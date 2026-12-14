import { describe, expect, it } from "vitest";
import { EMPTY_FILTERS, filterProblem, parseSkills } from "./filters";

describe("parseSkills", () => {
  it("splits on commas, trims and drops empty entries", () => {
    expect(parseSkills(" java, ,Spring Boot ,")).toEqual(["java", "Spring Boot"]);
  });

  it("returns an empty list for blank input", () => {
    expect(parseSkills("   ")).toEqual([]);
  });
});

describe("filterProblem", () => {
  const withFilters = (overrides: Partial<typeof EMPTY_FILTERS>) => ({ ...EMPTY_FILTERS, ...overrides });

  it("accepts empty filters", () => {
    expect(filterProblem(EMPTY_FILTERS)).toBeNull();
  });

  it("accepts a valid experience range, including equal bounds", () => {
    expect(filterProblem(withFilters({ minExperience: "3", maxExperience: "3" }))).toBeNull();
  });

  it("rejects min greater than max", () => {
    expect(filterProblem(withFilters({ minExperience: "10", maxExperience: "5" }))).toMatch(/greater than max/);
  });

  it.each(["-1", "61", "2.5"])("rejects experience %s", (years) => {
    expect(filterProblem(withFilters({ minExperience: years }))).toMatch(/whole number from 0 to 60/);
  });

  it("rejects more than 20 skills", () => {
    const skills = Array.from({ length: 21 }, (_, i) => `skill${i}`).join(",");
    expect(filterProblem(withFilters({ skills }))).toMatch(/at most 20 skills/);
  });

  it("rejects a skill longer than 50 characters", () => {
    expect(filterProblem(withFilters({ skills: "x".repeat(51) }))).toMatch(/at most 50 characters/);
  });
});
