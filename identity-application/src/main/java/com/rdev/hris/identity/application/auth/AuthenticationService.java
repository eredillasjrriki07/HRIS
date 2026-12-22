package com.rdev.hris.identity.application.auth;

import com.rdev.hris.identity.application.audit.AuditService;
import com.rdev.hris.identity.application.event.DomainEventPublisher;
import com.rdev.hris.identity.application.port.AccessTokenIssuer;
import com.rdev.hris.identity.application.port.PasswordHasher;
import com.rdev.hris.identity.application.port.RequestContext;
import com.rdev.hris.identity.application.port.RequestContextProvider;
import com.rdev.hris.identity.application.port.SecretTokens;
import com.rdev.hris.identity.application.port.SessionRepository;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.shared.IdentitySettings;
import com.rdev.hris.identity.domain.exception.DomainException;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.session.RefreshResult;
import com.rdev.hris.identity.domain.session.RefreshToken;
import com.rdev.hris.identity.domain.session.Session;
import com.rdev.hris.identity.domain.user.Email;
import com.rdev.hris.identity.domain.user.PasswordPolicy;
import com.rdev.hris.identity.domain.user.User;
import com.rdev.hris.identity.domain.user.UserStatus;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public final class AuthenticationService {

    private final UserRepository users;
    private final SessionRepository sessions;
    private final PasswordHasher passwordHasher;
    private final SecretTokens secrets;
    private final AccessTokenIssuer accessTokens;
    private final AuditService audit;
    private final DomainEventPublisher events;
    private final RequestContextProvider requestContext;
    private final UnitOfWork unitOfWork;
    private final Clock clock;
    private final IdentitySettings settings;

    public AuthenticationService(UserRepository users, SessionRepository sessions, PasswordHasher passwordHasher,
                                 SecretTokens secrets, AccessTokenIssuer accessTokens, AuditService audit,
                                 DomainEventPublisher events, RequestContextProvider requestContext,
                                 UnitOfWork unitOfWork, Clock clock, IdentitySettings settings) {
        this.users = users;
        this.sessions = sessions;
        this.passwordHasher = passwordHasher;
        this.secrets = secrets;
        this.accessTokens = accessTokens;
        this.audit = audit;
        this.events = events;
        this.requestContext = requestContext;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
        this.settings = settings;
    }

    /** Every failure gives the same auth.invalid_credentials error after the same password-hashing work. */
    public AuthTokens login(String email, String password) {
        Optional<User> found = findByEmail(email);
        // Hashing is slow on purpose, so it happens before the transaction that locks the user.
        String checkedHash = found.map(User::passwordHash).orElse(null);
        boolean passwordMatches = verify(password, checkedHash);

        if (found.isEmpty()) {
            audit.recordUnknownLogin();
            throw IdentityErrors.invalidCredentials();
        }
        UUID userId = found.get().id();

        // A failure is returned, not thrown, inside the transaction: throwing would roll back the failed-attempt count.
        Optional<AuthTokens> result = unitOfWork.execute(() -> {
            User user = users.findByIdForUpdate(userId).orElseThrow(IdentityErrors::invalidCredentials);
            Instant now = clock.instant();
            boolean accepted = passwordMatches
                    && checkedHash.equals(user.passwordHash()) // not changed while we were hashing
                    && user.canSignIn(now);
            if (!accepted) {
                user.recordFailedLogin(now, settings.lockoutPolicy());
                users.save(user);
                events.publishFrom(user);
                return Optional.empty();
            }
            return Optional.of(startSession(user, now));
        });
        return result.orElseThrow(IdentityErrors::invalidCredentials);
    }

    public AuthTokens refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw IdentityErrors.invalidRefreshToken();
        }
        String presentedHash = secrets.hash(rawRefreshToken);

        // As with login: detected reuse must commit the session revocation before we answer 401.
        Optional<AuthTokens> result = unitOfWork.execute(() -> {
            Session session = sessions.findByRefreshTokenHashForUpdate(presentedHash)
                    .orElseThrow(IdentityErrors::invalidRefreshToken);
            User user = users.findById(session.userId())
                    .filter(u -> u.status() == UserStatus.ACTIVE)
                    .orElseThrow(IdentityErrors::invalidRefreshToken);
            Instant now = clock.instant();
            String newRaw = secrets.generate();
            RefreshResult rotation = session.rotate(presentedHash, secrets.hash(newRaw), now, settings.sessionPolicy());
            sessions.save(session);
            events.publishFrom(session);
            return switch (rotation) {
                case RefreshResult.Rotated rotated ->
                        Optional.of(tokensFor(user, session, newRaw, rotated.newToken(), now));
                case RefreshResult.ReuseDetected _ -> Optional.empty();
            };
        });
        return result.orElseThrow(IdentityErrors::invalidRefreshToken);
    }

    private AuthTokens startSession(User user, Instant now) {
        RequestContext request = requestContext.current();
        String rawRefresh = secrets.generate();
        Session session = Session.start(user.id(), request.ipAddress(), request.userAgent(), secrets.hash(rawRefresh),
                now, settings.sessionPolicy());
        user.recordSuccessfulLogin(session.id(), now);
        users.save(user);
        sessions.save(session);
        events.publishFrom(user);
        return tokensFor(user, session, rawRefresh, session.refreshTokens().getFirst(), now);
    }

    private AuthTokens tokensFor(User user, Session session, String rawRefresh, RefreshToken refreshToken, Instant now) {
        Instant expiresAt = now.plus(settings.accessTokenLifetime());
        String accessToken = accessTokens.issue(user.id(), session.id(), user.mustChangePassword(), now, expiresAt);
        return new AuthTokens(accessToken, expiresAt, rawRefresh, refreshToken.expiresAt(), user.mustChangePassword());
    }

    private Optional<User> findByEmail(String raw) {
        try {
            return users.findByEmail(Email.of(raw));
        } catch (DomainException malformed) {
            return Optional.empty();
        }
    }

    private boolean verify(String password, String hash) {
        // A valid password is at most MAX_LENGTH code points, i.e. twice that many chars.
        boolean plausible = password != null && password.length() <= PasswordPolicy.MAX_LENGTH * 2;
        if (hash == null || !plausible) {
            passwordHasher.verifyDummy(plausible ? password : "");
            return false;
        }
        return passwordHasher.matches(password, hash);
    }
}
