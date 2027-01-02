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
- ``origin``: the source of the clone, ``ReMoto 4``, and the name it had until release 4.9.0, if it is
  that old (issue #193); the clone gets it with ``from``;
- ``name`` and ``description``: those of the clone;
- ``durationMs`` (optional): the duration of the clone, in ms;
- ``settings`` (optional): merged into the settings of the original, key by key; an object merges
  with the object it meets, and ``null`` removes the key;
- ``tables`` (optional): a list of changes, each ``{"table", "where", "set", "rows", "why"}``. The
  columns of ``set`` take its values in the rows whose columns equal those of ``where`` (a list in
  ``where`` matches any of its values), and those rows must be ``rows`` in number. ``why`` says
  where the values come from;
- ``why`` (optional): where each key of ``settings`` comes from;
- ``profile`` (optional): the name of a profile of scenarios/calibrated/profiles/ (issue #170),
  applied to the original before the changes of the diff, so the diff holds only the protocol of
  its task and the diff wins where both set a value;
- ``compared`` (optional): ``false`` for a clone not yet compared with people, which the page of
  scenarios marks apart until a row of the validity matrix compares it (issue #170); or the id of
  the scenario with which the row of its measure was made, when it is not this one (issue #194).

A profile, ``profiles/<name>.profile.json``, gathers the values the calibration measured for a
muscle or a nucleus in any task. It holds ``description``, ``settings``, ``why`` and ``tables``
as a diff does, but its changes of tables carry no ``rows``: a profile meets scenarios with other
rows, and changes every row that matches, none included. Its values are copied from the diffs of the
clones, but for those in ``chosen`` (optional): ``{setting: {key: why}}``, each a value of
``settings`` that the authors chose with the profile, and not in a clone, with where it comes from.
From version 2 of the ankle on (issue #202) each value also has a ``class``, one of CLASSES: in the
change of a table, and for the settings in ``class``, ``{setting: class}``.

A profile is a model with a version (issue #189): ``name``, ``version`` (a whole number, from 1) and
``status`` say which, and each clone that takes the profile gets them in ``origin.model``. **A change
of any value asks for the next version**: python/tests/test_calibrated_scenarios.py keeps the digest
of the values of each version. Each version has a name with its number, as ``ankle-5``, and the
name alone, ``ankle``, is the current one. ``gate`` names the groups of measures of the gate (docs/model-notes/,
section 42) and the verdict of each, ``null`` until the gate runs. scripts/model-page.mjs builds the
page of the model from this file.

``scenarios/calibrated/layers.json`` says which of the clones are the main scenarios, which change something
in the person, and what, and which are other experiments on the model (issue #189). This script does not read it: the list of the simulator,
the guide and the tests do, and :func:`changes_of_the_model` is what they compare it with.

The script reads nothing else and needs only the standard library.
"""

import argparse
import hashlib
import json
import math
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
SCENARIOS = REPO / "scenarios"
DIFFS = SCENARIOS / "calibrated"
SUFFIX = ".diff.json"
PROFILES = DIFFS / "profiles"
PROFILE_SUFFIX = ".profile.json"
#: where a value of a profile can come from (issue #202)
CLASSES = ("measured in people", "from another model", "tuned here")
#: What a diff written again on a profile keeps (:func:`remade`): the settings and the tables of its task.
#: The rows of the tracts and of the noise, their synapses, and which neurons are on are of the task too.
TASK_SETTINGS = ("tractSeries", "tractStd")
TASK_TABLES = ("CONFIGURATION", "DESCENDING_COMMANDS", "NERVE")
AGEING = {"settings": ("motoneuronLoss", "reinnervation", "persistentModulation"), "columns": ()}
#: What a scenario has of its own on purpose, beside its task: keys of ``settings``, and columns of the motor axons and
#: of the fibres in NEURON_TYPE. The reason of each one is in the ``why`` of its diff.
KEPT = {
    "delta-f-ta-ageing": AGEING,
    "force-variability-triceps-5-mvc-ageing": AGEING,
    "position-task-ageing": AGEING,
    # stimulated at the roots, and not at the nerve
    "posterior-root-reflexes": {"settings": ("nerveStimulus",), "columns": ("AXON_THRESHOLD1", "AXON_THRESHOLD2")},
}
#: The scenarios that exist to show a value that the profile replaced: on the profile they would show nothing.
SHOWS_ANOTHER_VALUE = {
    "h-reflex-m-wave-published-ia": "the published thresholds and synapses of the Ia fibres",
}
_SUPRAMAXIMAL = {
    "durationMs": 200.0,
    "tables": [
        {"table": "CONFIGURATION", "where": {}, "set": {"TFIN": 200.0}, "rows": 1,
         "why": "the task: the twitch is seen whole (issue #113)"},
        {"table": "NERVE", "where": {"CD_NERVE": "PTN"}, "set": {"PEAK": 30.0}, "rows": 1,
         "why": "the task: a pulse that fires every motor axon of the soleus (issue #113). 30 mA and not 25: with the spread of"
                " the thresholds of version 5, the last axon fires at 24 to 25.5 mA in seeds 1 to 5 (issue #194)"},
    ],
}
#: The scenarios of the teaching tasks of issue #113. Each one is ``h-reflex-m-wave`` with what its lesson is about, and
#: nothing else of its own. ``doubled`` names the synapses that it has at twice the conductance of ``h-reflex-m-wave``.
LESSONS = {
    "m-wave-supramaximal": _SUPRAMAXIMAL,
    "m-wave-motoneuron-loss": {
        **_SUPRAMAXIMAL,
        "settings": {"motoneuronLoss": {"SOL": 0.5}, "reinnervation": {"SOL": 0.65}},
        "why": {"motoneuronLoss": "the lesson: half the motoneurons of the soleus are lost, from the largest down. Chosen for the "
                                  "task, and not fitted to patients (issue #113)",
                "reinnervation": "the lesson: the middle of the plausible efficacy of the reinnervation in the model of Sleutjes et "
                                 "al. (2023) (MODEL-NOTES.md, section 19)"},
    },
    "h-reflex-spasticity": {
        "doubled": {"CD_CONDUCTANCE_TYPE": ["AF Ia-MN S", "AF Ia-MN FR", "AF Ia-MN FF"], "CD_NUCLEUS": ["SOL", "MG", "LG"]},
        "why doubled": "the lesson: the Ia synapses on the motoneurons of the triceps surae at twice their conductance, as a model of "
                       "the hyperreflexia of spasticity. A hypothesis, and not a fit to patients (issue #113)",
    },
}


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


def _change_table(tables: dict, change: dict, where: str, counted: bool = True) -> None:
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
    if counted and matched != change["rows"]:
        raise ValueError(f"{where}: {name} where {change['where']} matched {matched} rows, not {change['rows']}")


def _apply(legacy: dict, changes: dict, label: str, counted: bool = True) -> None:
    """The settings and the changes of tables of a diff or a profile, on the legacy part; the rows
    are counted in a diff and not in a profile."""
    if "settings" in changes:
        settings = legacy.setdefault("settings", {})
        _merge(settings, changes["settings"], f"{label} settings")
    for k, change in enumerate(changes.get("tables", [])):
        _change_table(legacy["tables"], change, f"{label} tables[{k}]", counted)


def digest(data: dict) -> str:
    """The SHA-256 of the values of a profile: its settings and what its tables change, and not the
    texts that say where they come from. Numbers count by value (225 is 225.0), and the order of the
    keys does not count."""
    def plain(value):
        if isinstance(value, dict):
            return {k: plain(v) for k, v in value.items()}
        if isinstance(value, list):
            return [plain(v) for v in value]
        return float(value) if isinstance(value, int) and not isinstance(value, bool) else value

    values = {"settings": data.get("settings", {}),
              "tables": [{k: change[k] for k in ("table", "where", "set")} for change in data.get("tables", [])]}
    return hashlib.sha256(json.dumps(plain(values), sort_keys=True, ensure_ascii=False).encode("utf-8")).hexdigest()


def model(data: dict) -> dict:
    """What a clone says of the model it uses, in its ``origin``."""
    return {"name": data["name"], "version": data["version"], "status": data["status"]}


def profile(name: str) -> dict:
    """A profile of scenarios/calibrated/profiles/, checked: no key a profile does not have, and no
    count of rows in its changes."""
    path = PROFILES / f"{name}{PROFILE_SUFFIX}"
    data = _read(path)
    extra = set(data) - {"name", "version", "status", "gate", "description", "settings", "tables", "why", "chosen", "class"}
    if extra:
        raise KeyError(f"{path.name}: unknown keys {sorted(extra)}")
    unnamed = [k for k in ("name", "version", "status") if not data.get(k)]
    if unnamed:
        raise KeyError(f"{path.name}: no {unnamed[0]}: a profile is a model with a name, a version and a status")
    for key, values in data.get("chosen", {}).items():
        missing = [k for k in values if k not in data.get("settings", {}).get(key, {})]
        if missing:
            raise KeyError(f"{path.name}: chosen {key} {missing[0]!r} is not in its settings")
    classes = list(data.get("class", {}).values()) + [c["class"] for c in data.get("tables", []) if "class" in c]
    unknown = [c for c in classes if c not in CLASSES]
    if unknown:
        raise KeyError(f"{path.name}: unknown class {unknown[0]!r}, not one of {CLASSES}")
    counted = [k for k, change in enumerate(data.get("tables", [])) if "rows" in change]
    if counted:
        raise KeyError(f"{path.name}: tables[{counted[0]}] has rows, which a profile does not count")
    return data


def build_text(diff: dict, label: str) -> str:
    """The text of the clone a diff gives, the diff as a dict (``label`` names it in the errors)."""
    original_path = SCENARIOS / f"{diff['from']}.json"
    original_text = original_path.read_text(encoding="utf-8").replace("\r\n", "\n")
    scenario = json.loads(original_text)
    known = {"from", "origin", "name", "description", "durationMs", "settings", "tables", "why", "profile", "compared"}
    extra = set(diff) - known
    if extra:
        raise KeyError(f"{label}: unknown keys {sorted(extra)}")
    scenario["name"] = diff["name"]
    scenario["description"] = diff["description"]
    # where the clone comes from is its own, and not that of the original (issue #193)
    if "origin" not in diff:
        raise KeyError(f"{label}: no origin: where the clone comes from, as in the other diffs")
    scenario["origin"] = {**diff["origin"], "from": diff["from"]}
    if "durationMs" in diff:
        scenario["durationMs"] = float(diff["durationMs"])
    legacy = scenario["legacy"]
    if "profile" in diff:
        taken = profile(diff["profile"])
        _apply(legacy, taken, f"{label} profile {diff['profile']}", counted=False)
        scenario["origin"]["model"] = model(taken)
    _apply(legacy, diff, label)
    return dumps(scenario) + ("\n" if original_text.endswith("\n") else "")


def _is_task(change: dict) -> bool:
    """Whether a change of a table is of the task of a scenario, and not a value of the calibration."""
    where = change["where"]
    return (change["table"] in TASK_TABLES
            or (change["table"] == "NEURON_TYPE" and where.get("CD_NUCLEUS") == "DT")
            or (change["table"] == "CONDUCTANCE_TYPE"
                and str(where.get("CD_CONDUCTANCE_TYPE", "")).startswith(("TR ", "Noise "))))


def changes_of_the_model(diff: dict) -> set[str]:
    """What a diff sets that is neither of its task nor which neurons are on: the keys of ``settings``, and the columns
    of the tables as ``TABLE.COLUMN``. On a profile, these are the changes that the scenario makes in the model."""
    tables = {f"{change['table']}.{column}" for change in diff.get("tables", []) if not _is_task(change)
              for column in change["set"] if (change["table"], column) != ("NEURON_TYPE", "ACTIVE")}
    return {key for key in diff.get("settings", {}) if key not in TASK_SETTINGS} | tables


def remade(name: str, profile_name: str = "ankle") -> dict:
    """The diff of a calibrated scenario written again on a profile (issue #194): its task, what KEPT says, and the
    profile in place of every other value that the calibration of its day gave it. It writes no file.

    The command stays as it is. A profile with more axons in a tract, or another force, asks for a command searched
    again, which is a run and not a change of the file. The name and the description stay too, and their numbers are
    of the old values. A scenario that would lose something of its own, and not only change its values for those of the
    profile, is refused."""
    if name in LESSONS:
        return _lesson(name, profile_name)
    if name in SHOWS_ANOTHER_VALUE:
        raise ValueError(f"{name} shows {SHOWS_ANOTHER_VALUE[name]}, which the profile replaced: rename it or withdraw it")
    diff, taken = _read(DIFFS / f"{name}{SUFFIX}"), profile(profile_name)
    kept = KEPT.get(name, {"settings": (), "columns": ()})
    settings = {k: v for k, v in diff.get("settings", {}).items() if k in TASK_SETTINGS + kept["settings"]}
    tables = []
    for change in diff.get("tables", []):
        if _is_task(change):
            tables.append(change)
        elif change["table"] == "NEURON_TYPE":
            motor = change["where"].get("CD_NEURON_TYPE") != "Ia"  # the thresholds of the Ia fibres are of the profile
            own = {c: v for c, v in change["set"].items() if c == "ACTIVE" or (motor and c in kept["columns"])}
            if own:
                tables.append({**change, "set": own})
    new = {k: v for k, v in diff.items() if k not in ("settings", "tables", "why", "profile")}
    new["profile"] = profile_name
    if "nerveStimulus" in settings:
        # a nerve that the profile does not name is stimulated as the one that it does, but for what the scenario says
        named = taken["settings"].get("nerveStimulus", {})
        settings["nerveStimulus"] = {nerve: own if nerve in named else {**named.get("PTN", {}), **own}
                                     for nerve, own in settings["nerveStimulus"].items()}
    if settings:
        new["settings"] = settings
        why = {k: v for k, v in diff.get("why", {}).items() if k in settings}
        if why:
            new["why"] = why
    axons = _same_axons(json.loads(build_text({**new, "tables": tables}, name)))
    if tables or axons:
        new["tables"] = tables + axons
    _refuse_a_loss(name, diff, new, taken, kept["settings"])
    return new


def _lesson(name: str, profile_name: str) -> dict:
    """The diff of a scenario of a teaching task: that of ``h-reflex-m-wave`` made again, with what LESSONS says."""
    old, base, own = _read(SCENARIOS / f"{name}.json"), remade("h-reflex-m-wave", profile_name), LESSONS[name]
    new = {**base, "origin": {k: v for k, v in old["origin"].items() if k in ("name", "source")},
           "name": old["name"], "description": old["description"], "tables": base["tables"] + own.get("tables", [])}
    new.update({k: own[k] for k in ("durationMs", "settings", "why") if k in own})
    if "doubled" in own:
        table = json.loads(build_text(base, name))["legacy"]["tables"]["CONDUCTANCE_TYPE"]
        rows = [r for r in (dict(zip(table["columns"], row)) for row in table["rows"])
                if all(r[k] in v for k, v in own["doubled"].items())]
        gains = {r["GMAX"] for r in rows}
        if len(gains) != 1:
            raise ValueError(f"{name}: the synapses to double have {len(gains)} conductances, and not one: {sorted(gains)}")
        new["tables"] = new["tables"] + [{"table": "CONDUCTANCE_TYPE", "where": own["doubled"], "set": {"GMAX": 2 * gains.pop()},
                                          "rows": len(rows), "why": own["why doubled"]}]
    return new


def _refuse_a_loss(name: str, diff: dict, new: dict, taken: dict, kept: tuple) -> None:
    """Every value that the old diff changed is in the new one, or is one that the profile sets."""
    old, now = (json.loads(build_text(d, name))["legacy"] for d in (diff, new))
    _apply(old, taken, name, counted=False)
    lost = [k for k in sorted(set(old["settings"]) | set(now["settings"]))
            if k not in kept and old["settings"].get(k) != now["settings"].get(k)]
    for table, values in old["tables"].items():
        columns = values["columns"]
        for before, after in zip(values["rows"], now["tables"][table]["rows"]):
            row = dict(zip(columns, before))
            lost += [f"{table}.{c}" for c, a, b in zip(columns, before, after)
                     if a != b and not (c == "QUANTITY" and row.get("CD_NUCLEUS") == "DT")]
    if lost:
        raise ValueError(f"{name}: {lost[0]} is of this scenario and not of the profile: say in KEPT that it stays")


def _same_axons(scenario: dict) -> list[dict]:
    """In a scenario with a tract for each muscle of the triceps surae, those of the gastrocnemii are copies of that of the
    soleus (section 11 of the model notes), so they have as many axons. A profile names only the tract of the soleus,
    because in the other scenarios the names of the two stand for interneurons."""
    table = scenario["legacy"]["tables"]["NEURON_TYPE"]
    rows = [dict(zip(table["columns"], row)) for row in table["rows"]]
    on = {row["CD_NEURON_TYPE"]: row["QUANTITY"] for row in rows if row["CD_NUCLEUS"] == "DT" and row["ACTIVE"]}
    if "CM_ext" not in on:
        return []
    return [{"table": "NEURON_TYPE", "where": {"CD_NUCLEUS": "DT", "CD_NEURON_TYPE": tract},
             "set": {"QUANTITY": on["CM_ext"]}, "rows": 1,
             "why": "a copy of the tract of the soleus, with as many axons (section 11 of the model notes)"}
            for tract in ("RBE_ext", "RBI_ext") if tract in on and on[tract] != on["CM_ext"]]


def build(diff_path: Path) -> tuple[Path, str]:
    """The clone a diff gives: its path in scenarios/ and its text."""
    clone_id = diff_path.name[: -len(SUFFIX)]
    return SCENARIOS / f"{clone_id}.json", build_text(_read(diff_path), diff_path.name)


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
