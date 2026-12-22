"use client";

import { Lock, LockOpen } from "lucide-react";
import { useParams } from "next/navigation";
import { useState } from "react";
import { NoAccess, RequirePermission } from "@/components/layout/Gate";
import { PageHeader } from "@/components/layout/PageHeader";
import { Banner } from "@/components/ui/Banner";
import { Button } from "@/components/ui/Button";
import { SideCard } from "@/components/ui/Card";
import { ConfirmDialog } from "@/components/ui/Dialog";
import { Loading, LoadError } from "@/components/ui/states";
import { ProfileCard } from "@/features/users/ProfileCard";
import { RoleAssignments } from "@/features/users/RoleAssignments";
import { LockedBadge, StatusBadge } from "@/features/users/badges";
import { useResend } from "@/features/users/useResend";
import {
  useDeactivateUserMutation,
  useMeQuery,
  useReactivateUserMutation,
  useRevokeUserSessionsMutation,
  useUnlockUserMutation,
  useUserQuery,
} from "@/lib/api/identityApi";
import type { UserDetail } from "@/lib/api/types";
import { firstName, formatDateTime } from "@/lib/format";
import { Permission } from "@/lib/permissions";
import { useAction } from "@/lib/useAction";
import { usePermissions } from "@/lib/usePermissions";

const BACK = { href: "/users", label: "Users" };

export default function UserPage() {
  const { id } = useParams<{ id: string }>();
  return (
    <RequirePermission permission={Permission.viewUsers}>
      <User id={id} />
    </RequirePermission>
  );
}

function User({ id }: { id: string }) {
  const { data: user, error, refetch } = useUserQuery(id);
  if (error && "status" in error && error.status === 403) {
    return <NoAccess error={error} />;
  }
  if (!user) {
    return (
      <>
        <PageHeader title="User" back={BACK} />
        {error ? <LoadError error={error} onRetry={refetch} /> : <Loading />}
      </>
    );
  }
  return (
    <>
      <PageHeader
        title={user.displayName}
        back={BACK}
        badges={
          <>
            <StatusBadge status={user.status} />
            {user.lockedUntil && <LockedBadge>Locked out</LockedBadge>}
          </>
        }
        actions={<Actions user={user} />}
      >
        <p className="text-muted">{user.email}</p>
      </PageHeader>
      <StatusBanner user={user} />
      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_320px]">
        <RoleAssignments user={user} />
        <div className="grid gap-6">
          {/* A new version means new values to start editing from. */}
          <ProfileCard key={user.version} user={user} />
          <Sessions user={user} />
        </div>
      </div>
    </>
  );
}

function StatusBanner({ user }: { user: UserDetail }) {
  const name = firstName(user.displayName);
  const [now] = useState(Date.now);
  if (user.lockedUntil) {
    return (
      <div className="mb-6">
        <Banner kind="warning" icon={Lock} title={`Locked out until ${formatDateTime(user.lockedUntil)}`}>
          Too many sign-ins in a row failed. Unlocking lets {name} try again now. The password stays the same.
        </Banner>
      </div>
    );
  }
  if (user.status === "INVITED" && user.invitationExpiresAt) {
    const expired = Date.parse(user.invitationExpiresAt) <= now;
    return (
      <div className="mb-6">
        <Banner
          kind="warning"
          title={`The invitation link ${expired ? "expired" : "expires"} ${formatDateTime(user.invitationExpiresAt)}`}
        >
          {name} hasn&apos;t set a password yet. Resending the invitation replaces the link.
        </Banner>
      </div>
    );
  }
  return null;
}

function Actions({ user }: { user: UserDetail }) {
  const { can } = usePermissions();
  const { data: me } = useMeQuery();
  const { resend, busy: resending } = useResend();
  const [deactivate, deactivating] = useDeactivateUserMutation();
  const [reactivate, reactivating] = useReactivateUserMutation();
  const [unlock, unlocking] = useUnlockUserMutation();
  const [confirming, setConfirming] = useState(false);
  const run = useAction();
  const name = firstName(user.displayName);
  return (
    <>
      {user.status === "ACTIVE" && can(Permission.deactivateUsers) && user.id !== me?.id && (
        <Button variant="secondary" onClick={() => setConfirming(true)}>
          Deactivate user
        </Button>
      )}
      {user.status === "DEACTIVATED" && can(Permission.deactivateUsers) && (
        <Button busy={reactivating.isLoading} onClick={() => run(reactivate(user.id), `${name} can sign in again.`)}>
          Reactivate user
        </Button>
      )}
      {user.status === "INVITED" && can(Permission.inviteUsers) && (
        <Button busy={resending} onClick={() => resend(user.id, user.email)}>
          Resend invitation
        </Button>
      )}
      {user.lockedUntil && can(Permission.unlockUsers) && (
        <Button busy={unlocking.isLoading} onClick={() => run(unlock(user.id), `${name}'s account is unlocked.`)}>
          <LockOpen aria-hidden size={16} />
          Unlock account
        </Button>
      )}
      {confirming && (
        <ConfirmDialog
          title={`Deactivate ${user.displayName}?`}
          confirm="Deactivate user"
          busy={deactivating.isLoading}
          onClose={() => setConfirming(false)}
          onConfirm={async () => {
            await run(deactivate(user.id), `${name}'s account is deactivated.`);
            setConfirming(false);
          }}
        >
          {name} is signed out of every device right away and can&apos;t sign in again. You can reactivate the account at any
          time.
        </ConfirmDialog>
      )}
    </>
  );
}

function Sessions({ user }: { user: UserDetail }) {
  const { can } = usePermissions();
  const [revoke, { isLoading }] = useRevokeUserSessionsMutation();
  const [confirming, setConfirming] = useState(false);
  const run = useAction();
  const name = firstName(user.displayName);
  if (user.status !== "ACTIVE" || !can(Permission.revokeSessions)) {
    return null;
  }
  return (
    <SideCard title="Sessions">
      <p className="mb-4">
        Signs {name} out on every device right away. It can&apos;t be undone, but {name} can sign in again.
      </p>
      <Button variant="secondary" onClick={() => setConfirming(true)}>
        Revoke all sessions
      </Button>
      {confirming && (
        <ConfirmDialog
          title={`Sign ${user.displayName} out everywhere?`}
          confirm="Revoke all sessions"
          busy={isLoading}
          onClose={() => setConfirming(false)}
          onConfirm={async () => {
            await run(revoke(user.id), `${name} is signed out on every device.`);
            setConfirming(false);
          }}
        >
          Work that {name} hasn&apos;t saved may be lost.
        </ConfirmDialog>
      )}
    </SideCard>
  );
}
