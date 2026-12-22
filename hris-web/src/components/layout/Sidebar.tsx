"use client";

import {
  Banknote, CalendarOff, ChevronDown, ChevronUp, CircleUserRound, Clock, IdCard, LogOut, Menu, ShieldCheck,
  UserRoundSearch, X, type LucideIcon,
} from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState } from "react";
import { useLogoutMutation, useMeQuery } from "@/lib/api/identityApi";
import { messageFor } from "@/lib/errors";
import { MODULES } from "@/lib/modules";
import { Permission } from "@/lib/permissions";
import { usePermissions } from "@/lib/usePermissions";
import { useAppDispatch } from "@/store";
import { showNotice } from "@/store/noticeSlice";
import { Logo } from "./Logo";

const ICONS: Record<string, LucideIcon> = {
  employees: IdCard,
  "applicant-tracking": UserRoundSearch,
  attendance: Clock,
  leave: CalendarOff,
  payroll: Banknote,
};

export const IDENTITY_PAGES = [
  { href: "/users", label: "Users", permission: Permission.viewUsers },
  { href: "/roles", label: "Roles", permission: Permission.viewRoles },
  { href: "/permissions", label: "Permissions", permission: Permission.viewPermissions },
  { href: "/audit-log", label: "Audit log", permission: Permission.viewAudit },
];

const ITEM = "flex min-h-10 w-full items-center gap-3 rounded-lg px-3 py-1 text-left text-sm font-medium hover:bg-forest-light/60";
const isAt = (pathname: string, href: string) => pathname === href || pathname.startsWith(`${href}/`);

export function Sidebar() {
  const [open, setOpen] = useState(false); // small screens only
  const Toggle = open ? X : Menu;
  return (
    <header className="bg-forest text-leaf lg:sticky lg:top-0 lg:flex lg:h-dvh lg:w-[232px] lg:shrink-0 lg:flex-col">
      <div className="flex items-center justify-between px-6 py-4 lg:pt-7 lg:pb-8">
        <Logo />
        <button
          type="button"
          aria-expanded={open}
          aria-label={open ? "Close menu" : "Open menu"}
          onClick={() => setOpen(!open)}
          className="flex size-10 items-center justify-center rounded-lg text-white lg:hidden"
        >
          <Toggle aria-hidden size={20} />
        </button>
      </div>
      <div
        onClick={(event) => (event.target as HTMLElement).closest("a") && setOpen(false)}
        className={`${open ? "flex" : "hidden"} grow flex-col justify-between gap-6 overflow-y-auto px-3 pb-5 lg:flex`}
      >
        <Navigation />
        <Account />
      </div>
    </header>
  );
}

function Navigation() {
  const pathname = usePathname();
  const { can } = usePermissions();
  const pages = IDENTITY_PAGES.filter((page) => can(page.permission));
  const inIdentity = IDENTITY_PAGES.some((page) => isAt(pathname, page.href));
  // Open on its own pages, unless the user decided otherwise.
  const [chosen, setChosen] = useState<boolean | null>(null);
  const expanded = chosen ?? inIdentity;
  const Chevron = expanded ? ChevronUp : ChevronDown;
  return (
    <nav aria-label="Main" className="flex flex-col gap-1">
      {MODULES.map(({ slug, label }) => {
        const Icon = ICONS[slug];
        return <Item key={slug} href={`/${slug}`} label={label} icon={Icon} active={isAt(pathname, `/${slug}`)} />;
      })}
      {pages.length > 0 && (
        <>
          <button
            type="button"
            aria-expanded={expanded}
            onClick={() => setChosen(!expanded)}
            className={`${ITEM} ${expanded ? "text-white" : ""}`}
          >
            <ShieldCheck aria-hidden size={17} className={expanded ? "text-mint" : ""} />
            <span className="grow">Identity &amp; Access</span>
            <Chevron aria-hidden size={16} />
          </button>
          {expanded &&
            pages.map((page) => (
              <Item key={page.href} href={page.href} label={page.label} active={isAt(pathname, page.href)} />
            ))}
        </>
      )}
    </nav>
  );
}

function Item({ href, label, icon: Icon, active }: { href: string; label: string; icon?: LucideIcon; active: boolean }) {
  return (
    <Link
      href={href}
      aria-current={active ? "page" : undefined}
      className={`${ITEM} ${active ? "bg-forest-light text-white" : ""} ${Icon ? "" : "pl-[41px]"}`}
    >
      {Icon && <Icon aria-hidden size={17} className={active ? "text-mint" : ""} />}
      {label}
    </Link>
  );
}

function Account() {
  const { data: me } = useMeQuery();
  const active = isAt(usePathname(), "/account");
  const [logout, { isLoading }] = useLogoutMutation();
  const dispatch = useAppDispatch();
  const signOut = async () => {
    const result = await logout({ everywhere: false });
    if (result.error) {
      dispatch(showNotice("error", messageFor(result.error)));
    }
  };
  return (
    <div className="flex flex-col gap-1 border-t border-forest-light pt-3">
      <Link href="/account" aria-current={active ? "page" : undefined} className={`${ITEM} ${active ? "bg-forest-light" : ""}`}>
        <CircleUserRound aria-hidden size={17} className={`shrink-0 ${active ? "text-mint" : ""}`} />
        <span className="min-w-0 text-[13px] leading-[18px]">
          <span className="block truncate">{me?.displayName ?? " "}</span>
          Your account
        </span>
      </Link>
      <button type="button" className={ITEM} disabled={isLoading} onClick={signOut}>
        <LogOut aria-hidden size={17} />
        Sign out
      </button>
    </div>
  );
}
