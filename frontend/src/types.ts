export const STATUSES = ["WISHLIST", "APPLIED", "SCREEN", "INTERVIEW", "OFFER", "REJECTED", "WITHDRAWN"] as const;
export type Status = (typeof STATUSES)[number];

export interface Application {
  id: number;
  company: string;
  title: string;
  location: string | null;
  url: string | null;
  notes: string | null;
  status: Status;
  appliedOn: string | null;
  /** Match score (0-100) recorded when the application was saved, if it was scored. */
  matchScore?: number | null;
  /** True when the posting text is stored; fetch it with applications.get. */
  hasPosting?: boolean;
  /** Only present on a single-application fetch, not in lists. */
  postingText?: string | null;
  createdAt: string;
  updatedAt: string;
}

/** Body for create/update (PUT replaces all fields). */
export type ApplicationInput = Pick<Application, "company" | "title" | "location" | "url" | "notes" | "status" | "appliedOn"> & {
  /** Optional on every call: leaving these out keeps whatever is stored. */
  postingText?: string | null;
  matchScore?: number | null;
};

export interface ParsedPosting {
  company: string | null;
  title: string | null;
  location: string | null;
  skills: string[];
  source: "llm" | "heuristic";
}

export interface Resume {
  content: string;
  updatedAt: string;
}

export interface MatchResult {
  /** 0-100, or null when the posting had no recognizable skills. */
  score: number | null;
  matched: string[];
  missing: string[];
}
