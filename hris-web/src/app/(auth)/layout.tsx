import type { ReactNode } from "react";
import { AuthPanel } from "@/components/layout/AuthPanel";

export default function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <div className="flex min-h-dvh flex-col lg:flex-row">
      <AuthPanel />
      <main className="flex grow items-start justify-center px-6 py-10 lg:items-center">
        <div className="w-full max-w-[400px]">{children}</div>
      </main>
    </div>
  );
}
