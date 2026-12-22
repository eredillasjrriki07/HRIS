package com.rdev.hris.identity.application;

import com.rdev.hris.identity.application.audit.AuditOutcome;
import com.rdev.hris.identity.application.auth.AuthTokens;
import com.rdev.hris.identity.domain.session.Session;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static com.rdev.hris.identity.application.IdentityFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class AuthenticationFlowTest {

    private final IdentityFixture f = new IdentityFixture();

    @Test
    void everyLoginFailureLooksTheSameAndCostsOneHashCheck() {
        f.activeUser("ann@hris.test");
        f.actor.signIn(f.adminId, null);
        f.invitations.invite("invited@hris.test", "Invited", java.util.Set.of());
        f.actor.signOut();

        for (String email : new String[]{"ann@hris.test", "nobody@hris.test", "invited@hris.test", "not-an-email", null}) {
            f.hashChecks = 0;
            assertFails("auth.invalid_credentials", () -> f.authentication.login(email, "wrong-password"));
            assertEquals(1, f.hashChecks);
        }
        assertEquals(5, f.audit.stream().filter(a -> a.action().equals("LoginFailed")
                && a.outcome() == AuditOutcome.FAILURE).count());
    }

    @Test
    void fiveFailuresLockTheAccountForFifteenMinutes() {
        f.activeUser("ann@hris.test");
        int rollbacks = f.uow.rollbacks;
        for (int i = 0; i < 5; i++) {
            assertFails("auth.invalid_credentials", () -> f.authentication.login("ann@hris.test", "wrong-password"));
        }
        assertEquals(rollbacks, f.uow.rollbacks, "failed attempts must be committed");
        assertEquals("locked", f.deliverMail().kind());
        assertFails("auth.invalid_credentials", () -> f.authentication.login("ann@hris.test", PASSWORD));

        f.clock.advance(Duration.ofMinutes(15));
        assertNotNull(f.authentication.login("ann@hris.test", PASSWORD));
    }

    @Test
    void refreshRotatesAndReuseRevokesTheSession() {
        f.activeUser("ann@hris.test");
        AuthTokens first = f.signIn("ann@hris.test", PASSWORD);
        AuthTokens second = f.authentication.refresh(first.refreshToken());
        assertNotEquals(first.refreshToken(), second.refreshToken());

        f.clock.advance(Duration.ofSeconds(11));
        int rollbacks = f.uow.rollbacks;
        assertFails("auth.invalid_refresh_token", () -> f.authentication.refresh(first.refreshToken()));
        assertEquals(rollbacks, f.uow.rollbacks, "the revocation must be committed");
        assertTrue(f.revocations.isRevoked(f.actor.userId, f.actor.sessionId));
        assertFails("auth.invalid_refresh_token", () -> f.authentication.refresh(second.refreshToken()));
    }

    @Test
    void parallelTabRefreshWithinGraceWindowIsAccepted() {
        f.activeUser("ann@hris.test");
        AuthTokens first = f.signIn("ann@hris.test", PASSWORD);
        f.authentication.refresh(first.refreshToken());
        assertNotNull(f.authentication.refresh(first.refreshToken()));
    }

    @Test
    void initialAdminMustChangePasswordAndOtherSessionsAreRevoked() {
        AuthTokens other = f.signIn(ADMIN_EMAIL, ADMIN_PASSWORD);
        UUID otherSession = f.actor.sessionId;
        AuthTokens current = f.signIn(ADMIN_EMAIL, ADMIN_PASSWORD);
        assertTrue(current.passwordChangeRequired());

        assertFails("identity.current_password_incorrect", () -> f.passwords.changePassword("nope", PASSWORD));
        assertFails("identity.password_unchanged", () -> f.passwords.changePassword(ADMIN_PASSWORD, ADMIN_PASSWORD));
        f.passwords.changePassword(ADMIN_PASSWORD, PASSWORD);

        assertTrue(f.revocations.isRevoked(f.adminId, otherSession));
        assertFalse(f.revocations.isRevoked(f.adminId, f.actor.sessionId));
        assertFails("auth.invalid_refresh_token", () -> f.authentication.refresh(other.refreshToken()));
        assertFalse(f.authentication.refresh(current.refreshToken()).passwordChangeRequired());
    }

    @Test
    void passwordResetIsSingleUseNewestLinkWinsAndSignsOutEverywhere() {
        f.activeUser("ann@hris.test");
        f.signIn("ann@hris.test", PASSWORD);
        f.passwords.forgotPassword("ANN@hris.test");
        String olderLink = f.deliverMail().token();
        f.passwords.forgotPassword("ann@hris.test");
        String link = f.deliverMail().token();

        assertFails("auth.invalid_token", () -> f.passwords.resetPassword(olderLink, "another-good-password"));
        f.passwords.resetPassword(link, "another-good-password");
        assertFails("auth.invalid_token", () -> f.passwords.resetPassword(link, "yet-another-password"));

        assertTrue(f.sessionRows.values().stream().allMatch(s -> s.revokedAt() != null));
        assertNotNull(f.authentication.login("ann@hris.test", "another-good-password"));
    }

    @Test
    void forgotPasswordForUnknownAccountsDoesNothingVisible() {
        f.passwords.forgotPassword("nobody@hris.test");
        f.passwords.forgotPassword("not-an-email");
        assertTrue(f.outbox.isEmpty());
    }

    @Test
    void resetLinkExpiresAfterOneHour() {
        f.activeUser("ann@hris.test");
        f.passwords.forgotPassword("ann@hris.test");
        String link = f.deliverMail().token();
        f.clock.advance(Duration.ofHours(1));
        assertFails("auth.invalid_token", () -> f.passwords.resetPassword(link, "another-good-password"));
    }

    @Test
    void aUserCannotRevokeSomeoneElsesSession() {
        f.activeUser("ann@hris.test");
        f.signIn("ann@hris.test", PASSWORD);
        Session anns = f.sessionRows.get(f.actor.sessionId);
        f.signIn(ADMIN_EMAIL, ADMIN_PASSWORD);
        assertFails("identity.session_not_found", () -> f.sessionService.revokeMine(anns.id()));
        assertNull(anns.revokedAt());
    }

    @Test
    void secretsNeverReachTheAuditLogOrOutbox() {
        f.activeUser("ann@hris.test");
        f.passwords.forgotPassword("ann@hris.test");
        AuthTokens tokens = f.signIn("ann@hris.test", PASSWORD);
        String recorded = f.audit.toString() + f.outbox + tokens;
        assertFalse(recorded.contains("secret-"));
        assertFalse(recorded.contains(PASSWORD));
        assertFalse(recorded.contains("jwt:"));
    }
}
