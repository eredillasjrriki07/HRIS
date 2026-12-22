import { createApi } from "@reduxjs/toolkit/query/react";
import { signedIn, signedOut } from "@/store/sessionSlice";
import { baseQuery, refreshSession, setAccessToken } from "./client";
import type {
  AuditEntry,
  AuditOutcome,
  CatalogEntry,
  Page,
  Profile,
  Role,
  Session,
  TokenResponse,
  UserDetail,
  UserStatus,
  UserStatusCounts,
  UserSummary,
} from "./types";

export interface UserQuery {
  search?: string;
  status?: UserStatus;
  lockedOut?: boolean;
  page: number;
  size: number;
}

export interface AuditQuery {
  from?: string;
  to?: string;
  action?: string;
  outcome?: AuditOutcome;
  search?: string;
  page: number;
  size: number;
}

/** The API rejects a change if the record is no longer at the version we last read. */
const ifMatch = (version: number) => ({ "If-Match": `"${version}"` });

const everyUserChange = ["Users", "Audit"] as const;
const everyRoleChange = ["Roles", "Users", "Me", "Audit"] as const;

export const api = createApi({
  reducerPath: "api",
  baseQuery,
  tagTypes: ["Me", "Sessions", "Users", "Roles", "Permissions", "Audit"],
  refetchOnMountOrArgChange: true,
  endpoints: (build) => ({
    // --- Signing in and passwords
    login: build.mutation<TokenResponse, { email: string; password: string }>({
      query: (body) => ({ url: "/auth/login", method: "POST", body }),
      async onQueryStarted(_, { dispatch, queryFulfilled }) {
        const outcome = await queryFulfilled.catch(() => null);
        if (outcome) {
          setAccessToken(outcome.data.accessToken);
          dispatch(signedIn({ passwordChangeRequired: outcome.data.passwordChangeRequired }));
        }
      },
    }),
    logout: build.mutation<void, { everywhere: boolean }>({
      query: ({ everywhere }) => ({ url: everywhere ? "/auth/logout-all" : "/auth/logout", method: "POST" }),
      async onQueryStarted(_, { dispatch, queryFulfilled }) {
        const done = await queryFulfilled.then(
          () => true,
          () => false,
        );
        if (done) {
          setAccessToken(null);
          dispatch(signedOut("byUser"));
        }
      },
    }),
    changePassword: build.mutation<void, { currentPassword: string; newPassword: string }>({
      query: (body) => ({ url: "/auth/change-password", method: "POST", body }),
      invalidatesTags: ["Sessions"],
      async onQueryStarted(_, { dispatch, queryFulfilled }) {
        const done = await queryFulfilled.then(
          () => true,
          () => false,
        );
        if (done) {
          // The old access token may still say that the password must be changed.
          const renewed = await refreshSession();
          dispatch(
            renewed.outcome === "refreshed"
              ? signedIn({ passwordChangeRequired: renewed.passwordChangeRequired })
              : signedOut("expired"),
          );
        }
      },
    }),
    forgotPassword: build.mutation<void, { email: string }>({
      query: (body) => ({ url: "/auth/forgot-password", method: "POST", body }),
    }),
    resetPassword: build.mutation<void, { token: string; newPassword: string }>({
      query: (body) => ({ url: "/auth/reset-password", method: "POST", body }),
    }),
    acceptInvitation: build.mutation<void, { token: string; password: string }>({
      query: (body) => ({ url: "/auth/accept-invitation", method: "POST", body }),
    }),

    // --- The signed-in user
    me: build.query<Profile, void>({ query: () => "/me", providesTags: ["Me"] }),
    mySessions: build.query<Session[], void>({ query: () => "/me/sessions", providesTags: ["Sessions"] }),
    revokeMySession: build.mutation<void, string>({
      query: (id) => ({ url: `/me/sessions/${id}`, method: "DELETE" }),
      invalidatesTags: ["Sessions", "Audit"],
    }),

    // --- Users
    users: build.query<Page<UserSummary>, UserQuery>({
      query: (params) => ({ url: "/users", params }),
      providesTags: ["Users"],
    }),
    userCounts: build.query<UserStatusCounts, void>({
      query: () => "/users/status-counts",
      providesTags: ["Users"],
    }),
    user: build.query<UserDetail, string>({ query: (id) => `/users/${id}`, providesTags: ["Users"] }),
    inviteUser: build.mutation<{ id: string }, { email: string; displayName: string; roleIds: string[] }>({
      query: (body) => ({ url: "/users", method: "POST", body }),
      invalidatesTags: ["Users", "Roles", "Audit"],
    }),
    resendInvitation: build.mutation<void, string>({
      query: (id) => ({ url: `/users/${id}/resend-invitation`, method: "POST" }),
      invalidatesTags: everyUserChange,
    }),
    renameUser: build.mutation<UserDetail, { id: string; version: number; displayName: string }>({
      query: ({ id, version, displayName }) => ({
        url: `/users/${id}`,
        method: "PUT",
        headers: ifMatch(version),
        body: { displayName },
      }),
      invalidatesTags: ["Users", "Me", "Audit"],
    }),
    deactivateUser: build.mutation<void, string>({
      query: (id) => ({ url: `/users/${id}/deactivate`, method: "POST" }),
      invalidatesTags: everyUserChange,
    }),
    reactivateUser: build.mutation<void, string>({
      query: (id) => ({ url: `/users/${id}/reactivate`, method: "POST" }),
      invalidatesTags: everyUserChange,
    }),
    unlockUser: build.mutation<void, string>({
      query: (id) => ({ url: `/users/${id}/unlock`, method: "POST" }),
      invalidatesTags: everyUserChange,
    }),
    revokeUserSessions: build.mutation<void, string>({
      query: (id) => ({ url: `/users/${id}/sessions`, method: "DELETE" }),
      invalidatesTags: ["Sessions", "Audit"],
    }),
    assignRole: build.mutation<void, { userId: string; roleId: string }>({
      query: ({ userId, roleId }) => ({
        url: `/users/${userId}/role-assignments`,
        method: "POST",
        body: { roleId },
      }),
      invalidatesTags: everyRoleChange,
    }),
    removeRole: build.mutation<void, { userId: string; assignmentId: string }>({
      query: ({ userId, assignmentId }) => ({
        url: `/users/${userId}/role-assignments/${assignmentId}`,
        method: "DELETE",
      }),
      invalidatesTags: everyRoleChange,
    }),

    // --- Roles and permissions
    roles: build.query<Role[], void>({ query: () => "/roles", providesTags: ["Roles"] }),
    role: build.query<Role, string>({ query: (id) => `/roles/${id}`, providesTags: ["Roles"] }),
    createRole: build.mutation<{ id: string }, { name: string; description: string | null; permissions: string[] }>({
      query: (body) => ({ url: "/roles", method: "POST", body }),
      invalidatesTags: everyRoleChange,
    }),
    // These two return the new version. Their caller saves both and then refreshes, see RoleEditor.
    updateRoleDetails: build.mutation<
      Role,
      { id: string; version: number; name: string; description: string | null }
    >({
      query: ({ id, version, ...body }) => ({ url: `/roles/${id}`, method: "PUT", headers: ifMatch(version), body }),
    }),
    replaceRolePermissions: build.mutation<Role, { id: string; version: number; permissions: string[] }>({
      query: ({ id, version, ...body }) => ({
        url: `/roles/${id}/permissions`,
        method: "PUT",
        headers: ifMatch(version),
        body,
      }),
    }),
    deleteRole: build.mutation<void, string>({
      query: (id) => ({ url: `/roles/${id}`, method: "DELETE" }),
      invalidatesTags: ["Roles", "Audit"],
    }),
    permissions: build.query<CatalogEntry[], void>({
      query: () => "/permissions",
      providesTags: ["Permissions"],
      keepUnusedDataFor: 600,
    }),

    // --- Audit log
    auditLog: build.query<Page<AuditEntry>, AuditQuery>({
      query: (params) => ({ url: "/audit-logs", params }),
      providesTags: ["Audit"],
    }),
  }),
});

export const everythingAboutRoles = [...everyRoleChange];

export const {
  useLoginMutation,
  useLogoutMutation,
  useChangePasswordMutation,
  useForgotPasswordMutation,
  useResetPasswordMutation,
  useAcceptInvitationMutation,
  useMeQuery,
  useMySessionsQuery,
  useRevokeMySessionMutation,
  useUsersQuery,
  useUserCountsQuery,
  useUserQuery,
  useInviteUserMutation,
  useResendInvitationMutation,
  useRenameUserMutation,
  useDeactivateUserMutation,
  useReactivateUserMutation,
  useUnlockUserMutation,
  useRevokeUserSessionsMutation,
  useAssignRoleMutation,
  useRemoveRoleMutation,
  useRolesQuery,
  useRoleQuery,
  useCreateRoleMutation,
  useUpdateRoleDetailsMutation,
  useReplaceRolePermissionsMutation,
  useDeleteRoleMutation,
  usePermissionsQuery,
  useAuditLogQuery,
} = api;
