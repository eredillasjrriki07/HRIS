package com.rdev.hris.identity.application.token;

import java.time.Instant;

public record IssuedToken(String rawToken, Instant expiresAt) {

    @Override
    public String toString() {
        return "IssuedToken[rawToken=***, expiresAt=" + expiresAt + "]";
    }
}
