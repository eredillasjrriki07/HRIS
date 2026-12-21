package com.rdev.hris.identity.domain.role;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

public final class EffectivePermissions {

    private EffectivePermissions() {}

    /**
     * Union of permissions across the roles of the user's active assignments.
     * Codes absent from the active catalog (obsolete or undeclared) are ignored.
     */
    public static Set<PermissionCode> resolve(Collection<Role> roles, Set<PermissionCode> activeCatalog) {
        Set<PermissionCode> effective = new HashSet<>();
        for (Role role : roles) {
            if (role.isDeleted()) {
                continue;
            }
            for (PermissionCode code : role.permissionCodes()) {
                if (activeCatalog.contains(code)) {
                    effective.add(code);
                }
            }
        }
        return effective;
    }
}