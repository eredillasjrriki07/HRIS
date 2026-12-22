package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.shared.ApplicationErrors;
import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.application.user.UserSearch;
import com.rdev.hris.identity.domain.user.Email;
import com.rdev.hris.identity.domain.user.User;
import com.rdev.hris.identity.domain.user.UserStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
@Transactional(readOnly = true)
class JpaUserRepository implements UserRepository {

    private final EntityManager em;

    JpaUserRepository(EntityManager em) {
        this.em = em;
    }

    @Override
    public Optional<User> findById(UUID id) {
        return Optional.ofNullable(em.find(UserEntity.class, id)).map(UserEntity::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<User> findByIdForUpdate(UUID id) {
        return RowLock.lockAndLoad(em, UserEntity.class, id).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByEmail(Email email) {
        return em.createQuery("select u from UserEntity u where u.email = :email", UserEntity.class)
                .setParameter("email", email.value())
                .getResultStream().findFirst().map(UserEntity::toDomain);
    }

    @Override
    public List<User> findAllById(Collection<UUID> ids) {
        return em.createQuery("select u from UserEntity u where u.id in :ids", UserEntity.class)
                .setParameter("ids", ids)
                .getResultStream().map(UserEntity::toDomain).toList();
    }

    @Override
    public Page<User> search(UserSearch search, Instant now) {
        StringBuilder where = new StringBuilder(" from UserEntity u where 1 = 1");
        Map<String, Object> parameters = new HashMap<>();
        if (search.text() != null && !search.text().isBlank()) {
            where.append(" and (u.email like :text escape '!' or lower(u.displayName) like :text escape '!')");
            parameters.put("text", Text.containsPattern(search.text()));
        }
        if (search.status() != null) {
            where.append(" and u.status = :status");
            parameters.put("status", search.status());
        }
        if (search.roleId() != null) {
            where.append(" and exists (select 1 from RoleAssignmentEntity a where a.user = u and a.roleId = :roleId)");
            parameters.put("roleId", search.roleId());
        }
        if (search.lockedOutOnly()) {
            where.append(" and u.lockedUntil > :now");
            parameters.put("now", now);
        }
        String sortField = switch (search.sort()) {
            case EMAIL -> "u.email";
            case DISPLAY_NAME -> "lower(u.displayName)";
            case STATUS -> "u.status";
            case LAST_LOGIN_AT -> "u.lastLoginAt";
            case CREATED_AT -> "u.createdAt";
        };
        String order = " order by " + sortField + (search.descending() ? " desc" : " asc") + " nulls last, u.id";

        TypedQuery<UserEntity> items = em.createQuery("select u" + where + order, UserEntity.class);
        TypedQuery<Long> total = em.createQuery("select count(u)" + where, Long.class);
        parameters.forEach(items::setParameter);
        parameters.forEach(total::setParameter);
        int size = search.page().size();
        List<User> users = items
                .setFirstResult(Math.multiplyExact(search.page().page(), size))
                .setMaxResults(size)
                .getResultStream().map(UserEntity::toDomain).toList();
        return new Page<>(users, search.page().page(), size, total.getSingleResult());
    }

    @Override
    public Map<UserStatus, Long> countByStatus() {
        return em.createQuery("select u.status, count(u) from UserEntity u group by u.status", Object[].class)
                .getResultStream().collect(Collectors.toMap(row -> (UserStatus) row[0], row -> (Long) row[1]));
    }

    @Override
    public boolean existsAny() {
        return !em.createQuery("select u.id from UserEntity u", UUID.class).setMaxResults(1).getResultList().isEmpty();
    }

    @Override
    public long countActiveWithRole(UUID roleId) {
        return em.createQuery("""
                        select count(distinct a.user.id) from RoleAssignmentEntity a
                        where a.roleId = :roleId and a.user.status = :active""", Long.class)
                .setParameter("roleId", roleId)
                .setParameter("active", UserStatus.ACTIVE)
                .getSingleResult();
    }

    @Override
    public Set<UUID> findDeactivatedIds() {
        return new HashSet<>(em.createQuery("select u.id from UserEntity u where u.status = :status", UUID.class)
                .setParameter("status", UserStatus.DEACTIVATED)
                .getResultList());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void save(User user) {
        UserEntity entity = em.find(UserEntity.class, user.id());
        if (entity == null) {
            entity = new UserEntity();
            entity.copyFrom(user);
            em.persist(entity);
        } else {
            if (entity.version != user.version()) {
                throw ApplicationErrors.concurrencyConflict();
            }
            entity.copyFrom(user);
        }
        em.flush();
    }
}
