package com.rdev.hris.identity.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Table;

import java.util.Optional;
import java.util.UUID;

/**
 * Locks a row until the transaction ends, then reads it. Hibernate's own locking refresh is not enough: it compares
 * versions, so a request that had to wait for the lock fails with a conflict instead of continuing with current data.
 */
final class RowLock {

    private RowLock() {
    }

    static <T> Optional<T> lockAndLoad(EntityManager em, Class<T> type, UUID id) {
        Table table = type.getAnnotation(Table.class);
        em.createNativeQuery("select id from " + table.schema() + "." + table.name()
                        + " where id = :id for no key update", UUID.class)
                .setParameter("id", id)
                .getResultList();
        T entity = em.find(type, id);
        if (entity != null) {
            em.refresh(entity); // it may have been loaded before we got the lock
        }
        return Optional.ofNullable(entity);
    }
}
