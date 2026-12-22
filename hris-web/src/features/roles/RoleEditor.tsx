"use client";

import { Info, TriangleAlert } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { PageHeader } from "@/components/layout/PageHeader";
import { Code } from "@/components/ui/Badge";
import { Banner } from "@/components/ui/Banner";
import { Button, buttonClass } from "@/components/ui/Button";
import { Card, CardHeader, SideCard } from "@/components/ui/Card";
import { Checkbox } from "@/components/ui/Checkbox";
import { ConfirmDialog } from "@/components/ui/Dialog";
import { Field, inputClass, TextField } from "@/components/ui/Field";
import { PermissionMeter } from "@/components/ui/PermissionMeter";
import { problemOf } from "@/lib/api/client";
import {
  api,
  everythingAboutRoles,
  useCreateRoleMutation,
  useDeleteRoleMutation,
  useReplaceRolePermissionsMutation,
  useUpdateRoleDetailsMutation,
} from "@/lib/api/identityApi";
import type { Role } from "@/lib/api/types";
import { messageFor } from "@/lib/errors";
import { count } from "@/lib/format";
import { choiceFor, type PermissionInfo } from "@/lib/permissions";
import { useAction } from "@/lib/useAction";
import { useKnownPermissions, usePermissions } from "@/lib/usePermissions";
import { useAppDispatch } from "@/store";
import { showNotice } from "@/store/noticeSlice";

/** Creates a role, or edits one. It keeps working from the role it was opened with; onReload starts over. */
export function RoleEditor({ role: latest, onReload }: { role?: Role; onReload?: () => void }) {
  const router = useRouter();
  const dispatch = useAppDispatch();
  const known = useKnownPermissions();
  const [role, setRole] = useState(latest);
  const [name, setName] = useState(role?.name ?? "");
  const [description, setDescription] = useState(role?.description ?? "");
  const [selected, setSelected] = useState<ReadonlySet<string>>(() => new Set(role?.permissions));
  const [error, setError] = useState<unknown>();
  const [busy, setBusy] = useState(false);
  const [create] = useCreateRoleMutation();
  const [updateDetails] = useUpdateRoleDetailsMutation();
  const [replacePermissions] = useReplaceRolePermissionsMutation();

  const details = { name: name.trim(), description: description.trim() || null };

  /** Two requests, because the API treats details and permissions as separate changes. */
  const saveChanges = async (original: Role): Promise<{ error?: unknown }> => {
    let current = original;
    if (details.name !== current.name || details.description !== current.description) {
      const result = await updateDetails({ id: current.id, version: current.version, ...details });
      if (result.error) {
        return result;
      }
      current = result.data;
      setRole(current); // if the second request fails, saving again continues from here
    }
    if (selected.size !== current.permissions.length || current.permissions.some((code) => !selected.has(code))) {
      const result = await replacePermissions({ id: current.id, version: current.version, permissions: [...selected] });
      if (result.error) {
        return result;
      }
    }
    return {};
  };

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    const result = role ? await saveChanges(role) : await create({ ...details, permissions: [...selected] });
    setBusy(false);
    setError(result.error);
    dispatch(api.util.invalidateTags(everythingAboutRoles));
    if (!result.error) {
      dispatch(showNotice("success", role ? "Role saved." : `Role ${details.name} created.`));
      router.push("/roles");
    }
  };

  const code = problemOf(error)?.code;
  const nameTaken = code === "identity.role_name_taken";
  const conflict = code === "identity.concurrency_conflict";
  return (
    <form onSubmit={onSubmit}>
      <PageHeader
        title={role ? `Edit ${role.name}` : "Create role"}
        back={{ href: "/roles", label: "Roles" }}
        actions={
          <>
            <Link href="/roles" className={buttonClass("secondary")}>
              Cancel
            </Link>
            <Button type="submit" busy={busy} disabled={conflict || role?.system}>
              {role ? "Save role" : "Create role"}
            </Button>
          </>
        }
      />
      {error !== undefined && !nameTaken && (
        <div className="mb-6">
          {conflict ? (
            <Banner
              kind="error"
              icon={TriangleAlert}
              title="This role changed while you were editing."
              action={
                <Button variant="secondary" size="small" onClick={onReload}>
                  Load latest version
                </Button>
              }
            >
              Your changes aren&apos;t saved. Load the latest version, then make them again.
            </Banner>
          ) : (
            <Banner kind="error">{messageFor(error)}</Banner>
          )}
        </div>
      )}
      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_320px]">
        <PermissionPicker known={known} original={role?.permissions ?? []} selected={selected} onChange={setSelected} />
        <div className="grid gap-6">
          <SideCard title="Details">
            <div className="grid gap-4">
              <TextField
                label="Name"
                required
                maxLength={100}
                value={name}
                onChange={(event) => setName(event.target.value)}
                error={nameTaken ? messageFor(error) : undefined}
              />
              <Field label="Description">
                {(attributes) => (
                  <textarea
                    {...attributes}
                    rows={3}
                    maxLength={500}
                    value={description}
                    onChange={(event) => setDescription(event.target.value)}
                    className={`${inputClass} block h-auto min-h-[88px] py-2`}
                  />
                )}
              </Field>
            </div>
          </SideCard>
          {latest && <Holders role={latest} />}
          {latest && <DeleteRole role={latest} />}
        </div>
      </div>
    </form>
  );
}

interface PickerProps {
  known: PermissionInfo[];
  original: string[];
  selected: ReadonlySet<string>;
  onChange: (selected: ReadonlySet<string>) => void;
}

function PermissionPicker({ known, original, selected, onChange }: PickerProps) {
  const { mine } = usePermissions();
  const baseId = useId();
  const originalSet = new Set(original);
  const modules = [...new Set(known.map((permission) => permission.module))];
  const toggle = (code: string, on: boolean) => {
    const next = new Set(selected);
    if (on) {
      next.add(code);
    } else {
      next.delete(code);
    }
    onChange(next);
  };
  return (
    <div className="grid gap-6">
      {modules.map((module) => {
        const permissions = known.filter((permission) => permission.module === module);
        return (
          <Card key={module}>
            <CardHeader
              title={`${module.charAt(0).toUpperCase()}${module.slice(1)} permissions`}
              note="You can grant only permissions you hold yourself."
            >
              <PermissionMeter known={permissions} granted={selected} />
            </CardHeader>
            <ul className="divide-y divide-line border-t border-line">
              {permissions.map((permission) => {
                const { checked, disabled, reason } = choiceFor(permission, known, selected, originalSet, mine);
                const id = `${baseId}-${permission.code}`;
                return (
                  <li key={permission.code} className="flex items-start gap-3 px-6 py-2.5">
                    <Checkbox
                      id={id}
                      className="mt-0.5"
                      checked={checked}
                      disabled={disabled}
                      aria-describedby={reason ? `${id}-reason` : undefined}
                      onChange={(event) => toggle(permission.code, event.target.checked)}
                    />
                    <div className="flex min-w-0 grow flex-wrap items-start justify-between gap-x-4 gap-y-1">
                      <div>
                        <label htmlFor={id} className={disabled && !checked ? "text-muted" : ""}>
                          {permission.label}
                        </label>
                        {reason && (
                          <p id={`${id}-reason`} className="flex gap-2 text-[13px] leading-[22px] text-muted">
                            <Info aria-hidden size={14} className="mt-1 shrink-0" />
                            {reason}
                          </p>
                        )}
                      </div>
                      <Code>{permission.code}</Code>
                    </div>
                  </li>
                );
              })}
            </ul>
          </Card>
        );
      })}
    </div>
  );
}

function Holders({ role }: { role: Role }) {
  return (
    <SideCard title="Who this affects">
      <p>
        {role.userCount === 0
          ? "Nobody holds this role yet."
          : `${count(role.userCount, "user")} ${role.userCount === 1 ? "holds" : "hold"} this role. What you save applies to them right away, even if they're signed in.`}
      </p>
    </SideCard>
  );
}

function DeleteRole({ role }: { role: Role }) {
  const router = useRouter();
  const [remove, { isLoading }] = useDeleteRoleMutation();
  const [confirming, setConfirming] = useState(false);
  const run = useAction();
  const held = role.userCount > 0;
  return (
    <SideCard title="Delete role">
      <p className="mb-4">
        {held
          ? `${count(role.userCount, "user")} ${role.userCount === 1 ? "holds" : "hold"} this role. Remove it from them before you delete it.`
          : "This can't be undone."}
      </p>
      <Button variant="secondary" disabled={held || role.system} onClick={() => setConfirming(true)}>
        Delete role
      </Button>
      {confirming && (
        <ConfirmDialog
          title={`Delete ${role.name}?`}
          confirm="Delete role"
          busy={isLoading}
          onClose={() => setConfirming(false)}
          onConfirm={async () => {
            if (await run(remove(role.id), `Role ${role.name} deleted.`)) {
              router.push("/roles");
            } else {
              setConfirming(false);
            }
          }}
        >
          This can&apos;t be undone. The audit log keeps its history.
        </ConfirmDialog>
      )}
    </SideCard>
  );
}
