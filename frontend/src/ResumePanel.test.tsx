/// <reference types="vitest/jsdom" />
import "@testing-library/jest-dom/vitest";
import { StrictMode } from "react";
import { act, cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import App from "./App";
import ResumePanel from "./ResumePanel";
import { applications, getToken, match, postings, resume, setToken, setUnauthorizedHandler } from "./api";
import type { Resume } from "./types";

const saved = { content: "Java", updatedAt: "2026-12-01T00:00:00Z" };

afterEach(() => {
  cleanup();
  setUnauthorizedHandler(() => {});
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  jsdom.window.localStorage.clear();
});

function openApp(initial: Resume | null) {
  vi.stubGlobal("localStorage", jsdom.window.localStorage);
  setToken("test-session");
  vi.spyOn(applications, "list").mockResolvedValue([]);
  vi.spyOn(resume, "get").mockResolvedValue(initial);
  vi.spyOn(postings, "parse").mockResolvedValue({
    title: "Developer", company: "Acme", location: null, skills: ["Java", "SQL"], source: "heuristic",
  });
  const score = vi.spyOn(match, "score").mockResolvedValue({ score: 50, matched: ["Java"], missing: ["SQL"] });
  const user = userEvent.setup();
  render(<StrictMode><App /></StrictMode>);
  return { user, score };
}

const button = (name: string) => screen.getByRole("button", { name });
const posting = () => screen.getByPlaceholderText(/Paste a job posting/);

it("retains the session and shows one match summary per parse with a saved resume", async () => {
  const { user, score } = openApp(saved);
  await screen.findByText("(saved)");
  expect(getToken()).toBe("test-session");
  await user.click(screen.getByText("Resume"));
  expect(screen.getByLabelText("Resume text")).toHaveValue("Java");
  expect(button("Save resume")).toBeDisabled();
  await user.type(posting(), "Java and SQL");
  await user.click(button("Parse posting"));
  const summary = await screen.findByRole("status");
  expect(summary).toHaveTextContent("Match: 50%");
  expect(summary).toHaveTextContent("In your resume: Java");
  expect(summary).toHaveTextContent("Not found: SQL");
  expect(score).toHaveBeenCalledExactlyOnceWith("Java and SQL");
  expect(postings.parse).toHaveBeenCalledExactlyOnceWith("Java and SQL");
});

it("enables matching on save and skips it after confirmed deletion", async () => {
  const { user, score } = openApp(null);
  const save = vi.spyOn(resume, "save").mockResolvedValue(saved);
  const remove = vi.spyOn(resume, "remove").mockResolvedValue(undefined);
  vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
  await user.click(screen.getByText("Resume"));
  const editor = screen.getByLabelText("Resume text");
  expect(button("Save resume")).toBeDisabled();
  await user.type(posting(), "Java and SQL");
  expect(screen.getByText(/Save a resume/)).toBeVisible();
  await user.type(editor, "Java");
  await user.click(button("Save resume"));
  expect(save).toHaveBeenCalledExactlyOnceWith("Java");
  expect(screen.queryByText(/Save a resume/)).not.toBeInTheDocument();
  await user.click(button("Delete"));
  expect(remove).not.toHaveBeenCalled();
  await user.click(button("Delete"));
  expect(remove).toHaveBeenCalledTimes(1);
  expect(editor).toHaveValue("");
  expect(screen.getByText(/Save a resume/)).toBeVisible();
  await user.click(button("Parse posting"));
  await screen.findByText(/Parsed by/);
  expect(score).not.toHaveBeenCalled();
  expect(screen.queryByRole("status")).not.toBeInTheDocument();
});

it("distinguishes a zero score from a posting with no recognizable skills", async () => {
  const { user, score } = openApp(saved);
  await screen.findByText("(saved)");
  score.mockResolvedValueOnce({ score: 0, matched: [], missing: ["SQL"] })
    .mockResolvedValueOnce({ score: null, matched: [], missing: [] });
  await user.type(posting(), "SQL");
  await user.click(button("Parse posting"));
  expect(await screen.findByRole("status")).toHaveTextContent("Match: 0%");
  await user.clear(posting());
  await user.type(posting(), "Team player");
  await user.click(button("Parse posting"));
  expect(await screen.findByText(/No recognizable skills/)).toBeVisible();
  expect(screen.queryByRole("status")).not.toBeInTheDocument();
});

// Regressions (fixed).

it("ignores a late first StrictMode response", async () => {
  let resolveFirst!: (r: Resume | null) => void;
  const slow = new Promise<Resume | null>((resolve) => { resolveFirst = resolve; });
  vi.spyOn(resume, "get").mockReturnValueOnce(slow).mockResolvedValue(saved);
  const user = userEvent.setup();
  render(<StrictMode><ResumePanel onChange={() => {}} /></StrictMode>);
  await screen.findByText("(saved)");
  await user.click(screen.getByText("Resume"));
  const editor = screen.getByLabelText("Resume text");
  await user.type(editor, " and SQL");
  await act(async () => resolveFirst(saved));
  expect(editor).toHaveValue("Java and SQL");
});

it("hides an obsolete score on resume removal", async () => {
  const { user } = openApp(saved);
  vi.spyOn(resume, "remove").mockResolvedValue(undefined);
  vi.spyOn(window, "confirm").mockReturnValue(true);
  await screen.findByText("(saved)");
  await user.type(posting(), "Java and SQL");
  await user.click(button("Parse posting"));
  await screen.findByRole("status");
  await user.click(screen.getByText("Resume"));
  await user.click(button("Delete"));
  await screen.findByText(/Save a resume/);
  expect(screen.queryByRole("status")).not.toBeInTheDocument();
});
