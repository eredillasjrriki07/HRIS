package com.rdev.hris.identity.contracts.directory;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Read-only lookup for created-by / approved-by labels. This is not an employee directory. */
public interface UserDirectory {

    Optional<UserReference> find(UUID userId);

    /** Unknown IDs are absent from the result. */
    Map<UUID, UserReference> findAll(Collection<UUID> userIds);
}
