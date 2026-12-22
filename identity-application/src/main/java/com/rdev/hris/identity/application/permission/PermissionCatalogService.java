package com.rdev.hris.identity.application.permission;

import com.rdev.hris.identity.application.port.PermissionCatalogRepository;
import com.rdev.hris.identity.contracts.permission.PermissionDeclaration;
import com.rdev.hris.identity.contracts.permission.PermissionDeclarationProvider;
import com.rdev.hris.identity.domain.role.PermissionCode;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class PermissionCatalogService {

    private final PermissionCatalogRepository catalog;

    public PermissionCatalogService(PermissionCatalogRepository catalog) {
        this.catalog = catalog;
    }

    public List<CatalogEntry> list() {
        return catalog.findAll();
    }

    /** Fails startup on a declaration mistake: malformed or duplicate code, wrong module prefix, unknown "requires". */
    public void synchronize(Collection<PermissionDeclarationProvider> providers) {
        Map<String, CatalogEntry> declared = new TreeMap<>();
        for (PermissionDeclarationProvider provider : providers) {
            for (PermissionDeclaration permission : provider.permissions()) {
                String code = PermissionCode.of(permission.code()).value();
                if (!code.startsWith(provider.module() + ".")) {
                    throw new IllegalStateException(
                            "Permission " + code + " does not belong to module " + provider.module());
                }
                CatalogEntry entry = new CatalogEntry(code, permission.description(), provider.module(),
                        permission.scopeType(), permission.delegable(), permission.fieldGroup(),
                        permission.requires(), false);
                if (declared.put(code, entry) != null) {
                    throw new IllegalStateException("Permission " + code + " is declared more than once");
                }
            }
        }
        for (CatalogEntry entry : declared.values()) {
            if (!declared.keySet().containsAll(entry.requires())) {
                throw new IllegalStateException("Permission " + entry.code() + " requires an undeclared permission");
            }
        }
        catalog.synchronize(declared.values());
    }
}
