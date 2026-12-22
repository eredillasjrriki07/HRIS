package com.rdev.hris.identity.application.permission;

import java.util.Set;

public record CatalogEntry(String code, String description, String module, String scopeType, boolean delegable,
                           String fieldGroup, Set<String> requires, boolean obsolete) {

    public CatalogEntry {
        requires = Set.copyOf(requires);
    }
}
