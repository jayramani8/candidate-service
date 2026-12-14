import { Select } from "./Select";

/** Page sizes offered to the user; the backend caps size at 100. */
const PAGE_SIZES = [5, 10, 20, 50, 100] as const;
export const DEFAULT_PAGE_SIZE = 10;
const PAGE_SIZE_OPTIONS = PAGE_SIZES.map((size) => ({ value: size as number, label: String(size) }));

interface Props {
  page: number;
  pageSize: number;
  totalPages: number;
  totalElements: number;
  onPageChange: (page: number) => void;
  onPageSizeChange: (size: number) => void;
}

export function Pagination({ page, pageSize, totalPages, totalElements, onPageChange, onPageSizeChange }: Props) {
  if (totalElements === 0) {
    return null;
  }
  const from = page * pageSize + 1;
  const to = Math.min(totalElements, from + pageSize - 1);

  return (
    <nav className="card pagination" aria-label="Pagination">
      <div className="inline page-size">
        <span id="rows-per-page-label">Rows per page</span>
        <Select
          value={pageSize}
          options={PAGE_SIZE_OPTIONS}
          onChange={onPageSizeChange}
          labelledBy="rows-per-page-label"
          className="select-compact"
        />
      </div>

      <span className="muted">
        Showing <strong>{from}</strong>–<strong>{to}</strong> of <strong>{totalElements}</strong>
      </span>

      <div className="page-nav">
        <button className="btn btn-small" disabled={page === 0} onClick={() => onPageChange(page - 1)}>
          ← Previous
        </button>
        <span className="muted nowrap">
          Page {page + 1} of {Math.max(totalPages, 1)}
        </span>
        <button className="btn btn-small" disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)}>
          Next →
        </button>
      </div>
    </nav>
  );
}
