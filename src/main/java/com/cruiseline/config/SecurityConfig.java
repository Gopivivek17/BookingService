package com.cruiseline.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Resource-server security for a downstream service.
 *
 * Simpler than auth-service: this service only VALIDATES JWTs (via the filter)
 * and enforces roles. There is no username/password login here, so there is no
 * AuthenticationManager, DaoAuthenticationProvider, PasswordEncoder or
 * UserDetailsService. CORS is handled by the API gateway.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final HeaderAuthenticationFilter headerAuthenticationFilter;
    private final JwtAuthEntryPoint jwtAuthEntryPoint;

    // Only infra endpoints are public here. All business endpoints require a
    // valid token (individual methods further restrict by role via @PreAuthorize).
    private static final String[] PUBLIC_PATHS = {
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/actuator/health"
    };

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(eh -> eh.authenticationEntryPoint(jwtAuthEntryPoint))
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers(PUBLIC_PATHS).permitAll()
                    .anyRequest().authenticated()
            )
            .addFilterBefore(headerAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    public SecurityConfig(HeaderAuthenticationFilter headerAuthenticationFilter, JwtAuthEntryPoint jwtAuthEntryPoint) {
        this.headerAuthenticationFilter = headerAuthenticationFilter;
        this.jwtAuthEntryPoint = jwtAuthEntryPoint;
    }
}
