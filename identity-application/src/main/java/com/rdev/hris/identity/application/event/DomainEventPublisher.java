package com.rdev.hris.identity.application.event;

import com.rdev.hris.identity.application.audit.AuditService;
import com.rdev.hris.identity.application.port.EventOutbox;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.domain.shared.AggregateRoot;
import com.rdev.hris.identity.domain.shared.DomainEvent;

import java.util.List;

/** Call after saving an aggregate, inside the same transaction. */
public final class DomainEventPublisher {

    private final EventOutbox outbox;
    private final AuditService audit;
    private final CacheInvalidator cacheInvalidator;
    private final UnitOfWork unitOfWork;

    public DomainEventPublisher(EventOutbox outbox, AuditService audit, CacheInvalidator cacheInvalidator,
                                UnitOfWork unitOfWork) {
        this.outbox = outbox;
        this.audit = audit;
        this.cacheInvalidator = cacheInvalidator;
        this.unitOfWork = unitOfWork;
    }

    public void publishFrom(AggregateRoot aggregate) {
        List<DomainEvent> events = aggregate.pullDomainEvents();
        if (events.isEmpty()) {
            return;
        }
        outbox.append(events, aggregate.version());
        events.forEach(audit::record);
        // Revocation must take effect immediately, so it does not wait for the Outbox publisher.
        unitOfWork.afterCommit(() -> events.forEach(cacheInvalidator::handle));
    }
}
