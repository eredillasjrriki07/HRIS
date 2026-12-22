import type { LucideIcon } from "lucide-react";
import type { ReactNode } from "react";

const TONES = {
  success: "bg-success-soft text-success-ink",
  warning: "bg-warning-soft text-warning-ink",
  danger: "bg-danger-soft text-danger",
  neutral: "bg-neutral text-muted",
  outline: "border border-field text-ink",
};

export function Badge({ tone, icon: Icon, children }: { tone: keyof typeof TONES; icon: LucideIcon; children: ReactNode }) {
  return (
    <span
      className={`inline-flex h-6 items-center gap-1.5 rounded px-1.5 text-[13px] font-semibold whitespace-nowrap ${TONES[tone]}`}
    >
      <Icon aria-hidden size={14} />
      {children}
    </span>
  );
}

/** A technical value such as a permission code or a trace ID. */
export function Code({ children }: { children: ReactNode }) {
  return (
    <code className="inline-block rounded bg-neutral px-1.5 font-mono text-[13px] leading-[22px] break-all">{children}</code>
  );
}
