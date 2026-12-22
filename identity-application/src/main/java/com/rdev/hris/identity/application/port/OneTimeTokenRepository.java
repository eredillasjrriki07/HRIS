package com.rdev.hris.identity.application.port;

import com.rdev.hris.identity.domain.session.OneTimeToken;
import com.rdev.hris.identity.domain.session.OneTimeTokenPurpose;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface OneTimeTokenRepository {

    /** Locks the row until the transaction ends, so that a link can only be used once. */
    Optional<OneTimeToken> findByHashForUpdate(String tokenHash, OneTimeTokenPurpose purpose);

    List<OneTimeToken> findUnused(UUID userId, OneTimeTokenPurpose purpose);

    /** When the current invitation link of each user expires or expired. Users without a link are missing. */
    Map<UUID, Instant> findInvitationExpiries(Collection<UUID> userIds);

    void save(OneTimeToken token);
}
