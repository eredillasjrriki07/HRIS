import { ArrowLeft } from "lucide-react";
import Link from "next/link";
import type { ReactNode } from "react";

export const linkClass = "text-brand underline underline-offset-[3px] hover:text-brand-dark";

interface Props {
  title: string;
  back?: { href: string; label: string };
  badges?: ReactNode;
  actions?: ReactNode;
  children?: ReactNode;
}

export function PageHeader({ title, back, badges, actions, children }: Props) {
  return (
    <div className="mb-6">
      {back && (
        <Link href={back.href} className={`mb-2 inline-flex items-center gap-2.5 text-sm ${linkClass}`}>
          <ArrowLeft aria-hidden size={16} />
          {back.label}
        </Link>
      )}
      <div className="flex min-h-10 flex-wrap items-center justify-between gap-x-6 gap-y-3">
        <div className="flex min-w-0 flex-wrap items-center gap-3">
          <h1 className="text-[30px] leading-9 font-semibold tracking-tight [overflow-wrap:anywhere]">{title}</h1>
          {badges}
        </div>
        {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
      </div>
      {children}
    </div>
  );
}
