package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.application.port.OneTimeTokenRepository;
import com.rdev.hris.identity.domain.session.OneTimeToken;
import com.rdev.hris.identity.domain.session.OneTimeTokenPurpose;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
@Transactional(propagation = Propagation.MANDATORY)
class JpaOneTimeTokenRepository implements OneTimeTokenRepository {

    private final EntityManager em;

    JpaOneTimeTokenRepository(EntityManager em) {
        this.em = em;
    }

    @Override
    public Optional<OneTimeToken> findByHashForUpdate(String tokenHash, OneTimeTokenPurpose purpose) {
        return em.createQuery("select t from OneTimeTokenEntity t where t.tokenHash = :hash and t.purpose = :purpose",
                        OneTimeTokenEntity.class)
                .setParameter("hash", tokenHash).setParameter("purpose", purpose)
                .getResultStream().findFirst()
                .flatMap(found -> RowLock.lockAndLoad(em, OneTimeTokenEntity.class, found.id))
                .map(OneTimeTokenEntity::toDomain);
    }

    @Override
    public List<OneTimeToken> findUnused(UUID userId, OneTimeTokenPurpose purpose) {
        return em.createQuery("""
                        select t from OneTimeTokenEntity t
                        where t.userId = :userId and t.purpose = :purpose and t.usedAt is null""", OneTimeTokenEntity.class)
                .setParameter("userId", userId).setParameter("purpose", purpose)
                .getResultStream().map(OneTimeTokenEntity::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Instant> findInvitationExpiries(Collection<UUID> userIds) {
        return em.createQuery("""
                        select t.userId, max(t.expiresAt) from OneTimeTokenEntity t
                        where t.userId in :userIds and t.purpose = :purpose and t.usedAt is null
                        group by t.userId""", Object[].class)
                .setParameter("userIds", userIds).setParameter("purpose", OneTimeTokenPurpose.INVITATION)
                .getResultStream().collect(Collectors.toMap(row -> (UUID) row[0], row -> (Instant) row[1]));
    }

    @Override
    public void save(OneTimeToken token) {
        OneTimeTokenEntity entity = em.find(OneTimeTokenEntity.class, token.id());
        if (entity == null) {
            entity = new OneTimeTokenEntity();
            entity.copyFrom(token);
            em.persist(entity);
        } else {
            entity.copyFrom(token);
        }
        em.flush();
    }
}
