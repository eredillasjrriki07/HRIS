"use client";

import { useResetPasswordMutation } from "@/lib/api/identityApi";
import { ChoosePassword } from "../ChoosePassword";

export default function ResetPasswordPage() {
  const [reset] = useResetPasswordMutation();
  return (
    <ChoosePassword
      title="Choose a new password"
      intro="Saving it signs you out on every device. You'll sign in again with the new password."
      submit="Save new password"
      done="Password saved. Sign in with your new password."
      save={(token, newPassword) => reset({ token, newPassword })}
    />
  );
}
