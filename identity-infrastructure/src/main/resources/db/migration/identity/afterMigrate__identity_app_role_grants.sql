-- Runs after every migration. Set hris.identity.database.app-role when the application connects as a different
-- database role than the one running Flyway (recommended). That role then cannot change audit history.
do $$
declare
    app_role text := '${identity_app_role}';
begin
    if app_role <> '' then
        execute format('grant usage on schema identity to %I', app_role);
        execute format('grant select, insert, update, delete on all tables in schema identity to %I', app_role);
        execute format('grant usage on all sequences in schema identity to %I', app_role);
        execute format('revoke update, delete, truncate on identity.identity_audit_log from %I', app_role);
    end if;
end
$$;
