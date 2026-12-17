"""Builds the calibrated scenarios (issue #139): public scenarios with what the calibration reproduces.

Each calibrated scenario is a clone of a public scenario with a few changes, each one measured
against public data in the validity matrix of MODEL-NOTES.md. Its file in scenarios/ is not edited
by hand: scenarios/calibrated/<id>.diff.json names the original, the name and the description of
the clone and its changes, and this script applies them to the original and writes
scenarios/<id>.json in the format of the other public scenarios (that of the printer of the
server). python/tests/test_calibrated_scenarios.py builds every clone again and checks that the
file in scenarios/ is exactly that, so a fix in an original reaches its clones when this script
runs again.

    python scripts/calibrated-scenarios.py           # writes every clone
    python scripts/calibrated-scenarios.py --check   # exits 1 if a clone is not what its diff gives

A diff file holds:

- ``from``: the id of the original, a file of scenarios/;
- ``name`` and ``description``: those of the clone;
- ``durationMs`` (optional): the duration of the clone, in ms;
- ``settings`` (optional): merged into the settings of the original, key by key; an object merges
  with the object it meets, and ``null`` removes the key;
- ``tables`` (optional): a list of changes, each ``{"table", "where", "set", "rows", "why"}``. The
  columns of ``set`` take its values in the rows whose columns equal those of ``where`` (a list in
  ``where`` matches any of its values), and those rows must be ``rows`` in number. ``why`` says
  where the values come from;
- ``why`` (optional): where each key of ``settings`` comes from.

The script reads nothing else and needs only the standard library.
"""

import argparse
import json
import math
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
SCENARIOS = REPO / "scenarios"
DIFFS = SCENARIOS / "calibrated"
SUFFIX = ".diff.json"


def _number(x) -> str:
    """A number as the printer of the server writes it, that is, as Java's Double.toString."""
    if isinstance(x, bool):
        return "true" if x else "false"
    if isinstance(x, int):
        return str(x)
    if math.isnan(x) or math.isinf(x):
        raise ValueError(f"not a number of a scenario: {x!r}")
    if x == 0:
        return "-0.0" if math.copysign(1, x) < 0 else "0.0"
    if 1e-3 <= abs(x) < 1e7:
        text = repr(x)
        if "e" in text:
            text = format(x, "f")
        return text if "." in text else text + ".0"
    # computerized scientific notation, with the shortest digits that give the number back
    mantissa, _, exponent = repr(abs(x)).partition("e")
    digits = mantissa.replace(".", "")
    point = mantissa.index(".") if "." in mantissa else len(mantissa)
    significant = digits.lstrip("0")
    exponent10 = int(exponent or 0) + point - (len(digits) - len(significant)) - 1
    significant = significant.rstrip("0") or "0"
    return f"{'-' if x < 0 else ''}{significant[0]}.{significant[1:] or '0'}E{exponent10}"


def dumps(value, indent: int = 0) -> str:
    """JSON as the printer of the server writes it: objects one key per line, arrays on one line."""
    pad = "  " * indent
    if isinstance(value, dict):
        if not value:
            return "{ }"
        items = [f'{pad}  {json.dumps(k, ensure_ascii=False)} : {dumps(v, indent + 1)}' for k, v in value.items()]
        return "{\n" + ",\n".join(items) + "\n" + pad + "}"
    if isinstance(value, list):
        return "[ ]" if not value else "[ " + ", ".join(dumps(v, indent) for v in value) + " ]"
    if value is None:
        return "null"
    if isinstance(value, str):
        return json.dumps(value, ensure_ascii=False)
    return _number(value)


def _read(path: Path) -> dict:
    return json.loads(path.read_text(encoding="utf-8"))


def _merge(target: dict, patch: dict, where: str) -> None:
    for key, value in patch.items():
        if value is None:
            if key not in target:
                raise KeyError(f"{where}: no key {key!r} to remove")
            del target[key]
        elif isinstance(value, dict) and isinstance(target.get(key), dict):
            _merge(target[key], value, f"{where}.{key}")
        else:
            target[key] = value


def _change_table(tables: dict, change: dict, where: str) -> None:
    name = change["table"]
    if name not in tables:
        raise KeyError(f"{where}: no table {name}")
    table = tables[name]
    columns = table["columns"]
    unknown = [c for c in list(change["set"]) + list(change["where"]) if c not in columns]
    if unknown:
        raise KeyError(f"{where}: table {name} has no column {unknown[0]!r}")
    matched = 0
    for row in table["rows"]:
        if all(row[columns.index(c)] in v if isinstance(v, list) else row[columns.index(c)] == v
               for c, v in change["where"].items()):
            for c, v in change["set"].items():
                row[columns.index(c)] = v
            matched += 1
    if matched != change["rows"]:
        raise ValueError(f"{where}: {name} where {change['where']} matched {matched} rows, not {change['rows']}")


def build(diff_path: Path) -> tuple[Path, str]:
    """The clone a diff gives: its path in scenarios/ and its text."""
    diff = _read(diff_path)
    clone_id = diff_path.name[: -len(SUFFIX)]
    original_path = SCENARIOS / f"{diff['from']}.json"
    original_text = original_path.read_text(encoding="utf-8").replace("\r\n", "\n")
    scenario = json.loads(original_text)
    known = {"from", "name", "description", "durationMs", "settings", "tables", "why"}
    extra = set(diff) - known
    if extra:
        raise KeyError(f"{diff_path.name}: unknown keys {sorted(extra)}")
    scenario["name"] = diff["name"]
    scenario["description"] = diff["description"]
    if "durationMs" in diff:
        scenario["durationMs"] = float(diff["durationMs"])
    legacy = scenario["legacy"]
    if "settings" in diff:
        settings = legacy.setdefault("settings", {})
        _merge(settings, diff["settings"], f"{diff_path.name} settings")
    for k, change in enumerate(diff.get("tables", [])):
        _change_table(legacy["tables"], change, f"{diff_path.name} tables[{k}]")
    text = dumps(scenario) + ("\n" if original_text.endswith("\n") else "")
    return SCENARIOS / f"{clone_id}.json", text


def diffs() -> list[Path]:
    return sorted(DIFFS.glob(f"*{SUFFIX}"))


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="only check that every clone is what its diff gives")
    args = parser.parse_args(argv)
    stale = []
    for diff_path in diffs():
        path, text = build(diff_path)
        current = path.read_text(encoding="utf-8").replace("\r\n", "\n") if path.exists() else None
        if args.check:
            if current != text:
                stale.append(path.name)
        elif current != text:
            path.write_bytes(text.encode("utf-8"))
            print(f"wrote {path.relative_to(REPO)}")
    if stale:
        print("not what their diff gives (run python scripts/calibrated-scenarios.py):", ", ".join(stale))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
