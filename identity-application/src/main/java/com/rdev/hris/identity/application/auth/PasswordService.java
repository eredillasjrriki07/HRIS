package com.rdev.hris.identity.application.auth;

import com.rdev.hris.identity.application.event.DomainEventPublisher;
import com.rdev.hris.identity.application.port.PasswordHasher;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.session.SessionService;
import com.rdev.hris.identity.application.shared.Actors;
import com.rdev.hris.identity.application.shared.ApplicationErrors;
import com.rdev.hris.identity.application.token.OneTimeTokenService;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.exception.DomainException;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.session.OneTimeTokenPurpose;
import com.rdev.hris.identity.domain.session.RevocationReason;
import com.rdev.hris.identity.domain.user.Email;
import com.rdev.hris.identity.domain.user.PasswordPolicy;
import com.rdev.hris.identity.domain.user.User;

import java.time.Clock;
import java.util.UUID;

public final class PasswordService {

    private final UserRepository users;
    private final PasswordHasher passwordHasher;
    private final PasswordPolicy passwordPolicy;
    private final OneTimeTokenService tokens;
    private final SessionService sessions;
    private final DomainEventPublisher events;
    private final CurrentActor actor;
    private final UnitOfWork unitOfWork;
    private final Clock clock;

    public PasswordService(UserRepository users, PasswordHasher passwordHasher, PasswordPolicy passwordPolicy,
                           OneTimeTokenService tokens, SessionService sessions, DomainEventPublisher events,
                           CurrentActor actor, UnitOfWork unitOfWork, Clock clock) {
        this.users = users;
        this.passwordHasher = passwordHasher;
        this.passwordPolicy = passwordPolicy;
        this.tokens = tokens;
        this.sessions = sessions;
        this.events = events;
        this.actor = actor;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    /** Never reveals whether the account exists. The link is created and e-mailed later by AccountEmailHandler. */
    public void forgotPassword(String rawEmail) {
        Email email;
        try {
            email = Email.of(rawEmail);
        } catch (DomainException malformed) {
            return;
        }
        unitOfWork.run(() -> users.findByEmail(email).ifPresent(user -> {
            if (user.requestPasswordReset(clock.instant())) {
                events.publishFrom(user);
            }
        }));
    }

    public void resetPassword(String rawToken, String newPassword) {
        unitOfWork.run(() -> {
            UUID userId = tokens.consume(rawToken, OneTimeTokenPurpose.PASSWORD_RESET);
            User user = users.findByIdForUpdate(userId).orElseThrow(IdentityErrors::invalidOneTimeToken);
            passwordPolicy.validate(newPassword, user.email());
            apply(user, passwordHasher.hash(newPassword), true);
            sessions.revokeAll(userId, RevocationReason.PASSWORD_RESET, null);
        });
    }

    /** Keeps the current session. Its client should refresh to get a token without the forced-change claim. */
    public void changePassword(String currentPassword, String newPassword) {
        UUID userId = Actors.requireUserId(actor);
        UUID currentSessionId = Actors.requireSessionId(actor);

        User before = users.findById(userId).orElseThrow(IdentityErrors::userNotFound);
        String checkedHash = before.passwordHash();
        if (currentPassword == null || checkedHash == null || !passwordHasher.matches(currentPassword, checkedHash)) {
            throw ApplicationErrors.currentPasswordIncorrect();
        }
        passwordPolicy.validate(newPassword, before.email());
        if (newPassword.equals(currentPassword)) {
            throw ApplicationErrors.passwordUnchanged();
        }
        String newHash = passwordHasher.hash(newPassword);

        unitOfWork.run(() -> {
            User user = users.findByIdForUpdate(userId).orElseThrow(IdentityErrors::userNotFound);
            if (!checkedHash.equals(user.passwordHash())) {
                throw ApplicationErrors.concurrencyConflict();
            }
            apply(user, newHash, false);
            sessions.revokeAll(userId, RevocationReason.PASSWORD_CHANGED, currentSessionId);
        });
    }

    private void apply(User user, String newHash, boolean viaReset) {
        user.changePassword(newHash, viaReset, clock.instant());
        users.save(user);
        tokens.invalidateAll(user.id(), OneTimeTokenPurpose.PASSWORD_RESET);
        events.publishFrom(user);
    }
}
