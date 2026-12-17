"""What the tests of the readers of public datasets share: a record made from the files of a test."""

from __future__ import annotations

import hashlib
import zipfile
from pathlib import Path

import pytest

from pyremoto.datasets import files as files_module
from pyremoto.datasets.registry import FileEntry, Record


def fake_record(monkeypatch, key: str, folder: Path, names: list[str], *, md5_only: tuple[str, ...] = (),
                absent: tuple[str, ...] = ()) -> Record:
    """A record of the files ``names`` as they are now in ``folder`` (or as the members of a zip there),
    and of the files ``absent``, which the record lists and the folder does not have."""
    entries = []
    for name in names:
        data = None
        for p in folder.rglob("*"):
            if p.is_file() and p.relative_to(folder).as_posix().endswith(name):
                data = p.read_bytes()
        if data is None:  # a member of a zip of the folder
            for z in folder.rglob("*.zip"):
                with zipfile.ZipFile(z) as zf:
                    for m in zf.namelist():
                        if (m == name or m.endswith("/" + name)) and not m.startswith("__MACOSX/"):
                            data = zf.read(m)
        entries.append(FileEntry(name, len(data), hashlib.md5(data).hexdigest(),
                                 None if name in md5_only else hashlib.sha256(data).hexdigest()))
    entries += [FileEntry(name, 1, None, "0" * 64) for name in absent]
    rec = Record(key=key, title="a test", licence="CC0", files=tuple(entries))
    monkeypatch.setattr(files_module, "record", lambda k: rec if k == key else pytest.fail(f"record {k}"))
    return rec
