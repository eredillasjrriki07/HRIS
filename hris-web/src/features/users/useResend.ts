"use client";

import { useResendInvitationMutation } from "@/lib/api/identityApi";
import { useAction } from "@/lib/useAction";

export function useResend() {
  const [send, { isLoading }] = useResendInvitationMutation();
  const run = useAction();
  return {
    busy: isLoading,
    resend: (userId: string, email: string) => run(send(userId), `New invitation sent to ${email}. The old link no longer works.`),
  };
}
