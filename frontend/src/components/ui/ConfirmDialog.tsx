import { useEffect, useRef, useState, type ReactNode } from "react";
import { TrashIcon } from "./Icons";

interface Props {
  title: string;
  message: ReactNode;
  confirmLabel: string;
  /** Runs the action. Resolve to finish (the parent then closes the dialog); reject to show the error here. */
  onConfirm: () => Promise<void>;
  onClose: () => void;
}

/**
 * A styled, accessible confirmation pop-up for destructive actions (replaces window.confirm).
 * Focus starts on "Cancel" so pressing Enter by accident never deletes anything.
 */
export function ConfirmDialog({ title, message, confirmLabel, onConfirm, onClose }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // No close() in a cleanup: unmounting removes the dialog anyway, and an explicit close() fires a "close"
  // event that would be treated as "Cancel" (React runs effects twice in development).
  useEffect(() => {
    if (!dialogRef.current?.open) dialogRef.current?.showModal();
  }, []);

  async function confirm() {
    setBusy(true);
    setError(null);
    try {
      await onConfirm();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Something went wrong. Please try again.");
      setBusy(false);
    }
  }

  return (
    <dialog
      ref={dialogRef}
      className="dialog confirm-dialog"
      aria-labelledby="confirm-title"
      aria-describedby="confirm-message"
      // Esc while the request is running would hide the outcome, so ignore it until it finishes.
      onCancel={(e) => busy && e.preventDefault()}
      onClose={onClose}
      // Clicking the dimmed backdrop (the dialog element itself, outside the panel) cancels.
      onClick={(e) => e.target === e.currentTarget && !busy && onClose()}
    >
      <div className="confirm-body">
        <span className="confirm-icon" aria-hidden="true">
          <TrashIcon />
        </span>
        <h2 id="confirm-title">{title}</h2>
        <div id="confirm-message" className="confirm-message">
          {message}
        </div>
        {error && (
          <div className="alert alert-error" role="alert">
            {error}
          </div>
        )}
      </div>
      <div className="confirm-actions">
        <button type="button" className="btn" onClick={onClose} disabled={busy} autoFocus>
          Cancel
        </button>
        <button type="button" className="btn btn-solid-danger" onClick={confirm} disabled={busy}>
          {busy ? "Deleting…" : confirmLabel}
        </button>
      </div>
    </dialog>
  );
}
