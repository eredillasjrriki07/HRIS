"use client";

import Link from "next/link";
import { RequirePermission } from "@/components/layout/Gate";
import { linkClass, PageHeader } from "@/components/layout/PageHeader";
import { Code } from "@/components/ui/Badge";
import { Card, CardHeader } from "@/components/ui/Card";
import { Loading, LoadError } from "@/components/ui/states";
import { Cell, Table } from "@/components/ui/Table";
import { usePermissionsQuery, useRolesQuery } from "@/lib/api/identityApi";
import { count } from "@/lib/format";
import { knownPermissions, Permission } from "@/lib/permissions";
import { usePermissions } from "@/lib/usePermissions";

export default function PermissionsPage() {
  return (
    <RequirePermission permission={Permission.viewPermissions}>
      <Permissions />
    </RequirePermission>
  );
}

function Permissions() {
  const { can } = usePermissions();
  const { data: catalog, error, refetch } = usePermissionsQuery();
  const { data: roles } = useRolesQuery(undefined, { skip: !can(Permission.viewRoles) });
  const known = knownPermissions(catalog);
  const modules = [...new Set(known.map((permission) => permission.module))];
  const grantedBy = (code: string) =>
    roles
      ?.filter((role) => role.permissions.includes(code))
      .sort((a, b) => b.permissions.length - a.permissions.length)
      .map((role) => role.name)
      .join(", ") || "No role";
  return (
    <>
      <PageHeader title="Permissions">
        <p className="max-w-[650px]">
          Each part of HRIS declares its own permissions in code, so you can&apos;t add or edit them here. You grant them
          through {roles ? <Link href="/roles" className={linkClass}>roles</Link> : "roles"}.
        </p>
      </PageHeader>
      {catalog ? (
        <div className="grid gap-6">
          {modules.map((module) => {
            const obsolete = catalog.filter((entry) => entry.obsolete && entry.module === module).length;
            const permissions = known.filter((permission) => permission.module === module);
            return (
              <Card key={module}>
                <CardHeader title={module.charAt(0).toUpperCase() + module.slice(1)}>
                  <p className="text-sm text-muted">
                    {count(permissions.length, "permission")}, {obsolete || "none"} obsolete
                  </p>
                </CardHeader>
                <Table columns={["Allows someone to", "Code", ...(roles ? ["Granted by"] : [])]}>
                  {permissions.map((permission) => (
                    <tr key={permission.code}>
                      <Cell>{permission.label}</Cell>
                      <Cell>
                        <Code>{permission.code}</Code>
                      </Cell>
                      {roles && <Cell>{grantedBy(permission.code)}</Cell>}
                    </tr>
                  ))}
                </Table>
              </Card>
            );
          })}
        </div>
      ) : error ? (
        <LoadError error={error} onRetry={refetch} />
      ) : (
        <Loading />
      )}
    </>
  );
}
