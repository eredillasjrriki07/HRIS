"use client";

import { Lock, Plus } from "lucide-react";
import Link from "next/link";
import { RequirePermission } from "@/components/layout/Gate";
import { linkClass, PageHeader } from "@/components/layout/PageHeader";
import { buttonClass } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import { PermissionMeter } from "@/components/ui/PermissionMeter";
import { Loading, LoadError } from "@/components/ui/states";
import { Cell, Table } from "@/components/ui/Table";
import { useRolesQuery } from "@/lib/api/identityApi";
import { count } from "@/lib/format";
import { Permission } from "@/lib/permissions";
import { useKnownPermissions, usePermissions } from "@/lib/usePermissions";

export default function RolesPage() {
  return (
    <RequirePermission permission={Permission.viewRoles}>
      <Roles />
    </RequirePermission>
  );
}

function Roles() {
  const { can } = usePermissions();
  const known = useKnownPermissions();
  const { data, error, refetch } = useRolesQuery();
  // System roles first, the most powerful on top.
  const roles = data?.toSorted(
    (a, b) => Number(b.system) - Number(a.system) || b.permissions.length - a.permissions.length || a.name.localeCompare(b.name),
  );
  return (
    <>
      <PageHeader
        title="Roles"
        actions={
          can(Permission.manageRoles) && (
            <Link href="/roles/new" className={buttonClass()}>
              <Plus aria-hidden size={16} />
              Create role
            </Link>
          )
        }
      >
        <p className="mt-2 max-w-[560px]">
          A role is a set of permissions. Someone with several roles gets everything those roles allow.
        </p>
      </PageHeader>
      {roles ? (
        <Card>
          <Table columns={["Role", "Permissions", "Users", "Type"]}>
            {roles.map((role) => (
              <tr key={role.id}>
                <Cell>
                  {!role.system && can(Permission.manageRoles) ? (
                    <Link href={`/roles/${role.id}`} className={`font-semibold ${linkClass}`}>
                      {role.name}
                    </Link>
                  ) : (
                    <span className="font-semibold">{role.name}</span>
                  )}
                  <span className="block text-[13px] leading-[18px] text-muted">{role.description}</span>
                </Cell>
                <Cell>
                  <PermissionMeter known={known} granted={role.permissions} />
                </Cell>
                <Cell>{role.userCount}</Cell>
                <Cell>
                  {role.system ? (
                    <span className="flex items-center gap-2 text-muted">
                      <Lock aria-hidden size={14} />
                      System
                    </span>
                  ) : (
                    "Custom"
                  )}
                </Cell>
              </tr>
            ))}
          </Table>
          <div className="flex flex-wrap justify-between gap-2 border-t border-line px-6 py-2.5 text-sm text-muted">
            <p>System roles can&apos;t be renamed or deleted.</p>
            <p>{count(roles.length, "role")}</p>
          </div>
        </Card>
      ) : error ? (
        <LoadError error={error} onRetry={refetch} />
      ) : (
        <Loading />
      )}
    </>
  );
}
