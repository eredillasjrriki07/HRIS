"use client";

import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/Button";
import { SideCard } from "@/components/ui/Card";
import { Facts } from "@/components/ui/Facts";
import { TextField } from "@/components/ui/Field";
import { useRenameUserMutation } from "@/lib/api/identityApi";
import type { UserDetail } from "@/lib/api/types";
import { formatDateTime } from "@/lib/format";
import { Permission } from "@/lib/permissions";
import { useAction } from "@/lib/useAction";
import { usePermissions } from "@/lib/usePermissions";

export function ProfileCard({ user }: { user: UserDetail }) {
  const { can } = usePermissions();
  const [displayName, setDisplayName] = useState(user.displayName);
  const [rename, { isLoading }] = useRenameUserMutation();
  const run = useAction();
  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    run(rename({ id: user.id, version: user.version, displayName }), "Name saved.");
  };
  return (
    <SideCard title="Profile">
      {can(Permission.editUsers) && (
        <form onSubmit={onSubmit} className="mb-4 flex flex-col items-stretch gap-4">
          <TextField
            label="Display name"
            required
            maxLength={150}
            value={displayName}
            onChange={(event) => setDisplayName(event.target.value)}
          />
          <Button
            type="submit"
            variant="secondary"
            busy={isLoading}
            disabled={displayName.trim() === user.displayName}
            className="self-start"
          >
            Save name
          </Button>
        </form>
      )}
      <Facts
        items={[
          ["Email", "Can't be changed"],
          ["Last sign-in", user.lastLoginAt ? formatDateTime(user.lastLoginAt) : "Never"],
          ["Created", formatDateTime(user.createdAt)],
        ]}
      />
    </SideCard>
  );
}
