package com.rdev.hris.identity.application.event;

import com.rdev.hris.identity.application.port.AccountMailer;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.token.IssuedToken;
import com.rdev.hris.identity.application.token.OneTimeTokenService;
import com.rdev.hris.identity.domain.event.IdentityEvents.*;
import com.rdev.hris.identity.domain.session.OneTimeTokenPurpose;
import com.rdev.hris.identity.domain.shared.DomainEvent;
import com.rdev.hris.identity.domain.user.User;
import com.rdev.hris.identity.domain.user.UserStatus;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * Called by the Outbox publisher, outside any transaction. Links are generated here, at send time, so no secret is
 * ever stored in the Outbox. A redelivered event sends a new link and invalidates the previous one.
 */
public final class AccountEmailHandler {

    private final UserRepository users;
    private final OneTimeTokenService tokens;
    private final AccountMailer mailer;
    private final UnitOfWork unitOfWork;
    private final Clock clock;

    public AccountEmailHandler(UserRepository users, OneTimeTokenService tokens, AccountMailer mailer,
                               UnitOfWork unitOfWork, Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.mailer = mailer;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    public void handle(DomainEvent event) {
        switch (event) {
            case UserInvited e -> sendInvitation(e.aggregateId());
            case InvitationResent e -> sendInvitation(e.aggregateId());
            case PasswordResetRequested e -> sendPasswordReset(e);
            case UserActivated e -> users.findById(e.aggregateId())
                    .ifPresent(user -> mailer.sendAccountActivated(user.email(), user.displayName()));
            case PasswordChanged e -> users.findById(e.aggregateId())
                    .ifPresent(user -> mailer.sendPasswordChanged(user.email(), user.displayName()));
            case AccountLocked e -> users.findById(e.aggregateId())
                    .ifPresent(user -> mailer.sendAccountLocked(user.email(), user.displayName(), e.lockedUntil()));
            default -> {
            }
        }
    }

    private void sendInvitation(UUID userId) {
        issue(userId, UserStatus.INVITED, OneTimeTokenPurpose.INVITATION).ifPresent(link -> mailer.sendInvitation(
                link.user().email(), link.user().displayName(), link.token().rawToken(), link.token().expiresAt()));
    }

    private void sendPasswordReset(PasswordResetRequested event) {
        if (!clock.instant().isBefore(event.occurredAt().plus(OneTimeTokenPurpose.PASSWORD_RESET.validity()))) {
            return; // delivered too late to still be what the user asked for
        }
        issue(event.aggregateId(), UserStatus.ACTIVE, OneTimeTokenPurpose.PASSWORD_RESET)
                .ifPresent(link -> mailer.sendPasswordReset(link.user().email(), link.user().displayName(),
                        link.token().rawToken(), link.token().expiresAt()));
    }

    /** Commits the token before the e-mail goes out, so a delivered link always works. */
    private Optional<Link> issue(UUID userId, UserStatus requiredStatus, OneTimeTokenPurpose purpose) {
        return unitOfWork.execute(() -> users.findByIdForUpdate(userId)
                .filter(user -> user.status() == requiredStatus)
                .map(user -> new Link(user, tokens.issue(userId, purpose))));
    }

    private record Link(User user, IssuedToken token) {
    }
}
