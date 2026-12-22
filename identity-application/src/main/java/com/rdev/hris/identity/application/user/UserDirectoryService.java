package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.contracts.directory.AccountStatus;
import com.rdev.hris.identity.contracts.directory.UserDirectory;
import com.rdev.hris.identity.contracts.directory.UserReference;
import com.rdev.hris.identity.domain.user.User;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Implements the contract used by other HRIS modules. */
public final class UserDirectoryService implements UserDirectory {

    private final UserRepository users;

    public UserDirectoryService(UserRepository users) {
        this.users = users;
    }

    @Override
    public Optional<UserReference> find(UUID userId) {
        return users.findById(userId).map(UserDirectoryService::toReference);
    }

    @Override
    public Map<UUID, UserReference> findAll(Collection<UUID> userIds) {
        return users.findAllById(userIds).stream()
                .map(UserDirectoryService::toReference)
                .collect(Collectors.toMap(UserReference::userId, reference -> reference));
    }

    private static UserReference toReference(User user) {
        AccountStatus status = switch (user.status()) {
            case INVITED -> AccountStatus.INVITED;
            case ACTIVE -> AccountStatus.ACTIVE;
            case DEACTIVATED -> AccountStatus.DEACTIVATED;
        };
        return new UserReference(user.id(), user.displayName(), status);
    }
}
