"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { Sidebar } from "@/components/layout/Sidebar";
import { useAppSelector } from "@/store";

/** Everything in here needs a signed-in user. */
export default function AppLayout({ children }: { children: ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const { status, signedOutByUser } = useAppSelector((state) => state.session);
  useEffect(() => {
    if (status === "signedOut") {
      // Come back here after signing in, but not after signing out on purpose.
      router.replace(signedOutByUser ? "/login" : `/login?next=${encodeURIComponent(pathname)}`);
    } else if (status === "passwordChangeRequired") {
      router.replace("/change-password");
    }
  }, [status, signedOutByUser, pathname, router]);

  if (status !== "signedIn") {
    return null;
  }
  return (
    <div className="flex min-h-dvh flex-col lg:flex-row">
      <Sidebar />
      <main className="min-w-0 grow px-4 py-6 sm:px-8">{children}</main>
    </div>
  );
}
