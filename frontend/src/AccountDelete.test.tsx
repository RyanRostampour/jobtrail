/// <reference types="vitest/jsdom" />
import "@testing-library/jest-dom/vitest";
import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import App from "./App";
import { account, applications, getToken, resume, setToken, setUnauthorizedHandler } from "./api";

afterEach(() => {
  cleanup();
  setUnauthorizedHandler(() => {});
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  jsdom.window.localStorage.clear();
});

function openApp() {
  vi.stubGlobal("localStorage", jsdom.window.localStorage);
  setToken("test-session");
  vi.spyOn(applications, "list").mockResolvedValue([]);
  vi.spyOn(resume, "get").mockResolvedValue(null);
  render(<App />);
  return userEvent.setup();
}

it("deletes the account after confirmation, then signs out", async () => {
  const remove = vi.spyOn(account, "remove").mockResolvedValue(undefined);
  const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
  const user = openApp();
  await user.click(screen.getByRole("button", { name: "Delete account" }));
  expect(confirm).toHaveBeenCalledOnce();
  expect(remove).toHaveBeenCalledOnce();
  await waitFor(() => expect(screen.getByText(/Sign in to your tracker/)).toBeInTheDocument());
  expect(getToken()).toBeNull();
});

it("does nothing when the confirmation is declined", async () => {
  const remove = vi.spyOn(account, "remove").mockResolvedValue(undefined);
  vi.spyOn(window, "confirm").mockReturnValue(false);
  const user = openApp();
  await user.click(screen.getByRole("button", { name: "Delete account" }));
  expect(remove).not.toHaveBeenCalled();
  expect(getToken()).toBe("test-session");
});

it("stays signed in and shows the error when deletion fails", async () => {
  vi.spyOn(account, "remove").mockRejectedValue(new Error("Server unavailable"));
  vi.spyOn(window, "confirm").mockReturnValue(true);
  const user = openApp();
  await user.click(screen.getByRole("button", { name: "Delete account" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("Server unavailable");
  expect(getToken()).toBe("test-session");
});
