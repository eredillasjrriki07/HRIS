"use client";

import { Ban, CircleCheck, CircleX } from "lucide-react";
import { useState } from "react";
import { RequirePermission } from "@/components/layout/Gate";
import { PageHeader } from "@/components/layout/PageHeader";
import { Badge } from "@/components/ui/Badge";
import { Button } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import { Field, TextField } from "@/components/ui/Field";
import { Select } from "@/components/ui/Select";
import { Loading, LoadError } from "@/components/ui/states";
import { Cell, EmptyRow, HiddenHeader, Pager, Table } from "@/components/ui/Table";
import { actorOf, AUDIT_ACTIONS, subjectOf } from "@/features/audit/describe";
import { EntryDetails } from "@/features/audit/EntryDetails";
import { useAuditLogQuery } from "@/lib/api/identityApi";
import type { AuditOutcome } from "@/lib/api/types";
import { formatDateTimeSeconds, startOfLocalDay } from "@/lib/format";
import { Permission } from "@/lib/permissions";
import { useDebounced } from "@/lib/useDebounced";
import { useAppDispatch, useAppSelector } from "@/store";
import { filterAudit } from "@/store/filtersSlice";

const PAGE_SIZE = 20;

export default function AuditLogPage() {
  return (
    <RequirePermission permission={Permission.viewAudit}>
      <PageHeader title="Audit log">
        <p>Every security and account change, newest first. Entries can&apos;t be edited or deleted.</p>
      </PageHeader>
      <AuditLog />
    </RequirePermission>
  );
}

function OutcomeBadge({ outcome }: { outcome: AuditOutcome }) {
  switch (outcome) {
    case "SUCCESS":
      return <Badge tone="success" icon={CircleCheck}>Success</Badge>;
    case "FAILURE":
      return <Badge tone="danger" icon={CircleX}>Failure</Badge>;
    case "DENIED":
      return <Badge tone="danger" icon={Ban}>Denied</Badge>;
  }
}

function AuditLog() {
  const dispatch = useAppDispatch();
  const filters = useAppSelector((state) => state.filters.audit);
  const [openId, setOpenId] = useState<string | null>(null);
  const search = useDebounced(filters.search.trim());
  const { data, error, refetch } = useAuditLogQuery({
    from: startOfLocalDay(filters.from),
    to: startOfLocalDay(filters.to, 1), // the API excludes "to" itself
    action: filters.action || undefined,
    outcome: filters.outcome || undefined,
    search: search || undefined,
    page: filters.page,
    size: PAGE_SIZE,
  });
  const open = data?.items.find((entry) => entry.id === openId);
  return (
    <>
      <Card>
        <div className="grid gap-3 px-6 pt-4 pb-6 sm:grid-cols-2 lg:grid-cols-5">
          <TextField label="From" type="date" value={filters.from} max={filters.to || undefined}
            onChange={(event) => dispatch(filterAudit({ from: event.target.value }))} />
          <TextField label="To" type="date" value={filters.to} min={filters.from || undefined}
            onChange={(event) => dispatch(filterAudit({ to: event.target.value }))} />
          <Field label="Event">
            {(attributes) => (
              <Select {...attributes} className="w-full" value={filters.action}
                onChange={(event) => dispatch(filterAudit({ action: event.target.value }))}>
                <option value="">Any event</option>
                {AUDIT_ACTIONS.map((action) => (
                  <option key={action}>{action}</option>
                ))}
              </Select>
            )}
          </Field>
          <Field label="Outcome">
            {(attributes) => (
              <Select {...attributes} className="w-full" value={filters.outcome}
                onChange={(event) => dispatch(filterAudit({ outcome: event.target.value as AuditOutcome | "" }))}>
                <option value="">Any outcome</option>
                <option value="SUCCESS">Success</option>
                <option value="FAILURE">Failure</option>
                <option value="DENIED">Denied</option>
              </Select>
            )}
          </Field>
          <TextField label="Actor or subject" type="search" value={filters.search}
            onChange={(event) => dispatch(filterAudit({ search: event.target.value }))} />
        </div>
        {data ? (
          <>
            <Table columns={["Time", "Event", "Actor", "Subject", "Outcome", <HiddenHeader key="details">Details</HiddenHeader>]} minWidth={960}>
              {data.items.map((entry) => (
                <tr key={entry.id} className={entry.id === openId ? "bg-tint" : ""}>
                  <Cell className="whitespace-nowrap">{formatDateTimeSeconds(entry.occurredAt)}</Cell>
                  <Cell className="font-mono text-[13px]">{entry.action}</Cell>
                  <Cell className="[overflow-wrap:anywhere]">{actorOf(entry)}</Cell>
                  <Cell className="[overflow-wrap:anywhere]">{subjectOf(entry)}</Cell>
                  <Cell>
                    <OutcomeBadge outcome={entry.outcome} />
                  </Cell>
                  <Cell className="text-right">
                    <Button variant="text" size="tight" aria-expanded={entry.id === openId}
                      onClick={() => setOpenId(entry.id === openId ? null : entry.id)}>
                      {entry.id === openId ? "Hide details" : "Show details"}
                    </Button>
                  </Cell>
                </tr>
              ))}
              {data.items.length === 0 && <EmptyRow columns={6}>No entries match these filters.</EmptyRow>}
            </Table>
            <Pager noun="entries" page={data.page} size={data.size} shown={data.items.length} total={data.totalItems}
              onPage={(page) => dispatch(filterAudit({ page }))} />
          </>
        ) : (
          <div className="px-6 pb-4">{error ? <LoadError error={error} onRetry={refetch} /> : <Loading />}</div>
        )}
      </Card>
      {open && <EntryDetails entry={open} />}
    </>
  );
}
