package com.rdev.hris.identity.domain.role;

import java.util.Set;

/**
 * Appendix A: Identity Phase 1 permission catalogue (code is the source of truth).
 */
public final class IdentityPermissions {

    private IdentityPermissions() {
    }

    public static final PermissionCode USERS_VIEW = PermissionCode.of("identity.users.view");
    public static final PermissionCode USERS_INVITE = PermissionCode.of("identity.users.invite");
    public static final PermissionCode USERS_EDIT = PermissionCode.of("identity.users.edit");
    public static final PermissionCode USERS_DEACTIVATE = PermissionCode.of("identity.users.deactivate");
    public static final PermissionCode USERS_UNLOCK = PermissionCode.of("identity.users.unlock");
    public static final PermissionCode ROLE_ASSIGNMENTS_MANAGE = PermissionCode.of("identity.role-assignments.manage");
    public static final PermissionCode ROLES_VIEW = PermissionCode.of("identity.roles.view");
    public static final PermissionCode ROLES_MANAGE = PermissionCode.of("identity.roles.manage");
    public static final PermissionCode PERMISSIONS_VIEW = PermissionCode.of("identity.permissions.view");
    public static final PermissionCode SESSIONS_REVOKE = PermissionCode.of("identity.sessions.revoke");
    public static final PermissionCode AUDIT_VIEW = PermissionCode.of("identity.audit.view");

    public static final Set<PermissionCode> ALL = Set.of(
            USERS_VIEW,
            USERS_INVITE,
            USERS_EDIT,
            USERS_DEACTIVATE,
            USERS_UNLOCK,
            ROLE_ASSIGNMENTS_MANAGE,
            ROLES_VIEW,
            ROLES_MANAGE,
            PERMISSIONS_VIEW,
            SESSIONS_REVOKE,
            AUDIT_VIEW
    );
}