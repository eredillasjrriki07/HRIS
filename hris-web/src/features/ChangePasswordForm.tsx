"use client";

import { useState, type FormEvent } from "react";
import { Banner } from "@/components/ui/Banner";
import { Button } from "@/components/ui/Button";
import { NewPasswordField, PasswordField } from "@/components/ui/Field";
import { problemOf } from "@/lib/api/client";
import { useChangePasswordMutation } from "@/lib/api/identityApi";
import { messageFor } from "@/lib/errors";

export function ChangePasswordForm({ onDone, fullWidth }: { onDone: () => void; fullWidth?: boolean }) {
  const [change, { isLoading, error }] = useChangePasswordMutation();
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const result = await change({ currentPassword, newPassword });
    if (!result.error) {
      setCurrentPassword("");
      setNewPassword("");
      onDone();
    }
  };

  const code = problemOf(error)?.code ?? "";
  const aboutCurrent = code === "identity.current_password_incorrect";
  const aboutNew = code.startsWith("identity.password_");
  return (
    <form onSubmit={onSubmit} className="flex flex-col gap-4">
      {error && !aboutCurrent && !aboutNew && <Banner kind="error">{messageFor(error)}</Banner>}
      <PasswordField
        label="Current password"
        autoComplete="current-password"
        required
        value={currentPassword}
        onChange={(event) => setCurrentPassword(event.target.value)}
        error={aboutCurrent ? messageFor(error) : undefined}
      />
      <NewPasswordField
        value={newPassword}
        onChange={(event) => setNewPassword(event.target.value)}
        error={aboutNew ? messageFor(error) : undefined}
      />
      <Button type="submit" busy={isLoading} className={fullWidth ? "" : "self-start"}>
        Change password
      </Button>
    </form>
  );
}
