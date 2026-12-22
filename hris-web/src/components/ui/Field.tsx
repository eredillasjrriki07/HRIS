"use client";

import { Eye, EyeOff, type LucideIcon } from "lucide-react";
import { useId, useState, type ComponentProps, type ReactNode } from "react";

export const inputClass =
  "h-10 w-full rounded-lg border border-field bg-white px-3 text-[15px] text-ink placeholder:text-muted aria-invalid:border-danger disabled:bg-neutral";

interface FieldProps {
  label: string;
  error?: string;
  hint?: ReactNode;
}

interface Attributes {
  id: string;
  "aria-invalid": boolean | undefined;
  "aria-describedby": string | undefined;
}

/** A label, a control, and the hint or error that belongs to it. */
export function Field({ label, error, hint, children }: FieldProps & { children: (attributes: Attributes) => ReactNode }) {
  const id = useId();
  const described = error || hint ? `${id}-help` : undefined;
  return (
    <div>
      <label htmlFor={id} className="mb-1 block text-sm font-semibold">
        {label}
      </label>
      {children({ id, "aria-invalid": error ? true : undefined, "aria-describedby": described })}
      {described && (
        <div id={described} className={`mt-1 text-[13px] leading-[18px] ${error ? "text-danger" : "text-muted"}`}>
          {error ?? hint}
        </div>
      )}
    </div>
  );
}

type TextFieldProps = FieldProps & Omit<ComponentProps<"input">, "id"> & { icon?: LucideIcon };

export function TextField({ label, error, hint, icon: Icon, className = "", ...input }: TextFieldProps) {
  return (
    <Field label={label} error={error} hint={hint}>
      {(attributes) => (
        <div className="relative">
          {Icon && <Icon aria-hidden size={18} className="absolute top-[11px] left-3 text-muted" />}
          <input {...attributes} {...input} className={`${inputClass} ${Icon ? "pl-10" : ""} ${className}`} />
        </div>
      )}
    </Field>
  );
}

export function PasswordField({ label, error, hint, icon: Icon, ...input }: TextFieldProps) {
  const [visible, setVisible] = useState(false);
  const Toggle = visible ? EyeOff : Eye;
  return (
    <Field label={label} error={error} hint={hint}>
      {(attributes) => (
        <div className="relative">
          {Icon && <Icon aria-hidden size={18} className="absolute top-[11px] left-3 text-muted" />}
          <input
            {...attributes}
            {...input}
            type={visible ? "text" : "password"}
            className={`${inputClass} pr-11 ${Icon ? "pl-10" : ""}`}
          />
          <button
            type="button"
            onClick={() => setVisible(!visible)}
            aria-label={visible ? "Hide password" : "Show password"}
            className="absolute top-0 right-0 flex h-10 w-10 items-center justify-center rounded-lg text-brand"
          >
            <Toggle aria-hidden size={18} />
          </button>
        </div>
      )}
    </Field>
  );
}

const MIN_LENGTH = 12;

/** For choosing a password: shows how many of the required characters are there. */
export function NewPasswordField({ value, ...props }: Omit<TextFieldProps, "label" | "hint"> & { value: string }) {
  const length = [...value].length;
  return (
    <PasswordField
      {...props}
      label="New password"
      value={value}
      autoComplete="new-password"
      required
      hint={
        <>
          <LengthMeter length={length} />
          Use 12 to 128 characters. Common passwords and your own email address aren&apos;t accepted.
        </>
      }
    />
  );
}

function LengthMeter({ length }: { length: number }) {
  return (
    <span className="mt-1 mb-1.5 flex items-center gap-2.5">
      <span aria-hidden className="flex grow gap-[3px]">
        {Array.from({ length: MIN_LENGTH }, (_, i) => (
          <span
            key={i}
            className={`h-2 grow rounded-[3px] border ${i < length ? "border-brand bg-brand" : "border-field"}`}
          />
        ))}
      </span>
      <span className="text-sm">
        {Math.min(length, MIN_LENGTH)} of {MIN_LENGTH}
      </span>
    </span>
  );
}
