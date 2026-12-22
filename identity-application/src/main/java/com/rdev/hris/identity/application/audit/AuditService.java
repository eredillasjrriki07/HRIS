package com.rdev.hris.identity.application.audit;

import com.rdev.hris.identity.application.port.AuditLog;
import com.rdev.hris.identity.application.port.RequestContextProvider;
import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.contracts.actor.ActorType;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.event.IdentityEvents.*;
import com.rdev.hris.identity.domain.role.Role;
import com.rdev.hris.identity.domain.shared.DomainEvent;
import com.rdev.hris.identity.domain.shared.UuidV7;
import com.rdev.hris.identity.domain.user.User;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class AuditService {

    private final AuditLog auditLog;
    private final UserRepository users;
    private final RoleRepository roles;
    private final CurrentActor actor;
    private final RequestContextProvider requestContext;
    private final UnitOfWork unitOfWork;
    private final Clock clock;

    public AuditService(AuditLog auditLog, UserRepository users, RoleRepository roles, CurrentActor actor,
                        RequestContextProvider requestContext, UnitOfWork unitOfWork, Clock clock) {
        this.auditLog = auditLog;
        this.users = users;
        this.roles = roles;
        this.actor = actor;
        this.requestContext = requestContext;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    public Page<AuditEntryView> search(AuditSearch search) {
        Page<AuditEntry> found = auditLog.search(search);
        Set<UUID> ids = found.items().stream().flatMap(entry -> Stream.of(entry.actorId(), subjectOf(entry)))
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, User> people = ids.isEmpty() ? Map.of()
                : users.findAllById(ids).stream().collect(Collectors.toMap(User::id, Function.identity()));
        Map<UUID, String> roleNames = ids.isEmpty() ? Map.of()
                : roles.findAllById(ids).stream().collect(Collectors.toMap(Role::id, Role::name));
        return found.map(entry -> {
            User who = entry.actorId() == null ? null : people.get(entry.actorId());
            UUID subjectId = subjectOf(entry);
            User subject = subjectId == null ? null : people.get(subjectId);
            String subjectName = subject != null ? subject.displayName()
                    : subjectId == null ? null : roleNames.get(subjectId);
            return new AuditEntryView(entry.id(), entry.occurredAt(), entry.actorType(), entry.actorId(),
                    entry.actorEmail(), who == null ? null : who.displayName(), entry.action(), entry.subjectType(),
                    entry.subjectId(), subjectName, subject == null ? null : subject.email().value(), entry.outcome(),
                    entry.request(), entry.before(), entry.after(), entry.details());
        });
    }

    /** A session has no name of its own; what matters is whose it is. */
    private static UUID subjectOf(AuditEntry entry) {
        return "SESSION".equals(entry.subjectType()) && entry.details().get("userId") != null
                ? UUID.fromString(entry.details().get("userId").toString()) : entry.subjectId();
    }

    /** Must be called inside the transaction that made the change, so neither can exist without the other. */
    public void record(DomainEvent event) {
        String subjectType = switch (event) {
            case RoleCreated _, RoleUpdated _, RoleDeleted _, RolePermissionsChanged _ -> "ROLE";
            case SessionRevoked _, RefreshTokenReuseDetected _ -> "SESSION";
            default -> "USER";
        };
        AuditOutcome outcome = switch (event) {
            case LoginFailed _, RefreshTokenReuseDetected _ -> AuditOutcome.FAILURE;
            default -> AuditOutcome.SUCCESS;
        };
        Map<String, Object> before = switch (event) {
            case UserProfileUpdated e -> values("displayName", e.oldDisplayName());
            case RoleUpdated e -> values("name", e.oldName(), "description", e.oldDescription());
            default -> Map.of();
        };
        Map<String, Object> after = switch (event) {
            case UserProfileUpdated e -> values("displayName", e.newDisplayName());
            case RoleUpdated e -> values("name", e.newName(), "description", e.newDescription());
            default -> Map.of();
        };
        Map<String, Object> details = switch (event) {
            case RoleCreated e -> values("name", e.name());
            case RoleDeleted e -> values("name", e.name());
            case RolePermissionsChanged e -> values("added", e.added(), "removed", e.removed());
            case RoleAssigned e -> values("assignmentId", e.assignmentId(), "roleId", e.roleId());
            case RoleRevoked e -> values("assignmentId", e.assignmentId(), "roleId", e.roleId());
            case PasswordChanged e -> values("viaReset", e.viaReset());
            case LoginSucceeded e -> values("sessionId", e.sessionId());
            case AccountLocked e -> values("lockedUntil", e.lockedUntil());
            case SessionRevoked e -> values("userId", e.userId(), "reason", e.reason());
            case RefreshTokenReuseDetected e -> values("userId", e.userId());
            default -> Map.of();
        };
        append(event.occurredAt(), selfActor(event), event.eventType(), subjectType, event.aggregateId(), outcome,
                before, after, details);
    }

    /** A failed sign-in for an email that matches no account. */
    public void recordUnknownLogin() {
        unitOfWork.run(() -> append(clock.instant(), null, "LoginFailed", "USER", null, AuditOutcome.FAILURE,
                Map.of(), Map.of(), Map.of("reason", "unknown_account")));
    }

    /**
     * Called by the API layer for every 403.
     *
     * @param details required or missing permissions; never returned to the caller
     */
    public void recordAccessDenied(String resource, Map<String, Object> details) {
        Map<String, Object> all = new LinkedHashMap<>(details);
        all.put("resource", resource);
        unitOfWork.run(() -> append(clock.instant(), null, "AccessDenied", "RESOURCE", null, AuditOutcome.DENIED,
                Map.of(), Map.of(), all));
    }

    /** The user who proved their identity as part of an otherwise anonymous request. */
    private static UUID selfActor(DomainEvent event) {
        return switch (event) {
            case LoginSucceeded _, PasswordChanged _, UserActivated _ -> event.aggregateId();
            default -> null;
        };
    }

    private void append(Instant occurredAt, UUID selfActorId, String action, String subjectType, UUID subjectId,
                        AuditOutcome outcome, Map<String, Object> before, Map<String, Object> after,
                        Map<String, Object> details) {
        ActorType type = actor.type();
        UUID actorId = actor.userId().orElse(null);
        if (type == ActorType.ANONYMOUS && selfActorId != null) {
            type = ActorType.USER;
            actorId = selfActorId;
        }
        String email = actorId == null ? null
                : users.findById(actorId).map(user -> user.email().value()).orElse(null);
        auditLog.append(new AuditEntry(UuidV7.next(), occurredAt, type, actorId, email, action, subjectType, subjectId,
                outcome, requestContext.current(), before, after, details));
    }

    /** Unlike Map.of, allows null values (e.g. an empty description). */
    private static Map<String, Object> values(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }
}
