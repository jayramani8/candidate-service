import type { CSSProperties } from "react";
import type { CandidateStatus } from "../api/types";

/** "INTERVIEWING" -> "Interviewing" */
export function formatStatus(status: CandidateStatus): string {
  return status.charAt(0) + status.slice(1).toLowerCase();
}

const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "medium" });

export function formatDate(iso: string): string {
  return dateFormat.format(new Date(iso));
}

/** "Priya", "Sharma" -> "PS" */
export function initials(...parts: string[]): string {
  return parts
    .map((part) => part.trim().charAt(0))
    .join("")
    .toUpperCase();
}

/**
 * A stable colour for a piece of text (same name or skill always gets the same colour),
 * exposed as the CSS custom property used by the avatar and chip styles.
 */
export function hueStyle(text: string): CSSProperties {
  let hash = 0;
  for (const char of text) {
    hash = (hash * 31 + char.charCodeAt(0)) | 0;
  }
  return { "--hue": Math.abs(hash) % 360 } as CSSProperties;
}
