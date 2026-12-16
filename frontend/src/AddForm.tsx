import { useEffect, useRef, useState, type FormEvent } from "react";
import { match, postings } from "./api";
import type { ApplicationInput, MatchResult } from "./types";

interface Props {
  onAdd: (input: ApplicationInput) => Promise<void>;
  hasResume: boolean;
  /** Changes whenever the saved resume is saved, replaced or deleted, which makes any shown score obsolete. */
  resumeRevision: number;
}

const empty = { company: "", title: "", location: "", url: "", notes: "" };

/** Paste a posting, let the backend extract fields, review them, then save. */
export default function AddForm({ onAdd, hasResume, resumeRevision }: Props) {
  const [posting, setPosting] = useState("");
  const [fields, setFields] = useState(empty);
  const [source, setSource] = useState<string | null>(null);
  const [matchResult, setMatchResult] = useState<MatchResult | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // The posting text the current score was computed for; a score is only saved with the text it belongs to.
  const scoredText = useRef<string | null>(null);

  const hasResumeRef = useRef(hasResume);
  hasResumeRef.current = hasResume;

  // A score belongs to the resume it was computed against; drop it when that resume changes.
  useEffect(() => setMatchResult(null), [resumeRevision]);

  const set = (k: keyof typeof empty) => (e: { target: { value: string } }) =>
    setFields((f) => ({ ...f, [k]: e.target.value }));

  async function parse() {
    setBusy(true);
    setError(null);
    try {
      const [p, m] = await Promise.all([
        postings.parse(posting),
        hasResume ? match.score(posting) : Promise.resolve(null),
      ]);
      setMatchResult(hasResumeRef.current ? m : null); // resume may have been deleted while parsing
      scoredText.current = hasResumeRef.current && m ? posting : null;
      setFields((f) => ({
        ...f,
        company: p.company ?? f.company,
        title: p.title ?? f.title,
        location: p.location ?? f.location,
        notes: p.skills.length ? `Skills: ${p.skills.join(", ")}` : f.notes,
      }));
      setSource(p.source);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not parse posting");
    } finally {
      setBusy(false);
    }
  }

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onAdd({
        company: fields.company.trim(),
        title: fields.title.trim(),
        location: fields.location.trim() || null,
        url: fields.url.trim() || null,
        notes: fields.notes.trim() || null,
        status: "WISHLIST",
        appliedOn: null,
        postingText: posting.trim() || null,
        matchScore: scoredText.current === posting ? (matchResult?.score ?? null) : null,
      });
      setFields(empty);
      setPosting("");
      setSource(null);
      setMatchResult(null);
      scoredText.current = null;
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not save");
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="add" onSubmit={submit}>
      <div className="intake">
        <h2>Add application</h2>
        <textarea
          aria-label="Job posting"
          placeholder="Paste a job posting here, then press Parse…"
          value={posting}
          onChange={(e) => setPosting(e.target.value)}
          rows={6}
          maxLength={20000}
        />
        <div className="row">
          <button type="button" className="secondary" onClick={parse} disabled={busy || !posting.trim()}>Parse posting</button>
          {source && <span className="muted">Parsed by {source === "llm" ? "AI" : "keyword fallback"}. Check before saving.</span>}
        </div>
        {matchResult && <MatchSummary result={matchResult} />}
        {!hasResume && posting.trim() !== "" && (
          <p className="muted">Save a resume to see how well this posting matches you.</p>
        )}
      </div>
      <div className="details">
        <div className="grid">
          <label>Company<input value={fields.company} onChange={set("company")} required maxLength={255} /></label>
          <label>Title<input value={fields.title} onChange={set("title")} required maxLength={255} /></label>
          <label>Location<input value={fields.location} onChange={set("location")} maxLength={255} /></label>
          <label>URL<input type="url" value={fields.url} onChange={set("url")} maxLength={1000} /></label>
        </div>
        <label>Notes<textarea value={fields.notes} onChange={set("notes")} rows={2} maxLength={4000} /></label>
        {error && <p className="error" role="alert">{error}</p>}
        <div className="row end">
          <button type="submit" disabled={busy}>Add to wishlist</button>
        </div>
      </div>
    </form>
  );
}

function MatchSummary({ result }: { result: MatchResult }) {
  if (result.score === null) {
    return <p className="muted">No recognizable skills found in this posting, so no match score.</p>;
  }
  return (
    <div className="match" role="status">
      <strong>Match: {result.score}%</strong>
      {result.matched.length > 0 && <span className="muted">In your resume: {result.matched.join(", ")}</span>}
      {result.missing.length > 0 && <span className="muted">Not found: {result.missing.join(", ")}</span>}
    </div>
  );
}
