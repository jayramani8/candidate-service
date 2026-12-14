import { describe, expect, it } from "vitest";
import { formatStatus, hueStyle, initials } from "./format";

describe("formatStatus", () => {
  it("capitalises only the first letter", () => {
    expect(formatStatus("INTERVIEWING")).toBe("Interviewing");
  });
});

describe("initials", () => {
  it("takes the first letter of each part, upper-cased", () => {
    expect(initials("priya", " sharma")).toBe("PS");
  });
});

describe("hueStyle", () => {
  it("gives the same text the same hue, within 0-359", () => {
    const hue = (hueStyle("java") as Record<string, number>)["--hue"];
    expect(hueStyle("java")).toEqual(hueStyle("java"));
    expect(hue).toBeGreaterThanOrEqual(0);
    expect(hue).toBeLessThan(360);
  });
});
