package com.rdev.hris.identity.contracts.actor;

public enum ActorType {
    USER,
    SYSTEM,
    /** A request without a valid access token, e.g. sign-in or accept-invitation. */
    ANONYMOUS
}
