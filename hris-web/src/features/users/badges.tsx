import { Ban, CircleCheck, Lock, Mail } from "lucide-react";
import type { ReactNode } from "react";
import { Badge } from "@/components/ui/Badge";
import type { UserStatus } from "@/lib/api/types";

export function StatusBadge({ status }: { status: UserStatus }) {
  switch (status) {
    case "ACTIVE":
      return <Badge tone="success" icon={CircleCheck}>Active</Badge>;
    case "INVITED":
      return <Badge tone="outline" icon={Mail}>Invited</Badge>;
    case "DEACTIVATED":
      return <Badge tone="neutral" icon={Ban}>Deactivated</Badge>;
  }
}

export function LockedBadge({ children }: { children: ReactNode }) {
  return <Badge tone="warning" icon={Lock}>{children}</Badge>;
}
