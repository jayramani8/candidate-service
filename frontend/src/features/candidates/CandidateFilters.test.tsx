import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { CandidateFilters } from "./CandidateFilters";
import { EMPTY_FILTERS } from "./filters";

describe("CandidateFilters", () => {
  it("adds a status when its toggle is clicked", async () => {
    const onChange = vi.fn();
    render(<CandidateFilters value={EMPTY_FILTERS} onChange={onChange} />);

    await userEvent.click(screen.getByLabelText("Hired"));

    expect(onChange).toHaveBeenCalledWith({ ...EMPTY_FILTERS, statuses: ["HIRED"] });
  });

  it("explains invalid filters", () => {
    render(
      <CandidateFilters value={{ ...EMPTY_FILTERS, minExperience: "10", maxExperience: "5" }} onChange={vi.fn()} />,
    );

    expect(screen.getByRole("alert")).toHaveTextContent("Min experience must not be greater than max.");
  });

  it("offers 'Clear all' only when something is filtered", async () => {
    const onChange = vi.fn();
    const { rerender } = render(<CandidateFilters value={EMPTY_FILTERS} onChange={onChange} />);
    expect(screen.queryByRole("button", { name: "Clear all" })).not.toBeInTheDocument();

    rerender(<CandidateFilters value={{ ...EMPTY_FILTERS, location: "Pune" }} onChange={onChange} />);
    await userEvent.click(screen.getByRole("button", { name: "Clear all" }));

    expect(onChange).toHaveBeenCalledWith(EMPTY_FILTERS);
  });
});
