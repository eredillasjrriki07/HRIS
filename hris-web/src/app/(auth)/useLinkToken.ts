"use client";

import { useEffect, useState } from "react";

/**
 * The token from an e-mailed link (…#token=…). It is taken out of the address at once, so that it does not stay in the
 * browser history. Undefined until the page has loaded, null if there is none.
 */
export function useLinkToken(): string | null | undefined {
  const [token, setToken] = useState<string | null>();
  useEffect(() => {
    const read = () => {
      const found = new URLSearchParams(window.location.hash.slice(1)).get("token");
      if (found) {
        window.history.replaceState(null, "", window.location.pathname);
      }
      // In development React runs effects twice; the second time the address is already clean.
      setToken((known) => found ?? known ?? null);
    };
    read();
    window.addEventListener("hashchange", read); // another link opened in this tab
    return () => window.removeEventListener("hashchange", read);
  }, []);
  return token;
}
