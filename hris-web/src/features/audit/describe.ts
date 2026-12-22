import type { AuditEntry } from "@/lib/api/types";
import { formatDateTime } from "@/lib/format";

/** Everything the API records, for the filter. */
export const AUDIT_ACTIONS = [
  "AccessDenied", "AccountLocked", "InvitationResent", "LoginFailed", "LoginSucceeded", "PasswordChanged",
  "PasswordResetRequested", "RefreshTokenReuseDetected", "RoleAssigned", "RoleCreated", "RoleDeleted",
  "RolePermissionsChanged", "RoleRevoked", "RoleUpdated", "SessionRevoked", "UserActivated", "UserDeactivated",
  "UserInvited", "UserProfileUpdated", "UserReactivated", "UserUnlocked",
];

export function actorOf(entry: AuditEntry): string {
  if (entry.actorType === "USER") {
    return entry.actorName ?? entry.actorEmail ?? "Unknown user";
  }
  // Nobody was signed in: the lockout is done by HRIS itself, the failed sign-in by whoever typed this address.
  if (entry.actorType === "SYSTEM" || entry.action === "AccountLocked") {
    return "System";
  }
  return (entry.action === "LoginFailed" && entry.subjectEmail) || "Not signed in";
}

export function subjectOf(entry: AuditEntry): string {
  const { resource, name, reason } = entry.details;
  return (
    entry.subjectName ??
    (typeof resource === "string" ? resource : undefined) ??
    (typeof name === "string" ? name : undefined) ??
    (reason === "unknown_account" ? "Unknown account" : "—")
  );
}

export interface Change {
  name: string;
  before: string;
  after: string;
}

/** What the entry changed, one row per property. */
export function changesOf(entry: AuditEntry, labelOf: (code: string) => string): Change[] {
  const names = [...new Set([...Object.keys(entry.before), ...Object.keys(entry.after)])];
  const changes = names
    .map((name) => ({ name: readable(name), before: text(entry.before[name]), after: text(entry.after[name]) }))
    .filter((change) => change.before !== change.after);
  if (entry.action === "RolePermissionsChanged") {
    const list = (codes: unknown, verb: string) =>
      Array.isArray(codes) && codes.length > 0 ? `${verb} ${codes.map((code) => `"${labelOf(String(code))}"`).join(", ")}` : "—";
    changes.push({
      name: "Permissions",
      before: list(entry.details.removed, "Removed"),
      after: list(entry.details.added, "Added"),
    });
  }
  return changes;
}

/** Details that are not already shown somewhere else. */
export function otherDetails(entry: AuditEntry, labelOf: (code: string) => string, roleNameOf: (id: string) => string | undefined): [string, string][] {
  const shown = new Set(["added", "removed", "resource", "name", "userId", "assignmentId", "sessionId"]);
  return Object.entries(entry.details)
    .filter(([name, value]) => !shown.has(name) && value !== null)
    .map(([name, value]) => {
      switch (name) {
        case "roleId":
          return ["Role", roleNameOf(String(value)) ?? String(value)];
        case "requiredPermission":
          return ["Needed permission", labelOf(String(value))];
        case "missingPermissions":
          return ["Missing permissions", (value as string[]).map(labelOf).join(", ")];
        case "lockedUntil":
          return ["Locked until", formatDateTime(String(value))];
        case "viaReset":
          return ["Changed with", value ? "A reset link" : "The current password"];
        default:
          return [readable(name), readable(text(value))];
      }
    });
}

function text(value: unknown): string {
  return value === null || value === undefined || value === "" ? "—" : typeof value === "string" ? value : JSON.stringify(value);
}

/** "displayName" and "unknown_account" become "Display name" and "Unknown account". */
function readable(name: string): string {
  const words = name.replace(/([a-z])([A-Z])/g, "$1 $2").replaceAll("_", " ").toLowerCase();
  return words.charAt(0).toUpperCase() + words.slice(1);
}
