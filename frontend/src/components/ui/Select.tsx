import { useEffect, useId, useRef, useState, type KeyboardEvent } from "react";

export interface SelectOption<T extends string | number> {
  value: T;
  label: string;
  /** Optional class for a coloured dot before the label (e.g. "status-hired"). */
  dotClass?: string;
}

interface Props<T extends string | number> {
  value: T;
  options: readonly SelectOption<T>[];
  onChange: (value: T) => void;
  /** Accessible name; use labelledBy instead when a visible label exists. */
  ariaLabel?: string;
  labelledBy?: string;
  className?: string;
}

const MENU_MAX_HEIGHT = 280;

/**
 * A styled single-select dropdown that replaces the native <select>.
 * Keeps keyboard focus on the trigger button and follows the WAI-ARIA "select-only combobox" pattern:
 * ↑/↓/Home/End move, Enter/Space pick, Esc/Tab close, typing a letter jumps to a matching option.
 */
export function Select<T extends string | number>({
  value,
  options,
  onChange,
  ariaLabel,
  labelledBy,
  className,
}: Props<T>) {
  const id = useId();
  const rootRef = useRef<HTMLDivElement>(null);
  const listRef = useRef<HTMLUListElement>(null);
  const [open, setOpen] = useState(false);
  const [dropUp, setDropUp] = useState(false);
  const selectedIndex = Math.max(
    0,
    options.findIndex((o) => o.value === value),
  );
  const [activeIndex, setActiveIndex] = useState(selectedIndex);
  const selected = options[selectedIndex];

  // Close when clicking anywhere outside the component.
  useEffect(() => {
    if (!open) return;
    function onPointerDown(event: PointerEvent) {
      if (!rootRef.current?.contains(event.target as Node)) setOpen(false);
    }
    document.addEventListener("pointerdown", onPointerDown);
    return () => document.removeEventListener("pointerdown", onPointerDown);
  }, [open]);

  // Inside a modal <dialog>, Esc also fires the dialog's "cancel" event, which would close the whole dialog.
  // When that Esc was used to close this menu, cancel it. (A ref, because the menu has already closed by then.)
  const escapeClosedMenu = useRef(false);
  useEffect(() => {
    const dialog = rootRef.current?.closest("dialog");
    if (!dialog) return;
    function onDialogCancel(event: Event) {
      if (escapeClosedMenu.current) {
        escapeClosedMenu.current = false;
        event.preventDefault();
      }
    }
    dialog.addEventListener("cancel", onDialogCancel);
    return () => dialog.removeEventListener("cancel", onDialogCancel);
  }, []);

  // Keep the highlighted option visible while moving with the keyboard.
  useEffect(() => {
    if (open) {
      listRef.current?.children[activeIndex]?.scrollIntoView({ block: "nearest" });
    }
  }, [open, activeIndex]);

  function openMenu(index = selectedIndex) {
    const rect = rootRef.current?.getBoundingClientRect();
    // Open upwards when there is not enough room below (e.g. at the bottom of a dialog or page).
    setDropUp(
      !!rect && window.innerHeight - rect.bottom < MENU_MAX_HEIGHT && rect.top > window.innerHeight - rect.bottom,
    );
    setActiveIndex(index);
    setOpen(true);
  }

  function choose(index: number) {
    const option = options[index];
    setOpen(false);
    if (option && option.value !== value) onChange(option.value);
  }

  function onKeyDown(event: KeyboardEvent<HTMLButtonElement>) {
    const last = options.length - 1;
    const move = (index: number) => {
      event.preventDefault();
      if (open) setActiveIndex(Math.min(last, Math.max(0, index)));
      else openMenu(Math.min(last, Math.max(0, index)));
    };
    switch (event.key) {
      case "ArrowDown":
        return move(open ? activeIndex + 1 : selectedIndex);
      case "ArrowUp":
        return move(open ? activeIndex - 1 : selectedIndex);
      case "Home":
        return move(0);
      case "End":
        return move(last);
      case "Enter":
      case " ":
        event.preventDefault();
        if (open) choose(activeIndex);
        else openMenu();
        return;
      case "Escape":
        if (open) {
          // Close only the menu, not a surrounding dialog.
          event.preventDefault();
          event.stopPropagation();
          escapeClosedMenu.current = true;
          // Reset in case the browser does not fire "cancel" (e.g. outside a dialog).
          setTimeout(() => (escapeClosedMenu.current = false), 0);
          setOpen(false);
        }
        return;
      case "Tab":
        setOpen(false);
        return;
      default:
        if (event.key.length === 1 && /\S/.test(event.key)) {
          const start = open ? activeIndex + 1 : selectedIndex + 1;
          const key = event.key.toLowerCase();
          for (let i = 0; i < options.length; i++) {
            const index = (start + i) % options.length;
            if (options[index]?.label.toLowerCase().startsWith(key)) return move(index);
          }
        }
    }
  }

  return (
    <div ref={rootRef} className={`select${open ? " open" : ""}${className ? ` ${className}` : ""}`}>
      <button
        type="button"
        className="select-trigger"
        role="combobox"
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={`${id}-list`}
        aria-activedescendant={open ? `${id}-opt-${activeIndex}` : undefined}
        aria-label={ariaLabel}
        aria-labelledby={labelledBy}
        onClick={() => (open ? setOpen(false) : openMenu())}
        onKeyDown={onKeyDown}
      >
        {selected?.dotClass && <span className={`dot ${selected.dotClass}`} aria-hidden="true" />}
        <span className="select-value">{selected?.label}</span>
        <svg className="select-chevron" width="12" height="12" viewBox="0 0 24 24" aria-hidden="true">
          <path
            d="m6 9 6 6 6-6"
            fill="none"
            stroke="currentColor"
            strokeWidth="3"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        </svg>
      </button>

      {open && (
        <ul
          ref={listRef}
          id={`${id}-list`}
          role="listbox"
          className={`select-menu${dropUp ? " up" : ""}`}
          style={{ maxHeight: MENU_MAX_HEIGHT }}
          tabIndex={-1}
        >
          {options.map((option, index) => {
            const isSelected = index === selectedIndex;
            return (
              <li
                key={String(option.value)}
                id={`${id}-opt-${index}`}
                role="option"
                aria-selected={isSelected}
                className={`select-option${index === activeIndex ? " active" : ""}${isSelected ? " selected" : ""}`}
                // Prevent the trigger from losing focus before the click registers.
                onMouseDown={(e) => e.preventDefault()}
                onMouseEnter={() => setActiveIndex(index)}
                onClick={() => choose(index)}
              >
                {option.dotClass && <span className={`dot ${option.dotClass}`} aria-hidden="true" />}
                <span className="select-value">{option.label}</span>
                {isSelected && (
                  <svg className="select-check" width="14" height="14" viewBox="0 0 24 24" aria-hidden="true">
                    <path
                      d="M5 12l5 5L20 7"
                      fill="none"
                      stroke="currentColor"
                      strokeWidth="3"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    />
                  </svg>
                )}
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}
