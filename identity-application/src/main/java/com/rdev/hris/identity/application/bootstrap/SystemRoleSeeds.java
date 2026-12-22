package com.rdev.hris.identity.application.bootstrap;

import com.rdev.hris.identity.domain.role.PermissionCode;

import java.util.Set;

import static com.rdev.hris.identity.domain.role.IdentityPermissions.*;

/** Approved seed matrix (2026-12-22); the spec left these exact grants open in section 12.2. */
public final class SystemRoleSeeds {

    private SystemRoleSeeds() {
    }

    public static final Set<PermissionCode> USER_ADMIN_PERMISSIONS = Set.of(
            USERS_VIEW, USERS_INVITE, USERS_EDIT, USERS_DEACTIVATE, USERS_UNLOCK,
            ROLE_ASSIGNMENTS_MANAGE, ROLES_VIEW, PERMISSIONS_VIEW, SESSIONS_REVOKE);

    public static final Set<PermissionCode> AUDITOR_PERMISSIONS = Set.of(
            USERS_VIEW, ROLES_VIEW, PERMISSIONS_VIEW, AUDIT_VIEW);
}
