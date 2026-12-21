package com.rdev.hris.identity.domain.role;

import com.rdev.hris.identity.domain.exception.IdentityErrors;

import java.util.Set;
import java.util.TreeSet;

/**
 * A caller may assign a role or grant permissions only if the caller personally holds them.
 */
public final class PrivilegeEscalationPolicy {

    private PrivilegeEscalationPolicy() {
    }

    public static void ensureCanGrant(Set<PermissionCode> callerPermissions, Set<PermissionCode> granted) {
        Set<PermissionCode> missing = new TreeSet<>(granted);
        missing.removeAll(callerPermissions);
        if (!missing.isEmpty()) {
            throw IdentityErrors.privilegeEscalation(missing);
        }
    }
}