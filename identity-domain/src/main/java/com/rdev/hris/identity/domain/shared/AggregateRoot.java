package com.rdev.hris.identity.domain.shared;

import java.util.ArrayList;
import java.util.List;

public abstract class AggregateRoot {

    private final List<DomainEvent> domainEvents = new ArrayList<>();
    private long version;

    protected void raise(DomainEvent event) {
        domainEvents.add(event);
    }

    /** Returns and clears the pending events (the application layer writes them to the Outbox). */
    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> copy = List.copyOf(domainEvents);
        domainEvents.clear();
        return copy;
    }

    /** Optimistic-concurrency token; set by the persistence mapper, never by business code. */
    public long version() {
        return version;
    }

    protected void restoreVersion(long version) {
        this.version = version;
    }
}