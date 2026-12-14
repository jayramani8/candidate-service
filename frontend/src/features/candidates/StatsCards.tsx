import { useEffect, useState, type ReactNode } from "react";
import type { ApiClient } from "../../api/client";
import type { CandidateStatus } from "../../api/types";
import { EMPTY_FILTERS } from "./filters";
import { AwardIcon, PipelineIcon, SendIcon, UsersIcon } from "../../components/ui/Icons";

interface Stat {
  key: string;
  label: string;
  hint: string;
  statuses: CandidateStatus[];
  tone: string;
  icon: ReactNode;
}

const STATS: Stat[] = [
  {
    key: "total",
    label: "Total candidates",
    hint: "Everyone in the talent pool",
    statuses: [],
    tone: "indigo",
    icon: <UsersIcon />,
  },
  {
    key: "pipeline",
    label: "In pipeline",
    hint: "New, screening or interviewing",
    statuses: ["NEW", "SCREENING", "INTERVIEWING"],
    tone: "sky",
    icon: <PipelineIcon />,
  },
  {
    key: "offered",
    label: "Offers out",
    hint: "Waiting for an answer",
    statuses: ["OFFERED"],
    tone: "violet",
    icon: <SendIcon />,
  },
  {
    key: "hired",
    label: "Hired",
    hint: "Successfully placed",
    statuses: ["HIRED"],
    tone: "emerald",
    icon: <AwardIcon />,
  },
];

interface Props {
  client: ApiClient;
  /** Changes whenever candidates are added, edited or deleted, so the counts refresh. */
  reloadToken: number;
  /** Statuses currently filtered on, to highlight the matching card. */
  activeStatuses: CandidateStatus[];
  onSelect: (statuses: CandidateStatus[]) => void;
}

/**
 * Pipeline summary. Each count is a size=1 search, so only the total is transferred (no candidate data),
 * and the four requests run in parallel.
 */
export function StatsCards({ client, reloadToken, activeStatuses, onSelect }: Props) {
  const [counts, setCounts] = useState<Record<string, number> | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all(
      STATS.map((stat) =>
        client
          .search(
            { filters: { ...EMPTY_FILTERS, statuses: stat.statuses }, page: 0, size: 1, sort: "createdAt,desc" },
            controller.signal,
          )
          .then((page) => [stat.key, page.totalElements] as const),
      ),
    )
      .then((entries) => setCounts(Object.fromEntries(entries)))
      // The summary is a nice-to-have: if it fails, the list (which reports errors itself) still works.
      .catch(() => {
        if (!controller.signal.aborted) setCounts(null);
      });
    return () => controller.abort();
  }, [client, reloadToken]);

  const activeKey = [...activeStatuses].sort().join();
  const total = counts?.total ?? 0;

  return (
    <section className="stats" aria-label="Pipeline summary">
      {STATS.map((stat) => {
        const count = counts?.[stat.key];
        const selected = activeKey === [...stat.statuses].sort().join();
        const share =
          stat.statuses.length > 0 && total > 0 && count !== undefined ? Math.round((count / total) * 100) : null;
        return (
          <button
            key={stat.key}
            type="button"
            className={`card stat stat-${stat.tone}${selected ? " selected" : ""}`}
            onClick={() => onSelect(stat.statuses)}
            aria-pressed={selected}
            title={stat.statuses.length > 0 ? `Show only: ${stat.hint.toLowerCase()}` : "Show all candidates"}
          >
            <span className="stat-icon">{stat.icon}</span>
            <span className="stat-text">
              <span className="stat-label">{stat.label}</span>
              <span className="stat-value">{count ?? "–"}</span>
              <span className="stat-hint">{share !== null ? `${share}% of all candidates` : stat.hint}</span>
            </span>
          </button>
        );
      })}
    </section>
  );
}
