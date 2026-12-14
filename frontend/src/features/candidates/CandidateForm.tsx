import { useEffect, useRef, useState, type FormEvent, type ReactNode } from "react";
import { ApiError, type ApiClient } from "../../api/client";
import { STATUSES, type Candidate, type CandidateInput, type CandidateStatus } from "../../api/types";
import { formatStatus } from "../../utils/format";
import { Select } from "../../components/ui/Select";

const STATUS_OPTIONS = STATUSES.map((status) => ({
  value: status,
  label: formatStatus(status),
  dotClass: `status-${status.toLowerCase()}`,
}));

interface Props {
  client: ApiClient;
  /** Candidate to edit, or null to create a new one. */
  candidate: Candidate | null;
  onSaved: (saved: Candidate, created: boolean) => void;
  onCancel: () => void;
  onUnauthorized: () => void;
}

/** Form state keeps every field as text; conversion to the API shape happens once, on submit. */
interface FormValues {
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  currentTitle: string;
  currentCompany: string;
  location: string;
  yearsOfExperience: string;
  status: CandidateStatus;
  skills: string;
}

function toFormValues(candidate: Candidate | null): FormValues {
  return {
    firstName: candidate?.firstName ?? "",
    lastName: candidate?.lastName ?? "",
    email: candidate?.email ?? "",
    phone: candidate?.phone ?? "",
    currentTitle: candidate?.currentTitle ?? "",
    currentCompany: candidate?.currentCompany ?? "",
    location: candidate?.location ?? "",
    yearsOfExperience: candidate ? String(candidate.yearsOfExperience) : "",
    status: candidate?.status ?? "NEW",
    skills: candidate?.skills.join(", ") ?? "",
  };
}

function toInput(values: FormValues): CandidateInput {
  const optional = (text: string) => (text.trim() === "" ? null : text.trim());
  return {
    firstName: values.firstName.trim(),
    lastName: values.lastName.trim(),
    email: values.email.trim(),
    phone: optional(values.phone),
    currentTitle: optional(values.currentTitle),
    currentCompany: optional(values.currentCompany),
    location: optional(values.location),
    yearsOfExperience: Number(values.yearsOfExperience),
    status: values.status,
    skills: values.skills
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean),
  };
}

export function CandidateForm({ client, candidate, onSaved, onCancel, onUnauthorized }: Props) {
  const isEdit = candidate !== null;
  const [values, setValues] = useState<FormValues>(() => toFormValues(candidate));
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [conflict, setConflict] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const dialogRef = useRef<HTMLDialogElement>(null);

  // A native <dialog> gives focus trapping, Esc-to-close and a backdrop for free.
  useEffect(() => {
    dialogRef.current?.showModal();
  }, []);

  function set<K extends keyof FormValues>(key: K, value: FormValues[K]) {
    setValues((current) => ({ ...current, [key]: value }));
    setFieldErrors(({ [key]: _removed, ...rest }) => rest);
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setFormError(null);
    setFieldErrors({});
    try {
      const input = toInput(values);
      const saved = isEdit ? await client.update(candidate.id, input, candidate.version) : await client.create(input);
      onSaved(saved, !isEdit);
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        onUnauthorized();
        return;
      }
      if (e instanceof ApiError && e.code === "DUPLICATE_EMAIL") {
        setFieldErrors({ email: "is already used by another candidate" });
      } else if (e instanceof ApiError) {
        setFieldErrors(e.fieldErrors);
        setConflict(e.code === "VERSION_CONFLICT");
        setFormError(e.message);
      } else {
        setFormError(e instanceof Error ? e.message : "Something went wrong.");
      }
      setSubmitting(false);
    }
  }

  return (
    <dialog ref={dialogRef} className="dialog" onClose={onCancel}>
      <form onSubmit={handleSubmit}>
        <div className="dialog-header">
          <h2>{isEdit ? `Edit ${candidate.firstName} ${candidate.lastName}` : "Add a new candidate"}</h2>
          <p>{isEdit ? "Update the details and save your changes." : "Fields marked * are required."}</p>
        </div>

        <div className="dialog-body">
          {formError && (
            <div className="alert alert-error" role="alert">
              {formError}
              {conflict && (
                <p className="small">
                  Close this form and open the candidate again to see the latest version, then re-apply your changes.
                </p>
              )}
            </div>
          )}

          <div className="grid-2">
            <Field label="First name *" error={fieldErrors.firstName}>
              <input
                value={values.firstName}
                onChange={(e) => set("firstName", e.target.value)}
                required
                maxLength={100}
              />
            </Field>
            <Field label="Last name *" error={fieldErrors.lastName}>
              <input
                value={values.lastName}
                onChange={(e) => set("lastName", e.target.value)}
                required
                maxLength={100}
              />
            </Field>
            <Field label="Email *" error={fieldErrors.email}>
              <input
                type="email"
                value={values.email}
                onChange={(e) => set("email", e.target.value)}
                required
                maxLength={254}
              />
            </Field>
            <Field label="Phone" error={fieldErrors.phone}>
              <input
                type="tel"
                value={values.phone}
                onChange={(e) => set("phone", e.target.value)}
                placeholder="+91 98765 43210"
                maxLength={20}
              />
            </Field>
            <Field label="Current title" error={fieldErrors.currentTitle}>
              <input
                value={values.currentTitle}
                onChange={(e) => set("currentTitle", e.target.value)}
                maxLength={150}
              />
            </Field>
            <Field label="Current company" error={fieldErrors.currentCompany}>
              <input
                value={values.currentCompany}
                onChange={(e) => set("currentCompany", e.target.value)}
                maxLength={150}
              />
            </Field>
            <Field label="Location" error={fieldErrors.location}>
              <input value={values.location} onChange={(e) => set("location", e.target.value)} maxLength={100} />
            </Field>
            <Field label="Years of experience *" error={fieldErrors.yearsOfExperience}>
              <input
                type="number"
                min={0}
                max={60}
                step={1}
                value={values.yearsOfExperience}
                onChange={(e) => set("yearsOfExperience", e.target.value)}
                required
              />
            </Field>
            <div className={fieldErrors.status ? "field has-error" : "field"}>
              <span id="status-field-label">Status</span>
              <Select
                value={values.status}
                options={STATUS_OPTIONS}
                onChange={(status) => set("status", status)}
                labelledBy="status-field-label"
              />
              {fieldErrors.status && <span className="field-error">{fieldErrors.status}</span>}
            </div>
            <Field label="Skills (comma separated)" error={skillsError(fieldErrors)}>
              <input
                value={values.skills}
                onChange={(e) => set("skills", e.target.value)}
                placeholder="Java, Spring Boot"
              />
            </Field>
          </div>
        </div>

        <div className="dialog-actions">
          <button type="button" className="btn" onClick={onCancel} disabled={submitting}>
            Cancel
          </button>
          <button type="submit" className="btn btn-primary" disabled={submitting}>
            {submitting ? "Saving…" : isEdit ? "Save changes" : "Add candidate"}
          </button>
        </div>
      </form>
    </dialog>
  );
}

function Field({ label, error, children }: { label: string; error: string | undefined; children: ReactNode }) {
  return (
    <label className={error ? "has-error" : undefined}>
      {label}
      {children}
      {error && <span className="field-error">{error}</span>}
    </label>
  );
}

/** The API reports per-item errors as "skills[2]"; show them all under the single skills input. */
function skillsError(errors: Record<string, string>): string | undefined {
  const messages = Object.entries(errors)
    .filter(([field]) => field === "skills" || field.startsWith("skills["))
    .map(([field, message]) => {
      const index = /^skills\[(\d+)\]$/.exec(field)?.[1];
      return index === undefined ? message : `skill ${Number(index) + 1} ${message}`;
    });
  return messages.length > 0 ? messages.join("; ") : undefined;
}
