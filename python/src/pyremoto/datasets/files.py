"""The folder of a downloaded dataset: where its files are, whether they are the files of the
record, and how to read them without running anything that came with them.

The folder is the one where the user downloaded the dataset, laid out as its source lays it out.
A file of the record is found by its name as the record writes it, anywhere under the folder (a
record names ``Task 1/Manual labeling/A01.xlsx`` and the archive puts it under
``ScientificData/``), or, for a file the record lists from inside one of its zips, inside that
zip. Nothing is downloaded and nothing is extracted: a zip is read in place.

Before a reader uses a file, it checks it against the record: its size and its sha256 (or its md5
where the record has no sha256). The hash of a large file takes time, so a file whose size and
modification time have not changed since it was last checked is not hashed again: the result is
kept in ``datasets-checked.json`` in the cache folder of pyremoto (``PYREMOTO_CACHE``, or
``~/.cache/pyremoto``).

The formats are read by the libraries made for them: MAT v5 by SciPy and MAT v7.3 by h5py. An xlsx
workbook is a zip of XML, read with the standard library, and a CSV file by the standard library
too, its delimiter (``,`` or ``;``) found from its header and its decimal mark (point or comma) by
:func:`number`. A ``.npy`` is read only if it holds numbers: one of objects is a pickle, and opening
a pickle runs code, so it is refused.
"""

from __future__ import annotations

import csv
import hashlib
import io
import json
import os
import re
import stat
import zipfile
from dataclasses import dataclass, field
from pathlib import Path, PurePosixPath
from typing import IO, Iterable, Sequence

import numpy as np

from .registry import FileEntry, Record, record

__all__ = ["DatasetError", "FileCheck", "Verification", "DatasetFolder", "verify", "read_csv_table",
           "read_xlsx", "load_mat", "load_npy"]

CHUNK = 1 << 22


class DatasetError(Exception):
    """A file of a dataset is missing, has changed, or cannot be read safely."""


@dataclass(frozen=True)
class FileCheck:
    """The check of one file of the record: ``ok``, ``missing``, ``changed`` (another size or hash)
    or ``unchecked`` (found, not compared). ``where`` is the path found, or the zip and the member."""

    name: str
    status: str
    where: str = ""
    detail: str = ""


@dataclass
class Verification:
    """The files of a record that a reader needs, checked in a folder."""

    key: str
    folder: Path
    checks: list[FileCheck] = field(default_factory=list)

    @property
    def ok(self) -> bool:
        return all(c.status in ("ok", "unchecked") for c in self.checks)

    @property
    def missing(self) -> list[str]:
        return [c.name for c in self.checks if c.status == "missing"]

    @property
    def changed(self) -> list[str]:
        return [c.name for c in self.checks if c.status == "changed"]

    def raise_if_failed(self) -> None:
        if not self.ok:
            raise DatasetError(str(self))

    def __str__(self) -> str:
        lines = [f"{self.key} in {self.folder}: {sum(c.status == 'ok' for c in self.checks)} of "
                 f"{len(self.checks)} files as in the record"]
        for c in self.checks:
            if c.status not in ("ok", "unchecked"):
                lines.append(f"  {c.status}: {c.name}" + (f" ({c.detail})" if c.detail else ""))
        return "\n".join(lines)


def _cache_file() -> Path:
    base = os.environ.get("PYREMOTO_CACHE")
    return (Path(base) if base else Path.home() / ".cache" / "pyremoto") / "datasets-checked.json"


def _load_cache() -> dict:
    try:
        return json.loads(_cache_file().read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return {}


def _save_cache(cache: dict) -> None:
    path = _cache_file()
    try:
        path.parent.mkdir(parents=True, exist_ok=True)
        tmp = path.with_suffix(".tmp")
        tmp.write_text(json.dumps(cache, indent=0, sort_keys=True), encoding="utf-8")
        tmp.replace(path)
    except OSError:
        pass  # a cache that cannot be written only costs time


def _digest(stream: IO[bytes], algorithm: str) -> str:
    h = hashlib.new(algorithm)
    while True:
        block = stream.read(CHUNK)
        if not block:
            return h.hexdigest()
        h.update(block)


def check_member_name(name: str) -> None:
    """Refuses a member of a zip that could land outside a folder: ``..``, an absolute path, a
    drive letter or a backslash."""
    p = PurePosixPath(name)
    if ".." in p.parts or name.startswith(("/", "\\")) or re.match(r"^[A-Za-z]:", name) or "\\" in name:
        raise DatasetError(f"a member of a zip with an unsafe name: {name!r}")


class DatasetFolder:
    """The folder of one dataset of ``datasets/``, checked against its record.

    ``check`` is ``"hash"`` (the size and the hash; the default), ``"size"`` (only the size) or
    ``"none"`` (the files only have to be there).
    """

    def __init__(self, key: str, folder: str | Path, *, check: str = "hash"):
        if check not in ("hash", "size", "none"):
            raise ValueError(f"check must be 'hash', 'size' or 'none', not {check!r}")
        self.record: Record = record(key)
        self.folder = Path(folder)
        if not self.folder.is_dir():
            raise DatasetError(f"{key}: {self.folder} is not a folder")
        self.check = check
        self._index: list[tuple[str, Path]] | None = None
        self._zips: dict[str, zipfile.ZipFile] = {}

    # -------------------------------------------------------------------- finding the files

    def _files(self) -> list[tuple[str, Path]]:
        if self._index is None:
            self._index = sorted((p.relative_to(self.folder).as_posix(), p)
                                 for p in self.folder.rglob("*") if p.is_file())
        return self._index

    def path(self, name: str, *, within: str | None = None) -> Path | None:
        """The file of the record called ``name``, anywhere under the folder, or ``None``. Where the
        same name is in several places (the extracted copy of a zip that has it in several folders),
        ``within`` keeps those whose path has it."""
        found = [p for rel, p in self._files() if rel == name or rel.endswith("/" + name)]
        if within is not None:
            found = [p for p in found if within in p.relative_to(self.folder).as_posix()]
        if len(found) > 1:
            raise DatasetError(f"{self.record.key}: {name!r} is in {len(found)} places under {self.folder}: "
                               + ", ".join(str(p) for p in found))
        return found[0] if found else None

    def _zip_holding(self, name: str, *, within: str | None = None) -> tuple[str, str] | None:
        """The zip of the record and its member called ``name`` (or ending in it), or ``None``. Where
        the same name is in several folders of the zips, ``within`` keeps the members whose path has
        it; if still more than one is left, which one is meant cannot be told."""
        found = []
        for f in self.record.files:
            if not f.name.lower().endswith(".zip") or f.name == name:
                continue
            if self.path(f.name) is None:
                continue
            for member in self.members(f.name):
                if (member == name or member.endswith("/" + name)) and (within is None or within in member):
                    found.append((f.name, member))
        if len(found) > 1:
            raise DatasetError(f"{self.record.key}: {name!r} is in {len(found)} places inside the zips: "
                               + ", ".join(f"{z}:{m}" for z, m in found) + " (within= tells which)")
        return found[0] if found else None

    # -------------------------------------------------------------------- checking them

    def verify(self, names: Iterable[str] | None = None, *, within: str | None = None) -> Verification:
        """Checks the files ``names`` of the record (all of them by default). ``within``, as in
        :meth:`path`, chooses among copies of a name in several folders."""
        names = list(self.record.names if names is None else names)
        out = Verification(self.record.key, self.folder)
        cache = _load_cache() if self.check == "hash" else {}
        dirty = False
        for name in names:
            entry = self.record.file(name)
            path = self.path(name, within=within)
            if path is not None:
                check, changed = self._check_path(entry, path, cache)
            else:
                inside = self._zip_holding(name, within=within)
                check, changed = ((FileCheck(name, "missing", detail="not under the folder"), False) if inside is None
                                  else self._check_member(entry, *inside, cache))
            dirty |= changed
            out.checks.append(check)
        if dirty:
            _save_cache(cache)
        return out

    def require(self, names: Iterable[str], *, within: str | None = None) -> None:
        """Checks ``names`` and raises :class:`DatasetError` saying which is missing or changed."""
        self.verify(names, within=within).raise_if_failed()

    def _check_path(self, entry: FileEntry, path: Path, cache: dict) -> tuple[FileCheck, bool]:
        size = path.stat().st_size
        if self.check == "none":
            return FileCheck(entry.name, "unchecked", str(path)), False
        if size != entry.bytes:
            return FileCheck(entry.name, "changed", str(path), f"{size:,} bytes, the record has {entry.bytes:,}"), False
        if self.check == "size":
            return FileCheck(entry.name, "ok", str(path)), False
        algorithm, expected = ("sha256", entry.sha256) if entry.sha256 else ("md5", entry.md5)
        if not expected:
            return FileCheck(entry.name, "ok", str(path), "the record has no hash"), False
        key = f"{path.resolve()}|{size}|{path.stat().st_mtime_ns}|{algorithm}"
        got = cache.get(key)
        computed = got is None
        if computed:
            with open(path, "rb") as fh:
                got = _digest(fh, algorithm)
            cache[key] = got
        if got != expected:
            return FileCheck(entry.name, "changed", str(path), f"another {algorithm}"), computed
        return FileCheck(entry.name, "ok", str(path)), computed

    def _check_member(self, entry: FileEntry, zip_name: str, member: str, cache: dict) -> tuple[FileCheck, bool]:
        where = f"{zip_name}:{member}"
        info = self._zip(zip_name).getinfo(member)
        if self.check == "none":
            return FileCheck(entry.name, "unchecked", where), False
        if info.file_size != entry.bytes:
            return FileCheck(entry.name, "changed", where, f"{info.file_size:,} bytes, the record has {entry.bytes:,}"), False
        if self.check == "size" or not (entry.sha256 or entry.md5):
            return FileCheck(entry.name, "ok", where), False
        algorithm, expected = ("sha256", entry.sha256) if entry.sha256 else ("md5", entry.md5)
        zpath = self.path(zip_name)
        st = zpath.stat()
        key = f"{zpath.resolve()}|{st.st_size}|{st.st_mtime_ns}|{member}|{algorithm}"
        got = cache.get(key)
        computed = got is None
        if computed:
            with self._zip(zip_name).open(member) as fh:
                got = _digest(fh, algorithm)
            cache[key] = got
        return (FileCheck(entry.name, "ok" if got == expected else "changed", where,
                          "" if got == expected else f"another {algorithm}"), computed)

    # -------------------------------------------------------------------- reading them

    def _zip(self, zip_name: str) -> zipfile.ZipFile:
        if zip_name not in self._zips:
            path = self.path(zip_name)
            if path is None:
                raise DatasetError(f"{self.record.key}: {zip_name} is not under {self.folder}")
            z = zipfile.ZipFile(path)
            for info in z.infolist():
                check_member_name(info.filename)
                if stat.S_ISLNK(info.external_attr >> 16):
                    raise DatasetError(f"{zip_name}: the member {info.filename!r} is a link")
            self._zips[zip_name] = z
        return self._zips[zip_name]

    def members(self, zip_name: str) -> list[str]:
        """The files inside a zip of the record, without folders and without the ``__MACOSX`` copies."""
        return [i.filename for i in self._zip(zip_name).infolist()
                if not i.is_dir() and not i.filename.startswith("__MACOSX/") and "/__MACOSX/" not in i.filename]

    def read_member(self, zip_name: str, member: str) -> bytes:
        return self._zip(zip_name).read(member)

    def open(self, name: str, *, within: str | None = None) -> IO[bytes]:
        """A file of the record, from the folder or from inside its zip, opened for reading."""
        path = self.path(name, within=within)
        if path is not None:
            return open(path, "rb")
        inside = self._zip_holding(name, within=within)
        if inside is None:
            raise DatasetError(f"{self.record.key}: {name} is not under {self.folder}")
        return io.BytesIO(self.read_member(*inside))

    def close(self) -> None:
        for z in self._zips.values():
            z.close()
        self._zips.clear()

    def __enter__(self) -> "DatasetFolder":
        return self

    def __exit__(self, *exc) -> None:
        self.close()


def verify(key: str, folder: str | Path, names: Iterable[str] | None = None, *, check: str = "hash",
           within: str | None = None) -> Verification:
    """Checks the files of the record ``key`` in ``folder`` (all of them, or ``names``)."""
    with DatasetFolder(key, folder, check=check) as d:
        return d.verify(names, within=within)


# ------------------------------------------------------------------------ formats


def read_csv_table(source: str | Path | bytes | IO[bytes], *, encoding: str = "utf-8-sig") -> tuple[list[str], list[list[str]]]:
    """The header and the rows of a CSV file, its dialect found from the header: the delimiter
    (``,`` or ``;``). The cells stay text; :func:`number` reads them with the decimal comma or point."""
    if isinstance(source, (str, Path)):
        text = Path(source).read_text(encoding=encoding)
    elif isinstance(source, bytes):
        text = source.decode(encoding)
    else:
        text = source.read().decode(encoding)
    first = text.split("\n", 1)[0]
    delimiter = ";" if first.count(";") > first.count(",") else ","
    rows = list(csv.reader(io.StringIO(text), delimiter=delimiter))
    while rows and not any(c.strip() for c in rows[-1]):
        rows.pop()
    return rows[0], rows[1:]


def number(cell: str) -> float:
    """A cell of a CSV file as a number, with a decimal comma or point; NaN when empty or ``NA``."""
    cell = cell.strip()
    if cell in ("", "NA", "NaN", "nan", "-"):
        return float("nan")
    return float(cell.replace(",", ".")) if cell.count(",") == 1 and "." not in cell else float(cell)


_XLSX = "{http://schemas.openxmlformats.org/spreadsheetml/2006/main}"
_XLSX_REL = "{http://schemas.openxmlformats.org/officeDocument/2006/relationships}"


def _column(ref: str) -> int:
    n = 0
    for ch in re.match(r"[A-Z]+", ref).group(0):
        n = n * 26 + ord(ch) - 64
    return n - 1


def read_xlsx(source: str | Path | bytes | IO[bytes]) -> dict[str, list[list]]:
    """Every sheet of an xlsx workbook, by name, as rows of values: the values stored in the cells
    (a number, a text, or ``None`` for an empty cell), not their formulas. Read with the standard
    library (an xlsx is a zip of XML), so it needs nothing else; a date stays the number Excel keeps."""
    import xml.etree.ElementTree as ET

    data = Path(source).read_bytes() if isinstance(source, (str, Path)) else (
        source if isinstance(source, bytes) else source.read())
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        for info in z.infolist():
            check_member_name(info.filename)
        names = z.namelist()
        shared = ["".join(t.text or "" for t in si.iter(f"{_XLSX}t"))
                  for si in ET.fromstring(z.read("xl/sharedStrings.xml")).findall(f"{_XLSX}si")] \
            if "xl/sharedStrings.xml" in names else []
        book = ET.fromstring(z.read("xl/workbook.xml"))
        rels = ET.fromstring(z.read("xl/_rels/workbook.xml.rels"))
        target = {r.get("Id"): r.get("Target") for r in rels}
        out = {}
        for sheet in book.iter(f"{_XLSX}sheet"):
            path = target[sheet.get(f"{_XLSX_REL}id")].lstrip("/")
            path = path if path.startswith("xl/") else "xl/" + path
            root = ET.fromstring(z.read(path))
            rows = []
            for r in root.iter(f"{_XLSX}row"):
                cells = {}
                for c in r.findall(f"{_XLSX}c"):
                    kind = c.get("t")
                    if kind == "inlineStr":
                        cells[_column(c.get("r"))] = "".join(t.text or "" for t in c.iter(f"{_XLSX}t"))
                        continue
                    v = c.find(f"{_XLSX}v")
                    if v is None or v.text is None:
                        continue
                    cells[_column(c.get("r"))] = (shared[int(v.text)] if kind == "s" else
                                                  v.text if kind in ("str", "e") else
                                                  bool(int(v.text)) if kind == "b" else float(v.text))
                row = [None] * (max(cells) + 1 if cells else 0)
                for k, x in cells.items():
                    row[k] = x
                index = int(r.get("r")) - 1 if r.get("r") else len(rows)
                while len(rows) < index:
                    rows.append([])
                rows.append(row)
            out[sheet.get("name")] = rows
        return out


_HDF5 = b"\x89HDF\r\n\x1a\n"


def load_mat(source: str | Path | bytes | IO[bytes], variable_names: Sequence[str] | None = None, **kwargs) -> dict:
    """A MAT file: v5 and earlier by ``scipy.io.loadmat`` (with ``kwargs``), v7.3 (HDF5) by h5py,
    returned as a dict of NumPy arrays of its top-level datasets. Needs SciPy, and h5py for v7.3."""
    if isinstance(source, (str, Path)):
        data = Path(source).read_bytes()
    elif isinstance(source, bytes):
        data = source
    else:
        data = source.read()
    if data[512:520] == _HDF5:
        try:
            import h5py
        except ImportError as e:  # pragma: no cover
            raise ImportError("a MAT v7.3 file needs h5py: pip install \"pyremoto[datasets]\"") from e
        out = {}
        with h5py.File(io.BytesIO(data), "r") as f:
            for k in (variable_names or [k for k in f.keys() if not k.startswith("#")]):
                if k in f and isinstance(f[k], h5py.Dataset):
                    out[k] = np.asarray(f[k])
        return out
    try:
        import scipy.io
    except ImportError as e:  # pragma: no cover
        raise ImportError("a MAT file needs SciPy: pip install \"pyremoto[datasets]\"") from e
    return scipy.io.loadmat(io.BytesIO(data), variable_names=variable_names, **kwargs)


def load_npy(source: str | Path | bytes | IO[bytes]) -> np.ndarray:
    """A ``.npy`` of numbers. One of objects is a pickle, whose loading runs code: it is refused."""
    if isinstance(source, (str, Path)):
        source = Path(source).read_bytes()
    stream = io.BytesIO(source) if isinstance(source, bytes) else source
    try:
        return np.load(stream, allow_pickle=False)
    except ValueError as e:
        raise DatasetError(f"a .npy of objects (a pickle) is not opened: {e}") from e
