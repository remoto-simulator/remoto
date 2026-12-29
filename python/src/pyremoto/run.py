"""Reading a ReMoto run: the folder written by ``remoto run`` or the .zip exported by the site.

A run holds ``manifest.json`` (status, seed, engine version, hash of the scenario), ``config.json``
(the exact scenario that ran) and ``results/``, one CSV per output: compressed (``.csv.gz``) in the
folder, plain (``.csv``) in the exported .zip. ``results/catalogo.csv`` describes every output, and
``results/tabela-resumo.csv`` lists every neuron with its spike count, including the ones that
never fired. The names of the files and of their columns are those the engine writes, in Portuguese.
Each output is taken by that name or by its English one (``forca-SOL`` or ``force-SOL``, see
:mod:`pyremoto.output_names`), and the files stay as they are.
"""

from __future__ import annotations

import csv
import difflib
import gzip
import io
import json
import re
import zipfile
from dataclasses import dataclass, field
from pathlib import Path
from typing import Iterator

import numpy as np

from .output_names import english_kind, english_name, file_kind, file_name, output_group

__all__ = ["Run", "Output", "Neuron", "SpikeOutput", "Series", "Signals"]

# The category of the neurons of each element of the catalog. Tracts are matched by their type
# alone, since the noise sources ("excitatory_RC") are listed as tracts too.
_CATEGORY = {"motoneuronios": "MN", "aferentes": "AF", "interneuronios": "IN"}
_UNIT_IN_HEADER = re.compile(r"^(?P<name>[^\[]*)\[(?P<unit>[^\]]*)\]$")


@dataclass(frozen=True)
class Output:
    """One line of the catalog: an output of the run and what it is.

    The fields are those of the file; ``english_name`` and ``english_kind`` are what to write in a
    script: ``run.spikes("spikes-SOL")``, ``run.outputs("spikes")``.
    """

    name: str  # that of the file: "forca-SOL"
    kind: str  # that of the file: "serie", "disparos" or "tabela"
    group: str  # "neural", "biomecanico" or "geral"
    element: str  # "motoneuronios", "aferentes", "emg", "musculo", ...
    nucleus: str  # "SOL", "IN_ext", "DT" (tracts), or "" (joint)
    subtype: str  # "Ia", "S", "CM_ext", ... or ""
    quantity: str  # "spikeTimes", "muscleForce", "EMG", "signals", ...
    point: str  # "terminal", "soma", "estimulo", "filtrado", "bruto", ... or ""
    unit: str
    label: str
    index: str  # the neuron or motor unit of a per-unit output, or ""

    @property
    def english_name(self) -> str:
        """The name of the output in English: ``"force-SOL"``."""
        return english_name(self.name)

    @property
    def english_kind(self) -> str:
        """``"series"``, ``"spikes"`` or ``"table"``."""
        return english_kind(self.kind)

    def __repr__(self) -> str:
        unit = f", unit={self.unit!r}" if self.unit else ""
        return f"Output({self.english_name!r}, {self.english_kind}, file={self.name!r}{unit}, label={self.label!r})"


class _Catalog(dict):
    """The outputs of a run by the names of the files, found by the English ones too.

    ``without`` has the groups that the run did not save, for the error to say why an output is not there."""

    without: tuple[str, ...] = ()

    def __missing__(self, name: str) -> Output:
        file = file_name(name)
        if file != name and dict.__contains__(self, file):
            return dict.__getitem__(self, file)
        raise KeyError(self.left_out(name) or f"no output {name!r} in this run{self.closest(name)}")

    def left_out(self, name: str) -> str | None:
        """Why an output of a group that the run did not save is not there; None for any other name."""
        group = output_group(name)
        if group not in self.without:
            return None
        return (f"this run did not save {name!r}: it was made without {group!r}. Run it again without leaving "
                "that group out; what it saved comes out the same")

    def __contains__(self, name: object) -> bool:
        return dict.__contains__(self, name) or isinstance(name, str) and dict.__contains__(self, file_name(name))

    def get(self, name: str, default=None):
        return self[name] if name in self else default

    def closest(self, name: str) -> str:
        """The outputs with the names closest to an unknown one, to end the message of an error."""
        english = {spelled: o.english_name for o in self.values() for spelled in (o.name, o.english_name)}
        found = dict.fromkeys(english[n] for n in difflib.get_close_matches(name, english, n=6, cutoff=0.5))
        return f"; the closest are {', '.join(list(found)[:3])}" if found else ""


@dataclass(frozen=True)
class Neuron:
    """One neuron of the summary table: where it is and how many spikes it fired."""

    nucleus: str
    category: str  # "MN", "AF", "IN", "TR" or "Noise"
    type: str  # "S", "FR", "FF", "Ia", "RC", "CM_ext", ...
    name: str  # "MN S 1", "TR CM_ext 3", ...
    index: int  # the number used in the spike files
    spikes: int


@dataclass
class SpikeOutput:
    """The spikes of one group of neurons at one point, one array of times (ms) per neuron.

    ``trains`` has every neuron of the group, in the order of the summary table, with an empty
    array for the ones that did not fire at that point.
    """

    output: Output
    neurons: list[Neuron]
    trains: list[np.ndarray]

    @property
    def count(self) -> int:
        return int(sum(len(t) for t in self.trains))


@dataclass
class Series:
    """A time series, with the time of each sample.

    The interval between samples is not always the integration step of the run. The engine keeps the EMG
    at every step, and thins the force, the torque, the joint angle and the other series of the muscles,
    the tendons, the receptors and the joint to about 20 kHz: with a step of 0.025 ms those have a sample
    every 0.05 ms. The mean interval of a tract with Gaussian intervals has one sample per interval drawn.
    """

    output: Output
    times_ms: np.ndarray
    values: np.ndarray
    unit: str


@dataclass
class Signals:
    """The stored signals of one neuron: several columns over the same times."""

    output: Output
    times_ms: np.ndarray
    columns: dict[str, np.ndarray] = field(default_factory=dict)
    units: dict[str, str] = field(default_factory=dict)


class Run:
    """A finished run of ReMoto, read from its folder or from its exported .zip.

    >>> run = Run("results/test")          # the folder of ``remoto run``
    >>> run = Run("01M8....zip")           # the .zip of "Export" on the site
    >>> run.seed, run.engine_version
    >>> run.outputs("spikes")              # what the run has, of one kind
    >>> force = run["force-SOL"]           # the same as run.series("force-SOL")
    >>> mns = run["spikes-SOL"]            # the same as run.spikes("spikes-SOL")

    Every output goes by its English name or by that of its file: ``run["forca-SOL"]`` is the same.
    """

    def __init__(self, path: str | Path):
        self.path = Path(path)
        if self.path.is_dir():
            self._zip = None
        elif zipfile.is_zipfile(self.path):
            self._zip = zipfile.ZipFile(self.path)
        else:
            raise FileNotFoundError(f"not a run folder or a run .zip: {self.path}")
        self.manifest: dict = json.loads(self._read_bytes("manifest.json"))
        self.scenario: dict = json.loads(self._read_bytes("config.json"))
        self.catalog: dict[str, Output] = _Catalog({
            row["nome"]: Output(
                name=row["nome"], kind=row["tipo"], group=row["grupo"], element=row["elemento"],
                nucleus=row["nucleo"], subtype=row["subtipo"], quantity=row["grandeza"],
                point=row["ponto"], unit=row["unidade"], label=row["rotulo"], index=row["indice"])
            for row in self._rows("catalogo")
        })
        self.catalog.without = self.without
        params = {row["parametro"]: row["valor"] for row in self._rows("tabela-parametros")} \
            if self._has("tabela-parametros") else {}
        self.step_ms: float = float(params.get("passo", self.scenario.get("stepMs", 0.05)))
        self.duration_ms: float = float(params.get("duracao", self.scenario.get("durationMs", 0)))
        self._neurons: list[Neuron] | None = None

    # ---------------------------------------------------------------- provenance

    @property
    def run_id(self) -> str:
        return self.manifest.get("runId", "")

    @property
    def seed(self) -> int:
        return int(self.manifest["seed"])

    @property
    def subject_seed(self) -> int | None:
        """The seed of the subject (scenario settings "subjectSeed"), or None for a run without one."""
        value = self.manifest.get("subjectSeed")
        return None if value is None else int(value)

    @property
    def without(self) -> tuple[str, ...]:
        """The groups of outputs that the run did not save, by choice (``"force"``, ``"emg"``, ``"membrane"``);
        empty for a complete run."""
        return tuple(self.manifest.get("without") or ())

    @property
    def engine_version(self) -> str:
        return self.manifest.get("engineVersion", "")

    @property
    def scenario_name(self) -> str:
        return self.manifest.get("scenarioName") or self.scenario.get("name") or ""

    @property
    def scenario_sha256(self) -> str:
        return self.manifest.get("scenarioSha256", "")

    @property
    def status(self) -> str:
        return self.manifest.get("status", "")

    def provenance(self) -> dict[str, object]:
        """What identifies the run: with the same scenario, seed and engine, the same result."""
        return {
            "run_id": self.run_id,
            "scenario_name": self.scenario_name,
            "scenario_sha256": self.scenario_sha256,
            "seed": self.seed,
            "subject_seed": self.subject_seed,
            "engine_version": self.engine_version,
            "step_ms": self.step_ms,
            "duration_ms": self.duration_ms,
            "started_at": self.manifest.get("startedAt"),
            "finished_at": self.manifest.get("finishedAt"),
            **({"without": ", ".join(self.without)} if self.without else {}),
        }

    # ---------------------------------------------------------------- outputs

    def outputs(self, kind: str | None = None) -> list[Output]:
        """The outputs of the catalog, optionally of one kind: "spikes", "series" or "table" (or the
        name of the kind in the file: "disparos", "serie", "tabela")."""
        if kind is not None:
            kind = file_kind(kind)
        return [o for o in self.catalog.values() if kind is None or o.kind == kind]

    def __getitem__(self, name: str) -> "SpikeOutput | Series | Signals | list[dict[str, str]]":
        """An output by its name, in the form of its kind: that of :meth:`spikes`, :meth:`series`,
        :meth:`signals` or :meth:`table`."""
        output = self.catalog[name]
        if output.kind == "disparos":
            return self.spikes(name)
        if output.kind == "serie":
            return self.series(name)
        return self.signals(name) if output.quantity == "signals" else self.table(name)

    def __contains__(self, name: object) -> bool:
        return name in self.catalog

    def __iter__(self) -> Iterator[str]:
        """The English names of the outputs, in the order of the catalog."""
        return iter([o.english_name for o in self.catalog.values()])

    @property
    def neurons(self) -> list[Neuron]:
        """Every neuron of the run, from the summary table."""
        if self._neurons is None:
            self._neurons = [
                Neuron(nucleus=r["nucleo"], category=r["categoria"], type=r["tipo"], name=r["cd"],
                       index=int(r["unidade"]), spikes=int(r["disparos"]))
                for r in self._rows("tabela-resumo")
            ] if self._has("tabela-resumo") else []
        return self._neurons

    def neurons_of(self, output: Output) -> list[Neuron]:
        """The neurons a spike output covers, from the summary table."""
        if output.element == "tratos" or output.subtype:
            return [n for n in self.neurons if n.nucleus == output.nucleus and n.type == output.subtype]
        category = _CATEGORY.get(output.element)
        return [n for n in self.neurons if n.nucleus == output.nucleus and n.category == category]

    def spikes(self, name: str) -> SpikeOutput:
        """The spike trains of a ``spikes-*`` output, one per neuron of the group."""
        output = self._output(name, "disparos")
        times: dict[int, list[float]] = {}
        for row in self._rows(output.name):
            times.setdefault(int(row["unidade"]), []).append(float(row["t_ms"]))
        neurons = self.neurons_of(output)
        indices = [n.index for n in neurons]
        if len(set(indices)) != len(indices):
            # Several sources share one name in the summary (the excitatory noise of the Renshaw
            # cells of each side, both "excitatory_RC 1..350"), while the spike file numbers them
            # all together (0..699): the file's numbering is the only one that tells them apart.
            category = neurons[0].category
            total = max(len(neurons), max(times) + 1 if times else 0)
            neurons = [Neuron(output.nucleus, category, output.subtype, f"{output.subtype} {i}", i,
                              len(times.get(i, []))) for i in range(total)]
        known = {n.index for n in neurons}
        # a neuron that fired but is not in the summary table still gets its train
        extra = sorted(set(times) - known)
        neurons = neurons + [Neuron(output.nucleus, _CATEGORY.get(output.element, ""), output.subtype,
                                    f"{output.subtype or output.element} {i}", i, len(times[i]))
                             for i in extra]
        trains = [np.sort(np.asarray(times.get(n.index, []), dtype=float)) for n in neurons]
        return SpikeOutput(output, neurons, trains)

    def series(self, name: str) -> Series:
        """A series, such as ``force-SOL``: times (ms) and values, with the unit of the file."""
        output = self._output(name, "serie")
        header, data = self._matrix(output.name)
        unit = _unit(header[1]) or output.unit
        return Series(output, data[:, 0], data[:, 1], unit)

    def signals(self, name: str) -> Signals:
        """The stored signals of one neuron (``signals-*``): Vs, Vd and conductances over time."""
        output = self._output(name, "tabela")
        header, data = self._matrix(output.name)
        sig = Signals(output, data[:, 0])
        for i, col in enumerate(header[1:], start=1):
            m = _UNIT_IN_HEADER.match(col)
            key = m.group("name") if m else col
            sig.columns[key] = data[:, i]
            sig.units[key] = m.group("unit") if m else ""
        return sig

    def table(self, name: str) -> list[dict[str, str]]:
        """A table output (``table-*``) as rows of text, as the engine wrote it."""
        file = file_name(name)
        if not self._has(file):
            raise FileNotFoundError(self.catalog.left_out(name)
                                    or f"result {name!r} not found in {self.path}{self.catalog.closest(name)}")
        return list(self._rows(file))

    # ---------------------------------------------------------------- files

    def _output(self, name: str, kind: str) -> Output:
        output = self.catalog[name]
        if output.kind != kind:
            raise ValueError(f"{name!r} is of the kind {output.english_kind!r}, not {english_kind(kind)!r}")
        return output

    def _member(self, name: str) -> str | None:
        """The path of a result inside the run, compressed or not; None when it is absent."""
        for candidate in (f"results/{name}.csv.gz", f"results/{name}.csv"):
            if self._zip is None:
                if (self.path / candidate).is_file():
                    return candidate
            elif candidate in self._zip.namelist():
                return candidate
        return None

    def _has(self, name: str) -> bool:
        return self._member(name) is not None

    def _read_bytes(self, member: str) -> bytes:
        if self._zip is None:
            return (self.path / member).read_bytes()
        return self._zip.read(member)

    def _text(self, name: str) -> str:
        member = self._member(name)
        if member is None:
            raise FileNotFoundError(f"result {name!r} not found in {self.path}")
        raw = self._read_bytes(member)
        if member.endswith(".gz"):
            raw = gzip.decompress(raw)
        return raw.decode("utf-8")

    def _rows(self, name: str) -> Iterator[dict[str, str]]:
        return csv.DictReader(io.StringIO(self._text(name)))

    def _matrix(self, name: str) -> tuple[list[str], np.ndarray]:
        text = self._text(name)
        header = next(csv.reader(io.StringIO(text)))
        data = np.loadtxt(io.StringIO(text), delimiter=",", skiprows=1, ndmin=2)
        if data.size == 0:
            data = np.empty((0, len(header)))
        return header, data

    def close(self) -> None:
        if self._zip is not None:
            self._zip.close()

    def __enter__(self) -> "Run":
        return self

    def __exit__(self, *exc) -> None:
        self.close()

    def __repr__(self) -> str:
        return (f"Run({str(self.path)!r}, scenario={self.scenario_name!r}, seed={self.seed}, "
                f"engine={self.engine_version!r}, {len(self.catalog)} outputs)")


def sampling_interval_ms(times_ms: np.ndarray, step_ms: float) -> float | None:
    """The interval (ms) between the samples of a series, read from its own times.

    The engine takes samples at integration steps, so the interval is a whole number of steps, and it
    comes back as that multiple of ``step_ms``, free of the rounding of the times in the file. None
    when the times are not evenly spaced, to within half a step. A series with fewer than two samples
    has no interval of its own, and gets the step.
    """
    if len(times_ms) < 2:
        return step_ms
    last = len(times_ms) - 1
    interval = round((times_ms[-1] - times_ms[0]) / last / step_ms) * step_ms
    if not interval > 0:
        return None
    off = np.abs(times_ms - (times_ms[0] + np.arange(last + 1) * interval)).max()
    return float(interval) if off < step_ms / 2 else None


def _unit(header: str) -> str:
    m = _UNIT_IN_HEADER.match(header)
    return m.group("unit") if m else ""
