package com.rdev.hris.identity.application.auth;

import java.time.Instant;

public record AuthTokens(String accessToken, Instant accessTokenExpiresAt, String refreshToken,
                         Instant refreshTokenExpiresAt, boolean passwordChangeRequired) {

    @Override
    public String toString() {
        return "AuthTokens[accessToken=***, refreshToken=***]";
    }
}
