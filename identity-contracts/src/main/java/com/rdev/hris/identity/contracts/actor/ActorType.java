package com.rdev.hris.identity.contracts.actor;

public enum ActorType {
    USER,
    /** Work outside a web request, e.g. startup or background jobs. Holds no permissions. */
    SYSTEM,
    /** A request without a valid access token, e.g. sign-in or accept-invitation. */
    ANONYMOUS
}
