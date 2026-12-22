package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.domain.user.UserStatus;

import java.time.Instant;
import java.util.UUID;

public record UserSummaryView(UUID id, String email, String displayName, UserStatus status, boolean lockedOut,
                              Instant lastLoginAt) {
}
