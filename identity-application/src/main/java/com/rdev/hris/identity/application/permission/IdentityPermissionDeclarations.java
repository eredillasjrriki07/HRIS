package com.rdev.hris.identity.application.permission;

import com.rdev.hris.identity.contracts.permission.PermissionDeclaration;
import com.rdev.hris.identity.contracts.permission.PermissionDeclarationProvider;
import com.rdev.hris.identity.domain.role.PermissionCode;

import java.util.List;
import java.util.stream.Stream;

import static com.rdev.hris.identity.domain.role.IdentityPermissions.*;

/** Identity's own permissions (spec Appendix A). */
public final class IdentityPermissionDeclarations implements PermissionDeclarationProvider {

    @Override
    public String module() {
        return "identity";
    }

    @Override
    public List<PermissionDeclaration> permissions() {
        return List.of(
                declare(USERS_VIEW, "List and view users."),
                declare(USERS_INVITE, "Invite users and resend invitations.", USERS_VIEW),
                declare(USERS_EDIT, "Edit a user display name.", USERS_VIEW),
                declare(USERS_DEACTIVATE, "Deactivate and reactivate users.", USERS_VIEW),
                declare(USERS_UNLOCK, "Unlock locked accounts.", USERS_VIEW),
                declare(ROLE_ASSIGNMENTS_MANAGE, "Add and remove role assignments for users.", USERS_VIEW, ROLES_VIEW),
                declare(ROLES_VIEW, "View roles."),
                declare(ROLES_MANAGE, "Create, edit and delete roles; set their permissions.", ROLES_VIEW),
                declare(PERMISSIONS_VIEW, "View permission catalog."),
                declare(SESSIONS_REVOKE, "Revoke another user's sessions.", USERS_VIEW),
                declare(AUDIT_VIEW, "Query Identity audit log."));
    }

    private static PermissionDeclaration declare(PermissionCode code, String description, PermissionCode... requires) {
        return PermissionDeclaration.of(code.value(), description,
                Stream.of(requires).map(PermissionCode::value).toArray(String[]::new));
    }
}
