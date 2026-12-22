package com.rdev.hris.identity.contracts.event;

import java.time.Instant;
import java.util.UUID;

/** Delivered at least once: consumers must ignore an eventId they have already processed. */
public sealed interface IntegrationEvent permits UserActivatedEvent, UserDeactivatedEvent {

    UUID eventId();

    Instant occurredAt();
}
