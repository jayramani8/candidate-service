import { describe, expect, it, vi } from "vitest";
import { ApiClient, ApiError } from "./client";
import type { SearchFilters } from "./types";

const FILTERS: SearchFilters = {
  q: "",
  statuses: [],
  skills: "",
  skillMatch: "ALL",
  location: "",
  company: "",
  minExperience: "",
  maxExperience: "",
};

function mockFetch(response: Response) {
  return vi.spyOn(globalThis, "fetch").mockResolvedValue(response);
}

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

describe("ApiClient", () => {
  const client = ApiClient.fromCredentials({ username: "recruiter", password: "pässword" });

  it("encodes credentials as UTF-8 HTTP Basic", () => {
    const decoded = new TextDecoder().decode(
      Uint8Array.from(atob(client.authHeader.replace("Basic ", "")), (c) => c.charCodeAt(0)),
    );
    expect(decoded).toBe("recruiter:pässword");
  });

  it("sends only the filters that are set, trimmed", async () => {
    const fetch = mockFetch(json({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0, hasNext: false }));

    await client.search({
      filters: { ...FILTERS, q: "  java dev ", statuses: ["NEW", "HIRED"], skills: "java, kafka", skillMatch: "ANY" },
      page: 2,
      size: 10,
      sort: "createdAt,desc",
    });

    const url = new URL(fetch.mock.calls[0]![0] as string, "http://localhost");
    expect(url.pathname).toBe("/api/v1/candidates");
    expect(url.searchParams.get("q")).toBe("java dev");
    expect(url.searchParams.getAll("status")).toEqual(["NEW", "HIRED"]);
    expect(url.searchParams.getAll("skills")).toEqual(["java", "kafka"]);
    expect(url.searchParams.get("skillMatch")).toBe("ANY");
    expect(url.searchParams.get("page")).toBe("2");
    expect(url.searchParams.has("location")).toBe(false);
  });

  it("turns a problem response into an ApiError with field errors", async () => {
    mockFetch(
      json(
        {
          detail: "Request validation failed",
          code: "VALIDATION_FAILED",
          errors: [{ field: "email", message: "must be a well-formed email address" }],
        },
        400,
      ),
    );

    const error = await client.create({} as never).catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({
      status: 400,
      code: "VALIDATION_FAILED",
      fieldErrors: { email: "must be a well-formed email address" },
    });
  });

  it("reports an unreachable server as status 0", async () => {
    vi.spyOn(globalThis, "fetch").mockRejectedValue(new TypeError("Failed to fetch"));

    await expect(client.me()).rejects.toMatchObject({ status: 0 });
  });
});
