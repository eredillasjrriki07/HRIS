package com.rdev.hris.identity.application.bootstrap;

import com.rdev.hris.identity.domain.role.PermissionCode;

import java.util.Set;

import static com.rdev.hris.identity.domain.role.IdentityPermissions.*;

/** PROPOSED seed matrix: the spec leaves these exact grants open (section 12.2) and they need approval. */
public final class SystemRoleSeeds {

    private SystemRoleSeeds() {
    }

    public static final Set<PermissionCode> USER_ADMIN_PERMISSIONS = Set.of(
            USERS_VIEW, USERS_INVITE, USERS_EDIT, USERS_DEACTIVATE, USERS_UNLOCK,
            ROLE_ASSIGNMENTS_MANAGE, ROLES_VIEW, PERMISSIONS_VIEW, SESSIONS_REVOKE);

    public static final Set<PermissionCode> AUDITOR_PERMISSIONS = Set.of(
            USERS_VIEW, ROLES_VIEW, PERMISSIONS_VIEW, AUDIT_VIEW);
}
