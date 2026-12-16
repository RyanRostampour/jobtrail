import "@testing-library/jest-dom/vitest";
import { cleanup, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import AddForm from "./AddForm";
import Board from "./Board";
import { applications, match, postings } from "./api";
import type { Application } from "./types";

const card: Application = {
  id: 18, company: "Acme", title: "Developer", status: "APPLIED", location: null,
  notes: null, url: null, appliedOn: null, matchScore: 75, hasPosting: true,
  createdAt: "2026-12-15T00:00:00Z", updatedAt: "2026-12-15T00:00:00Z",
};

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

it("shows saved percentages including zero and hides absent data", () => {
  render(<Board items={[
    card,
    { ...card, id: 19, title: "Designer", matchScore: 0 },
    { ...card, id: 20, title: "Writer", matchScore: null, hasPosting: false },
  ]} onMove={vi.fn()} onDelete={vi.fn()} />);
  const [developer, designer, writer] = screen.getAllByRole("article");
  expect(within(developer).getByText("75% match")).toBeVisible();
  expect(within(designer).getByText("0% match")).toBeVisible();
  expect(within(writer).queryByText(/% match/)).not.toBeInTheDocument();
  expect(within(writer).queryByText("Saved posting")).not.toBeInTheDocument();
});

it("fetches the saved posting only when opened and reuses it on reopen", async () => {
  const user = userEvent.setup();
  const get = vi.spyOn(applications, "get").mockResolvedValue({ ...card, postingText: "Build API clients" });
  render(<Board items={[card]} onMove={vi.fn()} onDelete={vi.fn()} />);
  const toggle = screen.getByText("Saved posting");
  expect(get).not.toHaveBeenCalled();
  await user.click(toggle);
  expect(await screen.findByText("Build API clients")).toBeVisible();
  expect(get).toHaveBeenCalledExactlyOnceWith(card.id);
  await user.click(toggle);
  expect(screen.getByText("Build API clients")).not.toBeVisible();
  await user.click(toggle);
  expect(screen.getByText("Build API clients")).toBeVisible();
  expect(get).toHaveBeenCalledTimes(1);
});

it.each([
  { change: "", expected: 50 },
  { change: " and Python", expected: null },
])("submits the current posting with score $expected after edit '$change'", async ({ change, expected }) => {
  const user = userEvent.setup();
  const onAdd = vi.fn().mockResolvedValue(undefined);
  vi.spyOn(postings, "parse").mockResolvedValue({
    company: card.company, title: card.title, location: null, skills: ["Java", "SQL"], source: "heuristic",
  });
  vi.spyOn(match, "score").mockResolvedValue({ score: 50, matched: ["Java"], missing: ["SQL"] });
  render(<AddForm onAdd={onAdd} hasResume resumeRevision={1} />);
  const input = screen.getByLabelText("Job posting");
  const original = "Developer at Acme: Java and SQL";
  await user.type(input, original);
  await user.click(screen.getByRole("button", { name: "Parse posting" }));
  expect(await screen.findByRole("status")).toHaveTextContent("Match: 50%");
  if (change) await user.type(input, change);
  await user.click(screen.getByRole("button", { name: "Add to wishlist" }));
  expect(onAdd).toHaveBeenCalledExactlyOnceWith(expect.objectContaining({
    postingText: original + change, matchScore: expected,
  }));
});
