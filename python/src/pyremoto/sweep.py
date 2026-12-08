"""A batch protocol: the same scenario run once for each value of a parameter, with measures.

This is ``remoto sweep`` from Python. The parameter, the measures and their windows are written as
on the command line, and the measures are computed by the runner itself, so a number read here is
the number ``remoto sweep`` writes in ``sweep.csv``. With ``seeds``, each value runs with several
seeds, and the summary of each measure is the one ``remoto sweep`` writes in ``sweep-summary.csv``.
"""

from __future__ import annotations

import csv
import math
import subprocess
import tempfile
from pathlib import Path
from typing import Iterable, Mapping, Sequence

from .execute import RunFailed, _find_jar, _find_java
from .scenario import Scenario

__all__ = ["sweep_local"]

#: The statistics of each measure in ``sweep-summary.csv``, in the order of its columns.
STATISTICS = ("n", "mean", "sd", "se", "ci95_low", "ci95_high")


class SweepRows(list):
    """The rows of a sweep, one per run, and, with ``seeds``, the summary of each value.

    ``summary`` is one row per value, in the order of the values: the parameter and, for each
    measure, a dict with ``n`` (the runs in which the measure has a value), ``mean``, ``sd`` (with
    ``n - 1``), ``se`` (``sd / sqrt(n)``), ``ci95_low`` and ``ci95_high`` (the 95 % confidence
    interval of the mean, with Student's t). A statistic that does not exist is ``nan``: the spread
    of a single run, for example. Without ``seeds`` it is ``None``.
    """

    summary: list[dict] | None = None


def sweep_local(scenario: Scenario | str | Path, param: str, values: Iterable[float],
                measures: Mapping[str, str] | Sequence[str], out: str | Path | None = None, *,
                references: Mapping[str, str | Path] | None = None, duration_ms: float | None = None,
                seed: int | None = None, seeds: int | None = None, threads: int | None = None,
                keep_runs: bool = False, jar: str | Path | None = None,
                java: str | Path | None = None) -> SweepRows:
    """Runs ``remoto sweep`` and returns one row per run: the parameter and each measure.

    ``param`` is the parameter that varies, as ``--param`` takes it: a cell of a table
    (``"NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN"``), a path of the settings
    (``"settings.nerveStimulus.PTN.pulseWidth"``), ``"seed"`` or ``"durationMs"``.

    ``measures`` maps the name of each column to the measure, as ``--measure`` takes it
    (``{"rate": "rate_mean(disparos-SOL,300,1000)"}``); a list of measures names each column by
    its own text. ``references`` gives the reference distribution of the ``_coverage`` measures:
    quantity or measure name to ``FILE[:COLUMN]``.

    ``seeds`` repeats each value with that many seeds, as ``--seeds``: repetition ``i`` (0 to
    ``seeds - 1``) runs with the seed of the scenario (or ``seed``) plus ``i``, so the first is the
    run without ``seeds``. There is then one row per run, the runs of each value together, with its
    ``"seed"``, and ``rows.summary`` has the mean and the confidence interval of each measure per
    value (see ``SweepRows``). Each value is an independent sample: the same seed at two values
    does not pair them, because a value can change how many draws a run makes.

    A measure that does not exist in a simulation (no unit measured, an empty window) comes back
    as ``nan``, never as zero. The rows are in the order of ``values``; the key of the parameter is
    ``param`` itself. ``out`` keeps ``sweep.csv`` (and ``sweep-summary.csv``, and with
    ``keep_runs`` each run); without it a temporary folder is used and removed.

    >>> rows = sweep_local("scenarios/remoto-17-default-soleus-contraction.json", "seed", [1, 2, 3],
    ...                    {"rate": "rate_mean(disparos-SOL,300,1000)"}, duration_ms=1000)
    >>> [row["rate"] for row in rows]
    """
    values = [float(v) for v in values]
    if not values:
        raise ValueError("a sweep needs at least one value")
    named = dict(measures) if isinstance(measures, Mapping) else {m: m for m in measures}
    if not named:
        raise ValueError("a sweep needs at least one measure")
    for name in named:
        if "=" in name and name != named[name]:
            raise ValueError(f"the name of a measure cannot have '=': {name!r}")
    if seeds is not None:
        if seeds < 1:
            raise ValueError(f"seeds is how many seeds each value runs with, 1 or more: {seeds}")
        if param.strip() == "seed":
            raise ValueError("seeds and the parameter 'seed' do not go together: the values of 'seed' are"
                             " already the seeds")
        if "seed" in named:
            raise ValueError("with seeds, 'seed' is the column of the seed of each run, not a measure")
    jar_path = _find_jar(jar)
    java_exe = _find_java(java)
    # the runner names each column m0, m1...: a measure written without a name would be named by
    # its own text, commas and all
    columns = {f"m{i}": name for i, name in enumerate(named)}
    with tempfile.TemporaryDirectory(prefix="remoto-sweep-") as tmp:
        if isinstance(scenario, Scenario):
            scenario_file = scenario.save(Path(tmp) / "scenario.json")
        else:
            scenario_file = Path(scenario)
        out_dir = Path(out) if out is not None else Path(tmp) / "sweep"
        cmd = [str(java_exe), "-jar", str(jar_path), "sweep", str(scenario_file), "--param", param,
               "--values", ",".join(_number(v) for v in values), "-o", str(out_dir)]
        for column, name in columns.items():
            cmd += ["--measure", f"{column}={_function(named[name])}"]
        for key, file in (references or {}).items():
            # a reference given for a measure by its name goes by the name of its column
            key = next((c for c, n in columns.items() if n == key), key)
            cmd += ["--reference", f"{key}={file}"]
        if duration_ms is not None:
            cmd.append(f"--duration-ms={duration_ms}")
        if seed is not None:
            cmd.append(f"--seed={seed}")
        if seeds is not None:
            cmd.append(f"--seeds={seeds}")
        if threads is not None:
            cmd.append(f"--threads={threads}")
        if keep_runs:
            cmd.append("--keep-runs")
        done = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
        if done.returncode != 0:
            raise RunFailed(f"remoto sweep exited with {done.returncode}:\n{done.stderr or done.stdout}")
        table = _read(out_dir / "sweep.csv")
        summary = _read(out_dir / "sweep-summary.csv") if seeds is not None else None
    header, body = table[0], table[1:]
    runs = len(values) * (seeds or 1)
    if len(body) != runs:
        raise RunFailed(f"sweep.csv has {len(body)} rows for {len(values)} values"
                        + (f" and {seeds} seeds" if seeds is not None else ""))
    first = 1 if seeds is None else 2
    if seeds is not None and header[1] != "seed":
        raise RunFailed(f"sweep.csv has no column 'seed' after the parameter: {header}")
    rows = SweepRows()
    for line in body:
        row = {param: float(line[0])}
        if seeds is not None:
            row["seed"] = int(line[1])
        for column, cell in zip(header[first:], line[first:]):
            row[columns[column]] = _cell(cell)
        rows.append(row)
    if summary is not None:
        rows.summary = _summary(summary, param, columns, len(values))
    return rows


def _summary(table: list[list[str]], param: str, columns: dict[str, str], count: int) -> list[dict]:
    """The rows of ``sweep-summary.csv`` as one row per value, each measure with its statistics."""
    header, body = table[0], table[1:]
    if header[1:] != ["measure", *STATISTICS] or len(body) != count * len(columns):
        raise RunFailed(f"sweep-summary.csv is not {count} values of {len(columns)} measures: {header}")
    result = []
    for start in range(0, len(body), len(columns)):
        row: dict = {param: float(body[start][0])}
        for line in body[start:start + len(columns)]:
            stats = {name: _cell(cell) for name, cell in zip(STATISTICS, line[2:])}
            stats["n"] = int(stats["n"])
            row[columns[line[1]]] = stats
        result.append(row)
    return result


def _read(path: Path) -> list[list[str]]:
    with open(path, newline="", encoding="utf-8") as f:
        return list(csv.reader(f))


def _cell(cell: str) -> float:
    return float(cell) if cell != "" else math.nan


def _function(measure: str) -> str:
    """The measure without a name of its own: the column is named by the caller."""
    text = measure.strip()
    head = text.split("(", 1)[0]
    return text.split("=", 1)[1].strip() if "=" in head else text


def _number(value: float) -> str:
    return str(int(value)) if value == int(value) and abs(value) < 1e15 else repr(value)
