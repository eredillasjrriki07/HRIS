package com.rdev.hris.identity.application.shared;

import com.rdev.hris.identity.domain.session.SessionPolicy;
import com.rdev.hris.identity.domain.user.LockoutPolicy;

import java.time.Duration;

/** Configurable values (spec Appendix C). */
public record IdentitySettings(Duration accessTokenLifetime, SessionPolicy sessionPolicy, LockoutPolicy lockoutPolicy) {

    public static final IdentitySettings DEFAULT =
            new IdentitySettings(Duration.ofMinutes(15), SessionPolicy.DEFAULT, LockoutPolicy.DEFAULT);

    public IdentitySettings {
        if (accessTokenLifetime.isNegative() || accessTokenLifetime.isZero()) {
            throw new IllegalArgumentException("accessTokenLifetime must be positive");
        }
    }
}
