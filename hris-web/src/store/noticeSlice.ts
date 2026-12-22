import { createSlice, nanoid, type PayloadAction } from "@reduxjs/toolkit";

export interface Notice {
  id: string;
  kind: "success" | "error";
  text: string;
}

/** The one short message at the bottom of the screen, e.g. "Invitation sent". A new one replaces the old one. */
const noticeSlice = createSlice({
  name: "notice",
  initialState: null as Notice | null,
  reducers: {
    showNotice: {
      reducer: (_, action: PayloadAction<Notice>) => action.payload,
      prepare: (kind: Notice["kind"], text: string) => ({ payload: { id: nanoid(), kind, text } }),
    },
    hideNotice: () => null,
  },
});

export const { showNotice, hideNotice } = noticeSlice.actions;
export default noticeSlice.reducer;
