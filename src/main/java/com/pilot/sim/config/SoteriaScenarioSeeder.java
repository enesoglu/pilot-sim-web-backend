package com.pilot.sim.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SoteriaScenarioSeeder implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    private record ScenarioSeed(
            long id,
            String code,
            String title,
            String description,
            String goal,
            boolean active
    ) {}

    /*
     * Platform scenario IDs intentionally use NASA's real scenario IDs:
     * 1, 2, 3, 5, 6, 7. Scenario 4 is documented but inactive/cancelled.
     *
     * Stress V16 CSV rows use a separate 0-5 chronological/run index. That is
     * kept inside the uploaded stress_v16.csv and should not be used as the
     * Spring flight.scenario_id.
     */
    private static final List<ScenarioSeed> SOTERIA_SCENARIOS = List.of(
            new ScenarioSeed(
                    1L,
                    "CHSLY FOUR",
                    "Traffic Compression & Energy Management",
                    "Simulates traffic merging at the CHSLY waypoint with significant profile changes from ATC, such as maintaining, increasing, or decreasing speed and being vectored off-profile. It represents a high energy demand scenario for the 737-800, requiring drag devices between CHSLY and NODEW.",
                    "Evaluate proactive energy management and response to late runway changes to RWY 18L and direct-to clearances designed to modulate traffic flow.",
                    true
            ),
            new ScenarioSeed(
                    2L,
                    "FILPZ THREE",
                    "Convective Weather",
                    "Features a moving thunderstorm front north of the arrival track, accompanied by radar attenuation and ambiguous cues from preceding aircraft regarding weather penetration. Includes reports of windshear, turbulence, and gusts affecting landing restrictions.",
                    "Assess decision-making regarding weather avoidance, such as requesting a divert or holding at PHAYE/FILPZ, and briefing for approach hazards.",
                    true
            ),
            new ScenarioSeed(
                    3L,
                    "BANKR TWO",
                    "Unanticipated Tailwinds & Autoflight Issues",
                    "Involves encountering tailwinds that differ from Flight Management Computer predictions, affecting aircraft spacing. Includes an autoflight failure where the autopilot fails to initiate a programmed turn at DEBBT, along with simulated pilot readback errors.",
                    "Monitor and mitigate spacing issues through energy management and ATC communication, and manually intervene to correct trajectory during autoflight failures.",
                    true
            ),
            new ScenarioSeed(
                    4L,
                    "JONZE TWO",
                    "Cancelled Scenario",
                    "This scenario was not included in the data collection due to experiment protocol time limitations.",
                    "N/A",
                    false
            ),
            new ScenarioSeed(
                    5L,
                    "MLLET TWO",
                    "Wake Turbulence & Communication Errors",
                    "Simulates a wake encounter behind heavy aircraft with associated roll upsets and speed loss. Includes an intentional ATC hearback/readback error regarding altitude constraints at MLLET.",
                    "Anticipate wake turbulence based on ATC communications and traffic flight paths, and identify or correct incorrect altitude clearances from ATC.",
                    true
            ),
            new ScenarioSeed(
                    6L,
                    "STOCR THREE",
                    "High Workload & Airport Flipping",
                    "Focuses on high workload management during complex FMS entries for outbound radials and a sudden airport flow flip where wind changes force a shift from South to North flow operations.",
                    "Manage temporal demands and mitigate challenges of clearance compliance under rapidly changing operational conditions.",
                    true
            ),
            new ScenarioSeed(
                    7L,
                    "PARQR THREE",
                    "Familiarization (Baseline)",
                    "A nominal scenario designed to allow pilots to acclimate to simulator controls and the research environment.",
                    "Provide a baseline for performance and allow for test conductor interaction and questions.",
                    true
            )
    );

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (ScenarioSeed scenario : SOTERIA_SCENARIOS) {
            upsertScenario(scenario);
        }
        resetPostgresIdentitySequence();
    }

    private void upsertScenario(ScenarioSeed scenario) {
        int updated = jdbcTemplate.update(
                """
                UPDATE scenarios
                   SET code = ?, title = ?, description = ?, goal = ?, active = ?
                 WHERE id = ?
                """,
                scenario.code(),
                scenario.title(),
                scenario.description(),
                scenario.goal(),
                scenario.active(),
                scenario.id()
        );

        if (updated == 0) {
            jdbcTemplate.update(
                    """
                    INSERT INTO scenarios (id, code, title, description, goal, active)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """,
                    scenario.id(),
                    scenario.code(),
                    scenario.title(),
                    scenario.description(),
                    scenario.goal(),
                    scenario.active()
            );
        }
    }

    private void resetPostgresIdentitySequence() {
        try {
            jdbcTemplate.execute(
                    "SELECT setval(pg_get_serial_sequence('scenarios', 'id'), GREATEST((SELECT MAX(id) FROM scenarios), 1), true)"
            );
        } catch (Exception ex) {
            log.debug("Skipping PostgreSQL scenarios id sequence reset: {}", ex.getMessage());
        }
    }
}
