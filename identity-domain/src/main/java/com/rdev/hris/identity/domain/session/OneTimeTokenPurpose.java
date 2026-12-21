package com.rdev.hris.identity.domain.session;

import java.time.Duration;

public enum OneTimeTokenPurpose {
    INVITATION(Duration.ofHours(72)),
    PASSWORD_RESET(Duration.ofHours(1));

    private final Duration validity;

    OneTimeTokenPurpose(Duration validity) {
        this.validity = validity;
    }

    public Duration validity() {
        return validity;
    }
}
