import type { CatalogEntry, Role } from "./api/types";

export const Permission = {
  viewUsers: "identity.users.view",
  inviteUsers: "identity.users.invite",
  editUsers: "identity.users.edit",
  deactivateUsers: "identity.users.deactivate",
  unlockUsers: "identity.users.unlock",
  assignRoles: "identity.role-assignments.manage",
  viewRoles: "identity.roles.view",
  manageRoles: "identity.roles.manage",
  viewPermissions: "identity.permissions.view",
  revokeSessions: "identity.sessions.revoke",
  viewAudit: "identity.audit.view",
} as const;

/** A permission as the screens show it. */
export interface PermissionInfo {
  code: string;
  label: string;
  module: string;
  requires: string[];
}

const info = (code: string, label: string, ...requires: string[]): PermissionInfo => ({
  code,
  label,
  module: "identity",
  requires,
});

/** Identity's permissions in the order of the design. The API sorts them by code, and only some users may list them. */
export const IDENTITY_PERMISSIONS: PermissionInfo[] = [
  info(Permission.viewUsers, "List and view users"),
  info(Permission.inviteUsers, "Invite users and resend invitations", Permission.viewUsers),
  info(Permission.editUsers, "Edit a user's display name", Permission.viewUsers),
  info(Permission.deactivateUsers, "Deactivate and reactivate users", Permission.viewUsers),
  info(Permission.unlockUsers, "Unlock locked accounts", Permission.viewUsers),
  info(Permission.assignRoles, "Add and remove role assignments", Permission.viewUsers, Permission.viewRoles),
  info(Permission.viewRoles, "View roles"),
  info(Permission.manageRoles, "Create, edit and delete roles", Permission.viewRoles),
  info(Permission.viewPermissions, "View the permission catalog"),
  info(Permission.revokeSessions, "Revoke another user's sessions", Permission.viewUsers),
  info(Permission.viewAudit, "Query the audit log"),
];

/** The permissions that exist now, from the API's catalog if we have it. Other modules' come after Identity's. */
export function knownPermissions(catalog: CatalogEntry[] | undefined): PermissionInfo[] {
  if (!catalog) {
    return IDENTITY_PERMISSIONS;
  }
  const position = new Map(IDENTITY_PERMISSIONS.map((p, index) => [p.code, index]));
  const place = (code: string) => position.get(code) ?? Number.MAX_SAFE_INTEGER;
  return catalog
    .filter((entry) => !entry.obsolete)
    .map((entry) => ({
      code: entry.code,
      label: IDENTITY_PERMISSIONS[place(entry.code)]?.label ?? entry.description.replace(/\.$/, ""),
      module: entry.module,
      requires: entry.requires,
    }))
    .sort((a, b) => place(a.code) - place(b.code) || a.code.localeCompare(b.code));
}

export interface Choice {
  checked: boolean;
  disabled: boolean;
  /** Why it is disabled. */
  reason?: string;
}

/**
 * Whether a permission can be switched on or off in the role editor.
 *
 * @param selected what the role would have now
 * @param original what the role had when it was opened; those may be kept even by someone who does not have them
 * @param mine the permissions of the person editing
 */
export function choiceFor(
  permission: PermissionInfo,
  known: PermissionInfo[],
  selected: ReadonlySet<string>,
  original: ReadonlySet<string>,
  mine: ReadonlySet<string>,
): Choice {
  if (selected.has(permission.code)) {
    const needed = known.some((other) => selected.has(other.code) && other.requires.includes(permission.code));
    return needed
      ? { checked: true, disabled: true, reason: "Other permissions in this role need this one." }
      : { checked: true, disabled: false };
  }
  if (!mine.has(permission.code) && !original.has(permission.code)) {
    return { checked: false, disabled: true, reason: "You don't have this permission yourself." };
  }
  const missing = known.filter((other) => permission.requires.includes(other.code) && !selected.has(other.code));
  return missing.length > 0
    ? { checked: false, disabled: true, reason: `Grant ${missing.map((m) => `"${m.label}"`).join(" and ")} first.` }
    : { checked: false, disabled: false };
}

/** Why someone with these permissions cannot give this role, or null if they can. */
export function whyNotGive(role: Role, known: PermissionInfo[], mine: ReadonlySet<string>): string | null {
  const missing = known.filter((p) => role.permissions.includes(p.code) && !mine.has(p.code));
  if (missing.length === 0) {
    return null;
  }
  const labels = missing.map((p) => p.label.charAt(0).toLowerCase() + p.label.slice(1));
  return `You can't give this role. You don't have: ${labels.join("; ")}.`;
}
