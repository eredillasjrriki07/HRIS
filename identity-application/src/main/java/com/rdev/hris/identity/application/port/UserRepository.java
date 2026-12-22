package com.rdev.hris.identity.application.port;

import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.application.user.UserSearch;
import com.rdev.hris.identity.domain.user.Email;
import com.rdev.hris.identity.domain.user.User;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * "ForUpdate" methods lock the row until the transaction ends and must return its current committed state.
 */
public interface UserRepository {

    Optional<User> findById(UUID id);

    Optional<User> findByIdForUpdate(UUID id);

    Optional<User> findByEmail(Email email);

    List<User> findAllById(Collection<UUID> ids);

    Page<User> search(UserSearch search);

    boolean existsAny();

    long countActiveWithRole(UUID roleId);

    Set<UUID> findDeactivatedIds();

    /** Must report a duplicate email as IdentityErrors.emailTaken() and a stale version as a concurrency conflict. */
    void save(User user);
}
