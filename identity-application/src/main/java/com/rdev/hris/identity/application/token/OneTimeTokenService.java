package com.rdev.hris.identity.application.token;

import com.rdev.hris.identity.application.port.OneTimeTokenRepository;
import com.rdev.hris.identity.application.port.SecretTokens;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.session.OneTimeToken;
import com.rdev.hris.identity.domain.session.OneTimeTokenPurpose;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Invitation and password-reset links. Every method must be called inside a transaction. */
public final class OneTimeTokenService {

    private final OneTimeTokenRepository tokens;
    private final SecretTokens secrets;
    private final Clock clock;

    public OneTimeTokenService(OneTimeTokenRepository tokens, SecretTokens secrets, Clock clock) {
        this.tokens = tokens;
        this.secrets = secrets;
        this.clock = clock;
    }

    /** Invalidates earlier links with the same purpose. */
    public IssuedToken issue(UUID userId, OneTimeTokenPurpose purpose) {
        invalidateAll(userId, purpose);
        String raw = secrets.generate();
        OneTimeToken token = OneTimeToken.issue(purpose, userId, secrets.hash(raw), clock.instant());
        tokens.save(token);
        return new IssuedToken(raw, token.expiresAt());
    }

    /** Uses up the link and returns the user it belongs to. */
    public UUID consume(String rawToken, OneTimeTokenPurpose purpose) {
        if (rawToken == null || rawToken.isBlank()) {
            throw IdentityErrors.invalidOneTimeToken();
        }
        OneTimeToken token = tokens.findByHashForUpdate(secrets.hash(rawToken), purpose)
                .orElseThrow(IdentityErrors::invalidOneTimeToken);
        token.consume(clock.instant());
        tokens.save(token);
        return token.userId();
    }

    public void invalidateAll(UUID userId, OneTimeTokenPurpose purpose) {
        Instant now = clock.instant();
        for (OneTimeToken token : tokens.findUnused(userId, purpose)) {
            token.invalidate(now);
            tokens.save(token);
        }
    }
}
