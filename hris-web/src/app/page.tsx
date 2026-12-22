"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { IDENTITY_PAGES } from "@/components/layout/Sidebar";
import { LoadError } from "@/components/ui/states";
import { useMeQuery } from "@/lib/api/identityApi";
import { useAppSelector } from "@/store";

/** Sends everyone to the first page they can use. */
export default function Home() {
  const router = useRouter();
  const status = useAppSelector((state) => state.session.status);
  const { data: me, error, refetch } = useMeQuery(undefined, { skip: status !== "signedIn" });
  useEffect(() => {
    if (status === "signedOut") {
      router.replace("/login");
    } else if (status === "passwordChangeRequired") {
      router.replace("/change-password");
    } else if (me) {
      router.replace(IDENTITY_PAGES.find((page) => me.permissions.includes(page.permission))?.href ?? "/account");
    }
  }, [status, me, router]);
  return error ? (
    <div className="mx-auto mt-24 max-w-lg px-6">
      <LoadError error={error} onRetry={refetch} />
    </div>
  ) : null;
}
