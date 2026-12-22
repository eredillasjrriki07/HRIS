create schema if not exists identity;

create table identity.identity_user (
    id                    uuid         primary key,
    email                 varchar(254) not null,
    display_name          varchar(150) not null,
    password_hash         varchar(255),
    status                varchar(20)  not null,
    must_change_password  boolean      not null,
    last_login_at         timestamptz,
    failed_login_attempts integer      not null,
    locked_until          timestamptz,
    created_at            timestamptz  not null,
    updated_at            timestamptz  not null,
    version               bigint       not null,
    constraint uq_identity_user_email unique (email),
    -- The application stores normalized emails; this makes the unique constraint case-insensitive for certain.
    constraint ck_identity_user_email check (email = lower(email)),
    constraint ck_identity_user_status check (status in ('INVITED', 'ACTIVE', 'DEACTIVATED'))
);
create index ix_identity_user_status on identity.identity_user (status);

create table identity.identity_role (
    id          uuid         primary key,
    name        varchar(100) not null,
    description varchar(500),
    system_role boolean      not null,
    created_at  timestamptz  not null,
    updated_at  timestamptz  not null,
    version     bigint       not null
);
create unique index uq_identity_role_name on identity.identity_role (lower(name));

create table identity.identity_role_permission (
    role_id         uuid         not null references identity.identity_role (id),
    permission_code varchar(200) not null,
    primary key (role_id, permission_code)
);

create table identity.identity_user_role_assignment (
    id          uuid        primary key,
    user_id     uuid        not null references identity.identity_user (id),
    role_id     uuid        not null,
    scope_type  varchar(20) not null,
    scope_value varchar(100),
    constraint fk_identity_assignment_role foreign key (role_id) references identity.identity_role (id),
    constraint uq_identity_assignment unique nulls not distinct (user_id, role_id, scope_type, scope_value)
);
create index ix_identity_assignment_role on identity.identity_user_role_assignment (role_id);

create table identity.identity_permission_catalog (
    code        varchar(200) primary key,
    description varchar(500) not null,
    module      varchar(100) not null,
    scope_type  varchar(100),
    delegable   boolean      not null,
    field_group varchar(100),
    requires    jsonb        not null,
    obsolete    boolean      not null
);

create table identity.identity_session (
    id                  uuid        primary key,
    user_id             uuid        not null references identity.identity_user (id),
    ip_address          varchar(45),
    user_agent          varchar(512),
    created_at          timestamptz not null,
    absolute_expires_at timestamptz not null,
    revoked_at          timestamptz,
    revocation_reason   varchar(30),
    version             bigint      not null
);
create index ix_identity_session_active on identity.identity_session (user_id, absolute_expires_at) where revoked_at is null;
create index ix_identity_session_revoked on identity.identity_session (revoked_at) where revoked_at is not null;

create table identity.identity_refresh_token (
    id                uuid        primary key,
    session_id        uuid        not null references identity.identity_session (id),
    token_hash        varchar(64) not null,
    issued_at         timestamptz not null,
    expires_at        timestamptz not null,
    used_at           timestamptz,
    replaced_by_id    uuid,
    grace_reuse_count integer     not null,
    constraint uq_identity_refresh_token_hash unique (token_hash)
);
create index ix_identity_refresh_token_session on identity.identity_refresh_token (session_id);

create table identity.identity_one_time_token (
    id         uuid        primary key,
    purpose    varchar(20) not null,
    user_id    uuid        not null references identity.identity_user (id),
    token_hash varchar(64) not null,
    created_at timestamptz not null,
    expires_at timestamptz not null,
    used_at    timestamptz,
    constraint uq_identity_one_time_token_hash unique (token_hash)
);
create index ix_identity_one_time_token_unused on identity.identity_one_time_token (user_id, purpose) where used_at is null;

create table identity.identity_audit_log (
    id             uuid        primary key,
    occurred_at    timestamptz not null,
    actor_type     varchar(20) not null,
    actor_id       uuid,
    actor_email    varchar(254),
    action         varchar(100) not null,
    subject_type   varchar(20) not null,
    subject_id     uuid,
    outcome        varchar(20) not null,
    ip_address     varchar(45),
    user_agent     varchar(512),
    correlation_id varchar(100),
    before_state   jsonb       not null,
    after_state    jsonb       not null,
    details        jsonb       not null
);
create index ix_identity_audit_occurred on identity.identity_audit_log (occurred_at desc, id desc);
create index ix_identity_audit_actor on identity.identity_audit_log (actor_id, occurred_at desc);
create index ix_identity_audit_subject on identity.identity_audit_log (subject_id, occurred_at desc);

-- Append-only for everyone, including the table owner. The grants in afterMigrate are the second layer.
create function identity.reject_audit_change() returns trigger language plpgsql as $$
begin
    raise exception 'identity_audit_log is append-only';
end
$$;
create trigger tr_identity_audit_append_only
    before update or delete or truncate on identity.identity_audit_log
    for each statement execute function identity.reject_audit_change();

create table identity.identity_outbox (
    sequence          bigint generated always as identity primary key,
    event_id          uuid         not null unique,
    event_type        varchar(100) not null,
    aggregate_id      uuid         not null,
    aggregate_version bigint       not null,
    correlation_id    varchar(100),
    payload           jsonb        not null,
    occurred_at       timestamptz  not null,
    published_at      timestamptz,
    attempts          integer      not null default 0,
    next_attempt_at   timestamptz  not null,
    last_error        varchar(300)
);
create index ix_identity_outbox_pending on identity.identity_outbox (sequence) where published_at is null;
