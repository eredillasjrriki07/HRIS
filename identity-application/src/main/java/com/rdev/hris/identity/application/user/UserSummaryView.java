package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.domain.user.UserStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** @param invitationExpiresAt only for invited users; null while no link has been sent yet */
public record UserSummaryView(UUID id, String email, String displayName, UserStatus status, boolean lockedOut,
                              Instant lockedUntil, Instant invitationExpiresAt, List<String> roles,
                              Instant lastLoginAt) {
}
