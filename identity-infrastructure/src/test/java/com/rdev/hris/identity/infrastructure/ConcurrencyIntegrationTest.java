package com.rdev.hris.identity.infrastructure;

import com.rdev.hris.identity.application.auth.AuthTokens;
import com.rdev.hris.identity.application.user.UserAdministrationService;
import com.rdev.hris.identity.domain.role.SystemRoles;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.*;

/** Things that only go wrong when requests arrive at the same moment. */
class ConcurrencyIntegrationTest extends IntegrationTest {

    @Autowired UserAdministrationService administration;

    @Test
    void parallelWrongPasswordsAreAllCounted() throws Exception {
        String email = uniqueEmail();
        UUID id = activeUser(email);
        List<String> results = race(Collections.nCopies(5, () -> authentication.login(email, "wrong-passphrase")));
        assertEquals(Collections.nCopies(5, "auth.invalid_credentials"), results);
        assertNotNull(users.findById(id).orElseThrow().lockedUntil());
        assertFails("auth.invalid_credentials", () -> authentication.login(email, PASSWORD));
    }

    @Test
    void anInvitationLinkWorksOnlyOnce() throws Exception {
        String email = uniqueEmail();
        actor.signIn(adminId, null);
        invitations.invite(email, "Racer", Set.of());
        String token = deliveredToken(email);
        List<String> results = race(Collections.nCopies(4, () -> {
            invitations.accept(token, PASSWORD);
            return null;
        }));
        assertEquals(1, Collections.frequency(results, "ok"));
        assertEquals(3, Collections.frequency(results, "auth.invalid_token"));
    }

    @Test
    void theSameEmailCanOnlyBeInvitedOnce() throws Exception {
        String email = uniqueEmail();
        List<String> results = race(Collections.nCopies(4, () -> {
            actor.signIn(adminId, null);
            return invitations.invite(email, "Twin", Set.of());
        }));
        assertEquals(1, Collections.frequency(results, "ok"));
        assertEquals(3, Collections.frequency(results, "identity.email_taken"));
    }

    @Test
    void twoParallelTabsCanBothRefresh() throws Exception {
        String email = uniqueEmail();
        activeUser(email);
        AuthTokens tokens = signIn(email, PASSWORD);
        assertEquals(List.of("ok", "ok"),
                race(Collections.nCopies(2, () -> authentication.refresh(tokens.refreshToken()))));
    }

    /** Leaves the shared initial admin untouched by the end. */
    @Test
    void superAdminsCannotRemoveEachOtherAtTheSameTime() throws Exception {
        UUID first = activeUser(uniqueEmail(), SystemRoles.SUPER_ADMIN);
        UUID second = activeUser(uniqueEmail(), SystemRoles.SUPER_ADMIN);
        actor.signIn(first, null);
        administration.deactivate(adminId);
        try {
            List<Callable<?>> duel = List.of(() -> deactivateAs(first, second), () -> deactivateAs(second, first));
            List<String> results = race(duel);
            assertEquals(1, Collections.frequency(results, "ok"), results.toString());
            assertEquals(1, Collections.frequency(results, "identity.last_super_admin"), results.toString());
            assertEquals(1, users.countActiveWithRole(roles.findByName(SystemRoles.SUPER_ADMIN).orElseThrow().id()));
        } finally {
            actor.signIn(first, null);
            administration.reactivate(adminId);
        }
    }

    private Object deactivateAs(UUID caller, UUID target) {
        actor.signIn(caller, null);
        administration.deactivate(target);
        return null;
    }
}
