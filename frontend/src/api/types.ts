// Mirrors the backend contract (see CandidateResponse, CreateCandidateRequest, UpdateCandidateRequest, PageResponse).

export const STATUSES = ["NEW", "SCREENING", "INTERVIEWING", "OFFERED", "HIRED", "REJECTED", "WITHDRAWN"] as const;

export type CandidateStatus = (typeof STATUSES)[number];

export interface Candidate {
  id: string;
  version: number;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  currentTitle: string | null;
  currentCompany: string | null;
  location: string | null;
  yearsOfExperience: number;
  status: CandidateStatus;
  skills: string[];
  createdAt: string;
  updatedAt: string;
}

/** Fields the user edits; shared by create and update. */
export interface CandidateInput {
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  currentTitle: string | null;
  currentCompany: string | null;
  location: string | null;
  yearsOfExperience: number;
  status: CandidateStatus;
  skills: string[];
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export type SkillMatch = "ALL" | "ANY";

export interface SearchFilters {
  q: string;
  statuses: CandidateStatus[];
  skills: string;
  skillMatch: SkillMatch;
  location: string;
  company: string;
  minExperience: string;
  maxExperience: string;
}

export interface CurrentUser {
  username: string;
  roles: string[];
}

export interface Credentials {
  username: string;
  password: string;
}

/** RFC 9457 problem body returned by the backend for every error. */
export interface Problem {
  status: number;
  title?: string;
  detail?: string;
  code?: string;
  requestId?: string;
  errors?: { field: string; message: string }[];
}
