package com.rdev.hris.identity.contracts.permission;

import java.util.List;

/** Implemented once by each module. Identity collects all providers and synchronizes the catalog at startup. */
public interface PermissionDeclarationProvider {

    /** Module name; must be the first segment of every declared code, e.g. "identity". */
    String module();

    List<PermissionDeclaration> permissions();
}
