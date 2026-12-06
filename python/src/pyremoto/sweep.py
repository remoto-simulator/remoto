"""A batch protocol: the same scenario run once for each value of a parameter, with measures.

This is ``remoto sweep`` from Python. The parameter, the measures and their windows are written as
on the command line, and the measures are computed by the runner itself, so a number read here is
the number ``remoto sweep`` writes in ``sweep.csv``.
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


def sweep_local(scenario: Scenario | str | Path, param: str, values: Iterable[float],
                measures: Mapping[str, str] | Sequence[str], out: str | Path | None = None, *,
                references: Mapping[str, str | Path] | None = None, duration_ms: float | None = None,
                seed: int | None = None, threads: int | None = None, keep_runs: bool = False,
                jar: str | Path | None = None, java: str | Path | None = None) -> list[dict[str, float]]:
    """Runs ``remoto sweep`` and returns one row per value: the parameter and each measure.

    ``param`` is the parameter that varies, as ``--param`` takes it: a cell of a table
    (``"NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN"``), a path of the settings
    (``"settings.nerveStimulus.PTN.pulseWidth"``), ``"seed"`` or ``"durationMs"``.

    ``measures`` maps the name of each column to the measure, as ``--measure`` takes it
    (``{"rate": "rate_mean(disparos-SOL,300,1000)"}``); a list of measures names each column by
    its own text. ``references`` gives the reference distribution of the ``_coverage`` measures:
    quantity or measure name to ``FILE[:COLUMN]``.

    A measure that does not exist in a simulation (no unit measured, an empty window) comes back
    as ``nan``, never as zero. The rows are in the order of ``values``; the key of the parameter is
    ``param`` itself. ``out`` keeps ``sweep.csv`` (and, with ``keep_runs``, each run); without it a
    temporary folder is used and removed.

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
        if threads is not None:
            cmd.append(f"--threads={threads}")
        if keep_runs:
            cmd.append("--keep-runs")
        done = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
        if done.returncode != 0:
            raise RunFailed(f"remoto sweep exited with {done.returncode}:\n{done.stderr or done.stdout}")
        with open(out_dir / "sweep.csv", newline="", encoding="utf-8") as f:
            table = list(csv.reader(f))
    header, body = table[0], table[1:]
    if len(body) != len(values):
        raise RunFailed(f"sweep.csv has {len(body)} rows for {len(values)} values")
    rows = []
    for line in body:
        row = {param: float(line[0])}
        for column, cell in zip(header[1:], line[1:]):
            row[columns[column]] = float(cell) if cell != "" else math.nan
        rows.append(row)
    return rows


def _function(measure: str) -> str:
    """The measure without a name of its own: the column is named by the caller."""
    text = measure.strip()
    head = text.split("(", 1)[0]
    return text.split("=", 1)[1].strip() if "=" in head else text


def _number(value: float) -> str:
    return str(int(value)) if value == int(value) and abs(value) < 1e15 else repr(value)
