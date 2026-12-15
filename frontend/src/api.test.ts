/// <reference types="vitest/jsdom" />
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { ApiError, applications, auth, getToken, postings, setToken, setUnauthorizedHandler } from "./api";
import type { ApplicationInput } from "./types";

const request = vi.fn<typeof fetch>();
const unauthorized = vi.fn();
const input: ApplicationInput = {
  company: "Acme", title: "Developer", status: "APPLIED", location: "Toronto",
  notes: null, url: null, appliedOn: "2026-12-01",
};

beforeEach(() => {
  // Node 26 can shadow jsdom's localStorage with an unavailable global.
  vi.stubGlobal("localStorage", jsdom.window.localStorage);
  vi.stubGlobal("fetch", request);
  setUnauthorizedHandler(unauthorized);
});

afterEach(() => {
  setToken(null);
  setUnauthorizedHandler(() => {});
  vi.unstubAllGlobals();
  vi.resetAllMocks();
});

it.each(["login", "register"] as const)("sends JSON credentials to %s without a bearer token", async (action) => {
  request.mockResolvedValueOnce(Response.json({ token: "issued" }));
  await expect(auth[action]("test@example.com", "test-password")).resolves.toEqual({ token: "issued" });
  expect(request).toHaveBeenCalledWith("/api/auth/" + action, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email: "test@example.com", password: "test-password" }),
  });
});

it("reads a page of applications with the stored token and clears it on sign-out", async () => {
  setToken("issued");
  const item = { id: 42, ...input };
  request.mockResolvedValueOnce(Response.json({ content: [item], totalElements: 1 }));
  await expect(applications.list()).resolves.toEqual([item]);
  expect(request).toHaveBeenCalledWith("/api/applications?size=200", expect.objectContaining({
    headers: expect.objectContaining({ Authorization: "Bearer issued" }),
  }));
  setToken(null);
  expect(getToken()).toBeNull();
});

it("posts and replaces the editable fields, then handles a bodyless delete", async () => {
  const updated = { ...input, status: "OFFER" } as const;
  request.mockResolvedValueOnce(Response.json({ ...input, id: 42 }, { status: 201 }))
    .mockResolvedValueOnce(Response.json({ ...updated, id: 42 }))
    .mockResolvedValueOnce(new Response(null, { status: 204 }));
  const created = await applications.create(input);
  expect(request).toHaveBeenNthCalledWith(1, "/api/applications", expect.objectContaining({
    method: "POST", body: JSON.stringify(input),
  }));
  await expect(applications.update(created.id, updated)).resolves.toEqual({ ...updated, id: 42 });
  expect(request).toHaveBeenNthCalledWith(2, "/api/applications/42", expect.objectContaining({
    method: "PUT", body: JSON.stringify(updated),
  }));
  await expect(applications.remove(created.id)).resolves.toBeUndefined();
  expect(request).toHaveBeenNthCalledWith(3, "/api/applications/42", expect.objectContaining({ method: "DELETE" }));
});

it("sends posting text and returns the parser source and skills", async () => {
  const text = "Developer at Acme\nJava";
  const parsed = { title: "Developer", company: "Acme", location: null, source: "heuristic", skills: ["Java"] };
  request.mockResolvedValueOnce(Response.json(parsed));
  await expect(postings.parse(text)).resolves.toEqual(parsed);
  expect(request).toHaveBeenCalledWith("/api/postings/parse", expect.objectContaining({
    method: "POST", body: JSON.stringify({ text }),
  }));
});

it("preserves problem details without signing out on a non-401 error", async () => {
  setToken("issued");
  request.mockResolvedValueOnce(Response.json({ detail: "Invalid title" }, { status: 400 }));
  const result = applications.create(input);
  await expect(result).rejects.toBeInstanceOf(ApiError);
  await expect(result).rejects.toMatchObject({ status: 400, message: "Invalid title" });
  expect(unauthorized).not.toHaveBeenCalled();
});

it("only triggers sign-out for a 401 when a token was sent", async () => {
  request.mockImplementation(async () => new Response(null, { status: 401, statusText: "Unauthorized" }));
  await expect(auth.login("test@example.com", "incorrect")).rejects.toMatchObject({ status: 401 });
  expect(unauthorized).not.toHaveBeenCalled();
  setToken("expired");
  await expect(applications.list()).rejects.toMatchObject({ status: 401, message: "Unauthorized" });
  expect(unauthorized).toHaveBeenCalledTimes(1);
});
