"""
seed_demo_data.py
─────────────────
Idempotent demo-data seeder for the AeroClarity jury demo.

What it does
============
1. (Optional) Wipes prior @aeroclarity.demo users + their flights from the
   database. Cascade-deletes flight_epochs / flight_analyses /
   flight_processing_jobs / flight_files first to satisfy FK constraints.
2. Registers one PILOT user per (crew, seat) pair found in
   ``fixtures/generated-demo-packages/demo-clean/``, skipping any pair
   listed in EXCLUDED_PILOT_PAIRS (default: c1 seat-0).
   Re-running is safe: existing users are detected and re-used.
3. Uploads ALL available demo-clean ZIPs for each included pilot so the
   jury sees complete scenario coverage.
4. Optionally sprinkles a few demo-partial uploads in for data-quality
   diversity (cognitive-only or stress+cognitive only).
5. Polls each upload until COMPLETED (or FAILED) and reports stats.

Dependencies
============
Standard library + ``curl`` (must be on PATH). Uses the postgres
client only for the wipe step.

Usage
=====
    python scripts/seed_demo_data.py            # full seed (wipes first)
    python scripts/seed_demo_data.py --no-wipe  # incremental — skip cleanup
    python scripts/seed_demo_data.py --wipe-only
    python scripts/seed_demo_data.py --dry-run  # show what would happen

Tuning knobs are at the top of the file.
"""
from __future__ import annotations

import argparse
import json
import os
import random
import re
import subprocess
import sys
import time
from dataclasses import dataclass

# Force UTF-8 stdout so the box-drawing characters render on Windows console.
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")

# ── Config ────────────────────────────────────────────────────────────────────
API_BASE       = os.environ.get("AEROCLARITY_API", "http://localhost:8080")
PG_BIN         = os.environ.get("PG_BIN", r"C:\Program Files\PostgreSQL\18\bin\psql.exe")
PG_HOST        = os.environ.get("PG_HOST", "localhost")
PG_USER        = os.environ.get("PG_USER", "postgres")
PG_DB          = os.environ.get("PG_DB", "pilot_sim_db")
PG_PASS        = os.environ.get("PG_PASS", "1004")

# Resolve to the workspace root (two levels up: backend/scripts/ → backend/ → workspace/).
WORKSPACE_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), os.pardir, os.pardir))
DEMO_CLEAN_DIR = os.path.join(WORKSPACE_ROOT, "fixtures", "generated-demo-packages", "demo-clean")
DEMO_PART_DIR  = os.path.join(WORKSPACE_ROOT, "fixtures", "generated-demo-packages", "demo-partial")

DEMO_EMAIL_SUFFIX = "@aeroclarity.demo"
DEMO_PASSWORD     = "demo12345"
# Active scenarios in the DB. demo-partial contains a few scenario 8/9
# packages that would fail upload (no DB row); we filter those out.
VALID_SCENARIO_IDS = {1, 2, 3, 5, 6, 7}

POLL_INTERVAL_S   = 1.0
POLL_TIMEOUT_S    = 45.0

# Pilots to completely exclude from demo seeding (no registration, no uploads).
EXCLUDED_PILOT_PAIRS: frozenset[tuple[str, int]] = frozenset({("c1", 0)})

# Coverage knobs:
# - PARTIAL_PROB controls the chance a pilot also gets a demo-partial flight
# - MIN/MAX_UPLOADS are kept for the partial-only fallback path
MIN_UPLOADS    = 3
MAX_UPLOADS    = 6
PARTIAL_PROB   = 0.35
RANDOM_SEED    = 42  # stable demo-coverage shape across runs

# ── HTTP helpers (stdlib + curl) ──────────────────────────────────────────────

def _curl_json(method: str, url: str, *, headers: dict | None = None, json_body: dict | None = None, fail_ok: bool = False) -> tuple[int, dict | str]:
    """Run a JSON request via curl. Returns (status_code, parsed_body or raw text)."""
    cmd = ["curl", "-s", "-o", "-", "-w", "\n%{http_code}", "-X", method, url]
    for k, v in (headers or {}).items():
        cmd += ["-H", f"{k}: {v}"]
    if json_body is not None:
        cmd += ["-H", "Content-Type: application/json", "-d", json.dumps(json_body)]
    result = subprocess.run(cmd, capture_output=True, text=True)
    raw = (result.stdout or "").rstrip()
    if "\n" not in raw:
        return -1, raw
    body, code_str = raw.rsplit("\n", 1)
    try:
        code = int(code_str)
    except ValueError:
        code = -1
    try:
        return code, json.loads(body) if body else {}
    except json.JSONDecodeError:
        if fail_ok:
            return code, body
        return code, body


def _curl_upload(token: str, file_path: str, user_id: int, scenario_id: int, crew_id: str) -> tuple[int, dict | str]:
    """Post the multipart upload via curl (-F handles multipart cleanly)."""
    url = f"{API_BASE}/api/flights/upload"
    cmd = [
        "curl", "-s", "-o", "-", "-w", "\n%{http_code}",
        "-X", "POST", url,
        "-H", f"Authorization: Bearer {token}",
        "-F", f"file=@{file_path}",
        "-F", f"userId={user_id}",
        "-F", f"scenarioId={scenario_id}",
        "-F", f"crewId={crew_id}",
    ]
    result = subprocess.run(cmd, capture_output=True, text=True)
    raw = (result.stdout or "").rstrip()
    if "\n" not in raw:
        return -1, raw
    body, code_str = raw.rsplit("\n", 1)
    try:
        code = int(code_str)
    except ValueError:
        code = -1
    try:
        return code, json.loads(body) if body else {}
    except json.JSONDecodeError:
        return code, body


# ── Postgres wipe (only demo users + their flights) ───────────────────────────

WIPE_SQL = r"""
DELETE FROM flight_epochs        WHERE flight_id IN (SELECT id FROM flights WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@aeroclarity.demo'));
DELETE FROM flight_analyses      WHERE flight_id IN (SELECT id FROM flights WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@aeroclarity.demo'));
DELETE FROM flight_processing_jobs WHERE flight_id IN (SELECT id FROM flights WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@aeroclarity.demo'));
DELETE FROM flight_files         WHERE flight_id IN (SELECT id FROM flights WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@aeroclarity.demo'));
DELETE FROM flights              WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@aeroclarity.demo');
DELETE FROM users                WHERE email LIKE '%@aeroclarity.demo';
"""

def wipe_demo_users():
    env = os.environ.copy()
    env["PGPASSWORD"] = PG_PASS
    print(f"  ▸ Wiping rows where email LIKE '%@aeroclarity.demo' …")
    result = subprocess.run(
        [PG_BIN, "-h", PG_HOST, "-U", PG_USER, "-d", PG_DB, "-c", WIPE_SQL],
        env=env, capture_output=True, text=True
    )
    if result.returncode != 0:
        print("    [ERR] psql wipe failed:", result.stderr[:500])
        sys.exit(1)
    # Show the DELETE row counts
    for line in result.stdout.splitlines():
        line = line.strip()
        if line.startswith("DELETE"):
            print(f"    {line}")


# ── Demo package discovery ────────────────────────────────────────────────────

@dataclass(frozen=True)
class PackageRef:
    path: str
    crew: str
    seat: int
    scenario_id: int
    quality: str  # "clean" | "partial"


_CLEAN_RE   = re.compile(r"^(c\d+)_seat(\d+)_scenario(\d+)_clean\.zip$")
_PARTIAL_RE = re.compile(r"^(c\d+)_seat(\d+)_scenario(\d+)_partial\.zip$")


def _scan(directory: str, regex: re.Pattern, quality: str) -> list[PackageRef]:
    if not os.path.isdir(directory):
        return []
    out: list[PackageRef] = []
    for name in sorted(os.listdir(directory)):
        m = regex.match(name)
        if not m:
            continue
        crew, seat, scen = m.groups()
        scenario_id = int(scen)
        if scenario_id not in VALID_SCENARIO_IDS:
            continue  # skip scenario 8/9 etc.
        out.append(PackageRef(
            path=os.path.join(directory, name),
            crew=crew, seat=int(seat),
            scenario_id=scenario_id, quality=quality,
        ))
    return out


def discover_packages() -> tuple[list[PackageRef], list[PackageRef]]:
    """Return (clean_packages, partial_packages)."""
    return (
        _scan(DEMO_CLEAN_DIR,   _CLEAN_RE,   "clean"),
        _scan(DEMO_PART_DIR,    _PARTIAL_RE, "partial"),
    )


# ── Pilot enrolment ───────────────────────────────────────────────────────────

@dataclass
class Pilot:
    crew: str
    seat: int
    email: str
    full_name: str
    user_id: int | None = None
    token: str | None = None


def make_pilot(crew: str, seat: int) -> Pilot:
    return Pilot(
        crew=crew, seat=seat,
        email=f"{crew}_s{seat}{DEMO_EMAIL_SUFFIX}",
        full_name=f"Pilot {crew.upper()} Seat {seat}",
    )


def register(p: Pilot) -> str:
    code, body = _curl_json("POST", f"{API_BASE}/api/auth/register", json_body={
        "email": p.email, "password": DEMO_PASSWORD,
        "fullName": p.full_name, "role": "PILOT",
    })
    # Spring returns 201 Created on a successful register.
    if 200 <= code < 300 and isinstance(body, dict) and "id" in body:
        p.user_id = body["id"]
        return "registered"
    # Already exists? login to fetch id
    if code in (400, 409) or (isinstance(body, str) and "already" in body.lower()):
        return _login(p)
    print(f"    [ERR] register {p.email}: {code} {body}")
    return "error"


def _login(p: Pilot) -> str:
    code, body = _curl_json("POST", f"{API_BASE}/api/auth/login", json_body={
        "email": p.email, "password": DEMO_PASSWORD,
    })
    if 200 <= code < 300 and isinstance(body, dict):
        p.user_id = body["id"]
        p.token = body["token"]
        return "existed"
    print(f"    [ERR] login {p.email}: {code} {body}")
    return "error"


def ensure_login(p: Pilot) -> bool:
    if p.token:
        return True
    return _login(p) == "existed"


# ── Upload + poll ─────────────────────────────────────────────────────────────

def upload_and_wait(p: Pilot, pkg: PackageRef) -> tuple[bool, str]:
    """Upload one package and poll until COMPLETED. Returns (ok, message)."""
    if not ensure_login(p):
        return False, "login failed"
    code, body = _curl_upload(p.token, pkg.path, p.user_id, pkg.scenario_id, p.crew)
    # Upload is async — Spring returns 202 Accepted, not 200.
    if not (200 <= code < 300) or not isinstance(body, dict) or "id" not in body:
        return False, f"upload {code}: {str(body)[:120]}"
    flight_id = body["id"]
    deadline = time.time() + POLL_TIMEOUT_S
    while time.time() < deadline:
        scode, sbody = _curl_json("GET", f"{API_BASE}/api/flights/{flight_id}/status",
                                  headers={"Authorization": f"Bearer {p.token}"})
        if 200 <= scode < 300 and isinstance(sbody, dict):
            st = sbody.get("status")
            if st == "COMPLETED":
                return True, f"#{flight_id} COMPLETED"
            if st == "FAILED":
                return False, f"#{flight_id} FAILED"
        time.sleep(POLL_INTERVAL_S)
    return False, f"#{flight_id} TIMEOUT after {POLL_TIMEOUT_S:.0f}s"


# ── Coverage planning ─────────────────────────────────────────────────────────

def pick_uploads(clean_for_pilot: list[PackageRef], partial_for_pilot: list[PackageRef], rng: random.Random) -> list[PackageRef]:
    """Upload ALL available clean packages for this pilot.

    For pilots that have no clean packages at all (edge case), fall back to
    all of their valid partial packages instead.  A small random subset of
    partial packages may also be appended to clean pilots so the
    data-coverage chips show some variation during the demo.
    """
    if not clean_for_pilot:
        # No clean packages — include all valid partials for this pilot.
        return list(partial_for_pilot)
    # Always upload every clean package (full scenario coverage for the jury).
    chosen = list(clean_for_pilot)
    # Optionally append one partial flight (~35 % of pilots) for variety.
    if partial_for_pilot and rng.random() < PARTIAL_PROB:
        chosen.append(rng.choice(partial_for_pilot))
    return chosen


# ── Main ──────────────────────────────────────────────────────────────────────

def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawTextHelpFormatter)
    ap.add_argument("--no-wipe",   action="store_true", help="Skip the @aeroclarity.demo wipe step.")
    ap.add_argument("--wipe-only", action="store_true", help="Only wipe; do not seed.")
    ap.add_argument("--dry-run",   action="store_true", help="Show plan; don't hit the API.")
    args = ap.parse_args()

    print("── AeroClarity demo seeder ──────────────────────────────────────────")
    print(f"  API:           {API_BASE}")
    print(f"  Clean dir:     {DEMO_CLEAN_DIR}")
    print(f"  Partial dir:   {DEMO_PART_DIR}")
    print(f"  Email suffix:  {DEMO_EMAIL_SUFFIX}")
    print()

    if not args.no_wipe and not args.dry_run:
        wipe_demo_users()
        print()
    elif args.dry_run and not args.no_wipe:
        print("  ▸ (dry-run: skipping the demo wipe step)")
        print()
    if args.wipe_only:
        print("  ▸ --wipe-only set, stopping after cleanup.")
        return

    clean_pkgs, partial_pkgs = discover_packages()
    pilot_keys: set[tuple[str, int]] = set()
    for pkg in clean_pkgs:
        if (pkg.crew, pkg.seat) not in EXCLUDED_PILOT_PAIRS:
            pilot_keys.add((pkg.crew, pkg.seat))
    for pkg in partial_pkgs:
        if (pkg.crew, pkg.seat) not in EXCLUDED_PILOT_PAIRS:
            pilot_keys.add((pkg.crew, pkg.seat))
    pilots = [make_pilot(c, s) for (c, s) in sorted(pilot_keys, key=lambda t: (int(t[0][1:]), t[1]))]
    excluded_label = ", ".join(f"{c}_s{s}" for c, s in sorted(EXCLUDED_PILOT_PAIRS))
    print(f"  ▸ Discovered {len(clean_pkgs)} clean + {len(partial_pkgs)} partial packages "
          f"→ {len(pilots)} unique pilots  (excluded: {excluded_label})")

    rng = random.Random(RANDOM_SEED)
    plan: list[tuple[Pilot, list[PackageRef]]] = []
    for p in pilots:
        own_clean   = [pkg for pkg in clean_pkgs   if pkg.crew == p.crew and pkg.seat == p.seat]
        own_partial = [pkg for pkg in partial_pkgs if pkg.crew == p.crew and pkg.seat == p.seat]
        plan.append((p, pick_uploads(own_clean, own_partial, rng)))

    total_uploads = sum(len(v) for _, v in plan)
    print(f"  ▸ Planning {total_uploads} uploads across {len(pilots)} pilots\n")

    if args.dry_run:
        for p, pkgs in plan:
            print(f"  {p.email:38s} → {len(pkgs):2d} flights")
            for pkg in pkgs:
                print(f"      {os.path.basename(pkg.path)}")
        return

    # 1) Register everyone first so login tokens are ready
    print("  ▸ Registering pilots …")
    for p in pilots:
        outcome = register(p)
        print(f"    {outcome:>11s}  {p.email}")
    print()

    # 2) Upload + poll each plan entry
    print("  ▸ Uploading flights …")
    ok = 0
    fail = 0
    failures: list[tuple[str, str, str]] = []
    t0 = time.time()
    for p, pkgs in plan:
        if not pkgs:
            continue
        ensure_login(p)
        for pkg in pkgs:
            success, msg = upload_and_wait(p, pkg)
            tag = "✓" if success else "✗"
            print(f"    {tag} {p.email[:24]:24s} {os.path.basename(pkg.path):46s} → {msg}")
            if success:
                ok += 1
            else:
                fail += 1
                failures.append((p.email, os.path.basename(pkg.path), msg))
    elapsed = time.time() - t0

    print()
    print("── Summary ──────────────────────────────────────────────────────────")
    print(f"  Pilots:    {len(pilots)}")
    print(f"  OK:        {ok}")
    print(f"  Failed:    {fail}")
    print(f"  Elapsed:   {elapsed:.1f}s")
    if failures:
        print()
        print("  Failures:")
        for email, pkg, msg in failures:
            print(f"    • {email} / {pkg} → {msg}")


if __name__ == "__main__":
    main()
