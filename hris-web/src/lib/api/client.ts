import {
  fetchBaseQuery,
  type BaseQueryFn,
  type FetchArgs,
  type FetchBaseQueryError,
  type FetchBaseQueryMeta,
} from "@reduxjs/toolkit/query";
import { signedIn, signedOut } from "@/store/sessionSlice";
import type { Problem, TokenResponse } from "./types";

const BASE_URL = `${process.env.NEXT_PUBLIC_API_URL ?? ""}/api/v1`;

/** Only in memory: scripts cannot steal it from storage, and it is gone when the tab closes. */
let accessToken: string | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

export type RefreshResult =
  | { outcome: "refreshed"; passwordChangeRequired: boolean }
  | { outcome: "rejected" }
  | { outcome: "unavailable" };

let refreshing: Promise<RefreshResult> | null = null;

/**
 * Exchanges the refresh cookie for a new access token. Each refresh token works once, and using an old one again looks
 * like theft and ends the session. So there is only ever one refresh at a time, also across browser tabs.
 */
export function refreshSession(): Promise<RefreshResult> {
  refreshing ??= exclusively(requestNewToken).finally(() => {
    refreshing = null;
  });
  return refreshing;
}

async function exclusively(task: () => Promise<RefreshResult>): Promise<RefreshResult> {
  return typeof navigator !== "undefined" && navigator.locks
    ? await navigator.locks.request("hris-refresh", task)
    : await task();
}

async function requestNewToken(): Promise<RefreshResult> {
  try {
    const response = await fetch(`${BASE_URL}/auth/refresh`, { method: "POST", credentials: "include" });
    if (response.ok) {
      const tokens = (await response.json()) as TokenResponse;
      accessToken = tokens.accessToken;
      return { outcome: "refreshed", passwordChangeRequired: tokens.passwordChangeRequired };
    }
    return { outcome: response.status === 401 ? "rejected" : "unavailable" };
  } catch {
    return { outcome: "unavailable" };
  }
}

const send = fetchBaseQuery({
  baseUrl: BASE_URL,
  credentials: "include",
  prepareHeaders: (headers) => {
    if (accessToken) {
      headers.set("Authorization", `Bearer ${accessToken}`);
    }
  },
});

/** Adds the access token, renews it when it has expired, and keeps the session state in the store up to date. */
export const baseQuery: BaseQueryFn<
  string | FetchArgs,
  unknown,
  FetchBaseQueryError,
  object,
  FetchBaseQueryMeta
> = async (args, api, options) => {
  const tokenUsed = accessToken;
  let result = await send(args, api, options);

  // Wrong passwords are 401 too, but with another code.
  if (problemOf(result.error)?.code === "auth.unauthenticated") {
    const renewed: RefreshResult =
      accessToken !== tokenUsed && accessToken !== null
        ? { outcome: "refreshed", passwordChangeRequired: false } // another request has just renewed it
        : await refreshSession();
    if (renewed.outcome === "refreshed") {
      result = await send(args, api, options);
    } else if (renewed.outcome === "rejected") {
      accessToken = null;
      api.dispatch(signedOut("expired"));
    }
  }

  const problem = problemOf(result.error);
  if (problem?.code === "auth.password_change_required") {
    api.dispatch(signedIn({ passwordChangeRequired: true }));
  }
  if (problem && result.error?.status === 429) {
    const seconds = Number(result.meta?.response?.headers.get("Retry-After"));
    return { error: { status: 429, data: { ...problem, retryAfterSeconds: seconds > 0 ? seconds : 60 } }, meta: result.meta };
  }
  return result;
};

/** The API's error body, if the error came from the API at all. */
export function problemOf(error: unknown): Problem | undefined {
  const data = (error as { data?: unknown } | undefined)?.data;
  return typeof data === "object" && data !== null && "code" in data ? (data as Problem) : undefined;
}
