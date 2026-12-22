"use client";

import Link from "next/link";
import { useEffect, type ReactNode } from "react";
import { problemOf, refreshSession } from "@/lib/api/client";
import { useMeQuery } from "@/lib/api/identityApi";
import { usePermissions } from "@/lib/usePermissions";
import { useAppDispatch, useAppSelector } from "@/store";
import { restoring, signedIn, signedOut, unreachable } from "@/store/sessionSlice";
import { Code } from "../ui/Badge";
import { Banner } from "../ui/Banner";
import { Button, buttonClass } from "../ui/Button";
import { LoadError } from "../ui/states";
import { PageHeader } from "./PageHeader";
import { IDENTITY_PAGES } from "./Sidebar";

/** When the page is opened or reloaded: is there still a session in the refresh cookie? */
export function SessionRestorer({ children }: { children: ReactNode }) {
  const status = useAppSelector((state) => state.session.status);
  const dispatch = useAppDispatch();
  useEffect(() => {
    if (status !== "restoring") {
      return;
    }
    let current = true;
    refreshSession().then((result) => {
      if (!current) {
        return;
      }
      if (result.outcome === "refreshed") {
        dispatch(signedIn({ passwordChangeRequired: result.passwordChangeRequired }));
      } else {
        dispatch(result.outcome === "rejected" ? signedOut("none") : unreachable());
      }
    });
    return () => {
      current = false;
    };
  }, [status, dispatch]);

  if (status === "unreachable") {
    return (
      <div className="mx-auto mt-24 max-w-lg px-6">
        <Banner
          kind="error"
          title="HRIS can't be reached."
          action={
            <Button variant="secondary" size="small" onClick={() => dispatch(restoring())}>
              Try again
            </Button>
          }
        >
          Check your connection. If it keeps happening, tell an administrator.
        </Banner>
      </div>
    );
  }
  return children;
}

/** Shows a page only to people with the permission. The API checks it again for every request. */
export function RequirePermission({ permission, children }: { permission: string; children: ReactNode }) {
  const { can, loaded } = usePermissions();
  const me = useMeQuery();
  if (!loaded) {
    return me.error ? <LoadError error={me.error} onRetry={me.refetch} /> : null;
  }
  return can(permission) ? children : <NoAccess />;
}

/** @param error the API's answer, whose reference an administrator can find in the audit log */
export function NoAccess({ error }: { error?: unknown }) {
  const { can } = usePermissions();
  const reference = problemOf(error)?.traceId;
  const home = IDENTITY_PAGES.find((page) => can(page.permission)) ?? { href: "/account", label: "your account" };
  return (
    <PageHeader title="You don't have access to this page">
      <p className="mt-3 mb-4 max-w-md">
        If you need it for your work, ask an administrator{reference ? " and give them this reference." : "."}
      </p>
      {reference && (
        <p className="mb-4">
          <Code>{reference}</Code>
        </p>
      )}
      <Link href={home.href} className={buttonClass("secondary")}>
        Back to {home.label.charAt(0).toLowerCase() + home.label.slice(1)}
      </Link>
    </PageHeader>
  );
}
