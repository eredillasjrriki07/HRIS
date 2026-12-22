-- Runs once, when the local database is created. The migrations grant this role what it needs.
create role hris_app login password 'local-app';
