package com.rdev.hris.identity.infrastructure;

import com.rdev.hris.identity.application.audit.AuditEntryView;
import com.rdev.hris.identity.application.audit.AuditOutcome;
import com.rdev.hris.identity.application.audit.AuditSearch;
import com.rdev.hris.identity.application.audit.AuditService;
import com.rdev.hris.identity.application.auth.AuthTokens;
import com.rdev.hris.identity.application.auth.PasswordService;
import com.rdev.hris.identity.application.bootstrap.IdentityBootstrap;
import com.rdev.hris.identity.application.permission.EffectivePermissionService;
import com.rdev.hris.identity.application.permission.IdentityPermissionDeclarations;
import com.rdev.hris.identity.application.role.RoleService;
import com.rdev.hris.identity.application.session.SessionService;
import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.application.shared.PageRequest;
import com.rdev.hris.identity.application.user.UserAdministrationService;
import com.rdev.hris.identity.application.user.UserQueryService;
import com.rdev.hris.identity.application.user.UserSearch;
import com.rdev.hris.identity.application.user.UserSortField;
import com.rdev.hris.identity.application.user.UserStatusCounts;
import com.rdev.hris.identity.application.user.UserSummaryView;
import com.rdev.hris.identity.contracts.event.UserActivatedEvent;
import com.rdev.hris.identity.domain.role.IdentityPermissions;
import com.rdev.hris.identity.domain.role.SystemRoles;
import com.rdev.hris.identity.domain.user.UserStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IdentityFlowIntegrationTest extends IntegrationTest {

    @Autowired PasswordService passwords;
    @Autowired SessionService sessions;
    @Autowired UserAdministrationService administration;
    @Autowired UserQueryService queries;
    @Autowired RoleService roleService;
    @Autowired EffectivePermissionService permissions;
    @Autowired AuditService audit;
    @Autowired IdentityBootstrap bootstrap;
    @Autowired TestApplication application;

    @Test
    void startupSeedsRolesAndAdminAndCanBeRepeated() {
        bootstrap.run(List.of(new IdentityPermissionDeclarations()), Optional.empty());
        assertEquals(3, roles.findAll().stream().filter(r -> r.isSystem()).count());
        assertEquals(IdentityPermissions.ALL, permissions.forUser(adminId));
        assertTrue(users.findById(adminId).orElseThrow().mustChangePassword());
        assertTrue(users.findById(adminId).orElseThrow().passwordHash().startsWith("{argon2id}$argon2id$"));
    }

    @Test
    void inviteAcceptLoginRefreshAndReuseDetection() {
        String email = uniqueEmail();
        UUID id = activeUser(email);
        AuthTokens first = signIn(email, PASSWORD);

        Jwt jwt = jwtDecoder.decode(first.accessToken());
        assertEquals(id.toString(), jwt.getSubject());
        assertEquals("k1", jwt.getHeaders().get("kid"));
        assertEquals("ES256", jwt.getHeaders().get("alg"));
        assertEquals(Set.of("sub", "sid", "jti", "iss", "aud", "iat", "exp"), jwt.getClaims().keySet());

        AuthTokens second = authentication.refresh(first.refreshToken());
        AuthTokens third = authentication.refresh(second.refreshToken());
        // Move the first use out of the 10-second grace window.
        jdbc.sql("update identity.identity_refresh_token set used_at = used_at - interval '1 minute' where used_at is not null")
                .update();
        assertFails("auth.invalid_refresh_token", () -> authentication.refresh(first.refreshToken()));
        assertFails("auth.invalid_refresh_token", () -> authentication.refresh(third.refreshToken()));
        assertThrows(JwtException.class, () -> jwtDecoder.decode(third.accessToken()));
        assertEquals("REFRESH_TOKEN_REUSE", jdbc.sql(
                "select revocation_reason from identity.identity_session where user_id = :id").param("id", id)
                .query(String.class).single());

        outbox.publishPending();
        assertTrue(application.integrationEvents.stream()
                .anyMatch(e -> e instanceof UserActivatedEvent a && a.userId().equals(id)));
    }

    @Test
    void passwordResetSignsOutEverywhere() {
        String email = uniqueEmail();
        activeUser(email);
        AuthTokens tokens = signIn(email, PASSWORD);
        passwords.forgotPassword(email);
        String link = deliveredToken(email);

        assertFails("identity.password_too_common", () -> passwords.resetPassword(link, "1QAZ2wsx3edc"));
        passwords.resetPassword(link, "another-good-passphrase"); // the failed attempt did not use up the link
        assertFails("auth.invalid_token", () -> passwords.resetPassword(link, "a-third-good-passphrase"));
        assertThrows(JwtException.class, () -> jwtDecoder.decode(tokens.accessToken()));
        assertFails("auth.invalid_credentials", () -> authentication.login(email, PASSWORD));
        assertNotNull(signIn(email, "another-good-passphrase"));
    }

    @Test
    void deactivationAndRoleChangesApplyImmediately() {
        String email = uniqueEmail();
        actor.signIn(adminId, null);
        String roleName = "Role " + UUID.randomUUID();
        UUID roleId = roleService.create(roleName, "Test", Set.of("identity.users.view", "identity.roles.view"));
        UUID id = activeUser(email, roleName);
        AuthTokens tokens = signIn(email, PASSWORD);
        assertEquals(List.of("identity.roles.view", "identity.users.view"), queries.me().permissions());

        actor.signIn(adminId, null);
        roleService.replacePermissions(roleId, Set.of("identity.users.view"), roleService.get(roleId).version());
        assertEquals(Set.of(IdentityPermissions.USERS_VIEW), permissions.forUser(id));
        assertFails("identity.concurrency_conflict", () -> roleService.update(roleId, "Other", null, 0));
        assertFails("identity.role_in_use", () -> roleService.delete(roleId));

        administration.deactivate(id);
        assertThrows(JwtException.class, () -> jwtDecoder.decode(tokens.accessToken()));
        assertTrue(permissions.forUser(id).isEmpty());
        administration.reactivate(id);
        assertThrows(JwtException.class, () -> jwtDecoder.decode(tokens.accessToken()), "the old session stays revoked");

        administration.removeRoleAssignment(id, queries.get(id).roleAssignments().getFirst().assignmentId());
        roleService.delete(roleId);
        assertFails("identity.role_not_found", () -> roleService.get(roleId));
    }

    @Test
    void sessionsAreListedAndRevoked() {
        String email = uniqueEmail();
        activeUser(email);
        AuthTokens first = signIn(email, PASSWORD);
        signIn(email, PASSWORD);
        var mine = sessions.listMine();
        assertEquals(2, mine.size());
        assertTrue(mine.getFirst().current());
        assertEquals(512, mine.getFirst().userAgent().length());
        sessions.revokeMine(mine.getLast().id());
        assertThrows(JwtException.class, () -> jwtDecoder.decode(first.accessToken()));
        assertEquals(1, sessions.listMine().size());
    }

    @Test
    void userSearchFiltersEscapesAndPages() {
        String marker = UUID.randomUUID().toString().substring(0, 8);
        actor.signIn(adminId, null);
        UUID auditor = roles.findByName(SystemRoles.AUDITOR).orElseThrow().id();
        invitations.invite("c-" + marker + "@hris.test", "Anna 100% " + marker, Set.of(auditor));
        invitations.invite("b-" + marker + "@hris.test", "berta " + marker, Set.of());
        invitations.invite("a-" + marker + "@hris.test", "Carl " + marker, Set.of(auditor));

        Page<UserSummaryView> page = search(marker, null, null, UserSortField.DISPLAY_NAME, 0, 2);
        assertEquals(3, page.totalItems());
        assertEquals(List.of("c-" + marker + "@hris.test", "b-" + marker + "@hris.test"),
                page.items().stream().map(UserSummaryView::email).toList());
        assertEquals(1, search(marker, null, null, UserSortField.DISPLAY_NAME, 1, 2).items().size());
        assertEquals(2, search(marker, UserStatus.INVITED, auditor, UserSortField.EMAIL, 0, 10).totalItems());
        assertEquals(0, search(marker, UserStatus.ACTIVE, null, UserSortField.LAST_LOGIN_AT, 0, 10).totalItems());
        assertEquals(1, search("100% " + marker, null, null, UserSortField.STATUS, 0, 10).totalItems());
        assertEquals(0, search("1%" + marker, null, null, UserSortField.CREATED_AT, 0, 10).totalItems());
    }

    private Page<UserSummaryView> search(String text, UserStatus status, UUID role, UserSortField sort, int page, int size) {
        return queries.search(new UserSearch(text, status, role, false, sort, false, new PageRequest(page, size)));
    }

    @Test
    void auditIsSearchableAndKeepsNullsAndDiffs() {
        actor.signIn(adminId, null);
        UUID roleId = roleService.create("Audited " + UUID.randomUUID(), null, Set.of());
        roleService.update(roleId, "Audited " + UUID.randomUUID(), "now described", 0);
        audit.recordAccessDenied("GET /api/v1/roles", java.util.Map.of("required", "identity.roles.view"));

        Page<AuditEntryView> found = audit.search(new AuditSearch(adminId, roleId, null, AuditOutcome.SUCCESS, null, null, null,
                new PageRequest(0, 10)));
        assertEquals(List.of("RoleUpdated", "RoleCreated"), found.items().stream().map(AuditEntryView::action).toList());
        AuditEntryView update = found.items().getFirst();
        assertEquals("admin@hris.test", update.actorEmail());
        assertTrue(update.before().containsKey("description"));
        assertNull(update.before().get("description"));
        assertEquals("now described", update.after().get("description"));
        assertEquals("trace-1", update.request().correlationId());
        assertTrue(audit.search(new AuditSearch(null, null, "AccessDenied", AuditOutcome.DENIED, null, null, null,
                new PageRequest(0, 10))).totalItems() >= 1);
    }

    @Test
    void listsShowRolesInvitationsLockoutsAndCounts() {
        String marker = UUID.randomUUID().toString().substring(0, 8);
        String active = "active-" + marker + "@hris.test";
        activeUser(active, SystemRoles.AUDITOR);
        actor.signIn(adminId, null);
        UUID auditor = roles.findByName(SystemRoles.AUDITOR).orElseThrow().id();
        long before = roleService.get(auditor).userCount();
        UserStatusCounts countsBefore = queries.countByStatus();
        String invited = "invited-" + marker + "@hris.test";
        UUID invitedId = invitations.invite(invited, "Invited", Set.of(auditor));
        assertNull(queries.get(invitedId).invitationExpiresAt(), "no link has been sent yet");
        deliveredToken(invited);
        assertEquals(before + 1, roleService.get(auditor).userCount());
        assertEquals(countsBefore.invited() + 1, queries.countByStatus().invited());
        assertEquals(countsBefore.total() + 1, queries.countByStatus().total());
        for (int i = 0; i < 5; i++) {
            assertFails("auth.invalid_credentials", () -> authentication.login(active, "not-the-passphrase"));
        }

        List<UserSummaryView> all = search(marker, null, null, UserSortField.EMAIL, 0, 10).items();
        assertEquals(List.of(List.of("Auditor"), List.of("Auditor")), all.stream().map(UserSummaryView::roles).toList());
        assertNotNull(all.getFirst().lockedUntil());
        assertNull(all.getFirst().invitationExpiresAt());
        assertNull(all.getLast().lockedUntil());
        assertEquals(queries.get(invitedId).invitationExpiresAt(), all.getLast().invitationExpiresAt());
        assertNotNull(all.getLast().invitationExpiresAt());
        assertEquals(List.of(active), queries.search(new UserSearch(marker, null, null, true, UserSortField.EMAIL, false,
                new PageRequest(0, 10))).items().stream().map(UserSummaryView::email).toList());
    }

    @Test
    void auditShowsNamesAndIsSearchableByThem() {
        String marker = UUID.randomUUID().toString().substring(0, 8);
        String email = "who-" + marker + "@hris.test";
        UUID id = activeUser(email);
        signIn(email, PASSWORD);
        sessions.logout();
        actor.signIn(adminId, null);
        administration.updateDisplayName(id, "Zoë " + marker, queries.get(id).version());
        UUID roleId = roleService.create("Team_" + marker, null, Set.of());

        List<AuditEntryView> found = auditAbout("ZOË " + marker);
        AuditEntryView renamed = found.stream().filter(e -> e.action().equals("UserProfileUpdated")).findFirst().orElseThrow();
        assertEquals("Zoë " + marker, renamed.subjectName());
        assertEquals(email, renamed.subjectEmail());
        assertEquals(users.findById(adminId).orElseThrow().displayName(), renamed.actorName());
        AuditEntryView session = found.stream().filter(e -> e.action().equals("SessionRevoked")).findFirst().orElseThrow();
        assertEquals("Zoë " + marker, session.subjectName());
        assertEquals("Team_" + marker, auditAbout("team_" + marker).getFirst().subjectName());
        assertTrue(auditAbout("team%" + marker).isEmpty());
        roleService.delete(roleId);
        assertTrue(auditAbout("team_" + marker).isEmpty());
    }

    private List<AuditEntryView> auditAbout(String text) {
        return audit.search(new AuditSearch(null, null, null, null, null, null, text, new PageRequest(0, 50))).items();
    }

    @Test
    void auditHistoryCannotBeChangedByTheApplicationOrTheOwner() throws SQLException {
        for (String sql : List.of("update identity.identity_audit_log set action = 'x'",
                "delete from identity.identity_audit_log", "truncate identity.identity_audit_log")) {
            DataAccessException denied = assertThrows(DataAccessException.class, () -> jdbc.sql(sql).update());
            assertTrue(denied.getMostSpecificCause().getMessage().contains("permission denied"));
            try (Connection owner = POSTGRES.createConnection(""); Statement statement = owner.createStatement()) {
                SQLException rejected = assertThrows(SQLException.class, () -> statement.execute(sql));
                assertTrue(rejected.getMessage().contains("append-only"));
            }
        }
    }

    @Test
    void failedMailIsRetriedAndNoSecretIsStored() {
        String email = uniqueEmail();
        actor.signIn(adminId, null);
        UUID id = invitations.invite(email, "Retry", Set.of());
        mail.broken = true;
        outbox.publishPending();
        assertEquals("org.springframework.mail.MailSendException", jdbc.sql(
                "select last_error from identity.identity_outbox where aggregate_id = :id and published_at is null")
                .param("id", id).query(String.class).single());

        mail.broken = false;
        outbox.publishPending();
        assertTrue(mail.sent.stream().noneMatch(m -> m.getTo()[0].equals(email)), "must wait before retrying");
        jdbc.sql("update identity.identity_outbox set next_attempt_at = now() - interval '1 minute' where aggregate_id = :id")
                .param("id", id).update();
        String token = deliveredToken(email);
        actor.signOut();
        invitations.accept(token, PASSWORD);

        AuthTokens tokens = signIn(email, PASSWORD);
        String stored = String.join("\n", jdbc.sql("""
                select payload::text || coalesce(last_error, '') from identity.identity_outbox
                union all select concat(before_state, after_state, details) from identity.identity_audit_log
                union all select token_hash from identity.identity_one_time_token
                union all select token_hash from identity.identity_refresh_token
                union all select password_hash from identity.identity_user""").query(String.class).list().stream()
                .map(String::valueOf).toList());
        for (String secret : List.of(token, PASSWORD, tokens.refreshToken(), tokens.accessToken())) {
            assertFalse(stored.contains(secret));
        }
    }
}
