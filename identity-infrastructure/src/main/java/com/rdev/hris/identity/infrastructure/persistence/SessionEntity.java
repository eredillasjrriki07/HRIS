package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.domain.session.RefreshToken;
import com.rdev.hris.identity.domain.session.RevocationReason;
import com.rdev.hris.identity.domain.session.Session;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "identity_session")
class SessionEntity {

    @Id
    UUID id;
    UUID userId;
    String ipAddress;
    String userAgent;
    Instant createdAt;
    Instant absoluteExpiresAt;
    Instant revokedAt;
    @Enumerated(EnumType.STRING)
    RevocationReason revocationReason;
    @Version
    long version;

    void copyFrom(Session session) {
        id = session.id();
        userId = session.userId();
        ipAddress = session.ipAddress();
        userAgent = session.userAgent();
        createdAt = session.createdAt();
        absoluteExpiresAt = session.absoluteExpiresAt();
        revokedAt = session.revokedAt();
        revocationReason = session.revocationReason();
    }

    Session toDomain(List<RefreshToken> tokens) {
        return Session.restore(id, userId, ipAddress, userAgent, createdAt, absoluteExpiresAt, revokedAt,
                revocationReason, tokens, version);
    }
}
