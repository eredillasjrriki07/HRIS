package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.shared.ApplicationErrors;
import com.rdev.hris.identity.domain.role.Role;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
@Transactional(readOnly = true)
class JpaRoleRepository implements RoleRepository {

    private final EntityManager em;

    JpaRoleRepository(EntityManager em) {
        this.em = em;
    }

    @Override
    public Optional<Role> findById(UUID id) {
        return Optional.ofNullable(em.find(RoleEntity.class, id)).map(RoleEntity::toDomain);
    }

    @Override
    public Optional<Role> findByName(String name) {
        return entityByName(name).map(RoleEntity::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Role> findByNameForUpdate(String name) {
        return entityByName(name)
                .flatMap(found -> RowLock.lockAndLoad(em, RoleEntity.class, found.id))
                .map(RoleEntity::toDomain);
    }

    @Override
    public List<Role> findAllById(Collection<UUID> ids) {
        return em.createQuery("select r from RoleEntity r where r.id in :ids", RoleEntity.class)
                .setParameter("ids", ids)
                .getResultStream().map(RoleEntity::toDomain).toList();
    }

    @Override
    public List<Role> findAll() {
        return em.createQuery("select r from RoleEntity r order by lower(r.name)", RoleEntity.class)
                .getResultStream().map(RoleEntity::toDomain).toList();
    }

    @Override
    public boolean isAssigned(UUID roleId) {
        return !em.createQuery("select a.id from RoleAssignmentEntity a where a.roleId = :roleId", UUID.class)
                .setParameter("roleId", roleId).setMaxResults(1).getResultList().isEmpty();
    }

    @Override
    public Map<UUID, Long> countUsers() {
        return em.createQuery("select a.roleId, count(distinct a.user.id) from RoleAssignmentEntity a group by a.roleId",
                        Object[].class)
                .getResultStream().collect(Collectors.toMap(row -> (UUID) row[0], row -> (Long) row[1]));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void save(Role role) {
        RoleEntity entity = em.find(RoleEntity.class, role.id());
        if (entity == null) {
            entity = new RoleEntity();
            entity.copyFrom(role);
            em.persist(entity);
        } else {
            requireSameVersion(entity, role);
            entity.copyFrom(role);
        }
        em.flush();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void delete(Role role) {
        RoleEntity entity = em.find(RoleEntity.class, role.id());
        if (entity == null) {
            return;
        }
        requireSameVersion(entity, role);
        em.remove(entity);
        em.flush();
    }

    private Optional<RoleEntity> entityByName(String name) {
        return em.createQuery("select r from RoleEntity r where lower(r.name) = lower(:name)", RoleEntity.class)
                .setParameter("name", name)
                .getResultStream().findFirst();
    }

    private static void requireSameVersion(RoleEntity entity, Role role) {
        if (entity.version != role.version()) {
            throw ApplicationErrors.concurrencyConflict();
        }
    }
}
