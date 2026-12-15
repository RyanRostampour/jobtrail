import "@testing-library/jest-dom/vitest";
import { cleanup, fireEvent, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import Board from "./Board";
import type { Application } from "./types";

afterEach(cleanup);

const developer: Application = {
  id: 7, title: "Developer", company: "Acme", status: "WISHLIST", location: "Toronto",
  notes: "Remote", url: "https://example.com/jobs/7", appliedOn: null,
  createdAt: "2026-12-01T00:00:00Z", updatedAt: "2026-12-01T00:00:00Z",
};
const designer: Application = {
  ...developer, id: 12, title: "Designer", company: "Zed", status: "APPLIED",
  location: null, notes: null, url: null,
};

function renderBoard(items = [developer, designer]) {
  const onMove = vi.fn();
  const onDelete = vi.fn();
  render(<Board items={items} onMove={onMove} onDelete={onDelete} />);
  return { onMove, onDelete };
}

function column(name: RegExp) {
  return screen.getByRole("heading", { name }).closest("section")!;
}

it("shows all seven stages with zero counts on an empty board", () => {
  renderBoard([]);
  expect(screen.getAllByRole("heading").map((h) => h.textContent)).toEqual([
    "Wishlist 0", "Applied 0", "Screen 0", "Interview 0", "Offer 0", "Rejected 0", "Withdrawn 0",
  ]);
  expect(screen.queryByRole("article")).not.toBeInTheDocument();
});

it("groups cards by status and displays optional details only when provided", () => {
  renderBoard();
  const wishlist = within(column(/^Wishlist 1$/));
  expect(wishlist.getByRole("article")).toHaveTextContent("Developer");
  expect(wishlist.getByText("Acme")).toBeVisible();
  expect(wishlist.getByText("Toronto")).toBeVisible();
  expect(wishlist.getByText("Remote")).toBeVisible();
  expect(wishlist.getByRole("link", { name: "Posting" })).toHaveAttribute("href", developer.url);
  const applied = within(column(/^Applied 1$/));
  expect(applied.getByRole("article")).toHaveTextContent("Designer");
  expect(applied.queryByRole("link")).not.toBeInTheDocument();
});

it("moves the selected card via its status menu", async () => {
  const user = userEvent.setup();
  const { onMove } = renderBoard();
  const select = screen.getByRole("combobox", { name: "Status for Designer" });
  expect(select).toHaveValue("APPLIED");
  await user.selectOptions(select, "INTERVIEW");
  expect(onMove).toHaveBeenCalledExactlyOnceWith(designer, "INTERVIEW");
});

it("requests deletion of the correct card", async () => {
  const user = userEvent.setup();
  const { onDelete } = renderBoard();
  await user.click(within(column(/^Applied/)).getByRole("button", { name: "Delete" }));
  expect(onDelete).toHaveBeenCalledExactlyOnceWith(designer);
});

it("moves a dragged card to another column and clears the drop highlight", () => {
  const { onMove } = renderBoard();
  const data = new Map<string, string>();
  const drag = { dataTransfer: { setData: data.set.bind(data), getData: data.get.bind(data) } };
  const target = column(/^Offer/);
  fireEvent.dragStart(within(column(/^Applied/)).getByRole("article"), drag);
  fireEvent.dragOver(target, drag);
  expect(target).toHaveClass("over");
  fireEvent.drop(target, drag);
  expect(target).not.toHaveClass("over");
  expect(onMove).toHaveBeenCalledExactlyOnceWith(designer, "OFFER");
});

it("ignores drops in the same column and unrecognized card IDs", () => {
  const { onMove } = renderBoard();
  for (const id of [developer.id, 999]) {
    fireEvent.drop(column(/^Wishlist/), { dataTransfer: { getData: () => String(id) } });
  }
  expect(onMove).not.toHaveBeenCalled();
});
