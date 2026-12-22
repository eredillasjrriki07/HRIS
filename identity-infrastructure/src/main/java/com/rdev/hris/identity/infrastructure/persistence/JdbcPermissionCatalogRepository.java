package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.application.permission.CatalogEntry;
import com.rdev.hris.identity.application.port.PermissionCatalogRepository;
import com.rdev.hris.identity.domain.role.PermissionCode;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
class JdbcPermissionCatalogRepository implements PermissionCatalogRepository {

    /** Arbitrary but fixed: makes application instances that start together synchronize one after the other. */
    private static final long STARTUP_LOCK = 4_914_201_226L;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcPermissionCatalogRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Set<PermissionCode> activeCodes() {
        return jdbc.sql("select code from identity.identity_permission_catalog where not obsolete")
                .query(String.class).list().stream().map(PermissionCode::of).collect(Collectors.toSet());
    }

    @Override
    public List<CatalogEntry> findAll() {
        return jdbc.sql("select * from identity.identity_permission_catalog order by code")
                .query((rs, _) -> new CatalogEntry(rs.getString("code"), rs.getString("description"),
                        rs.getString("module"), rs.getString("scope_type"), rs.getBoolean("delegable"),
                        rs.getString("field_group"),
                        json.readValue(rs.getString("requires"), new TypeReference<Set<String>>() { }),
                        rs.getBoolean("obsolete")))
                .list();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void synchronize(Collection<CatalogEntry> declared) {
        jdbc.sql("select pg_advisory_xact_lock(:key)").param("key", STARTUP_LOCK).query((_, _) -> null).list();
        jdbc.sql("update identity.identity_permission_catalog set obsolete = true").update();
        for (CatalogEntry entry : declared) {
            jdbc.sql("""
                            insert into identity.identity_permission_catalog
                                (code, description, module, scope_type, delegable, field_group, requires, obsolete)
                            values (:code, :description, :module, :scopeType, :delegable, :fieldGroup, :requires::jsonb, false)
                            on conflict (code) do update set
                                description = excluded.description, module = excluded.module,
                                scope_type = excluded.scope_type, delegable = excluded.delegable,
                                field_group = excluded.field_group, requires = excluded.requires, obsolete = false""")
                    .param("code", entry.code())
                    .param("description", entry.description())
                    .param("module", entry.module())
                    .param("scopeType", entry.scopeType())
                    .param("delegable", entry.delegable())
                    .param("fieldGroup", entry.fieldGroup())
                    .param("requires", json.writeValueAsString(entry.requires()))
                    .update();
        }
    }
}
