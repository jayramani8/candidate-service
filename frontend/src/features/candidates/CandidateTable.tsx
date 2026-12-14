import type { Candidate } from "../../api/types";
import { formatDate, formatStatus, hueStyle, initials } from "../../utils/format";
import { EditIcon, TrashIcon } from "../../components/ui/Icons";

/** Keeps every row one line high; the rest are listed in the "+N" chip's tooltip. */
const MAX_VISIBLE_SKILLS = 2;

interface Props {
  candidates: Candidate[];
  /** Number shown for the first row, so numbering continues across pages. */
  firstRowNumber: number;
  canWrite: boolean;
  onEdit: (candidate: Candidate) => void;
  onDelete: (candidate: Candidate) => void;
}

export function CandidateTable({ candidates, firstRowNumber, canWrite, onEdit, onDelete }: Props) {
  if (candidates.length === 0) {
    return (
      <div className="card empty">
        <span className="empty-icon" aria-hidden="true">
          🔍
        </span>
        <strong>No candidates found</strong>
        <span>Try removing a filter or searching for something else.</span>
      </div>
    );
  }

  return (
    <div className="card table-wrap">
      <table>
        <thead>
          <tr>
            <th className="row-no">#</th>
            <th>Candidate</th>
            <th>Role</th>
            <th>Location</th>
            <th className="num">Exp.</th>
            <th>Status</th>
            <th>Skills</th>
            <th className="col-added">Added</th>
            {canWrite && <th aria-label="Actions" />}
          </tr>
        </thead>
        <tbody>
          {candidates.map((c, index) => (
            <tr key={c.id}>
              <td className="row-no">{firstRowNumber + index}</td>
              <td>
                <div className="person">
                  <span className="avatar" style={hueStyle(c.email)} aria-hidden="true">
                    {initials(c.firstName, c.lastName)}
                  </span>
                  <div>
                    <div className="name">
                      {c.firstName} {c.lastName}
                    </div>
                    <div className="muted small">{c.email}</div>
                  </div>
                </div>
              </td>
              <td>
                <div className="role">{c.currentTitle ?? "—"}</div>
                {c.currentCompany && <div className="muted small">{c.currentCompany}</div>}
              </td>
              <td>{c.location ?? <span className="muted">—</span>}</td>
              <td className="num">
                <span className="exp">{c.yearsOfExperience}y</span>
              </td>
              <td>
                <span className={`badge status-${c.status.toLowerCase()}`}>{formatStatus(c.status)}</span>
              </td>
              <td>
                <div className="chips">
                  {c.skills.slice(0, MAX_VISIBLE_SKILLS).map((skill) => (
                    <span key={skill} className="chip" style={hueStyle(skill)}>
                      {skill}
                    </span>
                  ))}
                  {c.skills.length > MAX_VISIBLE_SKILLS && (
                    <span className="chip chip-more" title={c.skills.slice(MAX_VISIBLE_SKILLS).join(", ")}>
                      +{c.skills.length - MAX_VISIBLE_SKILLS}
                    </span>
                  )}
                </div>
              </td>
              <td className="nowrap muted col-added">{formatDate(c.createdAt)}</td>
              {canWrite && (
                <td className="actions">
                  <button
                    className="btn btn-icon btn-soft"
                    onClick={() => onEdit(c)}
                    aria-label={`Edit ${c.firstName} ${c.lastName}`}
                    title="Edit"
                  >
                    <EditIcon />
                  </button>
                  <button
                    className="btn btn-icon btn-danger"
                    onClick={() => onDelete(c)}
                    aria-label={`Delete ${c.firstName} ${c.lastName}`}
                    title="Delete"
                  >
                    <TrashIcon />
                  </button>
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
