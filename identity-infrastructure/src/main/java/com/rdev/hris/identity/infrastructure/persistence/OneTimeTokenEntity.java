package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.domain.session.OneTimeToken;
import com.rdev.hris.identity.domain.session.OneTimeTokenPurpose;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "identity_one_time_token")
class OneTimeTokenEntity {

    @Id
    UUID id;
    @Enumerated(EnumType.STRING)
    OneTimeTokenPurpose purpose;
    UUID userId;
    String tokenHash;
    Instant createdAt;
    Instant expiresAt;
    Instant usedAt;

    void copyFrom(OneTimeToken token) {
        id = token.id();
        purpose = token.purpose();
        userId = token.userId();
        tokenHash = token.tokenHash();
        createdAt = token.createdAt();
        expiresAt = token.expiresAt();
        usedAt = token.usedAt();
    }

    OneTimeToken toDomain() {
        return OneTimeToken.restore(id, purpose, userId, tokenHash, createdAt, expiresAt, usedAt);
    }
}
