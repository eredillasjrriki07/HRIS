package com.rdev.hris.identity.application.audit;

import com.rdev.hris.identity.application.port.RequestContext;
import com.rdev.hris.identity.contracts.actor.ActorType;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * An audit entry with today's names of the people and roles in it. A name is null if there is none, e.g. for a deleted
 * role. For a session, the subject's name and email are those of its user.
 */
public record AuditEntryView(UUID id, Instant occurredAt, ActorType actorType, UUID actorId, String actorEmail,
                             String actorName, String action, String subjectType, UUID subjectId, String subjectName,
                             String subjectEmail, AuditOutcome outcome, RequestContext request,
                             Map<String, Object> before, Map<String, Object> after, Map<String, Object> details) {
}
