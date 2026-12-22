package com.rdev.hris.identity.api.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.rdev.hris.identity.application.auth.AuthTokens;

import java.time.Instant;

/** The refresh token is only present for clients that asked for it in the body. */
@JsonInclude(JsonInclude.Include.NON_NULL)
record TokenResponse(String accessToken, String tokenType, Instant accessTokenExpiresAt, boolean passwordChangeRequired,
                     String refreshToken, Instant refreshTokenExpiresAt) {

    static TokenResponse withoutRefreshToken(AuthTokens tokens) {
        return new TokenResponse(tokens.accessToken(), "Bearer", tokens.accessTokenExpiresAt(),
                tokens.passwordChangeRequired(), null, null);
    }

    static TokenResponse withRefreshToken(AuthTokens tokens) {
        return new TokenResponse(tokens.accessToken(), "Bearer", tokens.accessTokenExpiresAt(),
                tokens.passwordChangeRequired(), tokens.refreshToken(), tokens.refreshTokenExpiresAt());
    }

    @Override
    public String toString() {
        return "TokenResponse[***]";
    }
}
