import { useState, type FormEvent } from "react";
import { ApiClient, ApiError } from "../../api/client";
import type { Session } from "../../api/session";
import { ThemeToggle } from "../../components/ui/ThemeToggle";

interface Props {
  onLogin: (session: Session) => void;
  /** Shown on open, e.g. when a saved session could not be restored because the server is unreachable. */
  initialError?: string | null;
}

export function LoginForm({ onLogin, initialError = null }: Props) {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(initialError);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    const client = ApiClient.fromCredentials({ username: username.trim(), password });
    try {
      const user = await client.me();
      onLogin({ client, user });
    } catch (e) {
      setError(e instanceof ApiError && e.status === 401 ? "Wrong username or password." : messageOf(e));
      setSubmitting(false);
    }
  }

  return (
    <main className="login">
      <section className="login-hero">
        <div className="brand">
          <span className="brand-mark">C</span>
          <span className="brand-name">CandidateHub</span>
        </div>
        <div>
          <h2>Find the right people, faster.</h2>
          <p>Keep every candidate in one place, then search and filter your talent pool in seconds.</p>
          <ul className="feature-list">
            <li>Search by name, email, title or company</li>
            <li>Combine filters for skills, status, location and experience</li>
            <li>Safe editing: concurrent changes are never lost</li>
          </ul>
        </div>
        <span className="small">Candidate management demo</span>
      </section>

      <section className="login-panel">
        <ThemeToggle />
        <form className="card login-card" onSubmit={handleSubmit}>
          <div>
            <h2>Welcome back</h2>
            <p className="muted">Sign in to manage candidates.</p>
          </div>
          {error && (
            <div className="alert alert-error" role="alert">
              {error}
            </div>
          )}
          <label>
            Username
            <input
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              autoComplete="username"
              required
              autoFocus
            />
          </label>
          <label>
            Password
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              required
            />
          </label>
          <button type="submit" className="btn btn-primary" disabled={submitting}>
            {submitting ? "Signing in…" : "Sign in"}
          </button>
          <p className="hint">
            Demo accounts
            <br />
            <code>recruiter / recruiter-pass</code> full access
            <br />
            <code>viewer / viewer-pass</code> read only
          </p>
        </form>
      </section>
    </main>
  );
}

function messageOf(error: unknown): string {
  return error instanceof Error ? error.message : "Something went wrong.";
}
