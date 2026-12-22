package com.rdev.hris.identity.application.session;

import com.rdev.hris.identity.application.event.DomainEventPublisher;
import com.rdev.hris.identity.application.port.SessionRepository;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.shared.Actors;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.session.RevocationReason;
import com.rdev.hris.identity.domain.session.Session;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class SessionService {

    private final SessionRepository sessions;
    private final UserRepository users;
    private final DomainEventPublisher events;
    private final CurrentActor actor;
    private final UnitOfWork unitOfWork;
    private final Clock clock;

    public SessionService(SessionRepository sessions, UserRepository users, DomainEventPublisher events,
                          CurrentActor actor, UnitOfWork unitOfWork, Clock clock) {
        this.sessions = sessions;
        this.users = users;
        this.events = events;
        this.actor = actor;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    public List<SessionView> listMine() {
        UUID currentSessionId = actor.sessionId().orElse(null);
        return sessions.findActiveByUserId(Actors.requireUserId(actor), clock.instant()).stream()
                .map(s -> new SessionView(s.id(), s.ipAddress(), s.userAgent(), s.createdAt(), s.absoluteExpiresAt(),
                        s.id().equals(currentSessionId)))
                .toList();
    }

    public void revokeMine(UUID sessionId) {
        revokeOwned(sessionId);
    }

    public void logout() {
        revokeOwned(Actors.requireSessionId(actor));
    }

    public void logoutAll() {
        UUID userId = Actors.requireUserId(actor);
        unitOfWork.run(() -> revokeAll(userId, RevocationReason.LOGOUT_ALL, null));
    }

    /** Administrative: requires identity.sessions.revoke. */
    public void revokeAllOf(UUID userId) {
        unitOfWork.run(() -> {
            users.findByIdForUpdate(userId).orElseThrow(IdentityErrors::userNotFound);
            revokeAll(userId, RevocationReason.ADMIN_REVOKED, null);
        });
    }

    /**
     * For use by other use cases, inside their transaction.
     *
     * @param exceptSessionId session to keep, or null to revoke every session
     */
    public void revokeAll(UUID userId, RevocationReason reason, UUID exceptSessionId) {
        Instant now = clock.instant();
        for (Session session : sessions.findActiveByUserIdForUpdate(userId, now)) {
            if (!session.id().equals(exceptSessionId)) {
                revoke(session, reason, now);
            }
        }
    }

    private void revokeOwned(UUID sessionId) {
        UUID userId = Actors.requireUserId(actor);
        unitOfWork.run(() -> {
            Session session = sessions.findByIdForUpdate(sessionId)
                    .filter(s -> s.userId().equals(userId)) // someone else's session looks like an unknown one
                    .orElseThrow(IdentityErrors::sessionNotFound);
            revoke(session, RevocationReason.LOGOUT, clock.instant());
        });
    }

    private void revoke(Session session, RevocationReason reason, Instant now) {
        session.revoke(reason, now);
        sessions.save(session);
        events.publishFrom(session);
    }
}
