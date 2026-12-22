package com.rdev.hris.identity.application.port;

import com.rdev.hris.identity.domain.user.Email;

import java.time.Instant;

/** Builds and sends account e-mails. Raw tokens must never be logged. A failure must throw so that delivery is retried. */
public interface AccountMailer {

    void sendInvitation(Email to, String displayName, String rawToken, Instant expiresAt);

    void sendAccountActivated(Email to, String displayName);

    void sendPasswordReset(Email to, String displayName, String rawToken, Instant expiresAt);

    void sendPasswordChanged(Email to, String displayName);

    void sendAccountLocked(Email to, String displayName, Instant lockedUntil);
}
