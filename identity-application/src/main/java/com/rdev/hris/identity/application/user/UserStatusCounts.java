package com.rdev.hris.identity.application.user;

/** How many users there are per status, over all users. */
public record UserStatusCounts(long total, long active, long invited, long deactivated) {
}
