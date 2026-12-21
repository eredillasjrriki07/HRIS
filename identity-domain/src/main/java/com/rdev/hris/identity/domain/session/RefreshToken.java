package com.rdev.hris.identity.domain.session;

import com.rdev.hris.identity.domain.shared.UuidV7;

import java.time.Instant;
import java.util.UUID;

/**
 * Only the SHA-256 hash is stored. The session is the rotation family. Mutators are package-private.
 */
public final class RefreshToken {

    private final UUID id;
    private final UUID sessionId;
    private final String tokenHash;
    private final Instant issuedAt;
    private final Instant expiresAt;
    private Instant usedAt;
    private UUID replacedById;
    private int graceReuseCount;

    private RefreshToken(UUID id, UUID sessionId, String tokenHash, Instant issuedAt, Instant expiresAt, Instant usedAt, UUID replacedById, int graceReuseCount) {
        this.id = id;
        this.sessionId = sessionId;
        this.tokenHash = tokenHash;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
        this.usedAt = usedAt;
        this.replacedById = replacedById;
        this.graceReuseCount = graceReuseCount;
    }

    static RefreshToken issue(UUID sessionId, String tokenHash, Instant now, Instant expiresAt) {
        return new RefreshToken(UuidV7.next(), sessionId, tokenHash, now, expiresAt, null, null, 0);
    }

    public static RefreshToken restore(UUID id, UUID sessionId, String tokenHash, Instant issuedAt, Instant expiresAt, Instant usedAt, UUID replacedById, int graceReuseCount) {
        return new RefreshToken(id, sessionId, tokenHash, issuedAt, expiresAt, usedAt, replacedById, graceReuseCount);
    }

    boolean isUsed() {
        return usedAt != null;
    }

    boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    void markUsed(Instant now) {
        this.usedAt = now;
    }

    void markReplacedBy(UUID newTokenId) {
        this.replacedById = newTokenId;
    }

    void registerGraceReuse() {
        this.graceReuseCount++;
    }

    public UUID id() {
        return id;
    }

    public UUID sessionId() {
        return sessionId;
    }

    public String tokenHash() {
        return tokenHash;
    }

    public Instant issuedAt() {
        return issuedAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public Instant usedAt() {
        return usedAt;
    }

    public UUID replacedById() {
        return replacedById;
    }

    public int graceReuseCount() {
        return graceReuseCount;
    }
}