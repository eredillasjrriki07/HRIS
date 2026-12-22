package com.rdev.hris.identity.contracts.event;

import java.time.Instant;
import java.util.UUID;

/** Identifiers and status only. */
public record UserDeactivatedEvent(UUID eventId, Instant occurredAt, UUID userId, String status) implements IntegrationEvent {
}
