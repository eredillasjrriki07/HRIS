package com.rdev.hris.identity.application.audit;

import com.rdev.hris.identity.application.shared.PageRequest;

import java.time.Instant;
import java.util.UUID;

/**
 * A null filter means "any".
 *
 * @param text matches part of the name or email of the actor or subject
 */
public record AuditSearch(UUID actorId, UUID subjectId, String action, AuditOutcome outcome,
                          Instant from, Instant to, String text, PageRequest page) {
}
