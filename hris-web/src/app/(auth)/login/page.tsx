"use client";

import { Lock, Mail } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { linkClass } from "@/components/layout/PageHeader";
import { Banner } from "@/components/ui/Banner";
import { Button } from "@/components/ui/Button";
import { PasswordField, TextField } from "@/components/ui/Field";
import { problemOf } from "@/lib/api/client";
import { useLoginMutation } from "@/lib/api/identityApi";
import { inWords, messageFor } from "@/lib/errors";
import { useAppSelector } from "@/store";
import { AuthHeading } from "../AuthHeading";

export default function LoginPage() {
  const router = useRouter();
  const session = useAppSelector((state) => state.session);
  const [login, { isLoading, error }] = useLoginMutation();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [waitSeconds, setWaitSeconds] = useState(0);

  useEffect(() => {
    if (session.status === "signedIn" || session.status === "passwordChangeRequired") {
      // Only the path of our own pages: a link must not be able to send people to another site after signing in.
      const next = new URLSearchParams(window.location.search).get("next") ?? "/";
      router.replace(/^\/(?![/\\])/.test(next) ? next : "/");
    }
  }, [session.status, router]);

  useEffect(() => {
    if (waitSeconds > 0) {
      const timer = setTimeout(() => setWaitSeconds(waitSeconds - 1), 1000);
      return () => clearTimeout(timer);
    }
  }, [waitSeconds]);

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const result = await login({ email, password });
    if (result.error) {
      setPassword("");
      setWaitSeconds(problemOf(result.error)?.retryAfterSeconds ?? 0);
    }
  };

  const rateLimited = problemOf(error)?.code === "request.rate_limited";
  return (
    <>
      <AuthHeading title="Sign in">Use the email address your invitation was sent to.</AuthHeading>
      <form onSubmit={onSubmit} className="flex flex-col gap-4">
        {session.expired && !error && <Banner kind="warning">Your session has ended. Sign in again.</Banner>}
        {error && !rateLimited && <Banner kind="error">{messageFor(error)}</Banner>}
        {waitSeconds > 0 && <Banner kind="warning">Too many attempts. Try again in {inWords(waitSeconds)}.</Banner>}
        <TextField
          label="Email"
          icon={Mail}
          type="email"
          autoComplete="username"
          required
          value={email}
          onChange={(event) => setEmail(event.target.value)}
        />
        <PasswordField
          label="Password"
          icon={Lock}
          autoComplete="current-password"
          required
          value={password}
          onChange={(event) => setPassword(event.target.value)}
        />
        <Button type="submit" busy={isLoading} disabled={waitSeconds > 0 || session.status === "restoring"}>
          Sign in
        </Button>
      </form>
      <p className="mt-4 border-b border-line pb-6">
        <Link href="/forgot-password" className={linkClass}>
          Forgot your password?
        </Link>
      </p>
      <p className="mt-4 max-w-[340px] text-[13px] leading-[18px] text-muted">
        Accounts are created by invitation. If you need one, ask an administrator.
      </p>
    </>
  );
}
