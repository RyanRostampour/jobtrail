/// <reference types="vitest/jsdom" />
import "@testing-library/jest-dom/vitest";
import { StrictMode } from "react";
import { act, cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import ResumePanel from "./ResumePanel";
import { resume, setToken } from "./api";
import type { Resume } from "./types";

const saved = { content: "Saved version", updatedAt: "2026-12-01T00:00:00Z" };
const extracted = "New resume from PDF";
const request = vi.fn<typeof fetch>();

beforeEach(() => {
  vi.stubGlobal("localStorage", jsdom.window.localStorage);
  vi.stubGlobal("fetch", request);
  setToken("upload-test");
});

afterEach(() => {
  cleanup();
  setToken(null);
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  request.mockReset();
});

async function openPanel(initial: Promise<Resume | null>) {
  vi.spyOn(resume, "get").mockReturnValue(initial);
  const user = userEvent.setup();
  const onChange = vi.fn();
  render(<StrictMode><ResumePanel onChange={onChange} /></StrictMode>);
  await user.click(screen.getByText("Resume"));
  const input = screen.getByLabelText("Upload PDF");
  const file = new File(["%PDF-1.7"], "resume.pdf", { type: "application/pdf" });
  return {
    upload: () => user.upload(input, file), file, onChange,
    editor: screen.getByLabelText("Resume text"),
    save: screen.getByRole("button", { name: "Save resume" }),
    user,
  };
}

it("uploads a file with browser-managed boundaries and saves JSON only after review", async () => {
  request.mockResolvedValueOnce(Response.json({ content: extracted }))
    .mockResolvedValueOnce(Response.json({ ...saved, content: extracted }));
  const { upload, file, editor, save, user, onChange } = await openPanel(Promise.resolve(null));
  expect(save).toBeDisabled();
  await upload();
  expect(editor).toHaveValue(extracted);
  expect(save).toBeEnabled();
  expect(onChange).not.toHaveBeenCalledWith(true);
  expect(request).toHaveBeenCalledTimes(1);
  const [path, init] = request.mock.calls[0];
  expect(path).toBe("/api/resume/extract");
  expect(init?.method).toBe("POST");
  expect(init?.body).toBeInstanceOf(FormData);
  expect((init?.body as FormData).get("file")).toBe(file);
  const headers = new Headers(init?.headers);
  expect(headers.get("Authorization")).toBe("Bearer upload-test");
  expect(headers.has("Content-Type")).toBe(false);

  await user.click(save);
  expect(request).toHaveBeenCalledTimes(2);
  expect(request).toHaveBeenLastCalledWith("/api/resume", expect.objectContaining({
    method: "PUT",
    headers: expect.objectContaining({ "Content-Type": "application/json" }),
    body: JSON.stringify({ content: extracted }),
  }));
  expect(onChange).toHaveBeenCalledWith(true);
});

it("shows the server detail without replacing existing text on failure", async () => {
  const detail = "The PDF could not be read. It may be damaged or password protected.";
  request.mockResolvedValueOnce(Response.json({ detail }, { status: 422 }));
  const { upload, editor, save } = await openPanel(Promise.resolve(saved));
  await upload();
  expect(await screen.findByRole("alert")).toHaveTextContent(detail);
  expect(editor).toHaveValue(saved.content);
  expect(save).toBeDisabled();
  expect(request).toHaveBeenCalledTimes(1);
});

it("keeps extracted text when the active StrictMode load finishes late", async () => {
  let finish!: (resume: Resume) => void;
  const initial = new Promise<Resume>((resolve) => { finish = resolve; });
  request.mockResolvedValueOnce(Response.json({ content: extracted }));
  const { upload, editor, save, onChange } = await openPanel(initial);
  await upload();
  expect(editor).toHaveValue(extracted);
  await act(async () => finish(saved));
  expect(onChange).toHaveBeenCalledWith(true);
  expect(editor).toHaveValue(extracted);
  expect(save).toBeEnabled();
  expect(request).toHaveBeenCalledTimes(1);
});
