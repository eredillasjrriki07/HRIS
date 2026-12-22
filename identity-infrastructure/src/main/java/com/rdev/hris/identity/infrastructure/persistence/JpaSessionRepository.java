package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.application.port.SessionRepository;
import com.rdev.hris.identity.application.shared.ApplicationErrors;
import com.rdev.hris.identity.domain.session.RefreshToken;
import com.rdev.hris.identity.domain.session.Session;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A long session collects thousands of rotated refresh tokens, so sessions are loaded without them. Only the lookup
 * by token loads one: the presented token, which is all that rotation needs. Saving never removes tokens.
 */
@Repository
@Transactional(readOnly = true)
class JpaSessionRepository implements SessionRepository {

    private static final String ACTIVE =
            "select s from SessionEntity s where s.userId = :userId and s.revokedAt is null and s.absoluteExpiresAt > :now";

    private final EntityManager em;

    JpaSessionRepository(EntityManager em) {
        this.em = em;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Session> findByIdForUpdate(UUID id) {
        return lock(id).map(entity -> entity.toDomain(List.of()));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Session> findByRefreshTokenHashForUpdate(String tokenHash) {
        return em.createQuery("select t from RefreshTokenEntity t where t.tokenHash = :hash", RefreshTokenEntity.class)
                .setParameter("hash", tokenHash)
                .getResultStream().findFirst()
                .flatMap(token -> lock(token.sessionId).map(session -> {
                    em.refresh(token); // another request may have rotated it while we waited for the lock
                    return session.toDomain(List.of(token.toDomain()));
                }));
    }

    @Override
    public List<Session> findActiveByUserId(UUID userId, Instant now) {
        return em.createQuery(ACTIVE + " order by s.createdAt desc", SessionEntity.class)
                .setParameter("userId", userId).setParameter("now", now)
                .getResultStream().map(entity -> entity.toDomain(List.of())).toList();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Session> findActiveByUserIdForUpdate(UUID userId, Instant now) {
        // Always locked in the same order, so two bulk revocations cannot deadlock.
        List<SessionEntity> found = em.createQuery(ACTIVE + " order by s.id", SessionEntity.class)
                .setParameter("userId", userId).setParameter("now", now).getResultList();
        return found.stream()
                .map(entity -> lock(entity.id).orElseThrow().toDomain(List.of()))
                .filter(session -> session.isActive(now)) // may have been revoked while we waited
                .toList();
    }

    @Override
    public Set<UUID> findIdsRevokedSince(Instant since) {
        return new HashSet<>(em.createQuery("select s.id from SessionEntity s where s.revokedAt >= :since", UUID.class)
                .setParameter("since", since).getResultList());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void save(Session session) {
        SessionEntity entity = em.find(SessionEntity.class, session.id());
        if (entity == null) {
            entity = new SessionEntity();
            entity.copyFrom(session);
            em.persist(entity);
        } else {
            if (entity.version != session.version()) {
                throw ApplicationErrors.concurrencyConflict();
            }
            entity.copyFrom(session);
        }
        em.flush(); // the session row must exist before its tokens
        session.refreshTokens().forEach(this::save);
        em.flush();
    }

    private void save(RefreshToken token) {
        RefreshTokenEntity entity = em.find(RefreshTokenEntity.class, token.id());
        if (entity == null) {
            entity = new RefreshTokenEntity();
            entity.copyFrom(token);
            em.persist(entity);
        } else {
            entity.copyFrom(token);
        }
    }

    private Optional<SessionEntity> lock(UUID id) {
        return RowLock.lockAndLoad(em, SessionEntity.class, id);
    }
}
