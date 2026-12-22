package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.application.port.EventOutbox;
import com.rdev.hris.identity.application.port.RequestContextProvider;
import com.rdev.hris.identity.domain.event.IdentityEvents;
import com.rdev.hris.identity.domain.shared.DomainEvent;
import com.rdev.hris.identity.infrastructure.messaging.OutboxStore;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
class JdbcEventOutbox implements EventOutbox, OutboxStore {

    private static final Map<String, Class<? extends DomainEvent>> EVENT_TYPES =
            Arrays.stream(IdentityEvents.class.getDeclaredClasses())
                    .filter(DomainEvent.class::isAssignableFrom)
                    .collect(Collectors.toMap(Class::getSimpleName, type -> type.asSubclass(DomainEvent.class)));

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final RequestContextProvider requestContext;
    private final Clock clock;

    JdbcEventOutbox(JdbcClient jdbc, JsonMapper json, RequestContextProvider requestContext, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.requestContext = requestContext;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(List<DomainEvent> events, long aggregateVersion) {
        String correlationId = Text.truncate(requestContext.current().correlationId(), 100);
        for (DomainEvent event : events) {
            jdbc.sql("""
                            insert into identity.identity_outbox (event_id, event_type, aggregate_id, aggregate_version,
                                                                  correlation_id, payload, occurred_at, next_attempt_at)
                            values (:eventId, :type, :aggregateId, :version, :correlationId, :payload::jsonb, :occurredAt, :now)""")
                    .param("eventId", event.eventId())
                    .param("type", event.eventType())
                    .param("aggregateId", event.aggregateId())
                    .param("version", aggregateVersion)
                    .param("correlationId", correlationId)
                    .param("payload", json.writeValueAsString(event))
                    .param("occurredAt", utc(event.occurredAt()))
                    .param("now", utc(clock.instant()))
                    .update();
        }
    }

    @Override
    @Transactional
    public List<PendingEvent> claim(int limit, int maxAttempts, Duration lease) {
        Instant now = clock.instant();
        // "skip locked" lets several application instances publish side by side without taking the same event.
        return jdbc.sql("""
                        update identity.identity_outbox set attempts = attempts + 1, next_attempt_at = :leaseUntil
                        where sequence in (select sequence from identity.identity_outbox
                                           where published_at is null and attempts < :maxAttempts and next_attempt_at <= :now
                                           order by sequence limit :limit for update skip locked)
                        returning sequence, event_type, attempts, correlation_id, payload""")
                .param("leaseUntil", utc(now.plus(lease)))
                .param("maxAttempts", maxAttempts)
                .param("now", utc(now))
                .param("limit", limit)
                .query((rs, _) -> new PendingEvent(rs.getLong("sequence"), rs.getString("event_type"),
                        rs.getInt("attempts"), rs.getString("correlation_id"), rs.getString("payload")))
                .list().stream().sorted(Comparator.comparingLong(PendingEvent::sequence)).toList();
    }

    @Override
    public DomainEvent read(PendingEvent event) {
        Class<? extends DomainEvent> type = EVENT_TYPES.get(event.eventType());
        if (type == null) {
            throw new IllegalStateException("Unknown event type " + event.eventType());
        }
        return json.readValue(event.payload(), type);
    }

    @Override
    @Transactional
    public void markPublished(long sequence) {
        jdbc.sql("update identity.identity_outbox set published_at = :now, last_error = null where sequence = :sequence")
                .param("now", utc(clock.instant())).param("sequence", sequence).update();
    }

    @Override
    @Transactional
    public void markFailed(long sequence, String error, Duration retryAfter) {
        jdbc.sql("""
                        update identity.identity_outbox set last_error = :error, next_attempt_at = :retryAt
                        where sequence = :sequence""")
                .param("error", Text.truncate(error, 300))
                .param("retryAt", utc(clock.instant().plus(retryAfter)))
                .param("sequence", sequence).update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
