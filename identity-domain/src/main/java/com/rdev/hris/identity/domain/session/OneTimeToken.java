package com.rdev.hris.identity.domain.session;

import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.shared.UuidV7;

import java.time.Instant;
import java.util.UUID;

public final class OneTimeToken {

    private final UUID id;
    private final OneTimeTokenPurpose purpose;
    private final UUID userId;
    private final String tokenHash;
    private final Instant createdAt;
    private final Instant expiresAt;
    private Instant usedAt;

    private OneTimeToken(UUID id, OneTimeTokenPurpose purpose, UUID userId, String tokenHash, Instant createdAt, Instant expiresAt, Instant usedAt) {
        this.id = id;
        this.purpose = purpose;
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.usedAt = usedAt;
    }

    public static OneTimeToken issue(OneTimeTokenPurpose purpose, UUID userId, String tokenHash, Instant now) {
        return new OneTimeToken(UuidV7.next(), purpose, userId, tokenHash, now, now.plus(purpose.validity()), null);
    }

    public static OneTimeToken restore(UUID id, OneTimeTokenPurpose purpose, UUID userId, String tokenHash, Instant createdAt, Instant expiresAt, Instant usedAt) {
        return new OneTimeToken(id, purpose, userId, tokenHash, createdAt, expiresAt, usedAt);
    }

    public boolean isUsable(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    /** Single use: succeeds once, then throws. */
    public void consume(Instant now) {
        if (!isUsable(now)) {
            throw IdentityErrors.invalidOneTimeToken();
        }
        this.usedAt = now;
    }

    /** Supersede this token (a newer link was issued, or the password changed). Idempotent. */
    public void invalidate(Instant now) {
        if (usedAt == null) {
            this.usedAt = now;
        }
    }

    public UUID id() { return id; }
    public OneTimeTokenPurpose purpose() { return purpose; }
    public UUID userId() { return userId; }
    public String tokenHash() { return tokenHash; }
    public Instant createdAt() { return createdAt; }
    public Instant expiresAt() { return expiresAt; }
    public Instant usedAt() { return usedAt; }
}