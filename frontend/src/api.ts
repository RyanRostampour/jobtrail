import type { Application, ApplicationInput, MatchResult, ParsedPosting, Resume } from "./types";

const TOKEN_KEY = "jobtrail.token";

export const getToken = () => localStorage.getItem(TOKEN_KEY);
export const setToken = (t: string | null) =>
  t ? localStorage.setItem(TOKEN_KEY, t) : localStorage.removeItem(TOKEN_KEY);

export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}

/** Set by the app so any 401 (expired or invalid token) logs the user out. */
let onUnauthorized: () => void = () => {};
export const setUnauthorizedHandler = (fn: () => void) => {
  // Block body on purpose: returning fn would make useEffect treat it as a cleanup and call it.
  onUnauthorized = fn;
};

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = getToken();
  const res = await fetch(path, {
    ...init,
    headers: {
      // For FormData the browser must set the multipart Content-Type (with its boundary) itself.
      ...(init.body instanceof FormData ? {} : { "Content-Type": "application/json" }),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...init.headers,
    },
  });
  if (!res.ok) {
    let detail = res.statusText;
    try {
      detail = (await res.json()).detail ?? detail; // RFC 7807 problem details
    } catch {
      /* empty body */
    }
    if (res.status === 401 && token) onUnauthorized();
    throw new ApiError(res.status, detail);
  }
  return res.status === 204 ? (undefined as T) : res.json();
}

export const auth = {
  login: (email: string, password: string) =>
    request<{ token: string }>("/api/auth/login", { method: "POST", body: JSON.stringify({ email, password }) }),
  register: (email: string, password: string) =>
    request<{ token: string }>("/api/auth/register", { method: "POST", body: JSON.stringify({ email, password }) }),
};

export const applications = {
  list: async () => (await request<{ content: Application[] }>("/api/applications?size=200")).content,
  get: (id: number) => request<Application>(`/api/applications/${id}`),
  create: (body: ApplicationInput) =>
    request<Application>("/api/applications", { method: "POST", body: JSON.stringify(body) }),
  update: (id: number, body: ApplicationInput) =>
    request<Application>(`/api/applications/${id}`, { method: "PUT", body: JSON.stringify(body) }),
  remove: (id: number) => request<void>(`/api/applications/${id}`, { method: "DELETE" }),
};

export const postings = {
  parse: (text: string) =>
    request<ParsedPosting>("/api/postings/parse", { method: "POST", body: JSON.stringify({ text }) }),
};

export const resume = {
  /** Resolves to null when the user has not saved a resume yet. */
  get: async (): Promise<Resume | null> => {
    try {
      return await request<Resume>("/api/resume");
    } catch (e) {
      if (e instanceof ApiError && e.status === 404) return null;
      throw e;
    }
  },
  /** Extracts text from a PDF for the user to review; nothing is saved by this call. */
  extract: (file: File) => {
    const body = new FormData();
    body.append("file", file);
    return request<{ content: string }>("/api/resume/extract", { method: "POST", body });
  },
  save: (content: string) => request<Resume>("/api/resume", { method: "PUT", body: JSON.stringify({ content }) }),
  remove: () => request<void>("/api/resume", { method: "DELETE" }),
};

export const match = {
  score: (text: string) =>
    request<MatchResult>("/api/postings/match", { method: "POST", body: JSON.stringify({ text }) }),
};

export const account = {
  /** Permanently deletes the signed-in account and all of its data. */
  remove: () => request<void>("/api/account", { method: "DELETE" }),
};
