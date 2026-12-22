package com.rdev.hris.identity.infrastructure.security;

import com.rdev.hris.identity.application.port.AccessRevocationCache;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

final class RevocationValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2TokenValidatorResult REJECTED = OAuth2TokenValidatorResult.failure(
            new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The session is no longer valid", null));

    private final AccessRevocationCache revocations;

    RevocationValidator(AccessRevocationCache revocations) {
        this.revocations = revocations;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        try {
            UUID userId = UUID.fromString(token.getSubject());
            UUID sessionId = UUID.fromString(token.getClaimAsString("sid"));
            return revocations.isRevoked(userId, sessionId) ? REJECTED : OAuth2TokenValidatorResult.success();
        } catch (IllegalArgumentException | NullPointerException e) {
            return REJECTED; // sub or sid is missing or malformed
        }
    }
}
