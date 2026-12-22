package com.rdev.hris.identity.application.user;

import java.util.UUID;

public record RoleAssignmentView(UUID assignmentId, UUID roleId, String roleName) {
}
