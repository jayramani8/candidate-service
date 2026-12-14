import { useEffect, useState } from "react";
import { MoonIcon, SunIcon } from "./Icons";

export type Theme = "light" | "dark";

const STORAGE_KEY = "theme";

/** The theme already applied by the inline script in index.html (saved choice, else system setting). */
function currentTheme(): Theme {
  return document.documentElement.dataset.theme === "dark" ? "dark" : "light";
}

interface Props {
  /** "ghost" for use on the coloured header, "default" on plain backgrounds. */
  variant?: "ghost" | "default";
}

export function ThemeToggle({ variant = "default" }: Props) {
  const [theme, setTheme] = useState<Theme>(currentTheme);

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
  }, [theme]);

  function toggle() {
    const next: Theme = theme === "dark" ? "light" : "dark";
    setTheme(next);
    try {
      localStorage.setItem(STORAGE_KEY, next);
    } catch {
      // Storage can be unavailable (e.g. private mode); the theme still applies for this visit.
    }
  }

  const label = theme === "dark" ? "Switch to light mode" : "Switch to dark mode";
  return (
    <button
      type="button"
      className={`btn theme-toggle${variant === "ghost" ? " btn-ghost" : ""}`}
      onClick={toggle}
      aria-label={label}
      title={label}
    >
      {theme === "dark" ? <SunIcon /> : <MoonIcon />}
    </button>
  );
}
