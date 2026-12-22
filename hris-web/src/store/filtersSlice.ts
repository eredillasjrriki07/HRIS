import { createSlice, type PayloadAction } from "@reduxjs/toolkit";
import type { AuditOutcome, UserStatus } from "@/lib/api/types";
import { localDate } from "@/lib/format";
import { signedOut } from "./sessionSlice";

export interface UserFilters {
  search: string;
  status: UserStatus | null;
  lockedOut: boolean;
  page: number;
}

export interface AuditFilters {
  /** Local dates, yyyy-mm-dd; empty means no limit. Both days are included. */
  from: string;
  to: string;
  action: string;
  outcome: AuditOutcome | "";
  search: string;
  page: number;
}

interface FiltersState {
  users: UserFilters;
  audit: AuditFilters;
}

const DAY = 24 * 60 * 60 * 1000;

const initialState = (): FiltersState => ({
  users: { search: "", status: null, lockedOut: false, page: 0 },
  audit: {
    from: localDate(new Date(Date.now() - 7 * DAY)),
    to: "",
    action: "",
    outcome: "",
    search: "",
    page: 0,
  },
});

/** List filters live in the store so that they survive opening a record and coming back. */
const filtersSlice = createSlice({
  name: "filters",
  initialState,
  reducers: {
    // Changing any filter goes back to the first page, unless the change is the page itself.
    filterUsers: (state, action: PayloadAction<Partial<UserFilters>>) => {
      state.users = { ...state.users, page: 0, ...action.payload };
    },
    filterAudit: (state, action: PayloadAction<Partial<AuditFilters>>) => {
      state.audit = { ...state.audit, page: 0, ...action.payload };
    },
  },
  extraReducers: (builder) => builder.addCase(signedOut, initialState),
});

export const { filterUsers, filterAudit } = filtersSlice.actions;
export default filtersSlice.reducer;
