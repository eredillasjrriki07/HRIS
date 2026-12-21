package com.rdev.hris.identity.domain.session;

import com.rdev.hris.identity.domain.event.IdentityEvents;
import com.rdev.hris.identity.domain.exception.DomainException;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.shared.AggregateRoot;
import com.rdev.hris.identity.domain.shared.UuidV7;

import java.time.Instant;
import java.util.*;

public final class Session extends AggregateRoot {

    private final UUID id; // the "sid" claim
    private final UUID userId;
    private final String ipAddress;
    private final String userAgent;
    private final Instant createdAt;
    private final Instant absoluteExpiresAt;
    private Instant revokedAt;
    private RevocationReason revocationReason;
    private final List<RefreshToken> refreshTokens = new ArrayList<>();

    private Session(UUID id, UUID userId, String ipAddress, String userAgent, Instant createdAt, Instant absoluteExpiresAt, Instant revokedAt, RevocationReason revocationReason) {
        this.id = id;
        this.userId = userId;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
        this.createdAt = createdAt;
        this.absoluteExpiresAt = absoluteExpiresAt;
        this.revokedAt = revokedAt;
        this.revocationReason = revocationReason;
    }

    // ------------------------------------------------------------------ factories

    /**
     * Creates the session with its initial refresh token (only the hash of the raw token is passed in).
     */
    public static Session start(UUID userId, String ipAddress, String userAgent, String initialRefreshTokenHash, Instant now, SessionPolicy policy) {
        Session session = new Session(UuidV7.next(), userId, truncate(ipAddress, 45), truncate(userAgent, 512), now, now.plus(policy.absoluteSessionCap()), null, null);
        session.refreshTokens.add(RefreshToken.issue(session.id, initialRefreshTokenHash, now, session.tokenExpiry(now, policy)));
        return session;
    }

    public static Session restore(UUID id, UUID userId, String ipAddress, String userAgent, Instant createdAt, Instant absoluteExpiresAt, Instant revokedAt, RevocationReason revocationReason, List<RefreshToken> tokens, long version) {
        Session session = new Session(id, userId, ipAddress, userAgent, createdAt, absoluteExpiresAt, revokedAt, revocationReason);
        session.refreshTokens.addAll(tokens);
        session.restoreVersion(version);
        return session;
    }

    // ------------------------------------------------------------------ behavior

    public boolean isActive(Instant now) {
        return revokedAt == null && now.isBefore(absoluteExpiresAt);
    }

    /**
     * Rotates the presented refresh token.
     * - Unused token: marks it used and issues a replacement.
     * - Used token inside the grace window (parallel tabs): issues one more replacement, bounded by
     * policy.maxGraceReuses(), so unlimited replay is impossible.
     * - Used token otherwise: revokes the whole session and returns ReuseDetected.
     *
     * @throws DomainException (auth.invalid_refresh_token) unknown, expired token or inactive session
     *                         (no state change)
     */
    public RefreshResult rotate(String presentedHash, String newTokenHash, Instant now, SessionPolicy policy) {
        if (!isActive(now)) {
            throw IdentityErrors.invalidRefreshToken();
        }
        RefreshToken presented = refreshTokens.stream()
                .filter(t -> t.tokenHash().equals(presentedHash))
                .findFirst()
                .orElseThrow(IdentityErrors::invalidRefreshToken);
        if (presented.isExpired(now)) {
            throw IdentityErrors.invalidRefreshToken();
        }

        if (presented.isUsed()) {
            boolean withinGrace = !now.isAfter(presented.usedAt().plus(policy.reuseGraceWindow()));
            if (withinGrace && presented.graceReuseCount() < policy.maxGraceReuses()) {
                presented.registerGraceReuse();
                RefreshToken replacement = RefreshToken.issue(id, newTokenHash, now, tokenExpiry(now, policy));
                refreshTokens.add(replacement);
                return new RefreshResult.Rotated(replacement, true);
            }
            raise(new IdentityEvents.RefreshTokenReuseDetected(UuidV7.next(), now, id, userId));
            revoke(RevocationReason.REFRESH_TOKEN_REUSE, now);
            return new RefreshResult.ReuseDetected();
        }

        RefreshToken replacement = RefreshToken.issue(id, newTokenHash, now, tokenExpiry(now, policy));
        presented.markUsed(now);
        presented.markReplacedBy(replacement.id());
        refreshTokens.add(replacement);
        return new RefreshResult.Rotated(replacement, false);
    }

    /**
     * Idempotent. Invalidates the whole refresh-token family.
     */
    public void revoke(RevocationReason reason, Instant now) {
        if (revokedAt != null) {
            return;
        }
        this.revokedAt = now;
        this.revocationReason = reason;
        raise(new IdentityEvents.SessionRevoked(UuidV7.next(), now, id, userId, reason.name()));
    }

    // ------------------------------------------------------------------ accessors

    public UUID id() {
        return id;
    }

    public UUID userId() {
        return userId;
    }

    public String ipAddress() {
        return ipAddress;
    }

    public String userAgent() {
        return userAgent;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant absoluteExpiresAt() {
        return absoluteExpiresAt;
    }

    public Instant revokedAt() {
        return revokedAt;
    }

    public RevocationReason revocationReason() {
        return revocationReason;
    }

    public List<RefreshToken> refreshTokens() {
        return Collections.unmodifiableList(refreshTokens);
    }

    public Optional<RefreshToken> findTokenByHash(String hash) {
        return refreshTokens.stream().filter(t -> t.tokenHash().equals(hash)).findFirst();
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Refresh token lifetime, capped by the 30-day absolute session cap.
     */
    private Instant tokenExpiry(Instant now, SessionPolicy policy) {
        Instant candidate = now.plus(policy.refreshTokenLifetime());
        return candidate.isAfter(absoluteExpiresAt) ? absoluteExpiresAt : candidate;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}