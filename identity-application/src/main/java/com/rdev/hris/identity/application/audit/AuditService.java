package com.rdev.hris.identity.application.audit;

import com.rdev.hris.identity.application.port.AuditLog;
import com.rdev.hris.identity.application.port.RequestContextProvider;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.contracts.actor.ActorType;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.event.IdentityEvents.*;
import com.rdev.hris.identity.domain.shared.DomainEvent;
import com.rdev.hris.identity.domain.shared.UuidV7;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class AuditService {

    private final AuditLog auditLog;
    private final UserRepository users;
    private final CurrentActor actor;
    private final RequestContextProvider requestContext;
    private final UnitOfWork unitOfWork;
    private final Clock clock;

    public AuditService(AuditLog auditLog, UserRepository users, CurrentActor actor,
                        RequestContextProvider requestContext, UnitOfWork unitOfWork, Clock clock) {
        this.auditLog = auditLog;
        this.users = users;
        this.actor = actor;
        this.requestContext = requestContext;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    public Page<AuditEntry> search(AuditSearch search) {
        return auditLog.search(search);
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
