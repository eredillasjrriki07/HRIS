package com.rdev.hris.identity.domain.session;

import java.time.Duration;

public record SessionPolicy(Duration refreshTokenLifetime, Duration absoluteSessionCap, Duration reuseGraceWindow, int maxGraceReuses) {

    public static final SessionPolicy DEFAULT = new SessionPolicy(Duration.ofDays(7), Duration.ofDays(30), Duration.ofSeconds(10), 1);

    public SessionPolicy {
        if (refreshTokenLifetime.isNegative()
                || refreshTokenLifetime.isZero()
                || absoluteSessionCap.isNegative()
                || absoluteSessionCap.isZero()
                || reuseGraceWindow.isNegative()
                || maxGraceReuses < 0) {
            throw new IllegalArgumentException("Invalid session policy values");
        }
    }
}