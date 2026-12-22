package com.rdev.hris.identity.application.port;

import com.rdev.hris.identity.domain.shared.DomainEvent;

import java.util.List;

/** Stores events in the current transaction. The adapter adds the correlation ID and publishes after commit. */
public interface EventOutbox {

    /** @param aggregateVersion version of the aggregate as it was loaded, before this change */
    void append(List<DomainEvent> events, long aggregateVersion);
}
