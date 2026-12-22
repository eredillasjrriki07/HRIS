"use client";

import { useMemo } from "react";
import { useMeQuery, usePermissionsQuery } from "./api/identityApi";
import { knownPermissions, Permission } from "./permissions";

/** What the signed-in user may do. Only for showing and hiding things: the API decides. */
export function usePermissions() {
  const { data: me } = useMeQuery();
  const mine = useMemo(() => new Set(me?.permissions), [me]);
  return { mine, can: (code: string) => mine.has(code), loaded: me !== undefined };
}

/** Every permission there is, in display order. */
export function useKnownPermissions() {
  const { can } = usePermissions();
  const { data } = usePermissionsQuery(undefined, {
    skip: !can(Permission.viewPermissions),
    refetchOnMountOrArgChange: false,
  });
  return useMemo(() => knownPermissions(data), [data]);
}
