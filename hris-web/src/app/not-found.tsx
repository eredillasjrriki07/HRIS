import Link from "next/link";
import { buttonClass } from "@/components/ui/Button";

export default function NotFound() {
  return (
    <main className="mx-auto mt-24 max-w-lg px-6">
      <h1 className="mb-3 text-[30px] leading-9 font-semibold">This page doesn&apos;t exist</h1>
      <p className="mb-6">The address may be mistyped, or the page may have moved.</p>
      <Link href="/" className={buttonClass("secondary")}>
        Go to HRIS
      </Link>
    </main>
  );
}
