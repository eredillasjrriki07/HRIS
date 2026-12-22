package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.application.event.DomainEventPublisher;
import com.rdev.hris.identity.application.permission.GrantGuard;
import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.session.SessionService;
import com.rdev.hris.identity.application.shared.Actors;
import com.rdev.hris.identity.application.shared.ApplicationErrors;
import com.rdev.hris.identity.application.token.OneTimeTokenService;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.role.Role;
import com.rdev.hris.identity.domain.session.OneTimeTokenPurpose;
import com.rdev.hris.identity.domain.session.RevocationReason;
import com.rdev.hris.identity.domain.user.User;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Endpoint permissions are enforced by the API layer; rules about the data itself are enforced here. */
public final class UserAdministrationService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final GrantGuard grantGuard;
    private final SuperAdminGuard superAdminGuard;
    private final SessionService sessions;
    private final OneTimeTokenService tokens;
    private final DomainEventPublisher events;
    private final CurrentActor actor;
    private final UnitOfWork unitOfWork;
    private final Clock clock;

    public UserAdministrationService(UserRepository users, RoleRepository roles, GrantGuard grantGuard,
                                     SuperAdminGuard superAdminGuard, SessionService sessions,
                                     OneTimeTokenService tokens, DomainEventPublisher events, CurrentActor actor,
                                     UnitOfWork unitOfWork, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.grantGuard = grantGuard;
        this.superAdminGuard = superAdminGuard;
        this.sessions = sessions;
        this.tokens = tokens;
        this.events = events;
        this.actor = actor;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    /** @param expectedVersion version the caller last read */
    public void updateDisplayName(UUID userId, String displayName, long expectedVersion) {
        change(userId, (user, callerId, now) -> {
            if (user.version() != expectedVersion) {
                throw ApplicationErrors.concurrencyConflict();
            }
            user.updateDisplayName(displayName, callerId, now);
        });
    }

    public void deactivate(UUID userId) {
        change(userId, (user, callerId, now) -> {
            user.deactivate(callerId, superAdminGuard.isLastActive(user), now);
            sessions.revokeAll(userId, RevocationReason.USER_DEACTIVATED, null);
            tokens.invalidateAll(userId, OneTimeTokenPurpose.PASSWORD_RESET);
        });
    }

    public void reactivate(UUID userId) {
        change(userId, User::reactivate);
    }

    public void unlock(UUID userId) {
        change(userId, User::unlock);
    }

    public void assignRole(UUID userId, UUID roleId) {
        change(userId, (user, callerId, now) -> {
            Role role = roles.findById(roleId).orElseThrow(IdentityErrors::roleNotFound);
            grantGuard.ensureCanAssign(callerId, role);
            user.assignRole(role.id(), callerId, now);
        });
    }

    public void removeRoleAssignment(UUID userId, UUID assignmentId) {
        change(userId, (user, callerId, now) -> {
            boolean isSuperAdminAssignment = user.roleAssignments().stream()
                    .filter(a -> a.id().equals(assignmentId))
                    .findFirst()
                    .flatMap(a -> roles.findById(a.roleId()))
                    .map(Role::isSuperAdmin)
                    .orElse(false);
            boolean removesLast = isSuperAdminAssignment && superAdminGuard.isLastActive(user);
            user.removeRoleAssignment(assignmentId, callerId, removesLast, now);
        });
    }

    private void change(UUID userId, UserChange change) {
        UUID callerId = Actors.requireUserId(actor);
        unitOfWork.run(() -> {
            User user = users.findByIdForUpdate(userId).orElseThrow(IdentityErrors::userNotFound);
            change.apply(user, callerId, clock.instant());
            users.save(user);
            events.publishFrom(user);
        });
    }

    @FunctionalInterface
    private interface UserChange {
        void apply(User user, UUID callerId, Instant now);
    }
}
