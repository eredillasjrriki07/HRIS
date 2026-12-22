package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.application.event.DomainEventPublisher;
import com.rdev.hris.identity.application.permission.GrantGuard;
import com.rdev.hris.identity.application.port.PasswordHasher;
import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.shared.Actors;
import com.rdev.hris.identity.application.token.OneTimeTokenService;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.role.Role;
import com.rdev.hris.identity.domain.session.OneTimeTokenPurpose;
import com.rdev.hris.identity.domain.user.Email;
import com.rdev.hris.identity.domain.user.PasswordPolicy;
import com.rdev.hris.identity.domain.user.User;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** The invitation link itself is created and e-mailed later by AccountEmailHandler. */
public final class InvitationService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final GrantGuard grantGuard;
    private final OneTimeTokenService tokens;
    private final PasswordHasher passwordHasher;
    private final PasswordPolicy passwordPolicy;
    private final DomainEventPublisher events;
    private final CurrentActor actor;
    private final UnitOfWork unitOfWork;
    private final Clock clock;

    public InvitationService(UserRepository users, RoleRepository roles, GrantGuard grantGuard,
                             OneTimeTokenService tokens, PasswordHasher passwordHasher, PasswordPolicy passwordPolicy,
                             DomainEventPublisher events, CurrentActor actor, UnitOfWork unitOfWork, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.grantGuard = grantGuard;
        this.tokens = tokens;
        this.passwordHasher = passwordHasher;
        this.passwordPolicy = passwordPolicy;
        this.events = events;
        this.actor = actor;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    /** Requires identity.users.invite. The caller must also hold every permission of the initial roles. */
    public UUID invite(String rawEmail, String displayName, Set<UUID> roleIds) {
        UUID callerId = Actors.requireUserId(actor);
        Email email = Email.of(rawEmail);
        return unitOfWork.execute(() -> {
            if (users.findByEmail(email).isPresent()) {
                throw IdentityErrors.emailTaken();
            }
            Instant now = clock.instant();
            User user = User.invite(email, displayName, callerId, now);
            for (UUID roleId : roleIds) {
                Role role = roles.findById(roleId).orElseThrow(IdentityErrors::roleNotFound);
                grantGuard.ensureCanAssign(callerId, role);
                user.assignRole(role.id(), callerId, now);
            }
            users.save(user);
            events.publishFrom(user);
            return user.id();
        });
    }

    /** Requires identity.users.invite. */
    public void resend(UUID userId) {
        UUID callerId = Actors.requireUserId(actor);
        unitOfWork.run(() -> {
            User user = users.findByIdForUpdate(userId).orElseThrow(IdentityErrors::userNotFound);
            user.resendInvitation(callerId, clock.instant());
            users.save(user);
            tokens.invalidateAll(userId, OneTimeTokenPurpose.INVITATION);
            events.publishFrom(user);
        });
    }

    public void accept(String rawToken, String password) {
        unitOfWork.run(() -> {
            UUID userId = tokens.consume(rawToken, OneTimeTokenPurpose.INVITATION);
            User user = users.findByIdForUpdate(userId).orElseThrow(IdentityErrors::invalidOneTimeToken);
            passwordPolicy.validate(password, user.email());
            user.activateFromInvitation(passwordHasher.hash(password), clock.instant());
            users.save(user);
            events.publishFrom(user);
        });
    }
}
