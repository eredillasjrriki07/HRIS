"use client";

import { Code } from "@/components/ui/Badge";
import { Card } from "@/components/ui/Card";
import { Facts } from "@/components/ui/Facts";
import { useRolesQuery } from "@/lib/api/identityApi";
import type { AuditEntry } from "@/lib/api/types";
import { describeBrowser, formatDateTimeSeconds } from "@/lib/format";
import { Permission } from "@/lib/permissions";
import { useKnownPermissions, usePermissions } from "@/lib/usePermissions";
import { actorOf, changesOf, otherDetails, subjectOf } from "./describe";

export function EntryDetails({ entry }: { entry: AuditEntry }) {
  const { can } = usePermissions();
  const known = useKnownPermissions();
  const { data: roles } = useRolesQuery(undefined, { skip: !can(Permission.viewRoles) });
  const labelOf = (code: string) => known.find((permission) => permission.code === code)?.label ?? code;
  const changes = changesOf(entry, labelOf);
  const { ipAddress, userAgent, correlationId } = entry.request;
  return (
    <Card className="mt-6 px-6 py-4">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-lg leading-7 font-semibold">Entry details</h2>
        <Code>{entry.action}</Code>
      </div>
      <div className="grid items-start gap-6 lg:grid-cols-2">
        <Facts
          items={[
            ["Time", formatDateTimeSeconds(entry.occurredAt)],
            ["Actor", actorOf(entry)],
            ["Subject", subjectOf(entry)],
            ...otherDetails(entry, labelOf, (id) => roles?.find((role) => role.id === id)?.name),
            ["IP address", ipAddress ? <Code key="ip">{ipAddress}</Code> : "—"],
            ["Browser", userAgent ? <span key="browser" title={userAgent}>{describeBrowser(userAgent).name}</span> : "—"],
            ["Trace ID", correlationId ? <Code key="trace">{correlationId}</Code> : "—"],
          ]}
        />
        {changes.length > 0 && (
          <table className="w-full border-separate border-spacing-x-3 border-spacing-y-1 text-left text-sm">
            <thead className="text-muted">
              <tr>
                {["Changed", "Before", "After"].map((heading) => (
                  <th key={heading} scope="col" className="font-semibold">
                    {heading}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {changes.map((change) => (
                <tr key={change.name}>
                  <th scope="row" className="font-normal">
                    {change.name}
                  </th>
                  <td className="rounded bg-danger-soft px-2 py-1 [overflow-wrap:anywhere]">{change.before}</td>
                  <td className="rounded bg-success-soft px-2 py-1 [overflow-wrap:anywhere]">{change.after}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </Card>
  );
}
