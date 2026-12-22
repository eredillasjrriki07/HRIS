package com.rdev.hris.identity.application.bootstrap;

import com.rdev.hris.identity.application.event.DomainEventPublisher;
import com.rdev.hris.identity.application.permission.PermissionCatalogService;
import com.rdev.hris.identity.application.port.AccessRevocationCache;
import com.rdev.hris.identity.application.port.EffectivePermissionCache;
import com.rdev.hris.identity.application.port.PasswordHasher;
import com.rdev.hris.identity.application.port.PermissionCatalogRepository;
import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.port.SessionRepository;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.shared.IdentitySettings;
import com.rdev.hris.identity.contracts.permission.PermissionDeclarationProvider;
import com.rdev.hris.identity.domain.role.PermissionCode;
import com.rdev.hris.identity.domain.role.Role;
import com.rdev.hris.identity.domain.role.SystemRoles;
import com.rdev.hris.identity.domain.user.Email;
import com.rdev.hris.identity.domain.user.PasswordPolicy;
import com.rdev.hris.identity.domain.user.User;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

/** Runs at every startup as the SYSTEM actor, before requests are served. Safe to repeat. */
public final class IdentityBootstrap {

    /** Covers clock differences between the token issuer and validator. */
    private static final Duration REVOCATION_MARGIN = Duration.ofMinutes(5);

    private final PermissionCatalogService catalogService;
    private final PermissionCatalogRepository catalog;
    private final RoleRepository roles;
    private final UserRepository users;
    private final SessionRepository sessions;
    private final PasswordHasher passwordHasher;
    private final PasswordPolicy passwordPolicy;
    private final AccessRevocationCache revocations;
    private final EffectivePermissionCache permissionCache;
    private final DomainEventPublisher events;
    private final UnitOfWork unitOfWork;
    private final Clock clock;
    private final IdentitySettings settings;

    public IdentityBootstrap(PermissionCatalogService catalogService, PermissionCatalogRepository catalog,
                             RoleRepository roles, UserRepository users, SessionRepository sessions,
                             PasswordHasher passwordHasher, PasswordPolicy passwordPolicy,
                             AccessRevocationCache revocations, EffectivePermissionCache permissionCache,
                             DomainEventPublisher events, UnitOfWork unitOfWork, Clock clock,
                             IdentitySettings settings) {
        this.catalogService = catalogService;
        this.catalog = catalog;
        this.roles = roles;
        this.users = users;
        this.sessions = sessions;
        this.passwordHasher = passwordHasher;
        this.passwordPolicy = passwordPolicy;
        this.revocations = revocations;
        this.permissionCache = permissionCache;
        this.events = events;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
        this.settings = settings;
    }

    /** @param initialAdmin required only while no user exists; ignored afterwards */
    public void run(Collection<PermissionDeclarationProvider> providers, Optional<InitialAdmin> initialAdmin) {
        unitOfWork.run(() -> {
            catalogService.synchronize(providers);
            Role superAdmin = seedSuperAdminRole();
            seedRole(SystemRoles.USER_ADMIN, "User administration and role assignments.",
                    SystemRoleSeeds.USER_ADMIN_PERMISSIONS);
            seedRole(SystemRoles.AUDITOR, "Read-only access and the audit log.", SystemRoleSeeds.AUDITOR_PERMISSIONS);
            if (!users.existsAny()) {
                createInitialAdmin(superAdmin, initialAdmin.orElseThrow(() -> new IllegalStateException(
                        "No users exist: the initial Super Admin must be configured")));
            }
        });
        permissionCache.evictAll(); // the catalog itself may have changed
        // Older revocations do not matter: every access token of those sessions has expired.
        Instant since = clock.instant().minus(settings.accessTokenLifetime()).minus(REVOCATION_MARGIN);
        revocations.rebuild(users.findDeactivatedIds(), sessions.findIdsRevokedSince(since));
    }

    private Role seedSuperAdminRole() {
        Set<PermissionCode> all = catalog.activeCodes();
        Instant now = clock.instant();
        Role role = roles.findByName(SystemRoles.SUPER_ADMIN).orElse(null);
        if (role == null) {
            role = Role.createSystem(SystemRoles.SUPER_ADMIN, "Full access to everything.", all, now);
        } else {
            role.syncFullCatalog(all, now);
        }
        roles.save(role);
        events.publishFrom(role);
        return role;
    }

    /** Only creates the role; later changes made by administrators are kept. */
    private void seedRole(String name, String description, Set<PermissionCode> permissions) {
        if (roles.findByName(name).isEmpty()) {
            Role role = Role.createSystem(name, description, permissions, clock.instant());
            roles.save(role);
            events.publishFrom(role);
        }
    }

    private void createInitialAdmin(Role superAdmin, InitialAdmin admin) {
        Email email = Email.of(admin.email());
        passwordPolicy.validate(admin.password(), email);
        Instant now = clock.instant();
        User user = User.bootstrapSuperAdmin(email, admin.displayName(), passwordHasher.hash(admin.password()), now);
        user.assignRole(superAdmin.id(), null, now);
        users.save(user);
        events.publishFrom(user);
    }
}
