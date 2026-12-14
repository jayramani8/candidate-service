import { useCallback, useEffect, useState } from "react";
import { ApiError } from "./api/client";
import { clearSession, restoreClient, storeSession, type Session } from "./api/session";
import { LoginForm } from "./features/auth/LoginForm";
import { CandidatesPage } from "./features/candidates/CandidatesPage";

export function App() {
  const [session, setSession] = useState<Session | null>(null);
  // True while a login saved before a page refresh is being checked with the server.
  const [restoring, setRestoring] = useState(() => restoreClient() !== null);
  const [restoreError, setRestoreError] = useState<string | null>(null);

  useEffect(() => {
    const client = restoreClient();
    if (!client) return;
    const controller = new AbortController();
    // Re-check the saved login: the password may have changed or the user been removed since.
    client
      .me(controller.signal)
      .then((user) => setSession({ client, user }))
      .catch((e: unknown) => {
        if (controller.signal.aborted) return;
        clearSession();
        if (!(e instanceof ApiError && e.status === 401)) {
          setRestoreError(e instanceof Error ? e.message : "Could not restore your session.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setRestoring(false);
      });
    return () => controller.abort();
  }, []);

  const login = useCallback((next: Session) => {
    storeSession(next.client);
    setRestoreError(null);
    setSession(next);
  }, []);

  const logout = useCallback(() => {
    clearSession();
    setSession(null);
  }, []);

  if (restoring) {
    return (
      <main className="restoring" aria-busy="true">
        <span className="spinner spinner-lg" aria-label="Restoring your session" />
      </main>
    );
  }
  if (!session) {
    return <LoginForm onLogin={login} initialError={restoreError} />;
  }
  return <CandidatesPage session={session} onLogout={logout} />;
}
