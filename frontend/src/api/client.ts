import type { Candidate, CandidateInput, Credentials, CurrentUser, Page, Problem, SearchFilters } from "./types";

const BASE = "/api/v1";

/** Error carrying the backend's problem details, so the UI can show field errors and react to codes. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string | undefined;
  readonly requestId: string | undefined;
  readonly fieldErrors: Record<string, string>;

  constructor(problem: Problem) {
    super(problem.detail ?? problem.title ?? `Request failed (${problem.status})`);
    this.name = "ApiError";
    this.status = problem.status;
    this.code = problem.code;
    this.requestId = problem.requestId;
    this.fieldErrors = Object.fromEntries((problem.errors ?? []).map((e) => [e.field, e.message]));
  }
}

export interface SearchRequest {
  filters: SearchFilters;
  page: number;
  size: number;
  sort: string;
}

/** Thin typed wrapper around the REST API, authenticated with HTTP Basic. */
export class ApiClient {
  /** The Authorization header value; kept so the session can be restored after a page refresh. */
  readonly authHeader: string;

  private constructor(authHeader: string) {
    this.authHeader = authHeader;
  }

  static fromCredentials(credentials: Credentials): ApiClient {
    // btoa only handles Latin-1; encode as UTF-8 first so non-ASCII passwords work.
    const bytes = new TextEncoder().encode(`${credentials.username}:${credentials.password}`);
    return new ApiClient(`Basic ${btoa(String.fromCharCode(...bytes))}`);
  }

  static fromAuthHeader(authHeader: string): ApiClient {
    return new ApiClient(authHeader);
  }

  me(signal?: AbortSignal): Promise<CurrentUser> {
    return this.request<CurrentUser>("GET", "/me", undefined, signal);
  }

  search({ filters, page, size, sort }: SearchRequest, signal?: AbortSignal): Promise<Page<Candidate>> {
    const params = new URLSearchParams({ page: String(page), size: String(size), sort });
    appendIfPresent(params, "q", filters.q);
    appendIfPresent(params, "location", filters.location);
    appendIfPresent(params, "company", filters.company);
    appendIfPresent(params, "minExperience", filters.minExperience);
    appendIfPresent(params, "maxExperience", filters.maxExperience);
    filters.statuses.forEach((status) => params.append("status", status));
    const skills = filters.skills
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
    if (skills.length > 0) {
      skills.forEach((skill) => params.append("skills", skill));
      params.set("skillMatch", filters.skillMatch);
    }
    return this.request<Page<Candidate>>("GET", `/candidates?${params}`, undefined, signal);
  }

  create(input: CandidateInput): Promise<Candidate> {
    return this.request<Candidate>("POST", "/candidates", input);
  }

  update(id: string, input: CandidateInput, version: number): Promise<Candidate> {
    return this.request<Candidate>("PUT", `/candidates/${encodeURIComponent(id)}`, { ...input, version });
  }

  delete(id: string): Promise<void> {
    return this.request<void>("DELETE", `/candidates/${encodeURIComponent(id)}`);
  }

  private async request<T>(method: string, path: string, body?: unknown, signal?: AbortSignal): Promise<T> {
    let response: Response;
    try {
      response = await fetch(`${BASE}${path}`, {
        method,
        signal,
        headers: {
          Authorization: this.authHeader,
          Accept: "application/json",
          ...(body !== undefined ? { "Content-Type": "application/json" } : {}),
        },
        body: body !== undefined ? JSON.stringify(body) : undefined,
      });
    } catch (error) {
      if (error instanceof DOMException && error.name === "AbortError") {
        throw error;
      }
      throw new ApiError({ status: 0, detail: "Cannot reach the server. Is the backend running on port 8080?" });
    }

    if (!response.ok) {
      throw new ApiError(await readProblem(response));
    }
    if (response.status === 204) {
      return undefined as T;
    }
    return (await response.json()) as T;
  }
}

async function readProblem(response: Response): Promise<Problem> {
  try {
    const problem = (await response.json()) as Problem;
    return { ...problem, status: response.status };
  } catch {
    // Non-JSON error (e.g. a proxy page): fall back to the HTTP status.
    return { status: response.status, detail: `${response.status} ${response.statusText}`.trim() };
  }
}

function appendIfPresent(params: URLSearchParams, name: string, value: string) {
  const trimmed = value.trim();
  if (trimmed) {
    params.set(name, trimmed);
  }
}
