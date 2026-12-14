import { useCallback, useEffect, useMemo, useState } from "react";
import { ApiError } from "../../api/client";
import type { Candidate, CandidateStatus, Page, SearchFilters } from "../../api/types";
import type { Session } from "../../api/session";
import { useDebouncedValue } from "../../hooks/useDebouncedValue";
import { CandidateFilters } from "./CandidateFilters";
import { EMPTY_FILTERS, filterProblem } from "./filters";
import { CandidateForm } from "./CandidateForm";
import { CandidateTable } from "./CandidateTable";
import { DEFAULT_PAGE_SIZE, Pagination } from "../../components/ui/Pagination";
import { Select } from "../../components/ui/Select";
import { ConfirmDialog } from "../../components/ui/ConfirmDialog";
import { ThemeToggle } from "../../components/ui/ThemeToggle";
import { StatsCards } from "./StatsCards";
import { ActiveFilters } from "./ActiveFilters";
import { PlusIcon, SearchIcon } from "../../components/ui/Icons";
import { hueStyle, initials } from "../../utils/format";

interface Props {
  session: Session;
  onLogout: () => void;
}

type Editor = { mode: "create" } | { mode: "edit"; candidate: Candidate } | null;

const SORT_OPTIONS = [
  { value: "createdAt,desc", label: "Newest first" },
  { value: "createdAt,asc", label: "Oldest first" },
  { value: "lastName,asc", label: "Last name A–Z" },
  { value: "yearsOfExperience,desc", label: "Most experience" },
  { value: "yearsOfExperience,asc", label: "Least experience" },
  { value: "updatedAt,desc", label: "Recently updated" },
] as const;

export function CandidatesPage({ session, onLogout }: Props) {
  const { client, user } = session;
  const canWrite = user.roles.includes("RECRUITER");

  const [filters, setFilters] = useState<SearchFilters>(EMPTY_FILTERS);
  const [sort, setSort] = useState("createdAt,desc");
  const [page, setPage] = useState(0);
  const [pendingDelete, setPendingDelete] = useState<Candidate | null>(null);
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE);
  const [result, setResult] = useState<Page<Candidate> | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [editor, setEditor] = useState<Editor>(null);
  const [reloadToken, setReloadToken] = useState(0);

  const debouncedFilters = useDebouncedValue(filters);

  // Go back to the first page in the same render that the debounced filters arrive, so the search
  // effect sees the new filters and page 0 together (resetting earlier would first fetch page 0 of
  // the old filters, a wasted request that briefly shows the wrong rows).
  const [pagedFilters, setPagedFilters] = useState(debouncedFilters);
  if (pagedFilters !== debouncedFilters) {
    setPagedFilters(debouncedFilters);
    setPage(0);
  }

  /** Any 401 means the credentials no longer work: return to the login screen. */
  const handleError = useCallback(
    (e: unknown) => {
      if (e instanceof ApiError && e.status === 401) {
        onLogout();
        return;
      }
      setError(describe(e));
    },
    [onLogout],
  );

  // Invalid filters would only get a 400, so they are never sent; the filter panel explains the problem.
  const filterError = filterProblem(debouncedFilters);

  // One object per search to run. reloadToken is part of it so a reload is a new request.
  const request = useMemo(
    () => ({ filters: debouncedFilters, page, size: pageSize, sort, reloadToken }),
    [debouncedFilters, page, pageSize, sort, reloadToken],
  );
  // The request whose outcome (rows or error) is on screen; loading means it is not the current one.
  const [settledRequest, setSettledRequest] = useState<typeof request | null>(null);
  const loading = filterError === null && settledRequest !== request;

  useEffect(() => {
    if (filterError !== null) return;
    // Abort the previous request so a slow, outdated response can never overwrite newer results.
    const controller = new AbortController();
    client
      .search(request, controller.signal)
      .then((page) => {
        setResult(page);
        setError(null);
      })
      .catch((e: unknown) => {
        if (controller.signal.aborted) return;
        // Drop the old rows so the table never shows results that do not match the visible filters.
        setResult(null);
        handleError(e);
      })
      .finally(() => {
        if (!controller.signal.aborted) setSettledRequest(request);
      });
    return () => controller.abort();
  }, [client, request, filterError, handleError]);

  const visibleResult = filterError === null ? result : null;
  const visibleError = filterError !== null ? `${filterError} Fix the filters to see results.` : loading ? null : error;

  /** The page is reset once the debounced filters change (see above), not here. */
  function changeFilters(next: SearchFilters) {
    setFilters(next);
  }

  function changeSort(next: string) {
    setSort(next);
    setPage(0);
  }

  function changePageSize(next: number) {
    setPageSize(next);
    setPage(0);
  }

  /** Called from the confirmation pop-up. Throwing keeps the pop-up open and shows the message there. */
  async function deleteCandidate(candidate: Candidate) {
    const name = `${candidate.firstName} ${candidate.lastName}`;
    try {
      await client.delete(candidate.id);
      setNotice(`${name} was deleted.`);
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        handleError(e);
        return;
      }
      // Already deleted by someone else: the goal is reached, just refresh the list.
      if (!(e instanceof ApiError && e.status === 404)) {
        throw new Error(describe(e));
      }
      setNotice(`${name} had already been deleted.`);
    }
    setPendingDelete(null);
    // Deleting the last row of a page would leave an empty page: step back one.
    if (result && result.content.length === 1 && page > 0) {
      setPage(page - 1);
    }
    // Always reload, so the stats cards refresh too (they only listen to reloadToken).
    setReloadToken((t) => t + 1);
  }

  function handleSaved(saved: Candidate, created: boolean) {
    setEditor(null);
    setNotice(`${saved.firstName} ${saved.lastName} was ${created ? "added" : "updated"}.`);
    setReloadToken((t) => t + 1);
  }

  return (
    <div className="layout">
      <header className="topbar">
        <div className="topbar-row">
          <div className="brand">
            <span className="brand-mark">C</span>
            <span className="brand-name">CandidateHub</span>
          </div>
          <div className="topbar-right">
            <div className="user-chip">
              <span className="avatar" style={hueStyle(user.username)}>
                {initials(user.username)}
              </span>
              <div>
                <strong>{user.username}</strong>
                <span>{canWrite ? "Recruiter" : "Viewer · read only"}</span>
              </div>
            </div>
            <ThemeToggle variant="ghost" />
            <button className="btn btn-ghost" onClick={onLogout}>
              Sign out
            </button>
          </div>
        </div>
        <div className="hero-title">
          <h1>Candidates</h1>
          <p>Search, filter and manage your talent pool.</p>
        </div>
      </header>

      <div className="content">
        <StatsCards
          client={client}
          reloadToken={reloadToken}
          activeStatuses={filters.statuses}
          onSelect={(statuses: CandidateStatus[]) => changeFilters({ ...filters, statuses })}
        />

        <aside className="card filters">
          <CandidateFilters value={filters} onChange={changeFilters} />
        </aside>

        <main className="results">
          <div className="card results-toolbar">
            <label className="search-box">
              <SearchIcon />
              <input
                type="search"
                placeholder="Search by name, email, title or company…"
                aria-label="Search candidates"
                value={filters.q}
                maxLength={100}
                onChange={(e) => changeFilters({ ...filters, q: e.target.value })}
              />
            </label>
            <div className="toolbar-actions">
              <div className="inline">
                <span id="sort-label">Sort</span>
                <Select value={sort} options={SORT_OPTIONS} onChange={changeSort} labelledBy="sort-label" />
              </div>
              {canWrite && (
                <button className="btn btn-primary" onClick={() => setEditor({ mode: "create" })}>
                  <PlusIcon /> Add candidate
                </button>
              )}
            </div>
          </div>

          <ActiveFilters
            filters={filters}
            total={visibleResult?.totalElements ?? null}
            loading={loading}
            onChange={changeFilters}
          />

          {notice && (
            <div className="alert alert-success" role="status">
              {notice}
              <button className="link" onClick={() => setNotice(null)} aria-label="Dismiss">
                ×
              </button>
            </div>
          )}
          {visibleError && (
            <div className="alert alert-error" role="alert">
              {visibleError}
            </div>
          )}

          {visibleResult && (
            <>
              <CandidateTable
                candidates={visibleResult.content}
                firstRowNumber={visibleResult.page * visibleResult.size + 1}
                canWrite={canWrite}
                onEdit={(candidate) => setEditor({ mode: "edit", candidate })}
                onDelete={setPendingDelete}
              />
              <Pagination
                page={visibleResult.page}
                pageSize={pageSize}
                totalPages={visibleResult.totalPages}
                totalElements={visibleResult.totalElements}
                onPageChange={setPage}
                onPageSizeChange={changePageSize}
              />
            </>
          )}
        </main>
      </div>

      {pendingDelete && (
        <ConfirmDialog
          title="Delete candidate?"
          message={
            <>
              <strong>
                {pendingDelete.firstName} {pendingDelete.lastName}
              </strong>{" "}
              <span className="muted">({pendingDelete.email})</span> will be permanently removed. This cannot be undone.
            </>
          }
          confirmLabel="Delete"
          onConfirm={() => deleteCandidate(pendingDelete)}
          onClose={() => setPendingDelete(null)}
        />
      )}
      {editor && (
        <CandidateForm
          client={client}
          candidate={editor.mode === "edit" ? editor.candidate : null}
          onSaved={handleSaved}
          onCancel={() => {
            setEditor(null);
            // Refresh so the list (and the version used by the next edit) reflects changes made by others.
            setReloadToken((t) => t + 1);
          }}
          onUnauthorized={onLogout}
        />
      )}
    </div>
  );
}

function describe(error: unknown): string {
  if (error instanceof ApiError) {
    const fields = Object.entries(error.fieldErrors).map(([field, message]) => `${field} ${message}`);
    return fields.length > 0 ? `${error.message}: ${fields.join("; ")}` : error.message;
  }
  return error instanceof Error ? error.message : "Something went wrong.";
}
