package com.rdev.hris.identity.application;

import com.rdev.hris.identity.application.event.IntegrationEventMapper;
import com.rdev.hris.identity.application.permission.IdentityPermissionDeclarations;
import com.rdev.hris.identity.contracts.event.UserActivatedEvent;
import com.rdev.hris.identity.contracts.event.UserDeactivatedEvent;
import com.rdev.hris.identity.contracts.permission.PermissionDeclaration;
import com.rdev.hris.identity.contracts.permission.PermissionDeclarationProvider;
import com.rdev.hris.identity.domain.role.IdentityPermissions;
import com.rdev.hris.identity.domain.role.SystemRoles;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.rdev.hris.identity.application.IdentityFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class AdministrationTest {

    private final IdentityFixture f = new IdentityFixture();

    private void asAdmin() {
        f.actor.signIn(f.adminId, null);
    }

    @Test
    void bootstrapIsIdempotentAndKeepsAdministratorChanges() {
        asAdmin();
        UUID auditor = f.roleId(SystemRoles.AUDITOR);
        f.roleService.replacePermissions(auditor, Set.of("identity.audit.view"), 0);

        f.bootstrap.run(List.of(new IdentityPermissionDeclarations()), Optional.empty());

        assertEquals(3, f.roleRows.size());
        assertEquals(1, f.userRows.size());
        assertEquals(List.of("identity.audit.view"), f.roleService.get(auditor).permissions());
    }

    @Test
    void newModulePermissionsReachSuperAdminAndRemovedOnesStopCounting() {
        PermissionDeclarationProvider leave = new PermissionDeclarationProvider() {
            public String module() { return "leave"; }
            public List<PermissionDeclaration> permissions() {
                return List.of(PermissionDeclaration.of("leave.requests.view", "View leave requests."));
            }
        };
        f.bootstrap.run(List.of(new IdentityPermissionDeclarations(), leave), Optional.empty());
        assertEquals(12, f.effective.forUser(f.adminId).size());

        f.bootstrap.run(List.of(new IdentityPermissionDeclarations()), Optional.empty());
        assertEquals(IdentityPermissions.ALL, f.effective.forUser(f.adminId));
        assertTrue(f.catalogRows.get("leave.requests.view").obsolete());
    }

    @Test
    void startupFailsWithoutAnInitialAdmin() {
        f.userRows.clear();
        assertThrows(IllegalStateException.class,
                () -> f.bootstrap.run(List.of(new IdentityPermissionDeclarations()), Optional.empty()));
    }

    @Test
    void resendingAnInvitationInvalidatesTheOldLink() {
        asAdmin();
        UUID id = f.invitations.invite("Ann@HRIS.test", "Ann", Set.of());
        String oldLink = f.deliverMail().token();
        f.invitations.resend(id);
        assertFails("auth.invalid_token", () -> f.invitations.accept(oldLink, PASSWORD));
        f.invitations.accept(f.deliverMail().token(), PASSWORD);
        assertFails("identity.email_taken", () -> f.invitations.invite("ann@hris.test", "Ann", Set.of()));
    }

    @Test
    void callersCannotGrantWhatTheyDoNotHold() {
        UUID userAdmin = f.activeUser("ua@hris.test", SystemRoles.USER_ADMIN);
        UUID target = f.activeUser("ann@hris.test");
        f.actor.signIn(userAdmin, null);

        f.administration.assignRole(target, f.roleId(SystemRoles.USER_ADMIN));
        assertFails("identity.duplicate_assignment",
                () -> f.administration.assignRole(target, f.roleId(SystemRoles.USER_ADMIN)));
        assertFails("identity.privilege_escalation",
                () -> f.administration.assignRole(target, f.roleId(SystemRoles.SUPER_ADMIN)));
        assertFails("identity.privilege_escalation",
                () -> f.invitations.invite("x@hris.test", "X", Set.of(f.roleId(SystemRoles.SUPER_ADMIN))));
        assertFails("identity.privilege_escalation",
                () -> f.roleService.create("Sneaky", null, Set.of("identity.audit.view")));
        assertFails("identity.unknown_permission",
                () -> f.roleService.create("Typo", null, Set.of("identity.users.veiw")));
    }

    @Test
    void theLastActiveSuperAdminIsProtected() {
        UUID userAdmin = f.activeUser("ua@hris.test", SystemRoles.USER_ADMIN);
        UUID assignment = f.userRows.get(f.adminId).roleAssignments().getFirst().id();
        f.actor.signIn(userAdmin, null);
        assertFails("identity.last_super_admin", () -> f.administration.deactivate(f.adminId));
        assertFails("identity.last_super_admin", () -> f.administration.removeRoleAssignment(f.adminId, assignment));

        f.activeUser("second@hris.test", SystemRoles.SUPER_ADMIN);
        f.actor.signIn(userAdmin, null);
        f.administration.removeRoleAssignment(f.adminId, assignment);
        assertTrue(f.effective.forUser(f.adminId).isEmpty());
    }

    @Test
    void deactivationTakesEffectImmediately() {
        UUID ann = f.activeUser("ann@hris.test", SystemRoles.AUDITOR);
        var tokens = f.signIn("ann@hris.test", PASSWORD);
        UUID session = f.actor.sessionId;
        assertEquals(4, f.effective.forUser(ann).size());
        assertFails("identity.cannot_deactivate_self", () -> f.administration.deactivate(ann));

        asAdmin();
        f.outbox.clear();
        f.administration.deactivate(ann);

        assertTrue(f.revocations.isRevoked(ann, session));
        assertTrue(f.effective.forUser(ann).isEmpty());
        assertFails("auth.invalid_refresh_token", () -> f.authentication.refresh(tokens.refreshToken()));
        assertFails("auth.invalid_credentials", () -> f.authentication.login("ann@hris.test", PASSWORD));

        f.administration.reactivate(ann);
        assertNotNull(f.authentication.login("ann@hris.test", PASSWORD));
        assertTrue(f.revokedSessions.contains(session), "the old session stays revoked");

        var published = f.outbox.stream().flatMap(e -> IntegrationEventMapper.map(e).stream()).toList();
        assertEquals(2, published.size());
        assertInstanceOf(UserDeactivatedEvent.class, published.get(0));
        assertInstanceOf(UserActivatedEvent.class, published.get(1));
    }

    @Test
    void roleChangesApplyToHoldersImmediately() {
        asAdmin();
        UUID role = f.roleService.create("Helpdesk", null, Set.of("identity.users.view"));
        UUID ann = f.activeUser("ann@hris.test", "Helpdesk");
        assertEquals(Set.of(IdentityPermissions.USERS_VIEW), f.effective.forUser(ann));

        asAdmin();
        f.roleService.replacePermissions(role, Set.of("identity.users.unlock"), 0);
        assertEquals(Set.of(IdentityPermissions.USERS_UNLOCK), f.effective.forUser(ann));
        assertFails("identity.role_in_use", () -> f.roleService.delete(role));
    }

    @Test
    void rolesAreProtectedAgainstConflictsAndSystemChanges() {
        asAdmin();
        UUID role = f.roleService.create("Helpdesk", null, Set.of());
        assertFails("identity.role_name_taken", () -> f.roleService.create("HELPDESK", null, Set.of()));
        assertFails("identity.concurrency_conflict", () -> f.roleService.update(role, "Support", null, 7));
        assertFails("identity.system_role_protected", () -> f.roleService.delete(f.roleId(SystemRoles.AUDITOR)));
        assertFails("identity.system_role_protected",
                () -> f.roleService.replacePermissions(f.roleId(SystemRoles.SUPER_ADMIN), Set.of(), 0));
        f.roleService.delete(role);
        assertFails("identity.role_not_found", () -> f.roleService.get(role));
    }

    @Test
    void profileEditIsAuditedWithActorAndDiff() {
        asAdmin();
        f.administration.updateDisplayName(f.adminId, "Boss", 0);
        assertFails("identity.concurrency_conflict", () -> f.administration.updateDisplayName(f.adminId, "X", 3));
        var entry = f.audit.getLast();
        assertEquals("UserProfileUpdated", entry.action());
        assertEquals(ADMIN_EMAIL, entry.actorEmail());
        assertEquals("Admin", entry.before().get("displayName"));
        assertEquals("Boss", entry.after().get("displayName"));
        assertEquals("10.0.0.1", entry.request().ipAddress());
        assertEquals("Boss", f.queries.me().displayName());
    }
}
