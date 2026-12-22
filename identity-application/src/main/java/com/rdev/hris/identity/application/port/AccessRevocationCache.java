package com.rdev.hris.identity.application.port;

import java.util.Set;
import java.util.UUID;

/** Checked on every authenticated request. An outage must never be treated as "not revoked". */
public interface AccessRevocationCache {

    boolean isRevoked(UUID userId, UUID sessionId);

    void userDeactivated(UUID userId);

    void userReactivated(UUID userId);

    void sessionRevoked(UUID sessionId);

    /** Called at startup, before the application serves requests. */
    void rebuild(Set<UUID> deactivatedUserIds, Set<UUID> revokedSessionIds);
}
