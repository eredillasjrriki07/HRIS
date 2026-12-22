package com.rdev.hris.identity.application;

import com.rdev.hris.identity.application.audit.AuditEntry;
import com.rdev.hris.identity.application.audit.AuditSearch;
import com.rdev.hris.identity.application.audit.AuditService;
import com.rdev.hris.identity.application.auth.AuthTokens;
import com.rdev.hris.identity.application.auth.AuthenticationService;
import com.rdev.hris.identity.application.auth.PasswordService;
import com.rdev.hris.identity.application.bootstrap.IdentityBootstrap;
import com.rdev.hris.identity.application.bootstrap.InitialAdmin;
import com.rdev.hris.identity.application.event.AccountEmailHandler;
import com.rdev.hris.identity.application.event.CacheInvalidator;
import com.rdev.hris.identity.application.event.DomainEventPublisher;
import com.rdev.hris.identity.application.permission.*;
import com.rdev.hris.identity.application.port.*;
import com.rdev.hris.identity.application.role.RoleService;
import com.rdev.hris.identity.application.session.SessionService;
import com.rdev.hris.identity.application.shared.IdentitySettings;
import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.application.token.OneTimeTokenService;
import com.rdev.hris.identity.application.user.*;
import com.rdev.hris.identity.contracts.actor.ActorType;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.exception.DomainException;
import com.rdev.hris.identity.domain.role.PermissionCode;
import com.rdev.hris.identity.domain.role.Role;
import com.rdev.hris.identity.domain.session.OneTimeToken;
import com.rdev.hris.identity.domain.session.OneTimeTokenPurpose;
import com.rdev.hris.identity.domain.session.Session;
import com.rdev.hris.identity.domain.shared.DomainEvent;
import com.rdev.hris.identity.domain.user.*;
import org.junit.jupiter.api.function.Executable;

import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The real services wired to in-memory ports, already bootstrapped with one Super Admin. */
class IdentityFixture {

    static final String ADMIN_EMAIL = "admin@hris.test";
    static final String ADMIN_PASSWORD = "initial-admin-secret";
    static final String PASSWORD = "a-perfectly-fine-password";

    final MutableClock clock = new MutableClock();
    final FakeActor actor = new FakeActor();
    final FakeUnitOfWork uow = new FakeUnitOfWork();
    final Map<UUID, User> userRows = new LinkedHashMap<>();
    final Map<UUID, Role> roleRows = new LinkedHashMap<>();
    final Map<UUID, Session> sessionRows = new LinkedHashMap<>();
    final Map<UUID, OneTimeToken> tokenRows = new LinkedHashMap<>();
    final Map<String, CatalogEntry> catalogRows = new TreeMap<>();
    final List<DomainEvent> outbox = new ArrayList<>();
    final List<AuditEntry> audit = new ArrayList<>();
    final List<Mail> mails = new ArrayList<>();
    final Set<UUID> deactivated = new HashSet<>();
    final Set<UUID> revokedSessions = new HashSet<>();
    final Map<UUID, Set<PermissionCode>> permissionCache = new HashMap<>();
    int hashChecks;

    record Mail(String kind, String to, String token) {
    }

    final UserRepository users = new UserRepository() {
        public Optional<User> findById(UUID id) { return Optional.ofNullable(userRows.get(id)); }
        public Optional<User> findByIdForUpdate(UUID id) { return findById(id); }
        public Optional<User> findByEmail(Email e) {
            return userRows.values().stream().filter(u -> u.email().equals(e)).findFirst();
        }
        public List<User> findAllById(Collection<UUID> ids) {
            return userRows.values().stream().filter(u -> ids.contains(u.id())).toList();
        }
        public Page<User> search(UserSearch s, Instant now) { throw new UnsupportedOperationException(); }
        public Map<UserStatus, Long> countByStatus() {
            return userRows.values().stream().collect(Collectors.groupingBy(User::status, Collectors.counting()));
        }
        public boolean existsAny() { return !userRows.isEmpty(); }
        public long countActiveWithRole(UUID roleId) {
            return userRows.values().stream().filter(u -> u.status() == UserStatus.ACTIVE && u.hasRole(roleId)).count();
        }
        public Set<UUID> findDeactivatedIds() {
            return userRows.values().stream().filter(u -> u.status() == UserStatus.DEACTIVATED).map(User::id)
                    .collect(Collectors.toSet());
        }
        public void save(User u) { userRows.put(u.id(), u); }
    };
    final RoleRepository roles = new RoleRepository() {
        public Optional<Role> findById(UUID id) { return Optional.ofNullable(roleRows.get(id)); }
        public Optional<Role> findByName(String n) {
            return roleRows.values().stream().filter(r -> r.name().equalsIgnoreCase(n)).findFirst();
        }
        public Optional<Role> findByNameForUpdate(String n) { return findByName(n); }
        public List<Role> findAllById(Collection<UUID> ids) {
            return roleRows.values().stream().filter(r -> ids.contains(r.id())).toList();
        }
        public List<Role> findAll() { return List.copyOf(roleRows.values()); }
        public boolean isAssigned(UUID id) { return userRows.values().stream().anyMatch(u -> u.hasRole(id)); }
        public Map<UUID, Long> countUsers() {
            return userRows.values().stream().flatMap(u -> u.roleAssignments().stream())
                    .collect(Collectors.groupingBy(a -> a.roleId(), Collectors.counting()));
        }
        public void save(Role r) { roleRows.put(r.id(), r); }
        public void delete(Role r) { roleRows.remove(r.id()); }
    };
    final SessionRepository sessions = new SessionRepository() {
        public Optional<Session> findByIdForUpdate(UUID id) { return Optional.ofNullable(sessionRows.get(id)); }
        public Optional<Session> findByRefreshTokenHashForUpdate(String h) {
            return sessionRows.values().stream().filter(s -> s.findTokenByHash(h).isPresent()).findFirst();
        }
        public List<Session> findActiveByUserId(UUID id, Instant now) {
            return sessionRows.values().stream().filter(s -> s.userId().equals(id) && s.isActive(now)).toList();
        }
        public List<Session> findActiveByUserIdForUpdate(UUID id, Instant now) { return findActiveByUserId(id, now); }
        public Set<UUID> findIdsRevokedSince(Instant since) {
            return sessionRows.values().stream().filter(s -> s.revokedAt() != null && !s.revokedAt().isBefore(since))
                    .map(Session::id).collect(Collectors.toSet());
        }
        public void save(Session s) { sessionRows.put(s.id(), s); }
    };
    final OneTimeTokenRepository tokenRepository = new OneTimeTokenRepository() {
        public Optional<OneTimeToken> findByHashForUpdate(String h, OneTimeTokenPurpose p) {
            return tokenRows.values().stream().filter(t -> t.tokenHash().equals(h) && t.purpose() == p).findFirst();
        }
        public List<OneTimeToken> findUnused(UUID id, OneTimeTokenPurpose p) {
            return tokenRows.values().stream()
                    .filter(t -> t.userId().equals(id) && t.purpose() == p && t.usedAt() == null).toList();
        }
        public Map<UUID, Instant> findInvitationExpiries(Collection<UUID> ids) {
            return ids.stream().flatMap(id -> findUnused(id, OneTimeTokenPurpose.INVITATION).stream())
                    .collect(Collectors.toMap(OneTimeToken::userId, OneTimeToken::expiresAt));
        }
        public void save(OneTimeToken t) { tokenRows.put(t.id(), t); }
    };
    final PermissionCatalogRepository catalog = new PermissionCatalogRepository() {
        public Set<PermissionCode> activeCodes() {
            return catalogRows.values().stream().filter(e -> !e.obsolete()).map(e -> PermissionCode.of(e.code()))
                    .collect(Collectors.toSet());
        }
        public List<CatalogEntry> findAll() { return List.copyOf(catalogRows.values()); }
        public void synchronize(Collection<CatalogEntry> declared) {
            catalogRows.replaceAll((_, e) -> new CatalogEntry(e.code(), e.description(), e.module(), e.scopeType(),
                    e.delegable(), e.fieldGroup(), e.requires(), true));
            declared.forEach(e -> catalogRows.put(e.code(), e));
        }
    };
    final AuditLog auditLog = new AuditLog() {
        public void append(AuditEntry e) { audit.add(e); }
        public Page<AuditEntry> search(AuditSearch s) { throw new UnsupportedOperationException(); }
    };
    final EffectivePermissionCache permissions = new EffectivePermissionCache() {
        public Set<PermissionCode> get(UUID id, Supplier<Set<PermissionCode>> loader) {
            return permissionCache.computeIfAbsent(id, _ -> loader.get());
        }
        public void evict(UUID id) { permissionCache.remove(id); }
        public void evictAll() { permissionCache.clear(); }
    };
    final AccessRevocationCache revocations = new AccessRevocationCache() {
        public boolean isRevoked(UUID userId, UUID sessionId) {
            return deactivated.contains(userId) || revokedSessions.contains(sessionId);
        }
        public void userDeactivated(UUID id) { deactivated.add(id); }
        public void userReactivated(UUID id) { deactivated.remove(id); }
        public void sessionRevoked(UUID id) { revokedSessions.add(id); }
        public void rebuild(Set<UUID> u, Set<UUID> s) {
            deactivated.clear();
            deactivated.addAll(u);
            revokedSessions.clear();
            revokedSessions.addAll(s);
        }
    };
    final PasswordHasher hasher = new PasswordHasher() {
        public String hash(String raw) { return "hashed:" + raw; }
        public boolean matches(String raw, String hash) { hashChecks++; return hash.equals(hash(raw)); }
        public void verifyDummy(String raw) { hashChecks++; }
    };
    final SecretTokens secrets = new SecretTokens() {
        private int next;
        public String generate() { return "secret-" + ++next; }
        public String hash(String raw) { return "sha:" + raw; }
    };
    final AccountMailer mailer = new AccountMailer() {
        public void sendInvitation(Email to, String n, String t, Instant x) { mails.add(new Mail("invitation", to.value(), t)); }
        public void sendAccountActivated(Email to, String n) { mails.add(new Mail("activated", to.value(), null)); }
        public void sendPasswordReset(Email to, String n, String t, Instant x) { mails.add(new Mail("reset", to.value(), t)); }
        public void sendPasswordChanged(Email to, String n) { mails.add(new Mail("changed", to.value(), null)); }
        public void sendAccountLocked(Email to, String n, Instant u) { mails.add(new Mail("locked", to.value(), null)); }
    };

    final RequestContextProvider request = () -> new RequestContext("10.0.0.1", "JUnit", "trace-1");
    final IdentitySettings settings = IdentitySettings.DEFAULT;
    final PasswordPolicy passwordPolicy = new PasswordPolicy("password1234"::equals);
    final AuditService auditService = new AuditService(auditLog, users, roles, actor, request, uow, clock);
    final DomainEventPublisher publisher = new DomainEventPublisher((events, _) -> outbox.addAll(events), auditService,
            new CacheInvalidator(permissions, revocations), uow);
    final EffectivePermissionService effective = new EffectivePermissionService(users, roles, catalog, permissions);
    final GrantGuard grantGuard = new GrantGuard(effective, catalog);
    final OneTimeTokenService tokens = new OneTimeTokenService(tokenRepository, secrets, clock);
    final SessionService sessionService = new SessionService(sessions, users, publisher, actor, uow, clock);
    final AuthenticationService authentication = new AuthenticationService(users, sessions, hasher, secrets,
            (user, session, _, _, _) -> "jwt:" + user + ":" + session, auditService, publisher, request, uow, clock, settings);
    final PasswordService passwords = new PasswordService(users, hasher, passwordPolicy, tokens, sessionService,
            publisher, actor, uow, clock);
    final InvitationService invitations = new InvitationService(users, roles, grantGuard, tokens, hasher,
            passwordPolicy, publisher, actor, uow, clock);
    final UserAdministrationService administration = new UserAdministrationService(users, roles, grantGuard,
            new SuperAdminGuard(roles, users), sessionService, tokens, publisher, actor, uow, clock);
    final UserQueryService queries = new UserQueryService(users, roles, tokenRepository, effective, actor, clock);
    final RoleService roleService = new RoleService(roles, grantGuard, publisher, actor, uow, clock);
    final IdentityBootstrap bootstrap = new IdentityBootstrap(new PermissionCatalogService(catalog), catalog, roles,
            users, sessions, hasher, passwordPolicy, revocations, permissions, publisher, uow, clock, settings);
    private final AccountEmailHandler emails = new AccountEmailHandler(users, tokens, mailer, uow, clock);

    final UUID adminId;

    IdentityFixture() {
        actor.type = ActorType.SYSTEM;
        bootstrap.run(List.of(new IdentityPermissionDeclarations()),
                Optional.of(new InitialAdmin(ADMIN_EMAIL, "Admin", ADMIN_PASSWORD)));
        adminId = users.findByEmail(Email.of(ADMIN_EMAIL)).orElseThrow().id();
        outbox.clear();
        actor.signOut();
    }

    /** Delivers everything in the Outbox to the e-mail handler and returns the last mail sent. */
    Mail deliverMail() {
        List<DomainEvent> pending = List.copyOf(outbox);
        outbox.clear();
        pending.forEach(emails::handle);
        return mails.isEmpty() ? null : mails.getLast();
    }

    /** Invites (as the Super Admin) and activates a user; leaves nobody signed in. */
    UUID activeUser(String email, String... roleNames) {
        actor.signIn(adminId, null);
        UUID id = invitations.invite(email, "Someone", Arrays.stream(roleNames).map(this::roleId).collect(Collectors.toSet()));
        actor.signOut();
        invitations.accept(deliverMail().token(), PASSWORD);
        outbox.clear();
        return id;
    }

    UUID roleId(String name) {
        return roles.findByName(name).orElseThrow().id();
    }

    /** Signs in for real and makes the result the current actor. */
    AuthTokens signIn(String email, String password) {
        AuthTokens result = authentication.login(email, password);
        String[] jwt = result.accessToken().split(":");
        actor.signIn(UUID.fromString(jwt[1]), UUID.fromString(jwt[2]));
        return result;
    }

    static void assertFails(String code, Executable action) {
        assertEquals(code, assertThrows(DomainException.class, action).code());
    }

    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2027-01-01T00:00:00Z");
        void advance(Duration d) { now = now.plus(d); }
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId z) { return this; }
        public Instant instant() { return now; }
    }

    static class FakeActor implements CurrentActor {
        ActorType type = ActorType.ANONYMOUS;
        UUID userId;
        UUID sessionId;
        void signIn(UUID user, UUID session) { type = ActorType.USER; userId = user; sessionId = session; }
        void signOut() { type = ActorType.ANONYMOUS; userId = null; sessionId = null; }
        public ActorType type() { return type; }
        public Optional<UUID> userId() { return Optional.ofNullable(userId); }
        public Optional<UUID> sessionId() { return Optional.ofNullable(sessionId); }
        public boolean has(String code) { throw new UnsupportedOperationException(); }
    }

    /** Does not undo changes, but counts rollbacks so tests can prove that a change would have been committed. */
    static class FakeUnitOfWork implements UnitOfWork {
        int rollbacks;
        private int depth;
        private final List<Runnable> hooks = new ArrayList<>();

        public <T> T execute(Supplier<T> work) {
            depth++;
            T result;
            try {
                result = work.get();
            } catch (RuntimeException e) {
                depth--;
                rollbacks++;
                hooks.clear();
                throw e;
            }
            if (--depth == 0) {
                List<Runnable> committed = List.copyOf(hooks);
                hooks.clear();
                committed.forEach(Runnable::run);
            }
            return result;
        }

        public void afterCommit(Runnable action) {
            if (depth == 0) {
                throw new IllegalStateException("No transaction");
            }
            hooks.add(action);
        }
    }
}
