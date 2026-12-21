package com.rdev.hris.identity.domain.shared;

import java.time.Instant;
import java.util.UUID;

public interface DomainEvent {
    UUID eventId();
    Instant occurredAt();
    UUID aggregateId();

    default String eventType() {
        return getClass().getSimpleName();
    }
}