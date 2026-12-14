import type { SearchFilters } from "../../api/types";

/** Filter state helpers shared by the filter panel, the active-filter chips, the stats cards and the page. */

export const EMPTY_FILTERS: SearchFilters = {
  q: "",
  statuses: [],
  skills: "",
  skillMatch: "ALL",
  location: "",
  company: "",
  minExperience: "",
  maxExperience: "",
};

// Mirror the backend's limits on GET /candidates (CandidateSearchParams), so bad input never reaches it.
const EXPERIENCE_MAX = 60;
const SKILLS_MAX = 20;
const SKILL_LENGTH_MAX = 50;

export function parseSkills(skills: string): string[] {
  return skills
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
}

/** Why these filters cannot be searched, or null when they are valid. */
export function filterProblem(filters: SearchFilters): string | null {
  const validYears = (text: string) => {
    if (text === "") return true;
    const n = Number(text);
    return Number.isInteger(n) && n >= 0 && n <= EXPERIENCE_MAX;
  };
  if (!validYears(filters.minExperience) || !validYears(filters.maxExperience)) {
    return `Experience must be a whole number from 0 to ${EXPERIENCE_MAX}.`;
  }
  if (
    filters.minExperience !== "" &&
    filters.maxExperience !== "" &&
    Number(filters.minExperience) > Number(filters.maxExperience)
  ) {
    return "Min experience must not be greater than max.";
  }
  const skills = parseSkills(filters.skills);
  if (skills.length > SKILLS_MAX) {
    return `Search for at most ${SKILLS_MAX} skills.`;
  }
  if (skills.some((skill) => skill.length > SKILL_LENGTH_MAX)) {
    return `Each skill must be at most ${SKILL_LENGTH_MAX} characters.`;
  }
  return null;
}
