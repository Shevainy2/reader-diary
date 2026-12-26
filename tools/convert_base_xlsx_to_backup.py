"""Convert the user's Base.xlsx reading journal into a ReaderDiary backup JSON.

Usage:
    python tools/convert_base_xlsx_to_backup.py fb2/Base.xlsx artifacts/Base-import.json

The workbook layout (sheet "Лист1") used by this converter:
  A — Фамилия (or comma-separated full author names), B — Имя,
  C — Название, D — Серия, E — Статус ("Прочел"/"Читаю"),
  F — Дата прочтения, G — Описание (book annotation),
  H — personal review (only row 2 is filled), I — source link (only row 2).
Rows with an empty title and the trailing unlinked text fragments below the table
are intentionally ignored.
"""
from __future__ import annotations

import argparse
import datetime as dt
import json
import re
import time
from pathlib import Path
from zoneinfo import ZoneInfo

from openpyxl import load_workbook

ZONE = ZoneInfo("Europe/Kiev")
STATUS_MAP = {"Прочел": "READ", "Читаю": "READING"}
URL_RE = re.compile(r"^https?://\S+$", re.IGNORECASE)
WORK_ID_RE = re.compile(r"/work/(\d+)")


def clean(value) -> str:
    if value is None:
        return ""
    return re.sub(r"\s+", " ", str(value).replace("\u00a0", " ")).strip()


def normalized(value: str) -> str:
    return re.sub(r"\s+", " ", value.strip().lower().replace("ё", "е"))


def epoch_ms(value: dt.datetime) -> int:
    if value.tzinfo is None:
        value = value.replace(tzinfo=ZONE)
    return int(value.timestamp() * 1000)


def parse_authors(last_names: str, first_names: str) -> list[str]:
    """Build full author names from A/B or split comma-separated A cells."""
    if first_names and last_names and "," not in last_names and "," not in first_names:
        return [clean(f"{first_names} {last_names}")]
    parts = [clean(part) for part in (last_names or first_names).split(",")]
    return [part for part in parts if part]


def convert(source: Path) -> tuple[dict, dict]:
    workbook = load_workbook(source, data_only=True, read_only=True)
    sheet = workbook["Лист1"] if "Лист1" in workbook.sheetnames else workbook.active
    rows = list(sheet.iter_rows(values_only=True))

    books, authors, series_list, book_authors = [], [], [], []
    reviews, sources, sessions = [], [], []
    author_ids: dict[str, int] = {}
    series_ids: dict[str, int] = {}
    next_source_id = 1
    next_session_id = 1
    next_review_id = 1
    skipped_empty_title = 0
    cleaned_descriptions = 0
    annotations = 0
    read_count = reading_count = 0

    for row_number, raw in enumerate(rows[1:], start=2):
        values = list(raw) + [None] * max(0, 9 - len(raw))
        title = clean(values[2])
        if not title:
            skipped_empty_title += 1
            continue
        if len(title) > 300:
            raise ValueError(f"Title on row {row_number} is longer than 300 characters")
        status_raw = clean(values[4])
        if status_raw not in STATUS_MAP:
            raise ValueError(f"Unknown status on row {row_number}: {status_raw!r}")
        status = STATUS_MAP[status_raw]
        date_value = values[5]
        if not isinstance(date_value, (dt.datetime, dt.date)):
            raise ValueError(f"Date on row {row_number} is not a date: {date_value!r}")
        if isinstance(date_value, dt.date) and not isinstance(date_value, dt.datetime):
            date_value = dt.datetime.combine(date_value, dt.time(12, 0))
        # Noon local time keeps the calendar date stable when the phone formats it.
        date_value = dt.datetime(date_value.year, date_value.month, date_value.day, 12, 0, tzinfo=ZONE)
        timestamp = epoch_ms(date_value)

        book_id = len(books) + 1
        book_authors_for_row: list[int] = []
        for author_name in parse_authors(clean(values[0]), clean(values[1])):
            key = normalized(author_name)
            author_id = author_ids.get(key)
            if author_id is None:
                author_id = len(authors) + 1
                author_ids[key] = author_id
                authors.append({"id": author_id, "name": author_name, "normalizedName": key})
            if author_id not in book_authors_for_row:
                book_authors_for_row.append(author_id)
                book_authors.append({"bookId": book_id, "authorId": author_id})

        series_name = clean(values[3])
        series_id = None
        if series_name:
            key = normalized(series_name)
            series_id = series_ids.get(key)
            if series_id is None:
                series_id = len(series_list) + 1
                series_ids[key] = series_id
                series_list.append({
                    "id": series_id, "name": series_name, "normalizedName": key,
                    "totalVolumes": None, "isCompleted": False,
                })

        description = clean(values[6])
        annotation = None
        source_url = clean(values[8]) or None
        if description:
            cleaned_descriptions += 1
            if description.lower().startswith("аннотация:"):
                description = description.split(":", 1)[1].strip()
            if not description or description.startswith("#"):
                # Empty "Аннотация:" and Excel errors (#NAME?) are not book descriptions.
                description = ""
            elif URL_RE.match(description):
                source_url = source_url or description
                description = ""
        if description:
            annotation = description
            annotations += 1

        review_text = clean(values[7]) if len(values) > 7 else ""
        if review_text:
            reviews.append({
                "id": next_review_id, "bookId": book_id, "text": review_text, "rating": None,
                "createdAt": timestamp, "updatedAt": timestamp,
            })
            next_review_id += 1

        if source_url:
            source_type = "URL"
            if "searchfloor.org" in source_url:
                source_type = "SEARCHFLOOR"
            elif "author.today" in source_url:
                source_type = "AUTHOR_TODAY"
            work_match = WORK_ID_RE.search(source_url)
            sources.append({
                "id": next_source_id, "bookId": book_id, "sourceType": source_type,
                "url": source_url, "externalId": work_match.group(1) if work_match else None,
                "title": "Ссылка из таблицы Base.xlsx", "isPrimary": True, "fetchedAt": timestamp,
            })
            next_source_id += 1

        books.append({
            "id": book_id,
            "title": title,
            "subtitle": None,
            "annotation": annotation,
            "coverFile": None,
            "coverRemoteUrl": None,
            "seriesId": series_id,
            "seriesNumber": None,
            "publicationYear": None,
            "publisher": None,
            "isbn": None,
            "language": None,
            "originalLanguage": None,
            "translators": None,
            "keywords": None,
            "format": "PAPER",
            "status": status,
            "currentPage": None,
            "totalPages": None,
            "rating": None,
            "textCharacters": None,
            "publicationStatus": None,
            "sourceUrl": source_url,
            "addedAt": timestamp,
            "updatedAt": timestamp,
            "startedAt": timestamp if status == "READING" else None,
            "finishedAt": timestamp if status == "READ" else None,
            "favorite": False,
            "manualFields": None,
        })
        if status == "READ":
            read_count += 1
            sessions.append({
                "id": next_session_id, "bookId": book_id, "startedAt": timestamp,
                "finishedAt": timestamp, "kind": "FIRST", "startPage": None, "endPage": None,
                "pagesRead": 0, "note": None,
            })
            next_session_id += 1
        else:
            reading_count += 1

    envelope = {
        "format": "reader-diary-backup",
        "version": 1,
        "exportedAt": int(time.time() * 1000),
        "coverFiles": [],
        "books": books,
        "authors": authors,
        "series": series_list,
        "genres": [],
        "bookAuthors": book_authors,
        "bookGenres": [],
        "sessions": sessions,
        "progress": [],
        "notes": [],
        "quotes": [],
        "reviews": reviews,
        "goals": [],
        "sources": sources,
        "history": [],
    }
    report = {
        "books": len(books), "read": read_count, "reading": reading_count,
        "authors": len(authors), "series": len(series_list), "annotations": annotations,
        "reviews": len(reviews), "sessions": len(sessions), "sources": len(sources),
        "descriptions_found": cleaned_descriptions, "rows_without_title_below_table": skipped_empty_title,
    }
    return envelope, report


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("xlsx", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    envelope, report = convert(args.xlsx)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(envelope, ensure_ascii=False, indent=1), encoding="utf-8")
    print(json.dumps(report, ensure_ascii=False, indent=1))
    print(f"Written: {args.output}")


if __name__ == "__main__":
    main()
