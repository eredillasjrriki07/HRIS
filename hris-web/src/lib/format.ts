const MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];
const two = (n: number) => String(n).padStart(2, "0");

/** In the user's own time zone, e.g. "09:31". */
export function formatTime(iso: string): string {
  const d = new Date(iso);
  return `${two(d.getHours())}:${two(d.getMinutes())}`;
}

/** "22 Dec 2026, 09:31" */
export function formatDateTime(iso: string): string {
  const d = new Date(iso);
  return `${d.getDate()} ${MONTHS[d.getMonth()]} ${d.getFullYear()}, ${formatTime(iso)}`;
}

/** "22 Dec 2026, 09:31:04" */
export function formatDateTimeSeconds(iso: string): string {
  return `${formatDateTime(iso)}:${two(new Date(iso).getSeconds())}`;
}

/** "2026-12-22" in local time, as date inputs use it. */
export function localDate(date: Date): string {
  return `${date.getFullYear()}-${two(date.getMonth() + 1)}-${two(date.getDate())}`;
}

/** The moment a local day starts; daysLater moves it, e.g. 1 for the end of that day. */
export function startOfLocalDay(day: string, daysLater = 0): string | undefined {
  const [year, month, date] = day.split("-").map(Number);
  // Browsers report years like 0002 while someone is still typing.
  return year >= 1000 ? new Date(year, month - 1, date + daysLater).toISOString() : undefined;
}

export function firstName(displayName: string): string {
  return displayName.trim().split(/\s+/)[0];
}

/** "1 user", "3 users" */
export function count(n: number, noun: string): string {
  return `${n} ${noun}${n === 1 ? "" : "s"}`;
}

/** "Firefox on macOS"; good enough to recognize your own devices. */
export function describeBrowser(userAgent: string | null): { name: string; mobile: boolean } {
  const ua = userAgent ?? "";
  const browser = /Edg/.test(ua) ? "Edge"
    : /OPR\//.test(ua) ? "Opera"
    : /Firefox|FxiOS/.test(ua) ? "Firefox"
    : /Chrome|CriOS/.test(ua) ? "Chrome"
    : /Safari/.test(ua) ? "Safari"
    : null;
  const system = /iPhone/.test(ua) ? "iPhone"
    : /iPad/.test(ua) ? "iPad"
    : /Android/.test(ua) ? "Android"
    : /Windows/.test(ua) ? "Windows"
    : /Mac OS X|Macintosh/.test(ua) ? "macOS"
    : /Linux/.test(ua) ? "Linux"
    : null;
  return {
    name: browser && system ? `${browser} on ${system}` : (browser ?? system ?? "Unknown device"),
    mobile: /iPhone|Android.*Mobile/.test(ua),
  };
}
