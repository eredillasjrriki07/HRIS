import Link from "next/link";
import { linkClass } from "@/components/layout/PageHeader";
import { buttonClass } from "@/components/ui/Button";

export function LinkNoLongerWorks() {
  return (
    <>
      <h1 className="mb-3 text-[30px] leading-9 font-semibold tracking-tight">This link no longer works</h1>
      <p className="mb-4">
        Links work once. Reset links last 1 hour and invitations last 72 hours, and a newer link replaces the one before it.
      </p>
      <Link href="/forgot-password" className={buttonClass("primary", "w-full")}>
        Request a new reset link
      </Link>
      <p className="my-4">If this was an invitation, ask an administrator to resend it.</p>
      <Link href="/login" className={linkClass}>
        Back to sign in
      </Link>
    </>
  );
}
