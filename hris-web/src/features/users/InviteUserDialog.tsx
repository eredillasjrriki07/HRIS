"use client";

import { Lock } from "lucide-react";
import { useId, useState, type FormEvent } from "react";
import { Banner } from "@/components/ui/Banner";
import { Button } from "@/components/ui/Button";
import { Checkbox } from "@/components/ui/Checkbox";
import { Dialog } from "@/components/ui/Dialog";
import { TextField } from "@/components/ui/Field";
import { PermissionMeter } from "@/components/ui/PermissionMeter";
import { problemOf } from "@/lib/api/client";
import { useInviteUserMutation, useRolesQuery } from "@/lib/api/identityApi";
import { messageFor } from "@/lib/errors";
import { Permission, whyNotGive } from "@/lib/permissions";
import { useKnownPermissions, usePermissions } from "@/lib/usePermissions";
import { useAppDispatch } from "@/store";
import { showNotice } from "@/store/noticeSlice";

export function InviteUserDialog({ onClose }: { onClose: () => void }) {
  const [email, setEmail] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [roleIds, setRoleIds] = useState<string[]>([]);
  const [invite, { isLoading, error }] = useInviteUserMutation();
  const dispatch = useAppDispatch();

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const result = await invite({ email, displayName, roleIds });
    if (!result.error) {
      dispatch(showNotice("success", `Invitation sent to ${email}.`));
      onClose();
    }
  };

  const aboutEmail = ["identity.email_taken", "identity.invalid_email"].includes(problemOf(error)?.code ?? "");
  return (
    <Dialog title="Invite user" width={540} onClose={onClose}>
      <form onSubmit={onSubmit} className="flex flex-col gap-4">
        {error && !aboutEmail && <Banner kind="error">{messageFor(error)}</Banner>}
        <TextField
          label="Email"
          type="email"
          autoComplete="off"
          required
          maxLength={254}
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          error={aboutEmail ? messageFor(error) : undefined}
          hint="This is how they sign in. It can't be changed later."
        />
        <TextField
          label="Display name"
          autoComplete="off"
          required
          maxLength={150}
          value={displayName}
          onChange={(event) => setDisplayName(event.target.value)}
        />
        <RolePicker selected={roleIds} onChange={setRoleIds} />
        <p className="text-[13px] text-muted">We&apos;ll email a link that works once and expires in 72 hours.</p>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" busy={isLoading}>
            Invite user
          </Button>
        </div>
      </form>
    </Dialog>
  );
}

function RolePicker({ selected, onChange }: { selected: string[]; onChange: (roleIds: string[]) => void }) {
  const { mine, can } = usePermissions();
  const known = useKnownPermissions();
  const { data: roles } = useRolesQuery(undefined, { skip: !can(Permission.viewRoles) });
  const baseId = useId();
  if (!roles) {
    return null;
  }
  // Smallest first: the least powerful role is the safest choice.
  const sorted = [...roles].sort((a, b) => a.permissions.length - b.permissions.length || a.name.localeCompare(b.name));
  return (
    <fieldset>
      <legend className="mb-1 text-sm font-semibold">Roles</legend>
      <div className="divide-y divide-line rounded-lg border border-line">
        {sorted.map((role) => {
          const reason = whyNotGive(role, known, mine);
          const reasonId = `${baseId}-${role.id}`;
          return (
            <div key={role.id} className="px-4 py-2.5">
              <label className="flex flex-wrap items-center gap-x-3 gap-y-1">
                <Checkbox
                  checked={selected.includes(role.id)}
                  disabled={reason !== null}
                  aria-describedby={reason ? reasonId : undefined}
                  onChange={(event) =>
                    onChange(event.target.checked ? [...selected, role.id] : selected.filter((id) => id !== role.id))
                  }
                />
                <span className={`grow ${reason ? "text-muted" : ""}`}>{role.name}</span>
                <PermissionMeter known={known} granted={role.permissions} />
              </label>
              {reason && (
                <p id={reasonId} className="mt-1 ml-8 flex gap-2 text-[13px] leading-[18px] text-muted">
                  <Lock aria-hidden size={14} className="mt-0.5 shrink-0" />
                  {reason}
                </p>
              )}
            </div>
          );
        })}
      </div>
    </fieldset>
  );
}
