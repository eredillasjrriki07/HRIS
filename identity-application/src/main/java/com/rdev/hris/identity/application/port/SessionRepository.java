package com.rdev.hris.identity.application.port;

import com.rdev.hris.identity.domain.session.Session;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** "ForUpdate" methods lock the rows until the transaction ends. */
public interface SessionRepository {

    Optional<Session> findByIdForUpdate(UUID id);

    /** Finds the session owning the token, whether or not that token has already been used. */
    Optional<Session> findByRefreshTokenHashForUpdate(String tokenHash);

    /** Not revoked and before the absolute expiry. */
    List<Session> findActiveByUserId(UUID userId, Instant now);

    List<Session> findActiveByUserIdForUpdate(UUID userId, Instant now);

    Set<UUID> findIdsRevokedSince(Instant since);

    void save(Session session);
}
