package com.rdev.hris.identity.application.permission;

import com.rdev.hris.identity.application.port.PermissionCatalogRepository;
import com.rdev.hris.identity.application.shared.ApplicationErrors;
import com.rdev.hris.identity.domain.role.PermissionCode;
import com.rdev.hris.identity.domain.role.PrivilegeEscalationPolicy;
import com.rdev.hris.identity.domain.role.Role;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A caller may only hand out permissions that the caller personally holds. */
public final class GrantGuard {

    private final EffectivePermissionService permissions;
    private final PermissionCatalogRepository catalog;

    public GrantGuard(EffectivePermissionService permissions, PermissionCatalogRepository catalog) {
        this.permissions = permissions;
        this.catalog = catalog;
    }

    /** Obsolete codes in the role are ignored: they grant nothing and nobody can hold them. */
    public void ensureCanAssign(UUID callerId, Role role) {
        Set<PermissionCode> granted = new HashSet<>(role.permissionCodes());
        granted.retainAll(catalog.activeCodes());
        PrivilegeEscalationPolicy.ensureCanGrant(permissions.resolve(callerId), granted);
    }

    /** For codes being newly added to a role; each must exist in the active catalog. */
    public void ensureCanAdd(UUID callerId, Set<PermissionCode> added) {
        Set<PermissionCode> unknown = new HashSet<>(added);
        unknown.removeAll(catalog.activeCodes());
        if (!unknown.isEmpty()) {
            throw ApplicationErrors.unknownPermissions(unknown.stream().map(PermissionCode::value).toList());
        }
        PrivilegeEscalationPolicy.ensureCanGrant(permissions.resolve(callerId), added);
    }
}
