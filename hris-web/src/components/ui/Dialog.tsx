"use client";

import { useEffect, useId, useRef, type ReactNode } from "react";
import { Button } from "./Button";

/** Shown for as long as it is rendered. The browser traps the focus and closes it with Escape. */
export function Dialog({ title, width, onClose, children }: { title: string; width: number; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    return () => dialog?.close();
  }, []);
  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      style={{ width }}
      className="m-auto max-w-[calc(100vw-2rem)] rounded-2xl bg-white p-6 text-ink shadow-2xl"
    >
      <h2 id={titleId} className="mb-3 text-lg leading-7 font-semibold">
        {title}
      </h2>
      {children}
    </dialog>
  );
}

interface ConfirmProps {
  title: string;
  confirm: string;
  busy: boolean;
  onConfirm: () => void;
  onClose: () => void;
  children: ReactNode;
}

export function ConfirmDialog({ title, confirm, busy, onConfirm, onClose, children }: ConfirmProps) {
  return (
    <Dialog title={title} width={480} onClose={onClose}>
      <p>{children}</p>
      <div className="mt-6 flex justify-end gap-2">
        <Button variant="secondary" onClick={onClose}>
          Cancel
        </Button>
        <Button variant="danger" busy={busy} onClick={onConfirm}>
          {confirm}
        </Button>
      </div>
    </Dialog>
  );
}
