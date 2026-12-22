import type { ReactNode } from "react";

export function AuthHeading({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="mb-6">
      <h1 className="mb-1.5 text-[30px] leading-9 font-semibold tracking-tight">{title}</h1>
      <div className="text-muted">{children}</div>
    </div>
  );
}
