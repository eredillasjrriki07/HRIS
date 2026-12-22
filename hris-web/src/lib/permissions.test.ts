import { describe, expect, it } from "vitest";
import type { CatalogEntry, Role } from "./api/types";
import { choiceFor, IDENTITY_PERMISSIONS, knownPermissions, Permission, whyNotGive } from "./permissions";

const known = IDENTITY_PERMISSIONS;
const all = new Set(known.map((p) => p.code));
const find = (code: string) => known.find((p) => p.code === code)!;
const none = new Set<string>();

describe("choiceFor", () => {
  it("asks for the permissions another one needs, all of them", () => {
    expect(choiceFor(find(Permission.unlockUsers), known, none, none, all)).toEqual({
      checked: false, disabled: true, reason: 'Grant "List and view users" first.',
    });
    expect(choiceFor(find(Permission.assignRoles), known, none, none, all).reason).toBe(
      'Grant "List and view users" and "View roles" first.',
    );
    expect(choiceFor(find(Permission.unlockUsers), known, new Set([Permission.viewUsers]), none, all).disabled).toBe(false);
  });

  it("keeps a permission that others in the role need", () => {
    const selected = new Set<string>([Permission.viewUsers, Permission.unlockUsers]);
    expect(choiceFor(find(Permission.viewUsers), known, selected, none, all)).toMatchObject({ checked: true, disabled: true });
    expect(choiceFor(find(Permission.unlockUsers), known, selected, none, all)).toEqual({ checked: true, disabled: false });
  });

  it("offers only permissions the editor has, or the role had already", () => {
    const audit = find(Permission.viewAudit);
    expect(choiceFor(audit, known, none, none, none).reason).toBe("You don't have this permission yourself.");
    expect(choiceFor(audit, known, none, new Set([audit.code]), none).disabled).toBe(false);
  });
});

describe("whyNotGive", () => {
  const role = { permissions: [Permission.viewUsers, Permission.manageRoles, Permission.viewAudit] } as Partial<Role> as Role;

  it("names what the giver is missing", () => {
    expect(whyNotGive(role, known, new Set([Permission.viewUsers]))).toBe(
      "You can't give this role. You don't have: create, edit and delete roles; query the audit log.",
    );
    expect(whyNotGive(role, known, all)).toBeNull();
  });
});

describe("knownPermissions", () => {
  const entry = (code: string, obsolete = false): CatalogEntry => ({
    code, description: `Does ${code}.`, module: code.split(".")[0], requires: [], obsolete,
  });

  it("follows the design's order, puts other modules last and leaves out obsolete ones", () => {
    const result = knownPermissions([
      entry("payroll.runs.view"), entry(Permission.viewAudit), entry(Permission.viewUsers), entry("identity.old.thing", true),
    ]);
    expect(result.map((p) => p.label)).toEqual(["List and view users", "Query the audit log", "Does payroll.runs.view"]);
  });
});
