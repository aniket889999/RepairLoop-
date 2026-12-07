package com.repairloop.security;

import com.repairloop.domain.Role;

/**
 * Authenticated caller extracted from the JWT.
 *
 * @param tokenVersion the user's token version when the token was issued; a token is
 *                     rejected once the stored version moves on (logout, password change)
 */
public record AuthPrincipal(Long userId, String email, String role, int tokenVersion) {

    public boolean is(Role r) {
        return r.name().equals(role);
    }

    public boolean isAdmin() {
        return is(Role.ADMIN);
    }
}
