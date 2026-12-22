package com.rdev.hris.identity.api.permission;

import com.rdev.hris.identity.application.permission.CatalogEntry;
import com.rdev.hris.identity.application.permission.PermissionCatalogService;
import com.rdev.hris.identity.contracts.access.RequiresPermission;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
class PermissionController {

    private final PermissionCatalogService catalog;

    PermissionController(PermissionCatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/api/v1/permissions")
    @RequiresPermission("identity.permissions.view")
    List<CatalogEntry> list() {
        return catalog.list();
    }
}
