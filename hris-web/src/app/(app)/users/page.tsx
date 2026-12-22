"use client";

import { Plus, Search } from "lucide-react";
import Link from "next/link";
import { useEffect, useState } from "react";
import { RequirePermission } from "@/components/layout/Gate";
import { linkClass, PageHeader } from "@/components/layout/PageHeader";
import { Button } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import { Checkbox } from "@/components/ui/Checkbox";
import { inputClass } from "@/components/ui/Field";
import { Loading, LoadError } from "@/components/ui/states";
import { Cell, EmptyRow, HiddenHeader, Pager, Table } from "@/components/ui/Table";
import { InviteUserDialog } from "@/features/users/InviteUserDialog";
import { LockedBadge, StatusBadge } from "@/features/users/badges";
import { useResend } from "@/features/users/useResend";
import { useUserCountsQuery, useUsersQuery } from "@/lib/api/identityApi";
import type { UserStatus, UserSummary } from "@/lib/api/types";
import { formatDateTime, formatTime } from "@/lib/format";
import { Permission } from "@/lib/permissions";
import { useDebounced } from "@/lib/useDebounced";
import { usePermissions } from "@/lib/usePermissions";
import { useAppDispatch, useAppSelector } from "@/store";
import { filterUsers } from "@/store/filtersSlice";

const PAGE_SIZE = 20;

export default function UsersPage() {
  return (
    <RequirePermission permission={Permission.viewUsers}>
      <Users />
    </RequirePermission>
  );
}

function Users() {
  const { can } = usePermissions();
  const dispatch = useAppDispatch();
  const filters = useAppSelector((state) => state.filters.users);
  const [inviting, setInviting] = useState(false);
  const search = useDebounced(filters.search.trim());
  const { data, error, refetch } = useUsersQuery({
    search: search || undefined,
    status: filters.status ?? undefined,
    lockedOut: filters.lockedOut || undefined,
    page: filters.page,
    size: PAGE_SIZE,
  });

  // The last row of the last page was removed.
  const beyondEnd = data !== undefined && data.items.length === 0 && filters.page > 0 && data.page === filters.page;
  useEffect(() => {
    if (beyondEnd) {
      dispatch(filterUsers({ page: 0 }));
    }
  }, [beyondEnd, dispatch]);

  return (
    <>
      <PageHeader
        title="Users"
        actions={
          can(Permission.inviteUsers) && (
            <Button onClick={() => setInviting(true)}>
              <Plus aria-hidden size={16} />
              Invite user
            </Button>
          )
        }
      />
      {error && !data ? (
        <LoadError error={error} onRetry={refetch} />
      ) : (
        <Card>
          <div className="flex flex-wrap items-center justify-between gap-4 px-6 py-4">
            <StatusTabs />
            <div className="flex flex-wrap items-center gap-4">
              <label className="flex items-center gap-2 text-sm">
                <Checkbox
                  checked={filters.lockedOut}
                  onChange={(event) => dispatch(filterUsers({ lockedOut: event.target.checked }))}
                />
                Locked out only
              </label>
              <div className="relative w-65 max-w-full">
                <Search aria-hidden size={18} className="absolute top-[11px] left-3 text-muted" />
                <input
                  type="search"
                  aria-label="Search by name or email"
                  placeholder="Name or email"
                  value={filters.search}
                  onChange={(event) => dispatch(filterUsers({ search: event.target.value }))}
                  className={`${inputClass} pl-10`}
                />
              </div>
            </div>
          </div>
          {data ? (
            <>
              <Table columns={["User", "Status", "Roles", "Last sign-in", <HiddenHeader key="actions">Actions</HiddenHeader>]} minWidth={940}>
                {data.items.map((user) => (
                  <UserRow key={user.id} user={user} />
                ))}
                {data.items.length === 0 && <EmptyRow columns={5}>No users match these filters.</EmptyRow>}
              </Table>
              <Pager
                noun="users"
                page={data.page}
                size={data.size}
                shown={data.items.length}
                total={data.totalItems}
                onPage={(page) => dispatch(filterUsers({ page }))}
              />
            </>
          ) : (
            <div className="px-6">
              <Loading />
            </div>
          )}
        </Card>
      )}
      {inviting && <InviteUserDialog onClose={() => setInviting(false)} />}
    </>
  );
}

function StatusTabs() {
  const dispatch = useAppDispatch();
  const current = useAppSelector((state) => state.filters.users.status);
  const { data: counts } = useUserCountsQuery();
  const tabs: { label: string; status: UserStatus | null; count?: number }[] = [
    { label: "All", status: null, count: counts?.total },
    { label: "Active", status: "ACTIVE", count: counts?.active },
    { label: "Invited", status: "INVITED", count: counts?.invited },
    { label: "Deactivated", status: "DEACTIVATED", count: counts?.deactivated },
  ];
  return (
    <div role="group" aria-label="Status" className="flex flex-wrap gap-1">
      {tabs.map(({ label, status, count }) => (
        <button
          key={label}
          type="button"
          aria-pressed={current === status}
          onClick={() => dispatch(filterUsers({ status }))}
          className={`h-10 rounded-lg px-3 text-sm font-semibold ${current === status ? "bg-success-soft text-success-ink" : "text-muted hover:bg-tint"}`}
        >
          {label} {count}
        </button>
      ))}
    </div>
  );
}

function UserRow({ user }: { user: UserSummary }) {
  const { can } = usePermissions();
  const { resend, busy } = useResend();
  return (
    <tr>
      <Cell>
        <Link href={`/users/${user.id}`} className={`font-semibold ${linkClass}`}>
          {user.displayName}
        </Link>
        <span className="block text-[13px] leading-[18px] text-muted">{user.email}</span>
      </Cell>
      <Cell>
        <span className="flex flex-wrap items-center gap-2">
          <StatusBadge status={user.status} />
          {user.lockedUntil && <LockedBadge>Locked out until {formatTime(user.lockedUntil)}</LockedBadge>}
          {user.status === "INVITED" && <InvitationExpiry at={user.invitationExpiresAt} />}
        </span>
      </Cell>
      <Cell>{user.roles.length > 0 ? user.roles.join(", ") : <span className="text-muted">None</span>}</Cell>
      <Cell className="whitespace-nowrap">{user.lastLoginAt ? formatDateTime(user.lastLoginAt) : "Never"}</Cell>
      <Cell className="text-right">
        {user.status === "INVITED" && can(Permission.inviteUsers) && (
          <Button variant="text" size="tight" busy={busy} onClick={() => resend(user.id, user.email)}>
            Resend invitation
          </Button>
        )}
      </Cell>
    </tr>
  );
}

function InvitationExpiry({ at }: { at: string | null }) {
  const [now] = useState(Date.now);
  return (
    <span className="text-[13px] text-muted">
      {at === null ? "Sending link" : `Link ${Date.parse(at) > now ? "expires" : "expired"} ${formatDateTime(at)}`}
    </span>
  );
}
