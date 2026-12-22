"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Banner } from "@/components/ui/Banner";
import { Button } from "@/components/ui/Button";
import { NewPasswordField } from "@/components/ui/Field";
import { problemOf } from "@/lib/api/client";
import { messageFor } from "@/lib/errors";
import { useAppDispatch } from "@/store";
import { showNotice } from "@/store/noticeSlice";
import { AuthHeading } from "./AuthHeading";
import { LinkNoLongerWorks } from "./LinkNoLongerWorks";
import { useLinkToken } from "./useLinkToken";

interface Props {
  title: string;
  intro: string;
  submit: string;
  done: string;
  save: (token: string, password: string) => Promise<{ error?: unknown }>;
}

/** The page behind both e-mailed links: accepting an invitation and resetting a password. */
export function ChoosePassword({ title, intro, submit, done, save }: Props) {
  const token = useLinkToken();
  const router = useRouter();
  const dispatch = useAppDispatch();
  const [password, setPassword] = useState("");
  const [error, setError] = useState<unknown>();
  const [busy, setBusy] = useState(false);

  if (token === undefined) {
    return null;
  }
  // An invited user who was deactivated or already activated has a dead link as well.
  if (token === null || ["auth.invalid_token", "identity.not_invited"].includes(problemOf(error)?.code ?? "")) {
    return <LinkNoLongerWorks />;
  }

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    const result = await save(token, password);
    setBusy(false);
    setError(result.error);
    if (!result.error) {
      dispatch(showNotice("success", done));
      router.replace("/login");
    }
  };

  const aboutPassword = problemOf(error)?.code.startsWith("identity.password_");
  return (
    <>
      <AuthHeading title={title}>
        <p className="text-ink">{intro}</p>
      </AuthHeading>
      <form onSubmit={onSubmit} className="flex flex-col gap-4">
        {error !== undefined && !aboutPassword && <Banner kind="error">{messageFor(error)}</Banner>}
        <NewPasswordField
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          error={aboutPassword ? messageFor(error) : undefined}
          autoFocus
        />
        <Button type="submit" busy={busy}>
          {submit}
        </Button>
      </form>
    </>
  );
}
