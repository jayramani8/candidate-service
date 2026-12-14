import { ApiClient } from "./client";
import type { CurrentUser } from "./types";

/** A signed-in user together with the API client that carries their credentials. */
export interface Session {
  client: ApiClient;
  user: CurrentUser;
}

/**
 * Keeps the login for the current browser tab only (sessionStorage), so a page refresh does not sign the
 * user out, while closing the tab or signing out does. It is never written to localStorage, so it is not
 * shared with other tabs or kept after the browser closes.
 *
 * Trade-off: the stored value is the HTTP Basic header, which script injected into the page (XSS) could read.
 * React escapes all rendered text and the app renders no raw HTML, which keeps that risk low for this demo;
 * production would use a short-lived token or an HttpOnly session cookie from an identity provider instead.
 */
const KEY = "candidate-hub.session";

export function storeSession(client: ApiClient): void {
  try {
    sessionStorage.setItem(KEY, client.authHeader);
  } catch {
    // Storage unavailable (e.g. blocked): the session simply won't survive a refresh.
  }
}

export function restoreClient(): ApiClient | null {
  try {
    const header = sessionStorage.getItem(KEY);
    return header ? ApiClient.fromAuthHeader(header) : null;
  } catch {
    return null;
  }
}

export function clearSession(): void {
  try {
    sessionStorage.removeItem(KEY);
  } catch {
    // Nothing stored, nothing to clear.
  }
}
