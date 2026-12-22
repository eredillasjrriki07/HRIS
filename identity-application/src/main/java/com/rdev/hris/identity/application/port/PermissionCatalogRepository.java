package com.rdev.hris.identity.application.port;

import com.rdev.hris.identity.application.permission.CatalogEntry;
import com.rdev.hris.identity.domain.role.PermissionCode;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface PermissionCatalogRepository {

    /** Codes declared by the running application; excludes obsolete ones. */
    Set<PermissionCode> activeCodes();

    /** Includes obsolete entries. */
    List<CatalogEntry> findAll();

    /** Inserts or updates the declared entries and marks every other stored entry obsolete. Idempotent. */
    void synchronize(Collection<CatalogEntry> declared);
}
