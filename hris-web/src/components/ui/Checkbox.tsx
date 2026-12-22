import type { ComponentProps } from "react";

/** A filled square when checked, as in the design. The square matches one cell of the permission meter. */
export function Checkbox({ className = "", ...props }: Omit<ComponentProps<"input">, "type">) {
  return (
    <input
      type="checkbox"
      className={`size-5 shrink-0 appearance-none rounded-[5px] border border-field bg-white checked:border-brand checked:bg-brand enabled:cursor-pointer disabled:bg-neutral disabled:checked:border-muted disabled:checked:bg-muted forced-colors:appearance-auto ${className}`}
      {...props}
    />
  );
}
