package com.rdev.hris.identity.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.rdev.hris.identity.application.port.AccessRevocationCache;
import com.rdev.hris.identity.application.shared.IdentitySettings;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * For a SINGLE application instance (spec 9.3). With several instances, a revocation on one would not reach the others:
 * replace this and the permission cache with a shared implementation (e.g. Redis) before scaling out.
 */
@Component
class InMemoryAccessRevocationCache implements AccessRevocationCache {

    private final Set<UUID> deactivatedUsers = ConcurrentHashMap.newKeySet();
    private final Cache<UUID, Boolean> revokedSessions;
    private volatile boolean ready;

    InMemoryAccessRevocationCache(IdentitySettings settings) {
        // Once every access token of the session has expired there is nothing left to block.
        revokedSessions = Caffeine.newBuilder()
                .expireAfterWrite(settings.accessTokenLifetime().plus(Duration.ofMinutes(5)))
                .build();
    }

    /** Until the first rebuild has finished, everything counts as revoked. */
    @Override
    public boolean isRevoked(UUID userId, UUID sessionId) {
        return !ready || deactivatedUsers.contains(userId) || revokedSessions.getIfPresent(sessionId) != null;
    }

    @Override
    public void userDeactivated(UUID userId) {
        deactivatedUsers.add(userId);
    }

    @Override
    public void userReactivated(UUID userId) {
        deactivatedUsers.remove(userId);
    }

    @Override
    public void sessionRevoked(UUID sessionId) {
        revokedSessions.put(sessionId, true);
    }

    @Override
    public void rebuild(Set<UUID> deactivatedUserIds, Set<UUID> revokedSessionIds) {
        deactivatedUsers.addAll(deactivatedUserIds);
        deactivatedUsers.retainAll(deactivatedUserIds);
        revokedSessionIds.forEach(this::sessionRevoked);
        ready = true;
    }
}
