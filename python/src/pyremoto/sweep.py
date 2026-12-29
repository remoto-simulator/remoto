"""A batch protocol: the same scenario run once for each value of a parameter, with measures.

This is ``remoto sweep`` from Python. The parameter, the measures and their windows are written as
on the command line, and the measures are computed by the runner itself, so a number read here is
the number ``remoto sweep`` writes in ``sweep.csv``. With ``seeds``, each value runs with several
seeds, and the summary of each measure is the one ``remoto sweep`` writes in ``sweep-summary.csv``.
"""

from __future__ import annotations

import csv
import math
import re
import subprocess
import tempfile
import warnings
from pathlib import Path
from typing import Iterable, Mapping, Sequence

from .execute import RunFailed, _find_jar, _find_java, _pass_warnings
from .output_names import check_measures, file_measure, groups_without
from .scenario import Scenario, scenario_file

__all__ = ["sweep_local"]

#: The exit code of ``remoto sweep`` when the model stopped some of the simulations: the table is
#: written, with the measures of those empty.
MODEL_STOPPED = 4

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


def sweep_local(scenario: Scenario | str | Path, param: str | None = None,
                values: Iterable[float] | None = None,
                measures: Mapping[str, str] | Sequence[str] | None = None, out: str | Path | None = None, *,
                design: str | Path | Iterable[Mapping[str, float]] | None = None,
                references: Mapping[str, str | Path] | None = None, duration_ms: float | None = None,
                seed: int | None = None, seeds: int | None = None, threads: int | None = None,
                keep_runs: bool = False, without: str | Iterable[str] | None = None, jar: str | Path | None = None,
                java: str | Path | None = None) -> SweepRows:
    """Runs ``remoto sweep`` and returns one row per run: the parameter and each measure.

    ``param`` is the parameter that varies, as ``--param`` takes it: a cell of a table
    (``"NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN"``), a path of the settings
    (``"settings.nerveStimulus.PTN.pulseWidth"``), ``"seed"`` or ``"durationMs"``.

    ``measures`` maps the name of each column to the measure, as ``--measure`` takes it
    (``{"rate": "rate_mean(spikes-SOL,300,1000)"}``), with the output by its English name or by that
    of the file; a list of measures names each column by its own text. ``references`` gives the
    reference distribution of the ``_coverage`` measures: quantity or measure name to
    ``FILE[:COLUMN]``.

    ``seeds`` repeats each value with that many seeds, as ``--seeds``: repetition ``i`` (0 to
    ``seeds - 1``) runs with the seed of the scenario (or ``seed``) plus ``i``, so the first is the
    run without ``seeds``. There is then one row per run, the runs of each value together, with its
    ``"seed"``, and ``rows.summary`` has the mean and the confidence interval of each measure per
    value (see ``SweepRows``). Each value is an independent sample: the same seed at two values
    does not pair them, because a value can change how many draws a run makes.

    ``design`` runs a table instead of one parameter, as ``--design`` (issue #121): one simulation
    per row, each with its own parameters and its own seed, as simulation-based inference and a
    sensitivity analysis need. It is the path of a CSV file, or the rows themselves: one mapping per
    simulation, from the address of each parameter (as ``param`` takes it) to its value, and
    ``"seed"`` to the seed of the row; every row has the same keys. Each row runs as its scenario
    would run alone, and comes back in the order of the design with its parameters, its ``"seed"``,
    its ``"engineVersion"`` (the engine that ran it) and the measures; with ``keep_runs``, the folder
    of each row is that of a run, with its manifest. ``param``, ``values`` and ``seeds`` are then
    left out; ``seed`` and
    ``duration_ms`` go only with a design without the column ``seed`` or ``durationMs``.

    A measure that does not exist in a simulation (no unit measured, an empty window) comes back
    as ``nan``, never as zero. So do the measures of a simulation that the model stopped, as a Hill
    muscle whose fibers are too short; a ``RuntimeWarning`` says which ones and why, and the others
    are not lost. The rows are in the order of ``values``; the key of the parameter is
    ``param`` itself. ``out`` keeps ``sweep.csv`` (and ``sweep-summary.csv``, and with
    ``keep_runs`` each run); without it a temporary folder is used and removed.

    ``without`` leaves groups of outputs out of each simulation, one name or several: ``"force"`` (the forces, the muscle,
    the tendon, the receptors and the joint), ``"emg"`` and ``"membrane"`` (the signals of the marked neurons).
    Everything is computed anyway, and what is saved is the same as in the complete run.
    A measure of an output that is left out is an error, before anything runs.

    >>> rows = sweep_local("legacy-soleus-contraction", "seed", [1, 2, 3],
    ...                    {"rate": "rate_mean(spikes-SOL,300,1000)"}, duration_ms=1000)
    >>> [row["rate"] for row in rows]
    >>> rows = sweep_local("legacy-soleus-contraction",
    ...                    measures={"force": "mean(force-SOL)"},
    ...                    design=[{"durationMs": 60, "seed": 1}, {"durationMs": 80, "seed": 2}])
    """
    if measures is None:
        raise ValueError("a sweep needs at least one measure")
    named = dict(measures) if isinstance(measures, Mapping) else {m: m for m in measures}
    if not named:
        raise ValueError("a sweep needs at least one measure")
    for name in named:
        if "=" in name and name != named[name]:
            raise ValueError(f"the name of a measure cannot have '=': {name!r}")
    left_out = groups_without(without)
    check_measures(named.values(), left_out)
    table_rows = None
    if design is not None:
        if param is not None or values is not None or seeds is not None:
            raise ValueError("a design already says what changes in each run: it does not go with param, values"
                             " or seeds (to repeat a row with other seeds, give the design a row per seed)")
        if not isinstance(design, (str, Path)):
            table_rows = _design_cells([dict(row) for row in design])
            keys = table_rows[0]
            clash = [name for name in named if name in keys]
            if clash:
                raise ValueError(f"a measure has the name of a column of the design: {clash}")
        for column, what in (("seed", "seed"), ("engineVersion", "engine")):
            if column in named:
                raise ValueError(f"with a design, {column!r} is the column of the {what} of each run, not a measure")
    else:
        if param is None or values is None:
            raise ValueError("give the parameter and its values, or a design")
        values = [float(v) for v in values]
        if not values:
            raise ValueError("a sweep needs at least one value")
    if seeds is not None:
        if seeds < 1:
            raise ValueError(f"seeds is how many seeds each value runs with, 1 or more: {seeds}")
        if param.strip() == "seed":
            raise ValueError("seeds and the parameter 'seed' do not go together: the values of 'seed' are"
                             " already the seeds")
        if "seed" in named:
            raise ValueError("with seeds, 'seed' is the column of the seed of each run, not a measure")
    scenario_path = None if isinstance(scenario, Scenario) else scenario_file(scenario)
    jar_path = _find_jar(jar)
    java_exe = _find_java(java)
    # the runner names each column m0, m1...: a measure written without a name would be named by
    # its own text, commas and all
    columns = {f"m{i}": name for i, name in enumerate(named)}
    with tempfile.TemporaryDirectory(prefix="remoto-sweep-") as tmp:
        if scenario_path is None:
            scenario_path = scenario.save(Path(tmp) / "scenario.json")
        out_dir = Path(out) if out is not None else Path(tmp) / "sweep"
        cmd = [str(java_exe), "-jar", str(jar_path), "sweep", str(scenario_path)]
        if design is None:
            cmd += ["--param", param, "--values", ",".join(_number(v) for v in values)]
        elif table_rows is None:
            cmd += ["--design", str(design)]
        else:
            design_file = Path(tmp) / "design.csv"
            with open(design_file, "w", newline="", encoding="utf-8") as f:
                csv.writer(f, lineterminator="\n").writerows(table_rows)
            cmd += ["--design", str(design_file)]
        cmd += ["-o", str(out_dir)]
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
        if left_out:
            cmd.append(f"--without={','.join(left_out)}")
        done = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
        if done.returncode == MODEL_STOPPED and (out_dir / "sweep.csv").is_file():
            said = re.search(r"^\d+ of \d+ simulations stopped.*", done.stderr, re.MULTILINE | re.DOTALL)
            warnings.warn((said[0] if said else done.stderr).strip(), RuntimeWarning, stacklevel=2)
        elif done.returncode != 0:
            raise RunFailed(f"remoto sweep exited with {done.returncode}:\n{done.stderr or done.stdout}")
        _pass_warnings(done.stderr)
        table = _read(out_dir / "sweep.csv")
        summary = _read(out_dir / "sweep-summary.csv") if seeds is not None else None
    header, body = table[0], table[1:]
    if design is not None:
        return _design_rows(header, body, columns, None if table_rows is None else len(table_rows) - 1)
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


def _design_cells(rows: list[dict]) -> list[list[str]]:
    """A design given as rows, as the lines of the CSV ``remoto sweep --design`` reads: the header
    (the keys of the first row, which every row has) and the cells of each row, each value written
    so that it reads back as the same number. Checked before anything runs."""
    if not rows:
        raise ValueError("a design needs at least one row")
    keys = list(rows[0])
    if not keys:
        raise ValueError("a row of a design needs at least one column")
    lines = [keys]
    for i, row in enumerate(rows):
        if set(row) != set(keys):
            raise ValueError(f"row {i} of the design has the columns {sorted(row)}, and the first row {sorted(keys)}")
        cells = []
        for key in keys:
            value = row[key]
            if key == "seed":
                if isinstance(value, bool) or int(value) != value:
                    raise ValueError(f"the seed of row {i} of the design is not a whole number: {value!r}")
                cells.append(str(int(value)))
            else:
                number = float(value)
                if not math.isfinite(number):
                    raise ValueError(f"row {i} of the design, {key}: {value!r} is not a finite number")
                cells.append(_number(number))
        lines.append(cells)
    return lines


def _design_rows(header: list[str], body: list[list[str]], columns: dict[str, str],
                 count: int | None) -> SweepRows:
    """The rows of ``sweep.csv`` of a design: the parameters, the seed, the engine and the measures."""
    at = header.index("seed") if "seed" in header else -1
    if at < 0 or header[at + 1:at + 2] != ["engineVersion"]:
        raise RunFailed(f"sweep.csv of a design has no columns 'seed' and 'engineVersion': {header}")
    if count is not None and len(body) != count:
        raise RunFailed(f"sweep.csv has {len(body)} rows for a design of {count}")
    rows = SweepRows()
    for line in body:
        row: dict = {name: float(cell) for name, cell in zip(header[:at], line[:at])}
        row["seed"] = int(line[at])
        row["engineVersion"] = line[at + 1]
        for column, cell in zip(header[at + 2:], line[at + 2:]):
            row[columns[column]] = _cell(cell)
        rows.append(row)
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
    """The measure as the runner takes it, with the outputs by the names of the files and without a name
    of its own: the column is named by the caller."""
    text = measure.strip()
    head = text.split("(", 1)[0]
    return file_measure(text.split("=", 1)[1].strip() if "=" in head else text)


def _number(value: float) -> str:
    return str(int(value)) if value == int(value) and abs(value) < 1e15 else repr(value)
