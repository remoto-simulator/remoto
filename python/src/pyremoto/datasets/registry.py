"""The records of the public datasets, as ``datasets/*.md`` of the repository writes them.

Each record ends with a table of the files that were read, their size in bytes and their hashes
(md5 where the source publishes one, sha256 always). ``registry.json``, next to this file, is that
table for every record, so that an installed pyremoto checks the files without the repository; it
is generated from the records with

    python -m pyremoto.datasets DATASETS_FOLDER

and a test of the repository checks that the two agree.
"""

from __future__ import annotations

import json
import re
import sys
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path

__all__ = ["FileEntry", "Record", "records", "record", "parse_record", "build_registry"]

_REGISTRY = Path(__file__).with_name("registry.json")


@dataclass(frozen=True)
class FileEntry:
    """One file of a record: its name as the record writes it (a path with forward slashes, from
    the folder of the dataset or from inside one of its zips), its size and its hashes."""

    name: str
    bytes: int
    md5: str | None
    sha256: str | None


@dataclass(frozen=True)
class Record:
    """A record of ``datasets/``: its key (the name of the file), its title, the licence it found
    (``None`` when it found none: such a dataset is read only to compare, and nothing derived from
    it enters the repository) and its files."""

    key: str
    title: str
    licence: str | None
    files: tuple[FileEntry, ...]

    def file(self, name: str) -> FileEntry:
        for f in self.files:
            if f.name == name:
                return f
        raise KeyError(f"{self.key}: no file {name!r} in the record")

    @property
    def names(self) -> list[str]:
        return [f.name for f in self.files]


_ROW = re.compile(r"^\|(.*)\|\s*$")


def _cells(line: str) -> list[str]:
    return [c.strip() for c in _ROW.match(line).group(1).split("|")]


def _code(cell: str) -> str:
    cell = cell.strip()
    if cell.startswith("`") and cell.endswith("`"):
        return cell[1:-1]
    return cell


def _licence(text: str) -> str | None:
    lines = text.splitlines()
    start = next((i for i, l in enumerate(lines) if l.lower().startswith("- licence checked:")), None)
    if start is None:
        raise ValueError("no line '- Licence checked:'")
    bullet = [lines[start]]
    for l in lines[start + 1:]:
        if not l.startswith("  "):
            break
        bullet.append(l.strip())
    line = " ".join(bullet)
    if "no licence" in line:
        return None
    verdict = line.split("→", 1)[1].split(". ", 1)[0] if "→" in line else line
    for name in ("CC BY 4.0", "CC0", "MIT"):
        if name in verdict:
            return name
    raise ValueError(f"licence not recognised: {line!r}")


def parse_record(key: str, text: str) -> Record:
    """Reads a record of ``datasets/``: its title, its licence and the table of its files."""
    lines = text.splitlines()
    title = lines[0].lstrip("#").strip()
    try:
        start = next(i for i, l in enumerate(lines) if l.strip().lower() == "## files")
    except StopIteration:
        raise ValueError(f"{key}: no section '## Files'") from None
    head = next(i for i in range(start, len(lines)) if lines[i].startswith("|"))
    columns = [c.lower() for c in _cells(lines[head])]
    if columns[:2] != ["file", "bytes"] or "sha256" not in columns:
        raise ValueError(f"{key}: the table of files has the columns {columns}")
    files = []
    for line in lines[head + 2:]:
        if not line.startswith("|"):
            break
        cells = dict(zip(columns, _cells(line)))
        md5 = _code(cells.get("md5", "")) or None
        sha = _code(cells.get("sha256", "")) or None
        files.append(FileEntry(name=_code(cells["file"]), bytes=int(cells["bytes"].replace(",", "")),
                               md5=md5, sha256=sha))
    names = [f.name for f in files]
    if len(set(names)) != len(names):
        raise ValueError(f"{key}: a file appears twice in the table")
    return Record(key=key, title=title, licence=_licence(text), files=tuple(files))


def build_registry(folder: str | Path) -> dict:
    """The content of ``registry.json`` from the records of a ``datasets/`` folder."""
    out = {}
    for path in sorted(Path(folder).glob("*.md")):
        if path.stem.lower() == "readme":
            continue
        r = parse_record(path.stem, path.read_text(encoding="utf-8"))
        out[r.key] = {"title": r.title, "licence": r.licence,
                      "files": [[f.name, f.bytes, f.md5, f.sha256] for f in r.files]}
    return out


@lru_cache(maxsize=1)
def records() -> dict[str, Record]:
    """Every record, from the ``registry.json`` installed with pyremoto."""
    data = json.loads(_REGISTRY.read_text(encoding="utf-8"))
    return {k: Record(key=k, title=v["title"], licence=v["licence"],
                      files=tuple(FileEntry(n, b, m, s) for n, b, m, s in v["files"]))
            for k, v in data.items()}


def record(key: str) -> Record:
    try:
        return records()[key]
    except KeyError:
        raise KeyError(f"no record {key!r}; the records are {', '.join(sorted(records()))}") from None


def _main(argv: list[str]) -> int:
    if len(argv) != 1:
        print("usage: python -m pyremoto.datasets DATASETS_FOLDER", file=sys.stderr)
        return 2
    data = build_registry(argv[0])
    _REGISTRY.write_text(json.dumps(data, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{_REGISTRY}: {len(data)} records, {sum(len(v['files']) for v in data.values())} files")
    return 0

