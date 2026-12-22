package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.application.shared.PageRequest;
import com.rdev.hris.identity.domain.user.UserStatus;

import java.util.UUID;

/**
 * A null filter means "any".
 *
 * @param text matches part of the email or display name
 */
public record UserSearch(String text, UserStatus status, UUID roleId, UserSortField sort, boolean descending,
                         PageRequest page) {
}
