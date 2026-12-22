"use client";

import { Check, Plus } from "lucide-react";
import { useState } from "react";
import { Code } from "@/components/ui/Badge";
import { Button } from "@/components/ui/Button";
import { Card, CardHeader } from "@/components/ui/Card";
import { Select } from "@/components/ui/Select";
import { PermissionMeter } from "@/components/ui/PermissionMeter";
import { Cell, EmptyRow, HiddenHeader, Table } from "@/components/ui/Table";
import { useAssignRoleMutation, useRemoveRoleMutation, useRolesQuery } from "@/lib/api/identityApi";
import type { Role, UserDetail } from "@/lib/api/types";
import { firstName } from "@/lib/format";
import { Permission, whyNotGive } from "@/lib/permissions";
import { useAction } from "@/lib/useAction";
import { useKnownPermissions, usePermissions } from "@/lib/usePermissions";

export function RoleAssignments({ user }: { user: UserDetail }) {
  const { can } = usePermissions();
  const known = useKnownPermissions();
  const { data: roles } = useRolesQuery(undefined, { skip: !can(Permission.viewRoles) });
  const [remove, { isLoading, originalArgs }] = useRemoveRoleMutation();
  const run = useAction();
  const manage = can(Permission.assignRoles);
  const name = firstName(user.displayName);
  const permissionsOf = (roleId: string) => roles?.find((role) => role.id === roleId)?.permissions ?? [];
  const granted = new Set(user.roleAssignments.flatMap((assignment) => permissionsOf(assignment.roleId)));

  const columns = ["Role", ...(roles ? ["Permissions"] : []), "Applies to"];
  return (
    <div className="grid gap-6">
      <Card>
        <CardHeader title="Role assignments">{manage && roles && <AddRole user={user} roles={roles} />}</CardHeader>
        <Table columns={[...columns, <HiddenHeader key="actions">Actions</HiddenHeader>]} minWidth={640}>
          {user.roleAssignments.map(({ assignmentId, roleId, roleName }) => (
            <tr key={assignmentId}>
              <Cell className="font-semibold">{roleName}</Cell>
              {roles && (
                <Cell>
                  <PermissionMeter known={known} granted={permissionsOf(roleId)} />
                </Cell>
              )}
              <Cell>Whole organization</Cell>
              <Cell className="text-right">
                {manage && (
                  <Button
                    variant="textDanger"
                    size="tight"
                    busy={isLoading && originalArgs?.assignmentId === assignmentId}
                    onClick={() => run(remove({ userId: user.id, assignmentId }), `${name} no longer has the role ${roleName}.`)}
                  >
                    Remove role
                  </Button>
                )}
              </Cell>
            </tr>
          ))}
          {user.roleAssignments.length === 0 && (
            <EmptyRow columns={columns.length + 1}>
              No roles yet. Without a role, {name} can only use their own account page.
            </EmptyRow>
          )}
        </Table>
      </Card>
      {roles && granted.size > 0 && (
        <Card>
          <CardHeader title={`What ${name} can do`} note="Everything these roles allow, added together. Changes take effect right away.">
            <PermissionMeter known={known} granted={granted} />
          </CardHeader>
          <ul className="divide-y divide-line border-t border-line">
            {known
              .filter((permission) => granted.has(permission.code))
              .map((permission) => (
                <li key={permission.code} className="flex flex-wrap items-center gap-x-3 gap-y-1 px-6 py-2.5">
                  <Check aria-hidden size={18} className="text-brand" />
                  <span className="grow">{permission.label}</span>
                  <Code>{permission.code}</Code>
                </li>
              ))}
          </ul>
        </Card>
      )}
    </div>
  );
}

function AddRole({ user, roles }: { user: UserDetail; roles: Role[] }) {
  const { mine } = usePermissions();
  const known = useKnownPermissions();
  const [assign, { isLoading }] = useAssignRoleMutation();
  const run = useAction();
  const [chosen, setChosen] = useState("");
  const held = new Set(user.roleAssignments.map((assignment) => assignment.roleId));
  const available = roles.filter((role) => !held.has(role.id));
  if (available.length === 0) {
    return null;
  }
  const role = available.find((r) => r.id === chosen);
  return (
    <form
      className="flex flex-wrap gap-2"
      onSubmit={async (event) => {
        event.preventDefault();
        if (role) {
          await run(assign({ userId: user.id, roleId: role.id }), `${firstName(user.displayName)} now has the role ${role.name}.`);
          setChosen("");
        }
      }}
    >
      <Select aria-label="Role to add" value={role?.id ?? ""} onChange={(event) => setChosen(event.target.value)} className="w-45">
        <option value="">Choose a role</option>
        {available.map((r) => {
          const blocked = whyNotGive(r, known, mine) !== null;
          return (
            <option key={r.id} value={r.id} disabled={blocked}>
              {blocked ? `${r.name} (more than you have)` : r.name}
            </option>
          );
        })}
      </Select>
      <Button type="submit" variant="secondary" busy={isLoading} disabled={!role}>
        <Plus aria-hidden size={16} />
        Add role
      </Button>
    </form>
  );
}
