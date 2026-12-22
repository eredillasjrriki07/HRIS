package com.rdev.hris.identity.application.audit;

import com.rdev.hris.identity.application.shared.PageRequest;

import java.time.Instant;
import java.util.UUID;

/** A null filter means "any". */
public record AuditSearch(UUID actorId, UUID subjectId, String action, AuditOutcome outcome,
                          Instant from, Instant to, PageRequest page) {
}
