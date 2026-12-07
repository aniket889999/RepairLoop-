package com.repairloop.security;

import com.repairloop.domain.Role;

/** Authenticated caller extracted from the JWT. */
public record AuthPrincipal(Long userId, String email, String role) {

    public boolean is(Role r) {
        return r.name().equals(role);
    }

    public boolean isAdmin() {
        return is(Role.ADMIN);
    }
}
