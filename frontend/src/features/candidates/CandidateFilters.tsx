import { STATUSES, type CandidateStatus, type SearchFilters } from "../../api/types";
import { formatStatus } from "../../utils/format";
import { EMPTY_FILTERS, filterProblem } from "./filters";

interface Props {
  value: SearchFilters;
  onChange: (next: SearchFilters) => void;
}

export function CandidateFilters({ value, onChange }: Props) {
  function set<K extends keyof SearchFilters>(key: K, next: SearchFilters[K]) {
    onChange({ ...value, [key]: next });
  }

  function toggleStatus(status: CandidateStatus) {
    set(
      "statuses",
      value.statuses.includes(status) ? value.statuses.filter((s) => s !== status) : [...value.statuses, status],
    );
  }

  const problem = filterProblem(value);
  const isFiltered = JSON.stringify(value) !== JSON.stringify(EMPTY_FILTERS);

  return (
    <form className="filter-form" onSubmit={(e) => e.preventDefault()} role="search">
      <div className="filters-title">
        Filters
        {isFiltered && (
          <button type="button" className="btn btn-small btn-soft" onClick={() => onChange(EMPTY_FILTERS)}>
            Clear all
          </button>
        )}
      </div>

      <fieldset>
        <legend>Status</legend>
        <div className="status-toggles">
          {STATUSES.map((status) => {
            const on = value.statuses.includes(status);
            return (
              <label key={status} className={`status-toggle status-${status.toLowerCase()}${on ? " on" : ""}`}>
                <input type="checkbox" checked={on} onChange={() => toggleStatus(status)} />
                {formatStatus(status)}
              </label>
            );
          })}
        </div>
      </fieldset>

      <label>
        Skills
        <input placeholder="java, kafka" value={value.skills} onChange={(e) => set("skills", e.target.value)} />
      </label>
      <div className="segmented" role="radiogroup" aria-label="Skill match">
        {(["ALL", "ANY"] as const).map((mode) => (
          <label key={mode} className={value.skillMatch === mode ? "active" : ""}>
            <input
              type="radio"
              name="skillMatch"
              checked={value.skillMatch === mode}
              onChange={() => set("skillMatch", mode)}
            />
            {mode === "ALL" ? "Has all skills" : "Has any skill"}
          </label>
        ))}
      </div>

      <label>
        Location
        <input
          placeholder="e.g. Pune"
          value={value.location}
          maxLength={100}
          onChange={(e) => set("location", e.target.value)}
        />
      </label>
      <label>
        Company
        <input
          placeholder="e.g. Acme"
          value={value.company}
          maxLength={150}
          onChange={(e) => set("company", e.target.value)}
        />
      </label>

      <fieldset>
        <legend>Experience (years)</legend>
        <div className="row">
          <input
            type="number"
            min={0}
            max={60}
            placeholder="Min"
            aria-label="Minimum years of experience"
            value={value.minExperience}
            onChange={(e) => set("minExperience", e.target.value)}
          />
          <input
            type="number"
            min={0}
            max={60}
            placeholder="Max"
            aria-label="Maximum years of experience"
            value={value.maxExperience}
            onChange={(e) => set("maxExperience", e.target.value)}
          />
        </div>
      </fieldset>
      {problem && (
        <p className="field-error" role="alert">
          {problem}
        </p>
      )}
    </form>
  );
}
