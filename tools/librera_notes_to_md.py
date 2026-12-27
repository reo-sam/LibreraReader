#!/usr/bin/env python3
"""Librera Notes -> Markdown: spoken bookmarks, highlights and margin notes, one note per book.

    python librera_notes_to_md.py FOLDER OUTPUT_FOLDER [part of a book's file name]

FOLDER holds app-Bookmarks.json and app-Annotations.json, copied from the phone
(Librera/profile.<name>/device.<model>/). The epub is not needed. Plain Python, no packages.

A book's note is written once. On a later run only what was made since is added, at its end,
so whatever you trimmed or wrote in the note stays as you left it.
"""
import datetime
import json
import re
import sys
from pathlib import Path

# Librera's own numbering, com.foobnix.pdf.info.model.AnnotationType
KINDS = {8: "highlight", 9: "underline", 11: "strikethrough"}


def load(folder, name):
    items = {}
    for path in sorted(Path(folder).rglob(name)):
        with open(path, encoding="utf-8-sig") as f:
            data = json.load(f)
        for key, item in data.items():
            if isinstance(item, dict) and item.get("path"):
                items[(item["path"], key)] = item
    return list(items.values())


def book_of(item):
    return re.split(r"[/\\]", item["path"])[-1]


def one_line(text):
    return re.sub(r"\s+", " ", text or "").strip()


def quoted(text):
    return ["> " + line if line.strip() else ">" for line in text.strip().splitlines()]


def bookmark_block(item, quick):
    line, before = one_line(item.get("line")), one_line(item.get("prevLine"))
    typed = (item.get("text") or "").strip()
    out = [f"> [!quote] {place(item)} · heard"]
    out.append("> " + (before + " " if before else "") + f"=={line}==")
    if typed and typed != quick:
        out += [">"] + quoted("**Note:** " + typed)
    return out


def mark_block(item):
    text = one_line(item.get("text"))
    kind = KINDS.get(item.get("type", 8), "highlight")
    if kind == "underline":
        text = f"<u>{text}</u>"
    elif kind == "strikethrough":
        text = f"~~{text}~~"
    out = [f"> [!quote] {place(item)} · {kind} {item.get('color', '')}".rstrip(), "> " + text]
    if (item.get("note") or "").strip():
        out += [">"] + quoted("**Note:** " + item["note"].strip())
    return out


def place(item):
    day = datetime.datetime.fromtimestamp(item["t"] / 1000).strftime("%Y-%m-%d")
    return f"{item.get('p', 0) * 100:.1f}% · {day}"


def main():
    args = sys.argv[1:]
    if len(args) not in (2, 3):
        sys.exit(__doc__)
    folder, out_dir = Path(args[0]), Path(args[1])
    wanted = args[2].lower() if len(args) == 3 else ""
    bookmarks = load(folder, "app-Bookmarks.json")
    marks = load(folder, "app-Annotations.json")
    if not bookmarks and not marks:
        sys.exit(f"No app-Bookmarks.json or app-Annotations.json with anything in it under {folder}")

    # The label Librera gives a quick bookmark, in whatever language the app is in
    labels = [b.get("text") for b in bookmarks if one_line(b.get("line"))]
    quick = max(set(labels), key=labels.count) if labels else "Quick Bookmark"

    books = {}
    pages_only = {}
    for b in bookmarks:
        if one_line(b.get("line")):
            books.setdefault(book_of(b), []).append((b, bookmark_block(b, quick)))
        else:
            pages_only[book_of(b)] = pages_only.get(book_of(b), 0) + 1
    for m in marks:
        books.setdefault(book_of(m), []).append((m, mark_block(m)))

    out_dir.mkdir(parents=True, exist_ok=True)
    for book, items in sorted(books.items()):
        if wanted not in book.lower():
            continue
        title = re.sub(r"(\.fb2)?\.[A-Za-z0-9]+$", "", book).strip()
        path = out_dir / (re.sub(r'[<>:"/\\|?*#^\[\]]', " ", title).strip()[:120] + " - Librera.md")
        old = path.read_text(encoding="utf-8") if path.exists() else ""
        seen = re.search(r"^librera_until: (\d+)", old, re.M)
        if old and not seen:
            print(f"skipped, not made by this script: {path.name}")
            continue
        since = int(seen.group(1)) if seen else 0
        new = sorted((i for i in items if i[0]["t"] > since), key=lambda i: (i[0].get("p", 0), i[0]["t"]))
        if not new:
            print(f"nothing new: {path.name}")
            continue
        until = max(i[0]["t"] for i in new)
        body = "\n\n".join("\n".join(block) for _, block in new) + "\n"
        if old:
            text = re.sub(r"^librera_until: \d+", f"librera_until: {until}", old, count=1, flags=re.M)
            text = text.rstrip() + f"\n\n## Added {datetime.date.today()}\n\n" + body
        else:
            safe = title.replace("\\", "\\\\").replace('"', '\\"')
            text = (f'---\ntitle: "{safe}"\nsource: librera\ntags: [book-highlights]\n'
                    f"librera_until: {until}\n---\n\n# {title}\n\n" + body)
        path.write_text(text, encoding="utf-8")
        print(f"{'added to' if old else 'written'}: {path.name} ({len(new)})")
    for book, n in sorted(pages_only.items()):
        if wanted in book.lower():
            print(f"{n} page-only bookmark(s), no sentence kept, use the older script: {book}")


if __name__ == "__main__":
    main()
