package com.pilot.sim.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    // Short-lived cache to avoid a DB round-trip on every video range request.
    // Video streaming fires dozens of concurrent requests per seek; without this
    // the connection pool exhausts within seconds.
    private static final long CACHE_TTL_MS = 5 * 60 * 1_000L; // 5 minutes
    private final ConcurrentHashMap<String, UserDetails> userCache     = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long>        userCacheTime = new ConcurrentHashMap<>();

    private UserDetails loadCached(String email) {
        long now = System.currentTimeMillis();
        Long ts = userCacheTime.get(email);
        if (ts != null && (now - ts) < CACHE_TTL_MS) {
            return userCache.get(email);
        }
        UserDetails fresh = userDetailsService.loadUserByUsername(email);
        userCache.put(email, fresh);
        userCacheTime.put(email, now);
        return fresh;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        
        final String authHeader = request.getHeader("Authorization");
        final String jwt;
        final String userEmail;

        // Primary: Authorization header. Fallback: ?token= query param (used by <video src>).
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            jwt = authHeader.substring(7);
        } else {
            String tokenParam = request.getParameter("token");
            if (tokenParam == null || tokenParam.isBlank()) {
                filterChain.doFilter(request, response);
                return;
            }
            jwt = tokenParam;
        }
        
        try {
            userEmail = jwtService.extractUsername(jwt);
        } catch (Exception e) {
            // Catch ExpiredJwtException, SignatureException, etc.
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\": \"Invalid or expired token\"}");
            return;
        }

        if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            UserDetails userDetails = loadCached(userEmail);

            if (jwtService.isTokenValid(jwt, userDetails)) {
                UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                        userDetails,
                        null,
                        userDetails.getAuthorities()
                );
                authToken.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request)
                );
                SecurityContextHolder.getContext().setAuthentication(authToken);
            }
        }
        filterChain.doFilter(request, response);
    }
}
