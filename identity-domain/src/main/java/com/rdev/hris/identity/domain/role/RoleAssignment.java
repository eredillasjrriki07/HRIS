package com.rdev.hris.identity.domain.role;

import java.util.Objects;
import java.util.UUID;

/** Unique per (user, role, scope). Every active assignment is Global in the MVP. */
public record RoleAssignment(UUID id, UUID userId, UUID roleId, Scope scope) {

    public RoleAssignment {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(roleId, "roleId");
        Objects.requireNonNull(scope, "scope");
    }

    public boolean matches(UUID otherRoleId, Scope otherScope) {
        return roleId.equals(otherRoleId) && scope.equals(otherScope);
    }
}