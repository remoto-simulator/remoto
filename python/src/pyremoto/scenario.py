"""A ReMoto scenario: the JSON file the site, the API and ``remoto run`` all read.

A scenario carries its name, seed, duration and step, and, for the original engine, the rows of
each table of the old database (``legacy.tables``: columns and rows), plus the optional
``settings`` with the choices the old database never stored (``cdMotoneuronModel``, ...). This
module reads and edits that file without interpreting the model: what a row means is documented
on the site and in ``docs/current-version.md``.
"""

from __future__ import annotations

import copy
import csv
import difflib
import json
import math
from pathlib import Path
from typing import Any, Iterator, Mapping

from .bundled import public_scenario, public_scenario_ids

__all__ = ["Scenario", "Table"]


class Table:
    """One table of the scenario: rows of values under named columns, edited in place."""

    def __init__(self, name: str, data: dict):
        self.name = name
        self._data = data

    @property
    def columns(self) -> list[str]:
        return list(self._data["columns"])

    def __len__(self) -> int:
        return len(self._data["rows"])

    def __iter__(self) -> Iterator[dict[str, Any]]:
        """Each row as a dict (a copy: change rows with :meth:`set`)."""
        cols = self._data["columns"]
        for row in self._data["rows"]:
            yield dict(zip(cols, row))

    def rows(self, **where: Any) -> list[dict[str, Any]]:
        """The rows whose columns equal the given values, e.g. ``rows(CD_NUCLEUS="SOL")``."""
        return [r for r in self if _matches(r, where)]

    def set(self, values: Mapping[str, Any], **where: Any) -> int:
        """Sets columns of the rows that match ``where``; returns how many rows changed.

        >>> scenario.table("NEURON_TYPE").set({"QUANTITY": 400}, CD_NUCLEUS="SOL", CD_NEURON_TYPE="S")
        """
        cols = self._data["columns"]
        unknown = [c for c in list(values) + list(where) if c not in cols]
        if unknown:
            raise KeyError(f"table {self.name} has no column {unknown[0]!r}; columns: {cols}")
        changed = 0
        for row in self._data["rows"]:
            if _matches(dict(zip(cols, row)), where):
                for col, value in values.items():
                    row[cols.index(col)] = value
                changed += 1
        return changed

    def __repr__(self) -> str:
        return f"Table({self.name!r}, {len(self)} rows, columns={self.columns})"


def scenario_file(path: str | Path) -> Path:
    """The path of a scenario file, or of the public scenario with that id (``legacy-soleus-contraction``).

    A file with that name in the current folder comes first. One that is not there and has the name of a public
    scenario that left (issue #195) or was renamed (issue #193) says what to use now and the last release that has
    it, as the server and the command line do. ``former_scenarios.json`` is a copy of the table they read."""
    given, path = str(path), Path(path)
    if not path.exists() or path.is_dir():  # a folder of results may have the name of its scenario
        public = public_scenario(given)
        if public:
            return public
        table = json.loads(Path(__file__).with_name("former_scenarios.json").read_text(encoding="utf-8"))
        name = path.name.removesuffix(".json")
        for former in table["scenarios"]:
            if former["id"] == name:
                said = (f"is now called {former['use']}. The last release with the old name is"
                        if former["reason"] == "renamed" else
                        f"was withdrawn. Use {former['use']} instead. The last release that has it is")
                raise FileNotFoundError(f"{path}: the scenario {name} ({former['code']}) {said} {former['lastRelease']}.")
        if public_scenario(name):
            raise FileNotFoundError(f"{path}: no such file. For the public scenario, give only its id, {name!r}.")
        close = difflib.get_close_matches(name, public_scenario_ids(), 3)
        raise FileNotFoundError(f"{path}: no such file" + (
            f", and no public scenario has this id. The closest ones: {', '.join(close)}." if close else "."))
    return path


class Scenario:
    """A scenario file, loaded to be read, changed and run.

    >>> s = Scenario.load("legacy-soleus-contraction")    # a public scenario, or the path of a file
    >>> s.duration_ms = 500
    >>> s.seed = 3
    >>> s.table("NEURON_TYPE").rows(CD_NUCLEUS="SOL")
    >>> s.save("my-scenario.json")
    """

    #: The height, in m, that ReMoto declares for the subject of the scenarios (issue #140): the
    #: reference of :meth:`scale_nerves` when none is given, and that of the field of the site. A
    #: convention of ReMoto 4: the thesis that gives the distances of the nerves does not state it.
    SUBJECT_HEIGHT_M = 1.70

    def __init__(self, data: dict):
        self.data = data

    @classmethod
    def load(cls, path: str | Path) -> "Scenario":
        return cls(json.loads(scenario_file(path).read_text(encoding="utf-8")))

    @classmethod
    def new(cls, base: "str | Path | Scenario") -> "Scenario":
        """A new scenario that starts as a copy of a public one, or of another, with today's choices written (issue #222).

        The choice is the rule of the persistent calcium current of the pulse membrane,
        ``settings["persistentCalcium"]``: ``"sustained"``, as in a copy made on the site and in the public
        scenarios with that membrane, which have it written since release 4.13.0 (issue #226). It counts when
        ``gammaCa`` (table ``MISCELLANEOUS``) is above 0. A file without the rule means ``"original"``, whose
        result depends on the integration step; :meth:`load` leaves it so, and a base that runs with it (the
        pulse membrane and ``gammaCa`` above 0) has ``"original"`` written, and keeps its result. A rule already
        there stays.

        >>> s = Scenario.new("legacy-soleus-contraction")
        >>> s.table("MISCELLANEOUS").set({"VALUE": 0.3}, PROPERTY="gammaCa")
        """
        scenario = base.copy() if isinstance(base, Scenario) else cls.load(base)
        if scenario.settings.get("persistentCalcium") is None:
            scenario.settings["persistentCalcium"] = "original" if scenario._runs_the_original_calcium() else "sustained"
        return scenario

    def _runs_the_original_calcium(self) -> bool:
        """Whether it runs the persistent calcium current by the rule of the original, whose result depends on the
        integration step: ``CalciumRule``, in Java."""
        # not self.settings, which writes one in the file, nor self.table: a scenario without tables has no such current
        legacy = self.data.get("legacy") or {}
        settings, table = legacy.get("settings") or {}, (legacy.get("tables") or {}).get("MISCELLANEOUS")
        try:
            level = sum(float(r["VALUE"]) for r in Table("MISCELLANEOUS", table).rows(PROPERTY="gammaCa")) if table else 0
        except (KeyError, TypeError, ValueError):
            return False  # this only warns: what is wrong with the table is for the simulator to say
        return (level > 0 and settings.get("cdMotoneuronModel", "mnModelPulse") == "mnModelPulse"
                and settings.get("persistentCalcium") in (None, "original"))

    @classmethod
    def from_json(cls, text: str) -> "Scenario":
        return cls(json.loads(text))

    def copy(self) -> "Scenario":
        return Scenario(copy.deepcopy(self.data))

    def to_json(self) -> str:
        return json.dumps(self.data, ensure_ascii=False, indent=2)

    def save(self, path: str | Path) -> Path:
        path = Path(path)
        path.write_text(self.to_json(), encoding="utf-8")
        return path

    # ---------------------------------------------------------------- top-level fields

    @property
    def name(self) -> str:
        return self.data.get("name") or ""

    @name.setter
    def name(self, value: str) -> None:
        self.data["name"] = value

    @property
    def seed(self) -> int:
        return int(self.data["seed"])

    @seed.setter
    def seed(self, value: int) -> None:
        self.data["seed"] = int(value)

    @property
    def duration_ms(self) -> float:
        return float(self.data["durationMs"])

    @duration_ms.setter
    def duration_ms(self, value: float) -> None:
        self.data["durationMs"] = float(value)

    @property
    def step_ms(self) -> float:
        return float(self.data.get("stepMs", 0.05))

    @step_ms.setter
    def step_ms(self, value: float) -> None:
        self.data["stepMs"] = float(value)

    @property
    def settings(self) -> dict[str, Any]:
        """The optional choices outside the tables; created empty when the file has none.

        They are the ``settings`` of the original engine, next to its tables (``legacy.settings``
        in the file): a ``settings`` at the top of the file is not a field of the scenario, and
        the runner drops it without a word.
        """
        try:
            legacy = self.data["legacy"]
        except KeyError as e:
            raise ValueError("this scenario has no settings of the original engine") from e
        return legacy.setdefault("settings", {})

    def set_tract_trains(self, tract: str, trains: Any, axons: int | None = None) -> int:
        """Gives a descending tract these spike trains in place of its gamma process (issue #106).

        ``tract`` is ``"DT:type"``, as in the other settings of a tract (``"DT:CM_ext"``).
        ``trains`` is one sequence of spike times (ms) per axon, or the path of a CSV file with one
        spike per line, ``axon,time_ms``: axons counted from 0, any order, a header line allowed.
        From a file, the tract gets as many axons as the highest axon plus one, or ``axons``. The
        editor of the browser reads the same file by the same rules, on the Descending Commands
        screen, and downloads the trains of a tract as such a file (issue #138).

        The quantity of the tract in ``NEURON_TYPE`` becomes the number of trains, the times of each
        axon are sorted, and the trains go to ``settings["tractSpikeTrains"]``. Returns the number of
        spikes. In a run, each spike reaches the synapses at the step nearest its time, and two spikes
        of an axon nearer than a step reach them in the same step. The generator of the tract still
        takes its draws, so the rest of the run is the same realization of the seed; its rate and
        order no longer reach the synapses, but they still set how many numbers it draws, so
        changing them gives another realization.

        >>> s.set_tract_trains("DT:CM_ext", "trains.csv")
        """
        nucleus, _, kind = tract.partition(":")
        if not nucleus or not kind:
            raise ValueError(f"a tract is named 'DT:type', as 'DT:CM_ext'; got {tract!r}")
        if isinstance(trains, (str, Path)):
            given = _read_trains(Path(trains), axons)
        else:
            given = [list(t) for t in trains]
            if axons is not None and axons != len(given):
                raise ValueError(f"{len(given)} trains for {axons} axons")
        clean = []
        for axon, train in enumerate(given):
            times = sorted(float(t) for t in train)
            if any(not math.isfinite(t) or t < 0 for t in times):
                raise ValueError(f"axon {axon}: the times are finite and from 0 ms")
            if any(a == b for a, b in zip(times, times[1:])):
                raise ValueError(f"axon {axon}: the same time twice")
            clean.append(times)
        if self.table("NEURON_TYPE").set({"QUANTITY": len(clean)}, CD_NUCLEUS=nucleus, CD_NEURON_TYPE=kind) == 0:
            raise KeyError(f"no tract {tract!r} in the table NEURON_TYPE")
        self.settings.setdefault("tractSpikeTrains", {})[tract] = clean
        return sum(len(t) for t in clean)

    def scale_nerves(self, factor: float | None = None, *, size: float | None = None,
                     reference: float | None = None,
                     measured: Mapping[str, Mapping[str, float]] | None = None) -> dict[str, dict[str, float]]:
        """Scales the distances of the nerves to the size of a person (issue #124).

        The table ``NERVE`` gives, per nerve, the distance from the point of the stimulus to the
        spinal entry (``STIMULUS_SPINAL_ENTRY``) and to the end plate (``STIMULUS_END_PLATE``), in m.
        With the conduction velocity of each axon they set the latencies: of the M wave (stimulus to
        end plate), of the H reflex (stimulus to spinal entry along the afferent, then spinal entry
        to end plate along the motor axon) and of every spike of a motoneuron on its way to the
        muscle. They change nothing else in the model.

        The rule: every distance is multiplied by ``factor``, the size of the person over that of
        the subject the scenario describes, in the same measure (the height, or the length of the
        leg): ``size / reference``. Most public scenarios keep the distances of the original
        thesis, given there as values for the subject modeled, whose size it does not state (0.6
        and 0.2 m for the tibial nerve stimulated at the popliteal fossa, 0.66 and 0.14 m for the
        common fibular). ReMoto declares that subject 1.70 m tall (``SUBJECT_HEIGHT_M``, issue
        #140), a convention and not a value of the thesis: without ``reference``, ``size`` is a
        height in m, from 0.5 to 2.5, and a size outside that (a height in cm, the length of a leg
        in m) is refused, since it needs its own reference.

        Distances measured in the exam take the place of the scaled ones, per nerve, in m:
        ``measured={"PTN": {"end_plate": 0.22}}``, with the keys ``spinal_entry`` and ``end_plate``.
        A nerve or distance not measured is scaled; without ``factor`` nor ``size``, it stays.
        Returns, per nerve, the two distances now in the scenario (rounded to the micrometer).

        >>> s.scale_nerves(size=1.87)                            # 10% taller than 1.70 m
        >>> s.scale_nerves(size=0.99, reference=0.90)            # the length of the leg
        >>> s.scale_nerves(measured={"PTN": {"end_plate": 0.22}})  # as measured with the tape
        """
        if factor is not None and size is not None:
            raise ValueError("give factor or size and reference, not both")
        if size is not None:
            if reference is None:
                height = _positive("size", size)
                if not 0.5 <= height <= 2.5:
                    raise ValueError(f"size without reference is a height in m, from 0.5 to 2.5, against the "
                                     f"{Scenario.SUBJECT_HEIGHT_M} m declared for the subject; got {size!r}. "
                                     f"Another measure (cm, the length of the leg) needs reference")
                reference = Scenario.SUBJECT_HEIGHT_M
            factor = _positive("size", size) / _positive("reference", reference)
        elif reference is not None:
            raise ValueError("reference goes with size")
        factor = 1.0 if factor is None else _positive("factor", factor)
        table = self.table("NERVE")
        nerves = [r["CD_NERVE"] for r in table]
        given = {} if measured is None else {str(k): dict(v) for k, v in measured.items()}
        for nerve, values in given.items():
            if nerve not in nerves:
                raise KeyError(f"no nerve {nerve!r} in the table NERVE; nerves: {nerves}")
            for key, value in values.items():
                if key not in ("spinal_entry", "end_plate"):
                    raise KeyError(f"{nerve}: the distances are 'spinal_entry' and 'end_plate'; got {key!r}")
                if not isinstance(value, (int, float)) or not math.isfinite(value) or value < 0:
                    raise ValueError(f"{nerve}.{key}: a distance in m, from 0; got {value!r}")
        result: dict[str, dict[str, float]] = {}
        for row in table:
            nerve = row["CD_NERVE"]
            m = given.get(nerve, {})
            spinal = float(m.get("spinal_entry", row["STIMULUS_SPINAL_ENTRY"] * factor))
            end_plate = float(m.get("end_plate", row["STIMULUS_END_PLATE"] * factor))
            spinal, end_plate = round(spinal, 6), round(end_plate, 6)
            table.set({"STIMULUS_SPINAL_ENTRY": spinal, "STIMULUS_END_PLATE": end_plate}, CD_NERVE=nerve)
            result[nerve] = {"spinal_entry": spinal, "end_plate": end_plate}
        return result

    def move_stimulus(self, nerve: str, end_plate: float) -> dict[str, float]:
        """Moves the point of the stimulus of a nerve along it, as the second point of an exam (issue #126).

        The nerve runs from the end plate to the spinal entry, ``STIMULUS_END_PLATE +
        STIMULUS_SPINAL_ENTRY`` m in the table ``NERVE``; that length stays, and the point of the
        stimulus goes to ``end_plate`` m from the end plate, from 0 to the length. Nothing else
        changes, so two runs that differ only here are the distal and the proximal stimulus of a
        study of conduction: the latency of the M wave follows the way from the point to the end
        plate, that of the H reflex the way of the afferent from the point to the spinal entry. The
        stretch of ``settings["axonSegment"]`` keeps its place, since it is given in m from the end
        plate too. Returns the two distances now in the scenario (rounded to the micrometer).

        >>> s.move_stimulus("PTN", end_plate=0.08)     # 0.12 m below the popliteal fossa
        {'spinal_entry': 0.72, 'end_plate': 0.08}
        """
        table = self.table("NERVE")
        rows = [r for r in table if r["CD_NERVE"] == nerve]
        if not rows:
            raise KeyError(f"no nerve {nerve!r} in the table NERVE; nerves: {[r['CD_NERVE'] for r in table]}")
        length = float(rows[0]["STIMULUS_SPINAL_ENTRY"]) + float(rows[0]["STIMULUS_END_PLATE"])
        if isinstance(end_plate, bool) or not isinstance(end_plate, (int, float)) or not 0 <= end_plate <= length:
            raise ValueError(f"{nerve}: end_plate is a distance in m from the end plate, from 0 to the length "
                             f"of the nerve, {length:g} m; got {end_plate!r}")
        end_plate = round(float(end_plate), 6)
        spinal = round(length - end_plate, 6)
        table.set({"STIMULUS_SPINAL_ENTRY": spinal, "STIMULUS_END_PLATE": end_plate}, CD_NERVE=nerve)
        return {"spinal_entry": spinal, "end_plate": end_plate}

    # ---------------------------------------------------------------- tables

    @property
    def tables(self) -> list[str]:
        return list(self._tables())

    def table(self, name: str) -> Table:
        tables = self._tables()
        if name not in tables:
            raise KeyError(f"no table {name!r}; tables: {sorted(tables)}")
        return Table(name, tables[name])

    def _tables(self) -> dict:
        try:
            return self.data["legacy"]["tables"]
        except KeyError as e:
            raise ValueError("this scenario has no tables of the original engine") from e

    def __repr__(self) -> str:
        return f"Scenario({self.name!r}, seed={self.data.get('seed')}, duration_ms={self.data.get('durationMs')})"


def _positive(name: str, value: Any) -> float:
    if isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value) or value <= 0:
        raise ValueError(f"{name} is a number above 0; got {value!r}")
    return float(value)


def _read_trains(path: Path, axons: int | None) -> list[list[float]]:
    """The spikes of a CSV file of lines ``axon,time_ms``, one list of times per axon."""
    by_axon: dict[int, list[float]] = {}
    # utf-8-sig: a CSV saved as UTF-8 by a spreadsheet starts with a mark of byte order, which
    # otherwise stays in the first field and makes a first line of numbers pass for a header
    with path.open(encoding="utf-8-sig", newline="") as f:
        for line, row in enumerate(csv.reader(f), start=1):
            if not "".join(row).strip():
                continue
            try:
                axon, time = int(row[0]), float(row[1])
            except (ValueError, IndexError):
                if line == 1:
                    continue  # a header
                raise ValueError(f"{path}, line {line}: expected axon,time_ms; got {row}") from None
            if axon < 0:
                raise ValueError(f"{path}, line {line}: the axons are counted from 0")
            by_axon.setdefault(axon, []).append(time)
    highest = max(by_axon, default=-1)
    count = highest + 1 if axons is None else axons
    if highest >= count:
        raise ValueError(f"{path}: axon {highest}, but the tract has {count} axons")
    return [by_axon.get(axon, []) for axon in range(count)]


def _matches(row: Mapping[str, Any], where: Mapping[str, Any]) -> bool:
    return all(row.get(k) == v for k, v in where.items())
