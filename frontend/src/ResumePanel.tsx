import { useEffect, useRef, useState } from "react";
import { resume } from "./api";

/** Collapsible editor for the user's saved resume, used by the posting match score. */
export default function ResumePanel({ onChange }: { onChange: (hasResume: boolean) => void }) {
  const [text, setText] = useState("");
  const [saved, setSaved] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  /** True once the user has typed, so a slow initial load can't replace their edits. */
  const edited = useRef(false);

  useEffect(() => {
    // StrictMode runs this effect twice; the cleanup makes the first run's late response a no-op.
    let current = true;
    resume
      .get()
      .then((r) => {
        if (!current) return;
        if (!edited.current) setText(r?.content ?? "");
        setSaved(r?.content ?? null);
        onChange(r !== null);
      })
      .catch((e: Error) => {
        if (current) setError(e.message);
      });
    return () => {
      current = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps -- load once on mount
  }, []);

  async function save() {
    setBusy(true);
    setError(null);
    try {
      const r = await resume.save(text);
      setSaved(r.content);
      onChange(true);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not save resume");
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    if (!window.confirm("Delete your saved resume?")) return;
    setBusy(true);
    setError(null);
    try {
      await resume.remove();
      edited.current = false;
      setText("");
      setSaved(null);
      onChange(false);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not delete resume");
    } finally {
      setBusy(false);
    }
  }

  return (
    <details className="card resume">
      <summary>
        Resume {saved === null ? <span className="muted">(none saved)</span> : <span className="muted">(saved)</span>}
      </summary>
      <p className="muted">
        Used to score how well a posting matches you. It stays on the server and is never sent to the AI parser.
      </p>
      <textarea
        aria-label="Resume text"
        value={text}
        onChange={(e) => {
          edited.current = true;
          setText(e.target.value);
        }}
        rows={8}
        maxLength={20000}
        placeholder="Paste your resume as plain text…"
      />
      {error && <p className="error" role="alert">{error}</p>}
      <div className="row">
        <button type="button" onClick={save} disabled={busy || !text.trim() || text === saved}>Save resume</button>
        {saved !== null && (
          <button type="button" className="link danger" onClick={remove} disabled={busy}>Delete</button>
        )}
      </div>
    </details>
  );
}
