import type { ReactNode } from "react";

export function Card({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <section className={`overflow-hidden rounded-2xl border border-line bg-white ${className}`}>{children}</section>;
}

/** A small card with a heading and padding, as used in the right-hand column. */
export function SideCard({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Card className="p-6 pt-4">
      <h2 className="mb-2 text-lg leading-7 font-semibold">{title}</h2>
      {children}
    </Card>
  );
}

export function CardHeader({ title, note, children }: { title: string; note?: string; children?: ReactNode }) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-3 px-6 py-4">
      <div>
        <h2 className="text-lg leading-6 font-semibold">{title}</h2>
        {note && <p className="text-[13px] leading-5 text-muted">{note}</p>}
      </div>
      {children}
    </div>
  );
}
