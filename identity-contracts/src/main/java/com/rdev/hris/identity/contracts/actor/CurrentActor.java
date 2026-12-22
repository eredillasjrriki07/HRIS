package com.rdev.hris.identity.contracts.actor;

import java.util.Optional;
import java.util.UUID;

/** The caller of the current operation. Use this instead of reading JWT claims or the SecurityContext. */
public interface CurrentActor {

    ActorType type();

    /** Present only for {@link ActorType#USER}. */
    Optional<UUID> userId();

    Optional<UUID> sessionId();

    /** True if the caller currently holds the permission, e.g. "identity.users.view". Global scope only in the MVP. */
    boolean has(String permissionCode);
}
