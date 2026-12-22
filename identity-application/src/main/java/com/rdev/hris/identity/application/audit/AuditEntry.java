package com.rdev.hris.identity.application.audit;

import com.rdev.hris.identity.application.port.RequestContext;
import com.rdev.hris.identity.contracts.actor.ActorType;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Never contains passwords, tokens or links. */
public record AuditEntry(UUID id, Instant occurredAt, ActorType actorType, UUID actorId, String actorEmail,
                         String action, String subjectType, UUID subjectId, AuditOutcome outcome,
                         RequestContext request, Map<String, Object> before, Map<String, Object> after,
                         Map<String, Object> details) {
}
