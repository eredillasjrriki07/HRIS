import type { ComponentProps } from "react";

type Variant = "primary" | "secondary" | "danger" | "text" | "textDanger";

const BASE =
  "inline-flex items-center justify-center gap-2.5 rounded-lg text-sm font-semibold whitespace-nowrap transition-colors";
const VARIANTS: Record<Variant, string> = {
  primary: "bg-brand text-white hover:bg-brand-dark",
  secondary: "border border-field bg-white text-ink hover:bg-tint",
  danger: "bg-danger text-white hover:bg-danger-dark",
  text: "text-brand hover:bg-tint",
  textDanger: "text-danger hover:bg-danger-soft",
};
const SIZES = { normal: "h-10 px-4", tight: "h-10 px-3", small: "h-8 px-3" };
const DISABLED = "disabled:border-transparent disabled:bg-neutral disabled:text-muted";

/** The look of a button, for links that should look like one. */
export function buttonClass(variant: Variant = "primary", extra = "", size: keyof typeof SIZES = "normal") {
  return `${BASE} ${SIZES[size]} ${VARIANTS[variant]} ${extra}`;
}

interface Props extends ComponentProps<"button"> {
  variant?: Variant;
  /** "tight" is for text buttons in table rows. */
  size?: keyof typeof SIZES;
  /** The action is running: the button cannot be pressed twice. */
  busy?: boolean;
}

export function Button({
  variant = "primary",
  size = "normal",
  busy = false,
  disabled,
  className = "",
  type = "button",
  ...rest
}: Props) {
  return (
    <button
      type={type}
      disabled={disabled || busy}
      aria-busy={busy || undefined}
      className={buttonClass(variant, `${DISABLED} ${className}`, size)}
      {...rest}
    />
  );
}
