"use client";

import { useParams } from "next/navigation";
import { useState } from "react";
import { RequirePermission } from "@/components/layout/Gate";
import { PageHeader } from "@/components/layout/PageHeader";
import { Loading, LoadError } from "@/components/ui/states";
import { RoleEditor } from "@/features/roles/RoleEditor";
import { useRoleQuery } from "@/lib/api/identityApi";
import { Permission } from "@/lib/permissions";

export default function RolePage() {
  const { id } = useParams<{ id: string }>();
  return (
    <RequirePermission permission={Permission.manageRoles}>
      <EditRole key={id} id={id} />
    </RequirePermission>
  );
}

function EditRole({ id }: { id: string }) {
  const { currentData: role, error, isFetching, refetch } = useRoleQuery(id);
  const [attempt, setAttempt] = useState(0);
  const [opened, setOpened] = useState(false);
  // Only start editing from fresh data. Later updates must not replace what the user has typed.
  if (!opened && role && !isFetching) {
    setOpened(true);
  }
  if (!role || !opened) {
    return (
      <>
        <PageHeader title="Role" back={{ href: "/roles", label: "Roles" }} />
        {error ? <LoadError error={error} onRetry={refetch} /> : <Loading />}
      </>
    );
  }
  return (
    <RoleEditor
      key={attempt}
      role={role}
      onReload={async () => {
        await refetch();
        setAttempt(attempt + 1);
      }}
    />
  );
}
