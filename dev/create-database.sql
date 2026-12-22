-- Local development only. Run once as the postgres user.
-- In pgAdmin, run the statements one at a time: "create database" cannot run together with others.
create role hris_owner login password 'local-owner';
create role hris_app login password 'local-app';
create database hris owner hris_owner;
