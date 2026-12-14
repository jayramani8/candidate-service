import type { SearchFilters } from "../../api/types";
import { EMPTY_FILTERS, parseSkills } from "./filters";
import { formatStatus } from "../../utils/format";
import { CloseIcon } from "../../components/ui/Icons";

interface Props {
  filters: SearchFilters;
  total: number | null;
  loading: boolean;
  onChange: (next: SearchFilters) => void;
}

interface Chip {
  key: string;
  label: string;
  remove: () => SearchFilters;
}

/** Summary line above the table: result count plus one removable chip per active filter. */
export function ActiveFilters({ filters, total, loading, onChange }: Props) {
  const chips: Chip[] = [];
  const f = filters;

  if (f.q.trim()) chips.push({ key: "q", label: `“${f.q.trim()}”`, remove: () => ({ ...f, q: "" }) });
  for (const status of f.statuses) {
    chips.push({
      key: `status-${status}`,
      label: formatStatus(status),
      remove: () => ({ ...f, statuses: f.statuses.filter((s) => s !== status) }),
    });
  }
  const skills = parseSkills(f.skills);
  if (skills.length > 0) {
    const joiner = f.skillMatch === "ALL" ? " + " : " or ";
    chips.push({ key: "skills", label: `Skills: ${skills.join(joiner)}`, remove: () => ({ ...f, skills: "" }) });
  }
  if (f.location.trim())
    chips.push({ key: "location", label: `📍 ${f.location.trim()}`, remove: () => ({ ...f, location: "" }) });
  if (f.company.trim())
    chips.push({ key: "company", label: `🏢 ${f.company.trim()}`, remove: () => ({ ...f, company: "" }) });
  if (f.minExperience !== "" || f.maxExperience !== "") {
    const label =
      f.minExperience !== "" && f.maxExperience !== ""
        ? `${f.minExperience}–${f.maxExperience} yrs`
        : f.minExperience !== ""
          ? `${f.minExperience}+ yrs`
          : `≤ ${f.maxExperience} yrs`;
    chips.push({ key: "exp", label, remove: () => ({ ...f, minExperience: "", maxExperience: "" }) });
  }

  return (
    <div className="active-filters" aria-live="polite">
      <span className="active-count">
        {total !== null && <strong>{total}</strong>} {total === 1 ? "candidate" : "candidates"}
        {chips.length > 0 ? " match" : ""}
        {loading && <span className="spinner" aria-label="Loading" />}
      </span>
      {chips.map((chip) => (
        <span key={chip.key} className="filter-chip">
          {chip.label}
          <button type="button" onClick={() => onChange(chip.remove())} aria-label={`Remove filter ${chip.label}`}>
            <CloseIcon />
          </button>
        </span>
      ))}
      {chips.length > 1 && (
        <button type="button" className="btn btn-small btn-soft" onClick={() => onChange(EMPTY_FILTERS)}>
          Clear all
        </button>
      )}
    </div>
  );
}
