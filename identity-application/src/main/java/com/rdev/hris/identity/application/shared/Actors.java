package com.rdev.hris.identity.application.shared;

import com.rdev.hris.identity.contracts.actor.CurrentActor;

import java.util.UUID;

public final class Actors {

    private Actors() {
    }

    public static UUID requireUserId(CurrentActor actor) {
        return actor.userId().orElseThrow(ApplicationErrors::unauthenticated);
    }

    public static UUID requireSessionId(CurrentActor actor) {
        return actor.sessionId().orElseThrow(ApplicationErrors::unauthenticated);
    }
}
