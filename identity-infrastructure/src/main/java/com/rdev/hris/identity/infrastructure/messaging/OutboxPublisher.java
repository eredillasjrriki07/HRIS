package com.rdev.hris.identity.infrastructure.messaging;

import com.rdev.hris.identity.application.event.AccountEmailHandler;
import com.rdev.hris.identity.application.event.IntegrationEventMapper;
import com.rdev.hris.identity.domain.shared.DomainEvent;
import com.rdev.hris.identity.infrastructure.messaging.OutboxStore.PendingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Delivers committed events at least once. Other HRIS modules receive theirs through a normal Spring
 * {@code @EventListener} for the types in identity-contracts; a listener that throws causes a redelivery.
 */
@Component
public class OutboxPublisher {

    static final int MAX_ATTEMPTS = 10;
    private static final int BATCH_SIZE = 20;
    /** Must be longer than handling a whole batch can take. */
    private static final Duration LEASE = Duration.ofMinutes(10);
    private static final Duration MAX_RETRY_DELAY = Duration.ofHours(1);

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxStore store;
    private final AccountEmailHandler emails;
    private final ApplicationEventPublisher integrationEvents;

    OutboxPublisher(OutboxStore store, AccountEmailHandler emails, ApplicationEventPublisher integrationEvents) {
        this.store = store;
        this.emails = emails;
        this.integrationEvents = integrationEvents;
    }

    /** Publishes everything that is due now. */
    public void publishPending() {
        List<PendingEvent> batch;
        do {
            batch = store.claim(BATCH_SIZE, MAX_ATTEMPTS, LEASE);
            batch.forEach(this::publish);
        } while (batch.size() == BATCH_SIZE);
    }

    private void publish(PendingEvent pending) {
        try {
            DomainEvent event = store.read(pending);
            IntegrationEventMapper.map(event).ifPresent(integrationEvents::publishEvent);
            emails.handle(event); // last, so that a failing listener does not cause the same e-mail to be sent again
            store.markPublished(pending.sequence());
        } catch (Exception e) {
            // Only the exception type: a mail server's message could quote the e-mail, including its link.
            String error = e.getClass().getName();
            Duration delay = retryDelay(pending.attempts());
            if (pending.attempts() >= MAX_ATTEMPTS) {
                log.error("Giving up on outbox event {} ({}) after {} attempts: {} [correlationId={}]",
                        pending.sequence(), pending.eventType(), pending.attempts(), error, pending.correlationId());
            } else {
                log.warn("Outbox event {} ({}) failed, retrying in {}: {} [correlationId={}]",
                        pending.sequence(), pending.eventType(), delay, error, pending.correlationId());
            }
            store.markFailed(pending.sequence(), error, delay);
        }
    }

    /** 10s, 20s, 40s, ... up to one hour. */
    private static Duration retryDelay(int attempts) {
        Duration delay = Duration.ofSeconds(10L << Math.min(attempts - 1, 20));
        return delay.compareTo(MAX_RETRY_DELAY) > 0 ? MAX_RETRY_DELAY : delay;
    }
}
