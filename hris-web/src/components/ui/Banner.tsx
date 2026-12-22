import { CircleAlert, CircleCheck, Clock, type LucideIcon } from "lucide-react";
import type { ReactNode } from "react";

type Kind = "error" | "warning" | "success";

const KINDS: Record<Kind, { box: string; icon: string; Icon: LucideIcon }> = {
  error: { box: "bg-danger-soft", icon: "text-danger", Icon: CircleAlert },
  warning: { box: "bg-warning-soft", icon: "text-warning-ink", Icon: Clock },
  success: { box: "bg-success-soft", icon: "text-success-ink", Icon: CircleCheck },
};

interface Props {
  kind: Kind;
  icon?: LucideIcon;
  title?: string;
  action?: ReactNode;
  children: ReactNode;
}

export function Banner({ kind, icon, title, action, children }: Props) {
  const { box, icon: color, Icon: DefaultIcon } = KINDS[kind];
  const Icon = icon ?? DefaultIcon;
  return (
    <div role={kind === "error" ? "alert" : "status"} className={`flex items-start gap-3 rounded-lg px-4 py-3.5 ${box}`}>
      <Icon aria-hidden size={18} className={`mt-[3px] shrink-0 ${color}`} />
      <div className="grow">
        {title && <p className="font-semibold">{title}</p>}
        <div>{children}</div>
      </div>
      {action}
    </div>
  );
}
