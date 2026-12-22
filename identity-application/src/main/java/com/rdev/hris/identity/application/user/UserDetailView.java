package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.domain.user.UserStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** @param version concurrency token to send back when updating */
public record UserDetailView(UUID id, String email, String displayName, UserStatus status, Instant lockedUntil,
                             Instant invitationExpiresAt, boolean mustChangePassword, Instant lastLoginAt, Instant createdAt, Instant updatedAt,
                             long version, List<RoleAssignmentView> roleAssignments) {
}
