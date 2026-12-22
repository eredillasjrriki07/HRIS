import { ChevronDown } from "lucide-react";
import type { ComponentProps } from "react";
import { inputClass } from "./Field";

/** The browser's own select, with the design's border and arrow. */
export function Select({ className = "", ...props }: ComponentProps<"select">) {
  return (
    <span className={`relative inline-block ${className}`}>
      <select {...props} className={`${inputClass} appearance-none pr-9 text-ellipsis`} />
      <ChevronDown aria-hidden size={16} className="pointer-events-none absolute top-3 right-3" />
    </span>
  );
}
