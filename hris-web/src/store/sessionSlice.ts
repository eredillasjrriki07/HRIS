import { createSlice, type PayloadAction } from "@reduxjs/toolkit";

/**
 * "restoring": the page was just opened and the refresh cookie has not been tried yet.
 * "unreachable": the server gave no answer, so we do not know whether there is a session.
 */
export type SessionStatus = "restoring" | "unreachable" | "signedOut" | "passwordChangeRequired" | "signedIn";

/** "none": there was no session to begin with. */
type SignedOutReason = "none" | "expired" | "byUser";

interface SessionState {
  status: SessionStatus;
  /** The session ended by itself while the page was in use. */
  expired: boolean;
  signedOutByUser: boolean;
}

const state = (status: SessionStatus, reason: SignedOutReason = "none"): SessionState => ({
  status,
  expired: reason === "expired",
  signedOutByUser: reason === "byUser",
});

/** Never holds the tokens: the access token stays in lib/api/client.ts, the refresh token in an HttpOnly cookie. */
const sessionSlice = createSlice({
  name: "session",
  initialState: state("restoring"),
  reducers: {
    restoring: () => state("restoring"),
    unreachable: () => state("unreachable"),
    signedIn: (_, action: PayloadAction<{ passwordChangeRequired: boolean }>) =>
      state(action.payload.passwordChangeRequired ? "passwordChangeRequired" : "signedIn"),
    signedOut: (_, action: PayloadAction<SignedOutReason>) => state("signedOut", action.payload),
  },
});

export const { restoring, unreachable, signedIn, signedOut } = sessionSlice.actions;
export default sessionSlice.reducer;
