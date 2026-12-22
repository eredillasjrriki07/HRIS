import type { PermissionInfo } from "@/lib/permissions";

interface Props {
  known: PermissionInfo[];
  granted: Iterable<string>;
  /** Text after the number, e.g. "permissions". */
  noun?: string;
}

/** One square per permission, always in the same order, so that roles can be compared at a glance. */
export function PermissionMeter({ known, granted, noun }: Props) {
  const has = new Set(granted);
  const total = known.filter((p) => has.has(p.code)).length;
  return (
    <span className="inline-flex flex-wrap items-center gap-x-2.5 gap-y-1">
      <span aria-hidden className="inline-flex flex-wrap gap-1">
        {known.map((p) => (
          <span
            key={p.code}
            title={p.label}
            className={`size-3.5 rounded-[3px] border ${has.has(p.code) ? "border-brand bg-brand" : "border-field"}`}
          />
        ))}
      </span>
      <span className="text-sm whitespace-nowrap">
        {total} of {known.length}
        {noun && ` ${noun}`}
      </span>
    </span>
  );
}
