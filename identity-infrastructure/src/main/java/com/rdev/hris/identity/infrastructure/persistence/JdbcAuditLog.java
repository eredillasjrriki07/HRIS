package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.application.audit.AuditEntry;
import com.rdev.hris.identity.application.audit.AuditOutcome;
import com.rdev.hris.identity.application.audit.AuditSearch;
import com.rdev.hris.identity.application.port.AuditLog;
import com.rdev.hris.identity.application.port.RequestContext;
import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.contracts.actor.ActorType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
class JdbcAuditLog implements AuditLog {

    /** Matches the actor, the subject, or the user of a session by today's names and emails. */
    private static final String ABOUT_PERSON_OR_ROLE = """
            (actor_email like :text escape '!'
             or exists (select 1 from identity.identity_user u
                        where (u.email like :text escape '!' or lower(u.display_name) like :text escape '!')
                          and (u.id in (actor_id, subject_id) or u.id::text = details ->> 'userId'))
             or exists (select 1 from identity.identity_role r
                        where r.id = subject_id and lower(r.name) like :text escape '!'))""";

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcAuditLog(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(AuditEntry entry) {
        jdbc.sql("""
                        insert into identity.identity_audit_log
                            (id, occurred_at, actor_type, actor_id, actor_email, action, subject_type, subject_id, outcome,
                             ip_address, user_agent, correlation_id, before_state, after_state, details)
                        values (:id, :occurredAt, :actorType, :actorId, :actorEmail, :action, :subjectType, :subjectId,
                                :outcome, :ip, :userAgent, :correlationId, :before::jsonb, :after::jsonb, :details::jsonb)""")
                .param("id", entry.id())
                .param("occurredAt", utc(entry.occurredAt()))
                .param("actorType", entry.actorType().name())
                .param("actorId", entry.actorId())
                .param("actorEmail", entry.actorEmail())
                .param("action", entry.action())
                .param("subjectType", entry.subjectType())
                .param("subjectId", entry.subjectId())
                .param("outcome", entry.outcome().name())
                .param("ip", Text.truncate(entry.request().ipAddress(), 45))
                .param("userAgent", Text.truncate(entry.request().userAgent(), 512))
                .param("correlationId", Text.truncate(entry.request().correlationId(), 100))
                .param("before", json.writeValueAsString(entry.before()))
                .param("after", json.writeValueAsString(entry.after()))
                .param("details", json.writeValueAsString(entry.details()))
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditEntry> search(AuditSearch search) {
        StringBuilder where = new StringBuilder(" from identity.identity_audit_log where true");
        Map<String, Object> parameters = new HashMap<>();
        filter(where, parameters, "actor_id = :actorId", "actorId", search.actorId());
        filter(where, parameters, "subject_id = :subjectId", "subjectId", search.subjectId());
        filter(where, parameters, "action = :action", "action", search.action());
        filter(where, parameters, "outcome = :outcome", "outcome",
                search.outcome() == null ? null : search.outcome().name());
        filter(where, parameters, "occurred_at >= :from", "from", search.from() == null ? null : utc(search.from()));
        filter(where, parameters, "occurred_at < :to", "to", search.to() == null ? null : utc(search.to()));

        filter(where, parameters, ABOUT_PERSON_OR_ROLE, "text",
                search.text() == null || search.text().isBlank() ? null : Text.containsPattern(search.text()));
        long total = jdbc.sql("select count(*)" + where).params(parameters).query(Long.class).single();
        int page = search.page().page();
        int size = search.page().size();
        parameters.put("limit", size);
        parameters.put("offset", (long) page * size);
        List<AuditEntry> items = jdbc
                .sql("select *" + where + " order by occurred_at desc, id desc limit :limit offset :offset")
                .params(parameters).query((rs, _) -> map(rs)).list();
        return new Page<>(items, page, size, total);
    }

    private static void filter(StringBuilder where, Map<String, Object> parameters, String condition, String name,
                               Object value) {
        if (value != null) {
            where.append(" and ").append(condition);
            parameters.put(name, value);
        }
    }

    private AuditEntry map(ResultSet rs) throws SQLException {
        return new AuditEntry(rs.getObject("id", UUID.class),
                rs.getObject("occurred_at", OffsetDateTime.class).toInstant(),
                ActorType.valueOf(rs.getString("actor_type")), rs.getObject("actor_id", UUID.class),
                rs.getString("actor_email"), rs.getString("action"), rs.getString("subject_type"),
                rs.getObject("subject_id", UUID.class), AuditOutcome.valueOf(rs.getString("outcome")),
                new RequestContext(rs.getString("ip_address"), rs.getString("user_agent"), rs.getString("correlation_id")),
                values(rs.getString("before_state")), values(rs.getString("after_state")), values(rs.getString("details")));
    }

    private Map<String, Object> values(String stored) {
        return json.readValue(stored, new TypeReference<>() { });
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
