"""The core of the readers of public datasets: the registry, the check of the files against it, the
reading of zips in place and the formats. No dataset is needed: the files are made here."""

from __future__ import annotations

import hashlib
import io
import json
import os
import zipfile
from pathlib import Path

import numpy as np
import pytest

from pyremoto.datasets import (DatasetError, DatasetFolder, Recording, load_mat, load_npy, number, read_csv_table,
                               read_xlsx, records, verify)
from pyremoto.datasets import files as files_module
from pyremoto.datasets.registry import FileEntry, Record, build_registry, parse_record

from datasets_helpers import fake_record

REPO_DATASETS = Path(__file__).resolve().parents[2] / "datasets"


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


# ------------------------------------------------------------------------ the registry


@pytest.mark.skipif(not REPO_DATASETS.is_dir(), reason="the datasets/ folder of the repository is not here")
def test_registry_json_is_the_records_of_the_repository():
    built = build_registry(REPO_DATASETS)
    installed = json.loads((Path(files_module.__file__).with_name("registry.json")).read_text(encoding="utf-8"))
    assert built == installed, "regenerate it: python -m pyremoto.datasets.registry datasets"


def test_every_record_has_files_with_a_hash():
    for key, rec in records().items():
        assert rec.files, key
        for f in rec.files:
            assert f.bytes > 0 and (f.sha256 or f.md5), (key, f.name)
            assert f.sha256 is None or len(f.sha256) == 64


def test_parse_record_reads_title_licence_and_table():
    text = ("# Someone et al. 2020\n\n- Licence checked: none on GitHub / no DOI → no licence: for comparison only.\n\n"
            "## Files\n\nThe files.\n\n| File | Bytes | md5 | sha256 |\n|---|---:|---|---|\n"
            "| `a/b.mat` | 1,234 | | `" + "0" * 64 + "` |\n| `c.zip` | 5 | `" + "1" * 32 + "` | `" + "2" * 64 + "` |\n")
    r = parse_record("someone2020", text)
    assert r.title == "Someone et al. 2020" and r.licence is None
    assert r.files[0] == FileEntry("a/b.mat", 1234, None, "0" * 64)
    assert r.file("c.zip").md5 == "1" * 32


def test_parse_record_reads_the_licence_of_a_bullet_on_two_lines():
    text = ("# X\n\n- Licence checked: cc-zero on Zenodo / CC0 1.0 in DataCite\n  → CC0. Something else.\n\n"
            "## Files\n\n| File | Bytes | sha256 |\n|---|---:|---|\n| `x` | 1 | `" + "3" * 64 + "` |\n")
    assert parse_record("x", text).licence == "CC0"


def test_parse_record_reads_the_mit_licence():
    text = ("# X\n\n- Licence checked: MIT, for the repository.\n\n"
            "## Files\n\n| File | Bytes | sha256 |\n|---|---:|---|\n| `x` | 1 | `" + "3" * 64 + "` |\n")
    assert parse_record("x", text).licence == "MIT"


# ------------------------------------------------------------------------ the check


def _rewrite(path: Path, data: bytes) -> None:
    """Writes ``data`` over a file already hashed, with a later time. The cache of hashes takes a file
    of the same size and the same time for the same file, and on Windows a write soon after another
    can keep the time it had."""
    before = path.stat().st_mtime_ns
    path.write_bytes(data)
    os.utime(path, ns=(before + 10**9, before + 10**9))


def test_verify_says_which_file_is_missing_or_changed(tmp_path, monkeypatch):
    (tmp_path / "sub").mkdir()
    (tmp_path / "sub" / "a.csv").write_text("x,y\n1,2\n")
    (tmp_path / "b.txt").write_text("hello")
    (tmp_path / "c.txt").write_text("gone soon")
    fake_record(monkeypatch, "test", tmp_path, ["sub/a.csv", "b.txt", "c.txt"])
    assert verify("test", tmp_path).ok
    (tmp_path / "c.txt").unlink()
    _rewrite(tmp_path / "b.txt", b"hellO")  # same size, another hash
    v = verify("test", tmp_path)
    assert not v.ok and v.missing == ["c.txt"] and v.changed == ["b.txt"]
    assert "missing: c.txt" in str(v) and "changed: b.txt" in str(v)
    assert verify("test", tmp_path, ["sub/a.csv"]).ok
    assert verify("test", tmp_path, ["b.txt"], check="size").ok
    with pytest.raises(DatasetError, match="c.txt"):
        DatasetFolder("test", tmp_path).require(["c.txt"])


def test_a_file_already_hashed_is_not_hashed_again(tmp_path, monkeypatch):
    (tmp_path / "a.bin").write_bytes(b"x" * 1000)
    fake_record(monkeypatch, "test", tmp_path, ["a.bin"])
    assert verify("test", tmp_path).ok
    calls = []
    real = files_module._digest
    monkeypatch.setattr(files_module, "_digest", lambda *a: calls.append(1) or real(*a))
    assert verify("test", tmp_path).ok and not calls


def test_the_md5_is_used_where_the_record_has_no_sha256(tmp_path, monkeypatch):
    (tmp_path / "a.bin").write_bytes(b"abc")
    fake_record(monkeypatch, "test", tmp_path, ["a.bin"], md5_only=("a.bin",))
    assert verify("test", tmp_path).ok
    _rewrite(tmp_path / "a.bin", b"abd")
    assert verify("test", tmp_path).changed == ["a.bin"]


def test_a_name_in_two_places_is_ambiguous(tmp_path, monkeypatch):
    for sub in ("one", "two"):
        (tmp_path / sub).mkdir()
        (tmp_path / sub / "a.txt").write_text("a")
    fake_record(monkeypatch, "test", tmp_path, ["one/a.txt"])
    d = DatasetFolder("test", tmp_path)
    with pytest.raises(DatasetError, match="2 places"):
        d.path("a.txt")
    assert d.path("a.txt", within="two") == tmp_path / "two" / "a.txt"


# ------------------------------------------------------------------------ zips


def _zip(path: Path, members: dict[str, bytes]) -> None:
    with zipfile.ZipFile(path, "w") as z:
        for name, data in members.items():
            z.writestr(name, data)


def test_a_zip_is_read_in_place_and_its_registered_members_checked(tmp_path, monkeypatch):
    _zip(tmp_path / "pack.zip", {"inner/x.txt": b"one", "__MACOSX/inner/._x.txt": b"junk", "inner/": b""})
    fake_record(monkeypatch, "test", tmp_path, ["pack.zip", "x.txt"])
    d = DatasetFolder("test", tmp_path)
    assert d.members("pack.zip") == ["inner/x.txt"]
    assert d.read_member("pack.zip", "inner/x.txt") == b"one"
    assert d.open("x.txt").read() == b"one"
    v = d.verify()
    assert v.ok and v.checks[1].where == "pack.zip:inner/x.txt"
    d.close()


def test_a_name_in_two_folders_of_a_zip_needs_within(tmp_path, monkeypatch):
    _zip(tmp_path / "pack.zip", {"big/x.txt": b"the large one", "small/x.txt": b"one"})
    rec = fake_record(monkeypatch, "test", tmp_path, ["pack.zip"])
    small = FileEntry("x.txt", 3, None, hashlib.sha256(b"one").hexdigest())
    both = Record(rec.key, rec.title, rec.licence, rec.files + (small,))
    monkeypatch.setattr(files_module, "record", lambda k: both)
    with DatasetFolder("test", tmp_path) as d:
        with pytest.raises(DatasetError, match="2 places"):
            d.require(["x.txt"])
        d.require(["x.txt"], within="small/")
        assert d.open("x.txt", within="small/").read() == b"one"
        assert d.verify(["x.txt"], within="big/").changed == ["x.txt"]


def test_the_hash_of_a_member_is_not_computed_twice(tmp_path, monkeypatch):
    _zip(tmp_path / "pack.zip", {"inner/x.txt": b"one"})
    fake_record(monkeypatch, "test", tmp_path, ["pack.zip", "x.txt"])
    calls, real = [], files_module._digest
    monkeypatch.setattr(files_module, "_digest", lambda fh, algorithm: calls.append(algorithm) or real(fh, algorithm))
    for _ in range(2):
        with DatasetFolder("test", tmp_path) as d:
            assert d.verify(["x.txt"]).ok
    assert calls == ["sha256"]


@pytest.mark.parametrize("bad", ["../evil.txt", "/abs.txt", "C:/drive.txt"])
def test_a_zip_with_an_unsafe_member_is_refused(tmp_path, monkeypatch, bad):
    _zip(tmp_path / "pack.zip", {bad: b"x"})
    fake_record(monkeypatch, "test", tmp_path, ["pack.zip"])
    with pytest.raises(DatasetError, match="unsafe"):
        DatasetFolder("test", tmp_path).members("pack.zip")


# ------------------------------------------------------------------------ formats


@pytest.mark.parametrize("text, values", [
    ("a,b\n1.5,2\n", [1.5, 2.0]),
    ("a;b\n1.5;2\n", [1.5, 2.0]),
    ("a;b\n1,5;2\n", [1.5, 2.0]),
    ("\ufeffa;b\n1,5;NA\n\n", [1.5, float("nan")]),
])
def test_the_three_dialects_of_csv(text, values):
    head, rows = read_csv_table(text.encode("utf-8"))
    assert head == ["a", "b"] and len(rows) == 1
    got = [number(c) for c in rows[0]]
    np.testing.assert_array_equal(got, values)


def _xlsx(sheets: dict[str, list[list]]) -> bytes:
    ns = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    strings: list[str] = []
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w") as z:
        book, rels = [], []
        for i, (name, rows) in enumerate(sheets.items(), start=1):
            xml_rows = []
            for r, row in enumerate(rows, start=1):
                cells = []
                for c, v in enumerate(row):
                    ref = f"{chr(65 + c)}{r}"
                    if v is None:
                        continue
                    if isinstance(v, str):
                        strings.append(v)
                        cells.append(f'<c r="{ref}" t="s"><v>{len(strings) - 1}</v></c>')
                    else:
                        cells.append(f'<c r="{ref}"><v>{v}</v></c>')
                xml_rows.append(f'<row r="{r}">{"".join(cells)}</row>')
            z.writestr(f"xl/worksheets/sheet{i}.xml",
                       f'<worksheet xmlns="{ns}"><sheetData>{"".join(xml_rows)}</sheetData></worksheet>')
            book.append(f'<sheet name="{name}" sheetId="{i}" r:id="rId{i}"/>')
            rels.append(f'<Relationship Id="rId{i}" Target="worksheets/sheet{i}.xml" Type="x"/>')
        z.writestr("xl/workbook.xml", f'<workbook xmlns="{ns}" xmlns:r="{rel}"><sheets>{"".join(book)}</sheets></workbook>')
        z.writestr("xl/_rels/workbook.xml.rels",
                   '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'
                   + "".join(rels) + "</Relationships>")
        z.writestr("xl/sharedStrings.xml",
                   f'<sst xmlns="{ns}">' + "".join(f"<si><t>{s}</t></si>" for s in strings) + "</sst>")
    return buf.getvalue()


def test_xlsx_sheets_are_read_with_the_standard_library():
    data = _xlsx({"First": [["Subject", "GM"], [1, 7.5], [2, None]], "Second": [["x"]]})
    book = read_xlsx(data)
    assert book["First"] == [["Subject", "GM"], [1.0, 7.5], [2.0]]
    assert book["Second"] == [["x"]]


def test_mat_v5_is_read_by_scipy(tmp_path):
    scipy_io = pytest.importorskip("scipy.io")
    scipy_io.savemat(tmp_path / "a.mat", {"x": np.arange(3.0), "fsamp": 2048})
    m = load_mat(tmp_path / "a.mat", squeeze_me=True)
    np.testing.assert_array_equal(m["x"], [0.0, 1.0, 2.0])
    assert float(m["fsamp"]) == 2048.0


def test_mat_v73_is_read_by_h5py(tmp_path):
    h5py = pytest.importorskip("h5py")
    path = tmp_path / "b.mat"
    with h5py.File(path, "w", userblock_size=512) as f:
        f["x"] = np.arange(4.0).reshape(2, 2)
    with open(path, "r+b") as fh:
        fh.write(b"MATLAB 7.3 MAT-file".ljust(128, b" "))
    m = load_mat(path)
    np.testing.assert_array_equal(m["x"], [[0.0, 1.0], [2.0, 3.0]])


def test_a_npy_of_numbers_is_read_and_one_of_objects_refused(tmp_path):
    np.save(tmp_path / "n.npy", np.arange(3))
    np.testing.assert_array_equal(load_npy(tmp_path / "n.npy"), [0, 1, 2])
    np.save(tmp_path / "o.npy", np.array([{"a": 1}], dtype=object), allow_pickle=True)
    with pytest.raises(DatasetError, match="pickle"):
        load_npy(tmp_path / "o.npy")


def test_a_recording_prints_what_it_has():
    from pyremoto.datasets.recording import series, spike_output
    rec = Recording("x", "f.mat", "S1", "TA", "30% MVC", 2048.0,
                    spike_output("x", "TA", [[3.0, 1.0], []]),
                    {"force": series("x", "force", [0.0, 1.0], rate_hz=1000.0, unit="N")})
    assert rec.spikes.trains[0].tolist() == [1.0, 3.0] and rec.spikes.count == 2
    assert rec.series["force"].times_ms.tolist() == [0.0, 1.0]
    assert "2 units" in repr(rec)
