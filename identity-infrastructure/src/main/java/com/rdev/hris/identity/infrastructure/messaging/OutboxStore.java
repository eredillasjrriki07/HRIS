package com.rdev.hris.identity.infrastructure.messaging;

import com.rdev.hris.identity.domain.shared.DomainEvent;

import java.time.Duration;
import java.util.List;

/** The publisher's side of the Outbox table. */
public interface OutboxStore {

    record PendingEvent(long sequence, String eventType, int attempts, String correlationId, String payload) {
    }

    /** Takes due events in order. If the application dies, they become due again once the lease ends. */
    List<PendingEvent> claim(int limit, int maxAttempts, Duration lease);

    DomainEvent read(PendingEvent event);

    void markPublished(long sequence);

    void markFailed(long sequence, String error, Duration retryAfter);
}
