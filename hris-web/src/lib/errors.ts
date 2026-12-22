import { problemOf } from "./api/client";

const MESSAGES: Record<string, string> = {
  "auth.invalid_credentials": "That email and password don't match an account that can sign in.",
  "auth.forbidden": "You don't have permission to do that.",
  "identity.privilege_escalation": "You can only give permissions you have yourself.",
  "identity.concurrency_conflict": "Someone else changed this while you were working. The latest version is shown now; try again.",
  "identity.email_taken": "Someone with this email address already has an account.",
  "identity.invalid_email": "Enter an email address like name@example.com.",
  "identity.password_too_short": "Use at least 12 characters.",
  "identity.password_too_long": "Use at most 128 characters.",
  "identity.password_too_common": "That password is too common. Choose one that's harder to guess.",
  "identity.password_same_as_email": "Your password can't be your email address.",
  "identity.password_unchanged": "Choose a password that's different from the current one.",
  "identity.current_password_incorrect": "That's not your current password.",
  "identity.role_name_taken": "Another role already has this name.",
  "identity.role_in_use": "People still hold this role. Remove it from them before you delete it.",
  "identity.last_super_admin": "This is the last active Super Admin. Give the role to someone else first.",
  "identity.cannot_deactivate_self": "You can't deactivate your own account.",
  "identity.user_not_found": "This user doesn't exist.",
  "identity.role_not_found": "This role doesn't exist. Someone may have deleted it.",
};

/** What to tell the user about a failed request. */
export function messageFor(error: unknown): string {
  const problem = problemOf(error);
  if (!problem) {
    return "HRIS can't be reached. Check your connection and try again.";
  }
  if (problem.retryAfterSeconds) {
    return `Too many attempts. Try again in ${inWords(problem.retryAfterSeconds)}.`;
  }
  if (problem.status >= 500) {
    return `Something went wrong on our side. If it keeps happening, tell an administrator this reference: ${problem.traceId}`;
  }
  return MESSAGES[problem.code] ?? problem.detail ?? "That didn't work. Try again.";
}

export function inWords(seconds: number): string {
  const [amount, unit] = seconds < 120 ? [Math.ceil(seconds), "second"] : [Math.ceil(seconds / 60), "minute"];
  return `${amount} ${unit}${amount === 1 ? "" : "s"}`;
}
