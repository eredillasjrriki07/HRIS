/** The JSON of the HRIS API (/api/v1). Times are ISO 8601 strings in UTC. */

export type UserStatus = "INVITED" | "ACTIVE" | "DEACTIVATED";

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
}

export interface TokenResponse {
  accessToken: string;
  accessTokenExpiresAt: string;
  passwordChangeRequired: boolean;
}

export interface Profile {
  id: string;
  email: string;
  displayName: string;
  mustChangePassword: boolean;
  roles: string[];
  permissions: string[];
}

export interface Session {
  id: string;
  ipAddress: string | null;
  userAgent: string | null;
  createdAt: string;
  expiresAt: string;
  current: boolean;
}

export interface UserSummary {
  id: string;
  email: string;
  displayName: string;
  status: UserStatus;
  lockedOut: boolean;
  lockedUntil: string | null;
  invitationExpiresAt: string | null;
  roles: string[];
  lastLoginAt: string | null;
}

export interface UserStatusCounts {
  total: number;
  active: number;
  invited: number;
  deactivated: number;
}

export interface RoleAssignment {
  assignmentId: string;
  roleId: string;
  roleName: string;
}

export interface UserDetail {
  id: string;
  email: string;
  displayName: string;
  status: UserStatus;
  lockedUntil: string | null;
  invitationExpiresAt: string | null;
  mustChangePassword: boolean;
  lastLoginAt: string | null;
  createdAt: string;
  updatedAt: string;
  version: number;
  roleAssignments: RoleAssignment[];
}

export interface Role {
  id: string;
  name: string;
  description: string | null;
  system: boolean;
  permissions: string[];
  userCount: number;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface CatalogEntry {
  code: string;
  description: string;
  module: string;
  requires: string[];
  obsolete: boolean;
}

export type AuditOutcome = "SUCCESS" | "FAILURE" | "DENIED";

export interface AuditEntry {
  id: string;
  occurredAt: string;
  actorType: "USER" | "SYSTEM" | "ANONYMOUS";
  actorId: string | null;
  actorEmail: string | null;
  actorName: string | null;
  action: string;
  subjectType: string;
  subjectId: string | null;
  subjectName: string | null;
  subjectEmail: string | null;
  outcome: AuditOutcome;
  request: { ipAddress: string | null; userAgent: string | null; correlationId: string | null };
  before: Record<string, unknown>;
  after: Record<string, unknown>;
  details: Record<string, unknown>;
}

/** RFC 9457 error body. "code" is stable; "detail" is English prose. */
export interface Problem {
  status: number;
  code: string;
  detail?: string;
  traceId?: string;
  errors?: { field: string; message: string }[];
  /** Added by our client from the Retry-After header. */
  retryAfterSeconds?: number;
}
