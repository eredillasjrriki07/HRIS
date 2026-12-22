"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { linkClass } from "@/components/layout/PageHeader";
import { Banner } from "@/components/ui/Banner";
import { Button } from "@/components/ui/Button";
import { TextField } from "@/components/ui/Field";
import { useForgotPasswordMutation } from "@/lib/api/identityApi";
import { messageFor } from "@/lib/errors";
import { AuthHeading } from "../AuthHeading";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [send, { isLoading, isSuccess, error }] = useForgotPasswordMutation();
  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    send({ email });
  };
  return (
    <>
      <AuthHeading title="Reset your password">
        <p className="text-ink">Enter your email and we&apos;ll send you a link to choose a new password.</p>
      </AuthHeading>
      {isSuccess ? (
        // The same answer for every address, so that nobody can find out who has an account.
        <Banner kind="success" title="Check your email">
          If {email} belongs to an account, a link is on its way. It works once and expires in 1 hour.
        </Banner>
      ) : (
        <form onSubmit={onSubmit} className="flex flex-col gap-4">
          {error && <Banner kind={"status" in error && error.status === 429 ? "warning" : "error"}>{messageFor(error)}</Banner>}
          <TextField
            label="Email"
            type="email"
            autoComplete="username"
            required
            autoFocus
            value={email}
            onChange={(event) => setEmail(event.target.value)}
          />
          <Button type="submit" busy={isLoading}>
            Send reset link
          </Button>
        </form>
      )}
      <p className="mt-4">
        <Link href="/login" className={linkClass}>
          Back to sign in
        </Link>
      </p>
    </>
  );
}
