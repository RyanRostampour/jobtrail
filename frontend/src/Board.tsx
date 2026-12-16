import { useState } from "react";
import { applications } from "./api";
import { STATUSES, type Application, type Status } from "./types";

interface Props {
  items: Application[];
  onMove: (app: Application, status: Status) => void;
  onDelete: (app: Application) => void;
}

const label = (s: Status) => s.charAt(0) + s.slice(1).toLowerCase();

/** The posting an application was created from, loaded only when the card's section is opened. */
function StoredPosting({ id }: { id: number }) {
  const [text, setText] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);

  return (
    <details
      className="posting"
      onToggle={(e) => {
        if (!e.currentTarget.open || text !== null) return;
        setFailed(false);
        applications.get(id).then((a) => setText(a.postingText ?? ""), () => setFailed(true));
      }}
    >
      <summary>Saved posting</summary>
      {failed && <p className="error">Could not load the posting.</p>}
      {text === null && !failed && <p className="muted">Loading…</p>}
      {text !== null && <pre>{text}</pre>}
    </details>
  );
}

export default function Board({ items, onMove, onDelete }: Props) {
  const [overColumn, setOverColumn] = useState<Status | null>(null);

  return (
    <div className="board">
      {STATUSES.map((status) => {
        const cards = items.filter((a) => a.status === status);
        return (
          <section
            key={status}
            data-status={status}
            className={`column${overColumn === status ? " over" : ""}`}
            onDragOver={(e) => {
              e.preventDefault();
              setOverColumn(status);
            }}
            onDragLeave={() => setOverColumn(null)}
            onDrop={(e) => {
              e.preventDefault();
              setOverColumn(null);
              const app = items.find((a) => a.id === Number(e.dataTransfer.getData("text/plain")));
              if (app && app.status !== status) onMove(app, status);
            }}
          >
            <h3>
              {label(status)} <span className="count">{cards.length}</span>
            </h3>
            {cards.map((a) => (
              <article
                key={a.id}
                className="card item"
                draggable
                onDragStart={(e) => e.dataTransfer.setData("text/plain", String(a.id))}
              >
                <strong>{a.title}</strong>
                <span>{a.company}</span>
                {typeof a.matchScore === "number" && (
                  <span className="badge" title="Match with your resume when this was saved">{a.matchScore}% match</span>
                )}
                {a.location && <span className="muted">{a.location}</span>}
                {a.notes && <span className="muted notes">{a.notes}</span>}
                <div className="row">
                  {/* Select is the keyboard- and touch-friendly alternative to drag and drop. */}
                  <select aria-label={`Status for ${a.title}`} value={a.status} onChange={(e) => onMove(a, e.target.value as Status)}>
                    {STATUSES.map((s) => (
                      <option key={s} value={s}>{label(s)}</option>
                    ))}
                  </select>
                  {a.url && <a href={a.url} target="_blank" rel="noreferrer noopener">Posting</a>}
                  <button type="button" className="link danger" onClick={() => onDelete(a)}>Delete</button>
                </div>
                {a.hasPosting && <StoredPosting id={a.id} />}
              </article>
            ))}
          </section>
        );
      })}
    </div>
  );
}
