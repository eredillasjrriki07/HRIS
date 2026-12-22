"use client";

import { Check, Monitor, Smartphone } from "lucide-react";
import { PageHeader } from "@/components/layout/PageHeader";
import { Button } from "@/components/ui/Button";
import { Card, CardHeader, SideCard } from "@/components/ui/Card";
import { Facts } from "@/components/ui/Facts";
import { PermissionMeter } from "@/components/ui/PermissionMeter";
import { Loading, LoadError } from "@/components/ui/states";
import { ChangePasswordForm } from "@/features/ChangePasswordForm";
import { useLogoutMutation, useMeQuery, useMySessionsQuery, useRevokeMySessionMutation } from "@/lib/api/identityApi";
import type { Session } from "@/lib/api/types";
import { describeBrowser, formatDateTime } from "@/lib/format";
import { useAction } from "@/lib/useAction";
import { useKnownPermissions } from "@/lib/usePermissions";
import { useAppDispatch } from "@/store";
import { showNotice } from "@/store/noticeSlice";

export default function AccountPage() {
  const dispatch = useAppDispatch();
  const known = useKnownPermissions();
  const { data: me, error, refetch } = useMeQuery();
  return (
    <>
      <PageHeader title="Your account" />
      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_320px]">
        <div className="grid gap-6">
          <Sessions />
          <Card>
            <CardHeader title="Change password" note="This signs out your other sessions. This one stays open." />
            <div className="max-w-[448px] px-6 pb-6">
              <ChangePasswordForm
                onDone={() => dispatch(showNotice("success", "Password changed. Your other sessions are signed out."))}
              />
            </div>
          </Card>
        </div>
        {me ? (
          <div className="grid gap-6">
            <SideCard title="Profile">
              <Facts items={[["Name", me.displayName], ["Email", me.email]]} />
            </SideCard>
            <SideCard title="Your roles">
              {me.roles.length > 0 ? (
                <>
                  <p className="mb-1.5 font-semibold">{me.roles.join(", ")}</p>
                  <PermissionMeter known={known} granted={me.permissions} noun="permissions" />
                </>
              ) : (
                <p>You don&apos;t have a role yet. Ask an administrator if you need one.</p>
              )}
            </SideCard>
          </div>
        ) : error ? (
          <LoadError error={error} onRetry={refetch} />
        ) : (
          <Loading />
        )}
      </div>
    </>
  );
}

function Sessions() {
  const { data: sessions, error, refetch } = useMySessionsQuery();
  const [logout, { isLoading }] = useLogoutMutation();
  const run = useAction();
  return (
    <Card>
      <CardHeader title="Where you're signed in" note="A session ends after 7 days without use, or 30 days after it started.">
        <Button variant="secondary" busy={isLoading} onClick={() => run(logout({ everywhere: true }), "You're signed out everywhere.")}>
          Sign out everywhere
        </Button>
      </CardHeader>
      {sessions ? (
        <ul className="divide-y divide-line border-t border-line">
          {sessions.map((session) => (
            <SessionRow key={session.id} session={session} />
          ))}
        </ul>
      ) : (
        <div className="border-t border-line px-6">{error ? <LoadError error={error} onRetry={refetch} /> : <Loading />}</div>
      )}
    </Card>
  );
}

function SessionRow({ session }: { session: Session }) {
  const [revoke, { isLoading }] = useRevokeMySessionMutation();
  const run = useAction();
  const { name, mobile } = describeBrowser(session.userAgent);
  const Icon = mobile ? Smartphone : Monitor;
  return (
    <li className="flex flex-wrap items-center gap-x-4 gap-y-2 px-6 py-3">
      <Icon aria-hidden size={18} className="shrink-0" />
      <div className="min-w-0 grow">
        <p className="font-medium">{name}</p>
        <p className="text-[13px] leading-[18px] text-muted">
          <span className="font-mono">{session.ipAddress}</span> · Started {formatDateTime(session.createdAt)} · Ends by{" "}
          {formatDateTime(session.expiresAt)}
        </p>
      </div>
      {session.current ? (
        <p className="flex items-center gap-2 text-sm text-success-ink">
          <Check aria-hidden size={16} />
          This device
        </p>
      ) : (
        <Button variant="textDanger" size="tight" busy={isLoading} onClick={() => run(revoke(session.id), `${name} is signed out.`)}>
          Revoke session
        </Button>
      )}
    </li>
  );
}
