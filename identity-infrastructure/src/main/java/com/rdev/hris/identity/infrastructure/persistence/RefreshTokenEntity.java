package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.domain.session.RefreshToken;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "identity_refresh_token")
class RefreshTokenEntity {

    @Id
    UUID id;
    UUID sessionId;
    String tokenHash;
    Instant issuedAt;
    Instant expiresAt;
    Instant usedAt;
    UUID replacedById;
    int graceReuseCount;

    void copyFrom(RefreshToken token) {
        id = token.id();
        sessionId = token.sessionId();
        tokenHash = token.tokenHash();
        issuedAt = token.issuedAt();
        expiresAt = token.expiresAt();
        usedAt = token.usedAt();
        replacedById = token.replacedById();
        graceReuseCount = token.graceReuseCount();
    }

    RefreshToken toDomain() {
        return RefreshToken.restore(id, sessionId, tokenHash, issuedAt, expiresAt, usedAt, replacedById, graceReuseCount);
    }
}
