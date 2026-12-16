import { useCallback, useEffect, useState } from "react";
import { account, applications, getToken, setToken, setUnauthorizedHandler } from "./api";
import AddForm from "./AddForm";
import AuthForm from "./AuthForm";
import Board from "./Board";
import ResumePanel from "./ResumePanel";
import type { Application, ApplicationInput, Status } from "./types";

export default function App() {
  const [authed, setAuthed] = useState(() => getToken() !== null);
  const [items, setItems] = useState<Application[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [resumeState, setResumeState] = useState({ has: false, revision: 0 });

  const logout = useCallback(() => {
    setToken(null);
    setItems([]);
    setAuthed(false);
  }, []);

  useEffect(() => setUnauthorizedHandler(logout), [logout]);

  useEffect(() => {
    if (!authed) return;
    applications.list().then(setItems).catch((e: Error) => setError(e.message));
  }, [authed]);

  if (!authed) return <AuthForm onAuthed={() => setAuthed(true)} />;

  async function add(input: ApplicationInput) {
    const created = await applications.create(input);
    setItems((prev) => [created, ...prev]);
  }

  async function move(app: Application, status: Status) {
    const previous = items;
    setItems((prev) => prev.map((a) => (a.id === app.id ? { ...a, status } : a))); // optimistic
    try {
      // Only the editable fields go back. Omitting the posting snapshot and score keeps the stored ones.
      const { id: _id, createdAt: _c, updatedAt: _u, hasPosting: _h, postingText: _p, matchScore: _m, ...rest } = {
        ...app,
        status,
      };
      const saved = await applications.update(app.id, rest);
      setItems((prev) => prev.map((a) => (a.id === saved.id ? saved : a)));
    } catch (e) {
      setItems(previous);
      setError(e instanceof Error ? e.message : "Could not update");
    }
  }

  async function deleteAccount() {
    if (
      !window.confirm(
        "Delete your account? This permanently removes your applications, saved postings and résumé. It cannot be undone.",
      )
    ) {
      return;
    }
    try {
      await account.remove();
      logout();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not delete the account");
    }
  }

  async function remove(app: Application) {
    if (!window.confirm(`Delete "${app.title}" at ${app.company}?`)) return;
    try {
      await applications.remove(app.id);
      setItems((prev) => prev.filter((a) => a.id !== app.id));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not delete");
    }
  }

  return (
    <main className="app">
      <header className="topbar">
        <h1>JobTrail</h1>
        <div className="topbar-actions">
          <button type="button" className="link danger" onClick={deleteAccount}>Delete account</button>
          <button type="button" className="link" onClick={logout}>Sign out</button>
        </div>
      </header>
      {error && (
        <p className="error" role="alert">
          {error} <button type="button" className="link" onClick={() => setError(null)}>Dismiss</button>
        </p>
      )}
      <ResumePanel onChange={(has) => setResumeState((s) => ({ has, revision: s.revision + 1 }))} />
      <AddForm onAdd={add} hasResume={resumeState.has} resumeRevision={resumeState.revision} />
      <Board items={items} onMove={move} onDelete={remove} />
    </main>
  );
}
