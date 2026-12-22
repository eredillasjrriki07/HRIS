package com.rdev.hris.identity.application.event;

import com.rdev.hris.identity.contracts.event.IntegrationEvent;
import com.rdev.hris.identity.contracts.event.UserActivatedEvent;
import com.rdev.hris.identity.contracts.event.UserDeactivatedEvent;
import com.rdev.hris.identity.domain.event.IdentityEvents.UserActivated;
import com.rdev.hris.identity.domain.event.IdentityEvents.UserDeactivated;
import com.rdev.hris.identity.domain.event.IdentityEvents.UserReactivated;
import com.rdev.hris.identity.domain.shared.DomainEvent;
import com.rdev.hris.identity.domain.user.UserStatus;

import java.util.Optional;

/** Used by the Outbox publisher to decide what other HRIS modules receive. */
public final class IntegrationEventMapper {

    private IntegrationEventMapper() {
    }

    public static Optional<IntegrationEvent> map(DomainEvent event) {
        return switch (event) {
            case UserActivated e -> Optional.of(
                    new UserActivatedEvent(e.eventId(), e.occurredAt(), e.aggregateId(), e.status()));
            // Otherwise other modules would consider a reactivated user deactivated forever.
            case UserReactivated e -> Optional.of(
                    new UserActivatedEvent(e.eventId(), e.occurredAt(), e.aggregateId(), UserStatus.ACTIVE.name()));
            case UserDeactivated e -> Optional.of(
                    new UserDeactivatedEvent(e.eventId(), e.occurredAt(), e.aggregateId(), e.status()));
            default -> Optional.empty();
        };
    }
}
