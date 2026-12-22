"use client";

import { useAcceptInvitationMutation } from "@/lib/api/identityApi";
import { ChoosePassword } from "../ChoosePassword";

export default function AcceptInvitationPage() {
  const [accept] = useAcceptInvitationMutation();
  return (
    <ChoosePassword
      title="Set your password"
      intro="An administrator invited you to HRIS. Choose a password to turn on your account."
      submit="Set password"
      done="Your account is ready. Sign in with your new password."
      save={(token, password) => accept({ token, password })}
    />
  );
}
