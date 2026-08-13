package com.cruiseline.config;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.List;

/**
 * Lightweight principal reconstructed from a JWT's claims (userId, email,
 * role). Downstream services have no users table, so — unlike auth-service —
 * this is NOT backed by a User entity or a database lookup.
 *
 * Exposes the same getUserId()/getEmail()/getRole() accessors the ported code
 * (e.g. AuditService) expects, plus a single ROLE_<role> authority so
 * @PreAuthorize("hasRole('ADMIN')") keeps working.
 */
public class UserPrincipal {

    private final Long userId;
    private final String email;
    private final String role;

    public UserPrincipal(Long userId, String email, String role) {
        this.userId = userId;
        this.email = email;
        this.role = role;
    }

    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    public Long getUserId() {
        return this.userId;
    }

    public String getEmail() {
        return this.email;
    }

    public String getRole() {
        return this.role;
    }
}
