package com.rdev.hris.identity.application.port;

import com.rdev.hris.identity.domain.role.Role;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Role names are matched case-insensitively. */
public interface RoleRepository {

    Optional<Role> findById(UUID id);

    Optional<Role> findByName(String name);

    /** Locks the row until the transaction ends. */
    Optional<Role> findByNameForUpdate(String name);

    List<Role> findAllById(Collection<UUID> ids);

    List<Role> findAll();

    boolean isAssigned(UUID roleId);

    /** Users per role, whatever their status. Roles without users may be missing. */
    Map<UUID, Long> countUsers();

    /** Must report a duplicate name as IdentityErrors.roleNameTaken() and a stale version as a concurrency conflict. */
    void save(Role role);

    void delete(Role role);
}
