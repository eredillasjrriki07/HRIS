import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { createStore } from "@/store";
import { signedIn } from "@/store/sessionSlice";
import { refreshSession, setAccessToken } from "./client";
import { api } from "./identityApi";

/** A tiny HRIS API: "good" is the only valid access token. */
let refreshes: number;
let refreshAnswer: () => Response;

const json = (status: number, body: object, headers = {}) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json", ...headers } });
const unauthenticated = () => json(401, { status: 401, code: "auth.unauthenticated" });

beforeEach(() => {
  refreshes = 0;
  refreshAnswer = () => json(200, { accessToken: "good", passwordChangeRequired: false });
  vi.stubGlobal("fetch", async (input: Request | string, init?: RequestInit) => {
    const request = new Request(input, init);
    const path = new URL(request.url).pathname;
    await new Promise((resolve) => setTimeout(resolve, 5));
    if (path === "/api/v1/auth/refresh") {
      refreshes++;
      return refreshAnswer();
    }
    if (path === "/api/v1/auth/login") {
      return json(429, { status: 429, code: "request.rate_limited" }, { "Retry-After": "42" });
    }
    return request.headers.get("Authorization") === "Bearer good" ? json(200, { path }) : unauthenticated();
  });
  setAccessToken("expired");
});
afterEach(() => vi.unstubAllGlobals());

function signedInStore() {
  const store = createStore();
  store.dispatch(signedIn({ passwordChangeRequired: false }));
  return store;
}

it("renews an expired token once for all waiting requests and repeats them", async () => {
  const store = signedInStore();
  const results = await Promise.all([
    store.dispatch(api.endpoints.me.initiate()),
    store.dispatch(api.endpoints.roles.initiate()),
    store.dispatch(api.endpoints.userCounts.initiate()),
  ]);
  expect(results.map((r) => r.isSuccess)).toEqual([true, true, true]);
  expect(refreshes).toBe(1);
  await store.dispatch(api.endpoints.permissions.initiate());
  expect(refreshes).toBe(1);
});

it("signs out and forgets all data when the session is over", async () => {
  const store = signedInStore();
  setAccessToken("good");
  await store.dispatch(api.endpoints.roles.initiate());
  setAccessToken("expired");
  refreshAnswer = unauthenticated;
  await store.dispatch(api.endpoints.me.initiate());
  expect(store.getState().session).toMatchObject({ status: "signedOut", expired: true });
  expect(api.endpoints.roles.select()(store.getState()).data).toBeUndefined();
});

it("stays signed in when the server has a problem", async () => {
  const store = signedInStore();
  refreshAnswer = () => json(503, {});
  const result = await store.dispatch(api.endpoints.me.initiate());
  expect(result.isError).toBe(true);
  expect(store.getState().session.status).toBe("signedIn");
  expect(await refreshSession()).toEqual({ outcome: "unavailable" });
});

it("tells how long to wait after too many attempts", async () => {
  const store = createStore();
  const result = await store.dispatch(api.endpoints.login.initiate({ email: "a@b.c", password: "x" }));
  expect(result.error).toMatchObject({ status: 429, data: { retryAfterSeconds: 42 } });
  expect(refreshes).toBe(0);
});
