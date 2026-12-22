package com.rdev.hris.identity.application.port;

import java.time.Instant;
import java.util.UUID;

/** Issues the ES256 JWT. Permissions and roles must never be put in the token. */
@FunctionalInterface
public interface AccessTokenIssuer {

    String issue(UUID userId, UUID sessionId, boolean passwordChangeRequired, Instant issuedAt, Instant expiresAt);
}
