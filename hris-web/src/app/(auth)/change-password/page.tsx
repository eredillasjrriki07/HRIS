"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { linkClass } from "@/components/layout/PageHeader";
import { ChangePasswordForm } from "@/features/ChangePasswordForm";
import { useLogoutMutation } from "@/lib/api/identityApi";
import { messageFor } from "@/lib/errors";
import { useAppDispatch, useAppSelector } from "@/store";
import { showNotice } from "@/store/noticeSlice";
import { AuthHeading } from "../AuthHeading";

/** Only for people who must change their password first; everyone else uses "Your account". */
export default function ChangePasswordPage() {
  const router = useRouter();
  const dispatch = useAppDispatch();
  const status = useAppSelector((state) => state.session.status);
  const [logout] = useLogoutMutation();
  useEffect(() => {
    if (status === "signedOut") {
      router.replace("/login");
    } else if (status === "signedIn") {
      router.replace("/");
    }
  }, [status, router]);

  if (status !== "passwordChangeRequired") {
    return null;
  }
  const signOut = async () => {
    const result = await logout({ everywhere: false });
    if (result.error) {
      dispatch(showNotice("error", messageFor(result.error)));
    }
  };
  return (
    <>
      <AuthHeading title="Change your password">
        <p className="text-ink">This account still has its starting password. Choose your own before you go on.</p>
      </AuthHeading>
      <ChangePasswordForm fullWidth onDone={() => dispatch(showNotice("success", "Password changed."))} />
      <p className="mt-4">
        <button type="button" onClick={signOut} className={linkClass}>
          Sign out instead
        </button>
      </p>
    </>
  );
}
