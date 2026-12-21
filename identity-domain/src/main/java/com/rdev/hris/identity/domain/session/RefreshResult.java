package com.rdev.hris.identity.domain.session;

public sealed interface RefreshResult {

    /**
     * Normal rotation, or a bounded replay inside the grace window (graceReplay = true).
     */
    record Rotated(RefreshToken newToken, boolean graceReplay) implements RefreshResult {
    }

    /**
     * Rotated token replayed outside the grace window: the whole session has been revoked. Persist it, then answer 401.
     */
    record ReuseDetected() implements RefreshResult {
    }
}