"use client";

import { X } from "lucide-react";
import { useEffect } from "react";
import { useAppDispatch, useAppSelector } from "@/store";
import { hideNotice } from "@/store/noticeSlice";

export function NoticeBar() {
  const notice = useAppSelector((state) => state.notice);
  const dispatch = useAppDispatch();
  useEffect(() => {
    // Errors stay until they are closed.
    if (notice?.kind === "success") {
      const timer = setTimeout(() => dispatch(hideNotice()), 5000);
      return () => clearTimeout(timer);
    }
  }, [notice, dispatch]);
  return (
    <div aria-live="polite" className="pointer-events-none fixed inset-x-4 bottom-6 z-20 flex justify-center">
      {notice && (
        <div
          className={`pointer-events-auto flex max-w-xl items-center gap-3 rounded-lg py-2 pr-2 pl-4 text-white shadow-lg ${notice.kind === "error" ? "bg-danger" : "bg-forest"}`}
        >
          {notice.text}
          <button
            type="button"
            aria-label="Close message"
            onClick={() => dispatch(hideNotice())}
            className="flex size-8 shrink-0 items-center justify-center rounded-md hover:bg-white/15"
          >
            <X aria-hidden size={16} />
          </button>
        </div>
      )}
    </div>
  );
}
