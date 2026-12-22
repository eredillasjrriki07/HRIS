"use client";

import { useCallback } from "react";
import { useAppDispatch } from "@/store";
import { showNotice } from "@/store/noticeSlice";
import { messageFor } from "./errors";

/** Waits for a change and tells the user how it went. Returns whether it worked. */
export function useAction() {
  const dispatch = useAppDispatch();
  return useCallback(
    async (change: PromiseLike<{ error?: unknown }>, done: string): Promise<boolean> => {
      const { error } = await change;
      dispatch(error ? showNotice("error", messageFor(error)) : showNotice("success", done));
      return !error;
    },
    [dispatch],
  );
}
