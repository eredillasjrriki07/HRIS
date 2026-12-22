"use client";

import { useState, type ReactNode } from "react";
import { Provider } from "react-redux";
import { SessionRestorer } from "@/components/layout/Gate";
import { NoticeBar } from "@/components/ui/NoticeBar";
import { createStore } from "@/store";

export function Providers({ children }: { children: ReactNode }) {
  const [store] = useState(createStore);
  return (
    <Provider store={store}>
      <SessionRestorer>{children}</SessionRestorer>
      <NoticeBar />
    </Provider>
  );
}
