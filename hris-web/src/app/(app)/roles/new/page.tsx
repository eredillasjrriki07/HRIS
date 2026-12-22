"use client";

import { RequirePermission } from "@/components/layout/Gate";
import { RoleEditor } from "@/features/roles/RoleEditor";
import { Permission } from "@/lib/permissions";

export default function NewRolePage() {
  return (
    <RequirePermission permission={Permission.manageRoles}>
      <RoleEditor />
    </RequirePermission>
  );
}
