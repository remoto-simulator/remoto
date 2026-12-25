"""Force variability across contraction levels: the study of Watanabe et al. (2013) in ReMoto 4.

The triceps surae (soleus and the two gastrocnemii) holds an isometric plantar flexion at several
levels of the maximal voluntary contraction (MVC), driven by 400 independent descending axons. The
script runs the levels, measures each run as the experiment was measured, and compares the scaling
of the torque fluctuation with the published one. One file regenerates the table and the figures:

    python python/examples/force_variability.py run    --out results/force-variability
    python python/examples/force_variability.py report --out results/force-variability

``run`` simulates what is missing and keeps one small JSON record per run (the measures, the seed,
the engine version and the hash of the scenario); it can be stopped and started again. ``report``
reads the records and writes ``table.csv``, ``report.md`` and, with Matplotlib, the figures.
``calibrate`` searches, for each level, the rate of the command that gives that fraction of the
torque of the MVC, with the calibration of pyremoto; the commands it finds are run by
``run --groups calibrated``.

What is run (``--groups``):

- ``mvc``: the maximal contraction of the model, Poisson axons at 250 spikes/s (a mean interval of
  4 ms), the rule of the 2013 study. Its mean torque is the 100 % of everything else.
- ``gamma2013``: the gamma commands of the study, 95 to 200 spikes/s with orders 7, 5, 4, 4, 4, 3,
  2 and 2, for 10 to 80 % MVC. The article gives the two ends (10.5 and 5 ms) and the orders; the
  rates in between are those of the ForceVariability example of projectFR, by its first author.
- ``poisson2013``: the same rates as Poisson processes, the comparison of the study.
- ``orders``: three of the rates at orders 1, 2, 4 and 7, to see what the order moves.
- ``calibrated``: the commands found by ``calibrate``.
- ``whole``: the levels in % of the maximal contraction of the whole pool, the definition of section
  46 of ``MODEL-NOTES.md``. Poisson axons at 250 spikes/s leave most of the fast units silent, so the
  levels of the other groups are about half of what they say (0.52 of it). It goes in a folder of its
  own, with the rate of that contraction: ``run --groups mvc,whole --out OTHER``.

The processing is that of the experiment: 5 s simulated and the last 3 s analysed; the torque
through a zero-phase 4th-order Butterworth low-pass filter at 25 Hz, with its regression line
subtracted before the standard deviation; the EMG envelope as the absolute value of the EMG through
the same kind of filter at 5 Hz; everything divided by the value at the simulated MVC.

It needs pyremoto with the extra ``analysis`` (SciPy), ``calibrate`` (Optuna) for the calibration
and Matplotlib for the figures, and ``remoto-cli.jar`` (``REMOTO_JAR``, or built in the repository).
"""

from __future__ import annotations

import argparse
import csv
import json
import math
import shutil
import sys
import tempfile
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

REPO = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(REPO / "python" / "src"))

from pyremoto import (Scenario, discharge_statistics, power_law, run_local, set_descending_command,  # noqa: E402
                      steady)
from pyremoto.analysis import lowpass  # noqa: E402
from pyremoto.run import sampling_interval_ms  # noqa: E402

SCENARIO = REPO / "scenarios" / "legacy-force-variability.json"
MUSCLES = ("SOL", "MG", "LG")

#: The commands of the 2013 study: target level (% MVC), rate of each axon (spikes/s), gamma order.
COMMANDS_2013 = [(10, 95.0, 7), (20, 110.0, 5), (30, 125.0, 4), (40, 140.0, 4),
                 (50, 155.0, 4), (60, 170.0, 3), (70, 185.0, 2), (80, 200.0, 2)]
MVC_RATE_HZ = 250.0
WHOLE_RATE_HZ = 600.0  # that of the maximal contraction of the whole pool

#: The commands of the levels in % of the maximal contraction of the whole pool (--mvc-rate 600), with
#: the gamma orders of the 2013 study: the rate is linear between runs on either side of the level.
COMMANDS_WHOLE = [(10, 102.672, 7), (20, 128.934, 5), (30, 152.937, 4), (40, 178.939, 4),
                  (50, 253.234, 4), (60, 402.181, 3), (70, 488.408, 2), (80, 558.088, 2)]

#: Table 3 of Watanabe et al. (2013): target level, torque mean and torque SD (% MVC), each as
#: mean and SD across the 11 subjects.
EXPERIMENT = [(10, 9.56, 0.95, 0.15, 0.07), (20, 19.08, 0.84, 0.31, 0.19), (30, 28.05, 1.22, 0.31, 0.16),
              (40, 37.43, 1.12, 0.50, 0.19), (50, 46.64, 1.15, 0.46, 0.18), (60, 56.63, 0.88, 0.58, 0.27),
              (70, 65.38, 1.36, 0.77, 0.40), (80, 74.33, 1.93, 0.83, 0.31)]
#: The published slope of the torque SD against the mean torque in log-log, with its 95 % interval.
EXPERIMENT_SLOPE = (0.80, 0.63, 0.97)

GROUP_NAMES = {"mvc": "MVC (Poisson)", "gamma2013": "Gamma command of 2013",
               "poisson2013": "Poisson command, same rates", "orders": "Orders at fixed rates",
               "calibrated": "Calibrated command", "whole": "Levels of the whole pool"}


# ---------------------------------------------------------------------------- what is run


def conditions(groups, out, mvc_rate_hz=MVC_RATE_HZ):
    """The conditions of the groups asked for: name, group, target level, rate and order (None: Poisson)."""
    found = []
    for group in groups:
        if group == "mvc":
            found.append(dict(name="mvc", group="mvc", level=100, rate_hz=mvc_rate_hz, order=None))
        elif group == "gamma2013":
            found += [dict(name=f"gamma2013-{level:02d}", group=group, level=level, rate_hz=rate, order=float(order))
                      for level, rate, order in COMMANDS_2013]
        elif group == "whole":
            found += [dict(name=f"whole-{level:02d}", group=group, level=level, rate_hz=rate, order=float(order))
                      for level, rate, order in COMMANDS_WHOLE]
        elif group == "poisson2013":
            found += [dict(name=f"poisson2013-{level:02d}", group=group, level=level, rate_hz=rate, order=None)
                      for level, rate, _ in COMMANDS_2013]
        elif group == "orders":
            found += [dict(name=f"orders-{level:02d}-{order}", group=group, level=level, rate_hz=rate,
                           order=float(order))
                      for level, rate, _ in COMMANDS_2013 if level in (10, 40, 80) for order in (1, 2, 4, 7)]
        elif group == "calibrated":
            files = sorted((out / "calibration").glob("level-*.json"))
            if not files:
                raise SystemExit(f"no calibrated command in {out / 'calibration'}: run the calibrate stage first")
            for file in files:
                c = json.loads(file.read_text(encoding="utf-8"))
                found.append(dict(name=f"calibrated-{c['level']:02d}", group=group, level=c["level"],
                                  rate_hz=c["rate_hz"], order=c["order"]))
        else:
            raise SystemExit(f"unknown group {group!r}; there are {list(GROUP_NAMES)}")
    return found


def command(base, tract, condition):
    """The scenario with the descending command of the condition."""
    scenario = base.copy()
    if condition["order"] is None:
        set_descending_command(scenario, tract, rate_hz=condition["rate_hz"])
        scenario.table("NEURON_TYPE").set({"DISTRIBUTION": "P"}, CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
    else:
        set_descending_command(scenario, tract, rate_hz=condition["rate_hz"], order=condition["order"])
    return scenario


# ---------------------------------------------------------------------------- one run


def measure(run, window, tract):
    """The measures of one run in the window, as the experiment measured them, not yet normalised."""
    a, b = window
    torque = run.series("torque")
    record = {
        "torque": _steady(steady(torque, a, b)),
        "torque_unfiltered_sd": steady(torque, a, b, cutoff_hz=None, remove_trend=False).sd,
        "torque_unit": torque.unit,
        "muscles": {},
    }
    # the filtered torque of the window at 200 samples/s, for the spectrum
    dt = sampling_interval_ms(torque.times_ms, run.step_ms)
    stride = max(1, round(5.0 / dt))
    smooth = lowpass(torque.values, 25.0, step_ms=dt)
    inside = (torque.times_ms >= a) & (torque.times_ms <= b)
    record["torque_trace"] = {"step_ms": stride * dt,
                              "values": [round(float(v), 5) for v in smooth[inside][::stride]]}
    for muscle in MUSCLES:
        if f"spikes-{muscle}" not in run.catalog:
            continue
        units = discharge_statistics(run.spikes(f"spikes-{muscle}"), a, b)
        m = {"units": units.summary(),
             "spikes": [int(v) for v in units.spikes],
             "rate_hz": _list(units.rate_hz), "isi_cv": _list(units.isi_cv), "cv2": _list(units.cv2)}
        if f"force-{muscle}" in run.catalog:
            m["force"] = _steady(steady(run.series(f"force-{muscle}"), a, b))
        if f"emg-{muscle}" in run.catalog:
            m["emg_envelope"] = _steady(steady(run.series(f"emg-{muscle}"), a, b, cutoff_hz=5.0, rectify=True,
                                               remove_trend=False))
        record["muscles"][muscle] = m
    if f"spikes-DT-{tract}" in run.catalog:
        axons = discharge_statistics(run.spikes(f"spikes-DT-{tract}"), a, b)
        record["tract_measured"] = {"axons": len(axons.spikes),
                                    "rate_hz": float(axons.spikes.sum()) / len(axons.spikes) / ((b - a) / 1000.0),
                                    "isi_cv_mean": axons.summary()["isi_cv_mean"]}
    return record


def simulate(base, condition, seed, args, records):
    """Runs one condition with one seed and writes its record; returns the record."""
    file = records / condition["name"] / f"seed-{seed}.json"
    if file.is_file() and not args.force:
        kept = json.loads(file.read_text(encoding="utf-8"))
        if condition["group"] == "mvc" and kept["rate_hz"] != condition["rate_hz"]:
            raise SystemExit(f"{file} has the MVC at {kept['rate_hz']:g} spikes/s, and not at "
                             f"{condition['rate_hz']:g}: use another folder, or --force")
        return kept
    started = time.time()
    folder = Path(tempfile.mkdtemp(prefix="remoto-fv-"))
    try:
        run = run_local(command(base, args.tract, condition), folder, duration_ms=args.duration_ms, seed=seed,
                        threads=args.threads, jar=args.jar)
        record = dict(condition)
        record.update(run.provenance())
        record.update(seed=seed, window_ms=list(args.window), tract=args.tract)
        record.update(measure(run, args.window, args.tract))
        record["wall_s"] = round(time.time() - started, 1)
        if args.keep_runs:
            kept = records.parent / "runs" / condition["name"] / f"seed-{seed}"
            kept.parent.mkdir(parents=True, exist_ok=True)
            shutil.rmtree(kept, ignore_errors=True)
            shutil.copytree(folder, kept)
    finally:
        shutil.rmtree(folder, ignore_errors=True)
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(json.dumps(_clean(record), allow_nan=False), encoding="utf-8")
    return record


def stage_run(args):
    out = Path(args.out)
    records = out / "records"
    base = Scenario.load(args.scenario)
    # seed by seed, so that a batch stopped half-way has every condition
    todo = [(c, seed) for seed in args.seeds for c in conditions(args.groups, out, args.mvc_rate)
            if c["group"] == "mvc" or c["level"] in args.levels]
    print(f"{len(todo)} runs of {args.duration_ms:g} ms, window {args.window[0]:g} to {args.window[1]:g} ms, "
          f"in {records}", flush=True)

    def one(item):
        condition, seed = item
        record = simulate(base, condition, seed, args, records)
        print(f"  {condition['name']} seed {seed}: torque {record['torque']['mean']:.2f} {record['torque_unit']}, "
              f"SD {record['torque']['sd']:.3f}, {record['wall_s']:.0f} s, engine {record['engine_version']}",
              flush=True)

    if args.jobs > 1:
        with ThreadPoolExecutor(args.jobs) as pool:
            list(pool.map(one, todo))
    else:
        for item in todo:
            one(item)


# ---------------------------------------------------------------------------- the calibration


def stage_calibrate(args):
    from pyremoto import calibrate

    out = Path(args.out)
    mvc = _mvc(_records(out))
    a, b = args.window
    base = Scenario.load(args.scenario)
    extra = json.loads(Path(args.targets).read_text(encoding="utf-8")) if args.targets else {}
    (out / "calibration").mkdir(parents=True, exist_ok=True)
    for level, rate_2013, order_2013 in COMMANDS_2013:
        if level not in args.levels:
            continue
        file = out / "calibration" / f"level-{level:02d}.json"
        if file.is_file() and not args.force:
            print(f"level {level}: already calibrated ({file})", flush=True)
            continue
        # the cost sees the mean torque, and the discharge targets of the level when there are any
        targets = {f"mean(torque,{a:g},{b:g})": mvc["torque"] * level / 100.0}
        targets.update(extra.get(str(level), {}))
        start = command(base, args.tract, dict(rate_hz=rate_2013, order=float(order_2013)))
        space = {"rate_hz": tuple(args.rate_range)}
        if args.search_order:
            space["order"] = tuple(args.order_range)
        print(f"level {level}: targets {targets}, space {space}", flush=True)
        found = calibrate(start, targets, tract=args.tract, space=space, n_trials=args.trials,
                          seeds=args.seeds, duration_ms=args.duration_ms, threads=args.threads, jar=args.jar,
                          progress=lambda t: print(f"    trial {t.number}: {t.params} -> cost {t.cost:.4f}",
                                                   flush=True))
        result = {"level": level, "rate_hz": found.params["rate_hz"],
                  "order": found.params.get("order", float(order_2013)), "order_searched": args.search_order,
                  "cost": found.cost, "targets": found.targets, "measures": found.measures,
                  "mvc_torque": mvc["torque"], "seeds": list(args.seeds), "duration_ms": args.duration_ms,
                  "window_ms": [a, b], "rate_2013": rate_2013, "order_2013": order_2013,
                  "trials": [{"number": t.number, "params": t.params, "measures": t.measures, "cost": t.cost}
                             for t in found.trials]}
        file.write_text(json.dumps(_clean(result), allow_nan=False, indent=1), encoding="utf-8")
        print(f"level {level}: {found.params}, cost {found.cost:.4f}", flush=True)


# ---------------------------------------------------------------------------- the report


def _records(out):
    files = sorted((Path(out) / "records").glob("*/seed-*.json"))
    if not files:
        raise SystemExit(f"no record in {Path(out) / 'records'}: run the run stage first")
    return [json.loads(f.read_text(encoding="utf-8")) for f in files]


def _mvc(records):
    """The references of the normalisation: the mean across the seeds of the MVC runs."""
    runs = [r for r in records if r["group"] == "mvc"]
    if not runs:
        raise SystemExit("no record of the MVC: run the run stage with the group mvc")
    mvc = {"runs": len(runs), "rate_hz": runs[0]["rate_hz"], "torque": _mean([r["torque"]["mean"] for r in runs]),
           "torque_sd_across_seeds": _sd([r["torque"]["mean"] for r in runs]), "muscles": {}}
    for muscle in runs[0]["muscles"]:
        ms = [r["muscles"][muscle] for r in runs]
        rates = [max((v for v in m["rate_hz"] if v is not None), default=math.nan) for m in ms]
        mvc["muscles"][muscle] = {
            "emg_envelope": _mean([m["emg_envelope"]["mean"] for m in ms]) if "emg_envelope" in ms[0] else math.nan,
            "max_rate_hz": _mean(rates), "max_rate_hz_highest": max(rates),
            "mean_rate_hz": _mean([m["units"]["rate_hz_mean"] for m in ms]),
            "active": _mean([m["units"]["active"] for m in ms]), "units": ms[0]["units"]["units"]}
    return mvc


def normalised(record, mvc):
    """The measures of a run as the article reports them: in % of the values at the MVC."""
    row = {"condition": record["name"], "group": record["group"], "level": record["level"],
           "rate_hz": record["rate_hz"], "order": record["order"], "seed": record["seed"],
           "torque_pct": 100.0 * record["torque"]["mean"] / mvc["torque"],
           "torque_sd_pct": 100.0 * record["torque"]["sd"] / abs(mvc["torque"]),
           "torque_cv_pct": 100.0 * record["torque"]["cv"]}
    for muscle, m in record["muscles"].items():
        if "emg_envelope" in m:
            reference = mvc["muscles"][muscle]["emg_envelope"]
            row[f"emg_{muscle}_pct"] = 100.0 * m["emg_envelope"]["mean"] / reference
            row[f"emg_sd_{muscle}_pct"] = 100.0 * m["emg_envelope"]["sd"] / reference
        row[f"active_{muscle}"] = m["units"]["active"]
        row[f"rate_{muscle}_hz"] = m["units"]["rate_hz_mean"]
        row[f"rate_sd_{muscle}_hz"] = m["units"]["rate_hz_sd"]
        row[f"isi_cv_{muscle}"] = m["units"]["isi_cv_median"]
        row[f"cv2_{muscle}"] = m["units"]["cv2_median"]
    return row


def summarise(rows):
    """One line per condition: the mean and the SD across seeds of every measure."""
    table = []
    for name in sorted({r["condition"] for r in rows}):
        runs = [r for r in rows if r["condition"] == name]
        line = {k: runs[0][k] for k in ("condition", "group", "level", "rate_hz", "order")}
        line["seeds"] = len(runs)
        for key in runs[0]:
            if key not in line and key != "seed":
                values = [r[key] for r in runs]
                line[key] = _mean(values)
                line[key + "_sd"] = _sd(values)
        table.append(line)
    return table


def slopes(rows, table):
    """The power laws against the mean torque, per group: across runs and across the level means."""
    found = {}
    for group in sorted({r["group"] for r in rows} - {"mvc", "orders"}):
        runs = [r for r in rows if r["group"] == group]
        levels = [t for t in table if t["group"] == group]
        if len(levels) < 3:
            continue
        measures = ["torque_sd_pct"] + [k for k in runs[0] if k.startswith("emg_")]
        found[group] = {
            m: {"runs": _fit([r["torque_pct"] for r in runs], [r[m] for r in runs]),
                "levels": _fit([t["torque_pct"] for t in levels], [t[m] for t in levels])}
            for m in measures}
    return found


def recruitment(records):
    """The first level at which each unit fires in at least half of the seeds, per group and muscle."""
    found = {}
    for group in sorted({r["group"] for r in records} - {"mvc", "orders"}):
        runs = [r for r in records if r["group"] == group]
        levels = sorted({r["level"] for r in runs})
        found[group] = {}
        for muscle in runs[0]["muscles"]:
            n = len(runs[0]["muscles"][muscle]["spikes"])
            first = np.full(n, np.nan)
            for level in reversed(levels):
                fired = np.mean([np.asarray(r["muscles"][muscle]["spikes"]) > 0
                                 for r in runs if r["level"] == level], axis=0)
                first[fired >= 0.5] = level
            found[group][muscle] = {"units": n,
                                    "first_level": {str(level): int(np.sum(first == level)) for level in levels},
                                    "never": int(np.sum(np.isnan(first)))}
    return found


def stage_report(args):
    out = Path(args.out)
    records = _records(out)
    mvc = _mvc(records)
    rows = [normalised(r, mvc) for r in records if r["group"] != "mvc"]
    table = summarise(rows) if rows else []
    laws = slopes(rows, table) if rows else {}
    recruited = recruitment(records) if rows else {}
    experiment = _fit([e[1] for e in EXPERIMENT], [e[3] for e in EXPERIMENT])
    engines = sorted({r["engine_version"] for r in records})
    summary = {"engine_versions": engines, "scenario_sha256": sorted({r["scenario_sha256"] for r in records}),
               "seeds": sorted({r["seed"] for r in records}), "duration_ms": records[0]["duration_ms"],
               "window_ms": records[0]["window_ms"], "mvc": mvc, "slopes": laws,
               "slope_of_table_3": experiment, "published_slope": EXPERIMENT_SLOPE, "recruitment": recruited,
               "table": table}
    (out / "report.json").write_text(json.dumps(_clean(summary), allow_nan=False, indent=1), encoding="utf-8")
    if table:
        columns = list(dict.fromkeys(k for line in table for k in line))
        with open(out / "table.csv", "w", newline="", encoding="utf-8") as f:
            writer = csv.DictWriter(f, columns)
            writer.writeheader()
            writer.writerows([{k: _cell(v) for k, v in line.items()} for line in table])
    (out / "report.md").write_text(markdown(summary, records), encoding="utf-8")
    print(f"wrote {out / 'report.md'}, table.csv and report.json", flush=True)
    if len(engines) > 1:
        print(f"warning: the records come from more than one engine version: {engines}", flush=True)
    if not args.no_figures and table:
        try:
            import matplotlib  # noqa: F401
        except ImportError:
            print("Matplotlib is not installed: no figures (pip install matplotlib)", flush=True)
            return
        for file in figures(out, summary, records):
            print(f"wrote {file}", flush=True)


def markdown(summary, records):
    mvc = summary["mvc"]
    unit = records[0]["torque_unit"]
    lines = ["# Force variability across contraction levels", "",
             f"Engine: `{', '.join(summary['engine_versions'])}`. Seeds: "
             f"{', '.join(str(s) for s in summary['seeds'])}. Each run: {summary['duration_ms']:g} ms, analysed "
             f"from {summary['window_ms'][0]:g} to {summary['window_ms'][1]:g} ms. {len(records)} runs; the record "
             "of each one has the hash of the scenario that ran, which differs by the command.", "",
             "## The MVC of the model", "",
             f"Poisson axons at {mvc['rate_hz']:g} spikes/s, {mvc['runs']} run(s). Mean torque: "
             f"{mvc['torque']:.2f} {unit} (SD across seeds {_text(mvc['torque_sd_across_seeds'], 2)}). "
             "This is the 100 % of the tables below.", "",
             "| Muscle | Units | Active | Mean rate (Hz) | Highest rate of a unit (Hz) |", "|---|---|---|---|---|"]
    for muscle, m in mvc["muscles"].items():
        lines.append(f"| {muscle} | {m['units']:.0f} | {m['active']:.1f} | {m['mean_rate_hz']:.1f} | "
                     f"{m['max_rate_hz_highest']:.1f} |")
    for group in [g for g in GROUP_NAMES if any(t["group"] == g for t in summary["table"])]:
        lines += ["", f"## {GROUP_NAMES[group]}", "",
                  "Mean (SD across seeds). Torque and its SD in % of the MVC; the CV of the torque in %.", "",
                  "| Level | Rate (/s) | Order | Seeds | Torque | Torque SD | Torque CV | "
                  + " | ".join(f"Active {m}" for m in mvc["muscles"]) + " | "
                  + " | ".join(f"Rate {m} (Hz)" for m in mvc["muscles"]) + " | ISI CV SOL | CV2 SOL |",
                  "|---" * (9 + 2 * len(mvc["muscles"])) + "|"]
        for t in [t for t in summary["table"] if t["group"] == group]:
            order = "Poisson" if t["order"] is None else f"{t['order']:g}"
            cells = [f"{t['level']}", f"{t['rate_hz']:.1f}", order, f"{t['seeds']}",
                     _pm(t, "torque_pct", 2), _pm(t, "torque_sd_pct", 3), _pm(t, "torque_cv_pct", 2)]
            cells += [_pm(t, f"active_{m}", 0) for m in mvc["muscles"]]
            cells += [_pm(t, f"rate_{m}_hz", 1) for m in mvc["muscles"]]
            cells += [_pm(t, "isi_cv_SOL", 3), _pm(t, "cv2_SOL", 3)]
            lines.append("| " + " | ".join(cells) + " |")
        if any(k.startswith("emg_") for t in summary["table"] if t["group"] == group for k in t):
            lines += ["", "EMG envelopes, mean and SD in % of the envelope at the MVC:", "",
                      "| Level | " + " | ".join(f"{m} mean | {m} SD" for m in mvc["muscles"]) + " |",
                      "|---" * (1 + 2 * len(mvc["muscles"])) + "|"]
            for t in [t for t in summary["table"] if t["group"] == group]:
                lines.append(f"| {t['level']} | " + " | ".join(
                    f"{_pm(t, f'emg_{m}_pct', 2)} | {_pm(t, f'emg_sd_{m}_pct', 3)}" for m in mvc["muscles"]) + " |")
    lines += ["", "## Scaling of the torque SD with the mean torque", "",
              "Slope of log10(SD) against log10(mean), both in % MVC, with the 95 % interval of a simple "
              "regression. *Runs* takes every run as a point; *levels* takes the mean of each level.", "",
              "| Data | Points | Slope | 95 % interval | r |", "|---|---|---|---|---|",
              f"| Experiment, published (11 subjects) | | {EXPERIMENT_SLOPE[0]:.2f} | "
              f"{EXPERIMENT_SLOPE[1]:.2f} to {EXPERIMENT_SLOPE[2]:.2f} | |",
              _law("Experiment, means of Table 3", summary["slope_of_table_3"])]
    for group, laws in summary["slopes"].items():
        lines.append(_law(f"{GROUP_NAMES[group]}, runs", laws["torque_sd_pct"]["runs"]))
        lines.append(_law(f"{GROUP_NAMES[group]}, levels", laws["torque_sd_pct"]["levels"]))
    emg = [(g, k, v) for g, laws in summary["slopes"].items() for k, v in laws.items() if k.startswith("emg_")]
    if emg:
        lines += ["", "## Scaling of the EMG envelopes with the mean torque", "",
                  "| Data | Points | Slope | 95 % interval | r |", "|---|---|---|---|---|"]
        for group, key, law in emg:
            kind = "SD" if key.startswith("emg_sd_") else "mean"
            muscle = key.split("_")[-2]
            lines.append(_law(f"{GROUP_NAMES[group]}, envelope {kind} of {muscle}, levels", law["levels"]))
    if summary["recruitment"]:
        lines += ["", "## Recruitment", "",
                  "Units whose first level of firing (in at least half of the seeds) is each level.", ""]
        for group, muscles in summary["recruitment"].items():
            levels = list(next(iter(muscles.values()))["first_level"])
            lines += [f"**{GROUP_NAMES[group]}**", "",
                      "| Muscle | Units | " + " | ".join(f"{level} %" for level in levels) + " | Never |",
                      "|---" * (len(levels) + 3) + "|"]
            for muscle, m in muscles.items():
                lines.append(f"| {muscle} | {m['units']} | "
                             + " | ".join(str(m["first_level"][level]) for level in levels) + f" | {m['never']} |")
            lines.append("")
    orders = [t for t in summary["table"] if t["group"] == "orders"]
    if orders:
        lines += ["", "## What the gamma order moves, at a fixed rate", "",
                  "| Rate (/s) | Order | Seeds | Torque | Torque SD | Torque CV | Rate SOL (Hz) | ISI CV SOL | CV2 SOL |",
                  "|---|---|---|---|---|---|---|---|---|"]
        for t in sorted(orders, key=lambda t: (t["rate_hz"], t["order"])):
            lines.append(f"| {t['rate_hz']:.0f} | {t['order']:g} | {t['seeds']} | {_pm(t, 'torque_pct', 2)} | "
                         f"{_pm(t, 'torque_sd_pct', 3)} | {_pm(t, 'torque_cv_pct', 2)} | {_pm(t, 'rate_SOL_hz', 2)} | "
                         f"{_pm(t, 'isi_cv_SOL', 3)} | {_pm(t, 'cv2_SOL', 3)} |")
    return "\n".join(lines) + "\n"


# ---------------------------------------------------------------------------- the figures

INK, MUTED, GRID, AXIS = "#191919", "#666666", "#e7e7e7", "#c2c2c2"
COLORS = {"gamma2013": "#257de0", "poisson2013": "#f47230", "calibrated": "#00b894", "whole": "#8e44ad"}
MUSCLE_COLORS = {"SOL": "#257de0", "MG": "#f47230", "LG": "#00b894"}


def figures(out, summary, records):
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    import matplotlib.ticker  # noqa: F401

    plt.rcParams.update({"font.size": 10, "text.color": INK, "axes.edgecolor": AXIS, "axes.labelcolor": MUTED,
                         "xtick.color": MUTED, "ytick.color": MUTED, "axes.spines.top": False,
                         "axes.spines.right": False, "axes.grid": True, "grid.color": GRID, "grid.linewidth": 0.8,
                         "lines.linewidth": 2, "lines.markersize": 7, "legend.frameon": False,
                         "figure.dpi": 150, "savefig.bbox": "tight", "axes.titlesize": 11,
                         "axes.titleweight": "bold", "axes.titlelocation": "left"})
    folder = out / "figures"
    folder.mkdir(exist_ok=True)
    table = summary["table"]
    groups = [g for g in COLORS if any(t["group"] == g for t in table)]
    written = []

    def save(fig, name):
        fig.savefig(folder / name)
        plt.close(fig)
        written.append(folder / name)

    def levels_of(group):
        return sorted((t for t in table if t["group"] == group), key=lambda t: t["level"])

    def loglog(ax, yticks=None):
        """Logarithmic axes with the ticks written as plain numbers."""
        ax.set_xscale("log")
        ax.set_yscale("log")
        ax.set_xticks([10, 20, 40, 80])
        if yticks:
            ax.set_yticks(yticks)
        for axis in (ax.xaxis, ax.yaxis):
            axis.set_major_formatter(matplotlib.ticker.FormatStrFormatter("%g"))
            axis.set_minor_formatter(matplotlib.ticker.NullFormatter())

    # 1. SD of the torque against its mean, log-log, with the experiment
    fig, ax = plt.subplots(figsize=(6.4, 4.6))
    ex = np.array(EXPERIMENT, dtype=float)
    ax.errorbar(ex[:, 1], ex[:, 3], yerr=ex[:, 4], fmt="s", color=INK, ecolor=AXIS, capsize=2,
                label="Experiment (Table 3; SD across 11 subjects)")
    xs = np.linspace(ex[0, 1], ex[-1, 1], 50)
    ax.plot(xs, _line(summary["slope_of_table_3"], xs), color=INK, linewidth=1, linestyle="--")
    for group in groups:
        ls = levels_of(group)
        x = np.array([t["torque_pct"] for t in ls])
        ax.errorbar(x, [t["torque_sd_pct"] for t in ls], yerr=[_zero(t["torque_sd_pct_sd"]) for t in ls],
                    fmt="o", color=COLORS[group], ecolor=COLORS[group], capsize=2,
                    label=f"{GROUP_NAMES[group]} (SD across seeds)")
        law = summary["slopes"].get(group, {}).get("torque_sd_pct", {}).get("levels")
        if law:
            ax.plot(x, _line(law, x), color=COLORS[group], linewidth=1.5)
    loglog(ax, [0.1, 0.2, 0.5, 1])
    ax.set_xlabel("Mean torque (% MVC)")
    ax.set_ylabel("Torque SD (% MVC)")
    ax.set_title("Torque SD against mean torque")
    ax.legend(loc="upper left", fontsize=8)
    save(fig, "torque-sd-vs-mean.png")

    # 2. CV of the torque at each level
    fig, ax = plt.subplots(figsize=(6.4, 4.2))
    ax.plot(ex[:, 0], 100 * ex[:, 3] / ex[:, 1], "s--", color=INK, linewidth=1,
            label="Experiment (SD / mean of Table 3)")
    for group in groups:
        ls = levels_of(group)
        ax.errorbar([t["level"] for t in ls], [t["torque_cv_pct"] for t in ls],
                    yerr=[_zero(t["torque_cv_pct_sd"]) for t in ls], fmt="o-", color=COLORS[group], capsize=2,
                    label=GROUP_NAMES[group])
    ax.set_xlabel("Target level (% MVC)")
    ax.set_ylabel("Torque CV (%)")
    ax.set_ylim(bottom=0)
    ax.set_title("Coefficient of variation of the torque")
    ax.legend(fontsize=8)
    save(fig, "torque-cv-vs-level.png")

    muscles = list(summary["mvc"]["muscles"])
    for group in groups:
        ls = levels_of(group)
        x = [t["torque_pct"] for t in ls]

        # 3. recruitment: active units of each muscle against the torque
        fig, ax = plt.subplots(figsize=(6.4, 4.2))
        for muscle in muscles:
            total = summary["mvc"]["muscles"][muscle]["units"]
            ax.errorbar(x, [100 * t[f"active_{muscle}"] / total for t in ls],
                        yerr=[100 * _zero(t[f"active_{muscle}_sd"]) / total for t in ls], fmt="o-",
                        color=MUSCLE_COLORS.get(muscle, INK), capsize=2, label=f"{muscle} ({total:.0f} units)")
        ax.set_xlabel("Mean torque (% MVC)")
        ax.set_ylabel("Active motor units (% of the pool)")
        ax.set_ylim(0, 105)
        ax.set_title(f"Recruitment: {GROUP_NAMES[group]}")
        ax.legend(fontsize=8)
        save(fig, f"recruitment-{group}.png")

        # 4. the rate of each unit at each level, and the irregularity of the discharge
        fig, axes = plt.subplots(1, len(muscles), figsize=(4.2 * len(muscles), 4.0), sharey=True, squeeze=False)
        first = {t["level"]: next(r for r in records if r["name"] == t["condition"]) for t in ls}
        every = 1
        for ax, muscle in zip(axes[0], muscles):
            n = len(next(iter(first.values()))["muscles"][muscle]["rate_hz"])
            every = max(every, n // 60)
            rates = np.array([[np.nan if v is None else v for v in first[t["level"]]["muscles"][muscle]["rate_hz"]]
                              for t in ls])
            for unit in range(0, n, max(1, n // 60)):
                ax.plot(x, rates[:, unit], color=MUSCLE_COLORS.get(muscle, INK), linewidth=0.6, alpha=0.5)
            ax.plot(x, [t[f"rate_{muscle}_hz"] for t in ls], "o-", color=INK, label="Mean across units and seeds")
            ax.set_xlabel("Mean torque (% MVC)")
            ax.set_title(muscle)
        axes[0][0].set_ylabel("Discharge rate (Hz)")
        axes[0][0].legend(fontsize=8, loc="upper left")
        fig.suptitle(f"Rate of about 60 units of each pool (one run): {GROUP_NAMES[group]}",
                     x=0.01, y=1.02, ha="left", fontsize=11, fontweight="bold")
        save(fig, f"unit-rates-{group}.png")

        fig, axes = plt.subplots(1, 2, figsize=(9.6, 3.8))
        for ax, key, label in ((axes[0], "isi_cv", "ISI CV (median across units)"),
                               (axes[1], "cv2", "ISI CV2 (median across units)")):
            for muscle in muscles:
                ax.errorbar(x, [t[f"{key}_{muscle}"] for t in ls], yerr=[_zero(t[f"{key}_{muscle}_sd"]) for t in ls],
                            fmt="o-", color=MUSCLE_COLORS.get(muscle, INK), capsize=2, label=muscle)
            ax.set_xlabel("Mean torque (% MVC)")
            ax.set_ylabel(label)
            ax.set_ylim(bottom=0)
        axes[0].set_title(f"Irregularity of the discharge: {GROUP_NAMES[group]}")
        axes[0].legend(fontsize=8)
        save(fig, f"discharge-variability-{group}.png")

        # 5. EMG envelopes against the torque, log-log
        if f"emg_{muscles[0]}_pct" in ls[0]:
            fig, axes = plt.subplots(1, 2, figsize=(9.6, 3.9))
            for ax, key, label in ((axes[0], "emg_{}_pct", "Envelope mean (% MVC)"),
                                   (axes[1], "emg_sd_{}_pct", "Envelope SD (% MVC)")):
                for muscle in muscles:
                    k = key.format(muscle)
                    ax.errorbar(x, [t[k] for t in ls], yerr=[_zero(t[k + "_sd"]) for t in ls], fmt="o-",
                                color=MUSCLE_COLORS.get(muscle, INK), capsize=2, label=muscle)
                loglog(ax)
                ax.set_xlabel("Mean torque (% MVC)")
                ax.set_ylabel(label)
            axes[0].set_title(f"EMG envelopes: {GROUP_NAMES[group]}")
            axes[0].legend(fontsize=8)
            save(fig, f"emg-envelopes-{group}.png")

        # 6. the spectrum of the torque at the lowest level
        low = ls[0]
        runs = [r for r in records if r["name"] == low["condition"]]
        fig, ax = plt.subplots(figsize=(6.4, 4.0))
        spectra = []
        for r in runs:
            v = np.asarray(r["torque_trace"]["values"])
            t = np.arange(v.size) * r["torque_trace"]["step_ms"] / 1000.0
            v = v - np.polyval(np.polyfit(t, v, 1), t)
            freq = np.fft.rfftfreq(8 * v.size, r["torque_trace"]["step_ms"] / 1000.0)
            spectra.append(np.abs(np.fft.rfft(v * np.hanning(v.size), 8 * v.size)) ** 2)
        mean = np.mean(spectra, axis=0)
        keep = freq <= 10
        ax.plot(freq[keep], mean[keep] / mean[keep].max(), color=COLORS[group])
        peak = freq[keep][np.argmax(mean[keep])]
        ax.axvline(peak, color=AXIS, linewidth=1)
        ax.annotate(f"peak {peak:.2f} Hz", (peak, 1.0), xytext=(6, -2), textcoords="offset points", color=INK,
                    fontsize=9, va="top")
        ax.set_xlabel("Frequency (Hz)")
        ax.set_ylabel("Power (fraction of the peak)")
        window_s = (summary["window_ms"][1] - summary["window_ms"][0]) / 1000.0
        ax.set_title(f"Torque spectrum at {low['level']} % MVC: {GROUP_NAMES[group]}\n"
                     f"mean of {len(runs)} run(s); a window of {window_s:g} s resolves {1 / window_s:.2f} Hz",
                     fontsize=10)
        save(fig, f"torque-spectrum-{group}.png")

    # 7. the calibrated command beside the one of 2013
    calibrated = levels_of("calibrated")
    if calibrated:
        fig, axes = plt.subplots(1, 2, figsize=(9.6, 3.8))
        levels = [c[0] for c in COMMANDS_2013]
        for ax, index, key, label in ((axes[0], 1, "rate_hz", "Rate of each axon (spikes/s)"),
                                      (axes[1], 2, "order", "Gamma order")):
            ax.plot(levels, [c[index] for c in COMMANDS_2013], "s--", color=INK, linewidth=1, label="2013")
            ax.plot([t["level"] for t in calibrated], [t[key] for t in calibrated], "o-",
                    color=COLORS["calibrated"], label="Calibrated")
            ax.set_xlabel("Target level (% MVC)")
            ax.set_ylabel(label)
            ax.set_ylim(bottom=0)
        axes[0].set_title("The calibrated command and the one of 2013")
        axes[0].legend(fontsize=8)
        save(fig, "calibrated-command.png")
    return written


# ---------------------------------------------------------------------------- support


def _steady(s):
    return {"mean": s.mean, "sd": s.sd, "cv": s.cv, "slope_per_s": s.slope, "samples": s.samples}


def _list(values):
    return [None if not math.isfinite(v) else round(float(v), 6) for v in values]


def _clean(value):
    """NaN and infinities as null, NumPy numbers as Python ones: JSON has neither."""
    if isinstance(value, dict):
        return {str(k): _clean(v) for k, v in value.items()}
    if isinstance(value, (list, tuple)):
        return [_clean(v) for v in value]
    if isinstance(value, (np.floating, float)):
        return float(value) if math.isfinite(value) else None
    if isinstance(value, np.integer):
        return int(value)
    return value


def _finite(values):
    return [float(v) for v in values if v is not None and math.isfinite(v)]


def _mean(values):
    v = _finite(values)
    return sum(v) / len(v) if v else math.nan


def _sd(values):
    v = _finite(values)
    return float(np.std(v, ddof=1)) if len(v) > 1 else math.nan


def _zero(value):
    return 0.0 if value is None or not math.isfinite(value) else value


def _fit(x, y):
    try:
        law = power_law([math.nan if v is None else v for v in x], [math.nan if v is None else v for v in y])
    except ValueError:
        return None
    return {"slope": law.slope, "intercept": law.intercept, "low": law.low, "high": law.high, "r": law.r,
            "points": law.points}


def _line(law, x):
    return 10.0 ** law["intercept"] * np.asarray(x, dtype=float) ** law["slope"]


def _law(label, law):
    if not law:
        return f"| {label} | | | | |"
    return (f"| {label} | {law['points']} | {law['slope']:.2f} | {law['low']:.2f} to {law['high']:.2f} | "
            f"{law['r']:.3f} |")


def _text(value, digits):
    return "n/a" if value is None or not math.isfinite(value) else f"{value:.{digits}f}"


def _pm(line, key, digits):
    if key not in line:
        return ""
    sd = line.get(key + "_sd")
    mean = _text(line[key], digits)
    return mean if sd is None or not math.isfinite(sd) else f"{mean} ({sd:.{digits}f})"


def _cell(value):
    if value is None or (isinstance(value, float) and not math.isfinite(value)):
        return ""
    return f"{value:.6g}" if isinstance(value, float) else value


def _numbers(text, kind=int):
    """``1,2,5`` or ``1-10``: a list of numbers."""
    found = []
    for part in text.split(","):
        if "-" in part and kind is int:
            a, b = part.split("-")
            found += list(range(int(a), int(b) + 1))
        else:
            found.append(kind(part))
    return found


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0],
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("stage", choices=["run", "calibrate", "report"])
    parser.add_argument("--out", required=True, help="the folder of the records, the table and the figures")
    parser.add_argument("--scenario", default=str(SCENARIO), help="the scenario (default: %(default)s)")
    parser.add_argument("--tract", default="CM_ext", help="the descending tract (default: %(default)s)")
    parser.add_argument("--groups", default="mvc,gamma2013", type=lambda t: t.split(","),
                        help="run: what to run, of mvc, gamma2013, poisson2013, orders, calibrated, whole "
                             "(default: mvc,gamma2013)")
    parser.add_argument("--mvc-rate", type=float,
                        help="run: the rate of the axons in the MVC, spikes/s (default: 250, or 600 with the group whole)")
    parser.add_argument("--seeds", default="1-10", type=_numbers, help="the seeds, 1-10 or 1,2,3 (default: 1-10)")
    parser.add_argument("--duration-ms", default=5000.0, type=float, help="the length of each run (default: 5000)")
    parser.add_argument("--window", default="2000,5000", type=lambda t: _numbers(t, float),
                        help="the window analysed, in ms (default: 2000,5000)")
    parser.add_argument("--threads", type=int, help="threads of each simulation (they never change the result)")
    parser.add_argument("--jobs", default=1, type=int, help="run: simulations at the same time (default: 1)")
    parser.add_argument("--jar", help="remoto-cli.jar (default: REMOTO_JAR, then the one built in the repository)")
    parser.add_argument("--force", action="store_true", help="run again what already has a record")
    parser.add_argument("--keep-runs", action="store_true", help="run: keep the folder of each run, with its series")
    parser.add_argument("--levels", default="10,20,30,40,50,60,70,80", type=_numbers,
                        help="the levels to run or to calibrate, in %% MVC (default: all, 10 to 80)")
    parser.add_argument("--trials", default=15, type=int, help="calibrate: candidates per level (default: 15)")
    parser.add_argument("--rate-range", default="50,260", type=lambda t: _numbers(t, float),
                        help="calibrate: the rates searched, spikes/s (default: 50,260)")
    parser.add_argument("--search-order", action="store_true",
                        help="calibrate: search the gamma order too (it needs discharge targets: --targets)")
    parser.add_argument("--order-range", default="1,10", type=lambda t: _numbers(t, float),
                        help="calibrate: the orders searched (default: 1,10)")
    parser.add_argument("--targets", help="calibrate: a JSON file with more targets for each level, "
                                          '{"10": {"rate_mean(spikes-SOL,2000,5000)": 8.0}, ...}')
    parser.add_argument("--no-figures", action="store_true", help="report: only the table and the text")
    args = parser.parse_args(argv)
    if args.mvc_rate is None:
        args.mvc_rate = WHOLE_RATE_HZ if "whole" in args.groups else MVC_RATE_HZ
    if len(args.window) != 2 or not args.window[0] < args.window[1] <= args.duration_ms:
        parser.error(f"the window must be inside the run: {args.window} in {args.duration_ms:g} ms")
    if args.jar is None and (REPO / "remoto-cli" / "target" / "remoto-cli.jar").is_file():
        args.jar = str(REPO / "remoto-cli" / "target" / "remoto-cli.jar")
    if args.stage == "calibrate" and args.seeds == list(range(1, 11)):
        args.seeds = [1]  # a calibration costs trials × seeds simulations: one seed unless asked
    {"run": stage_run, "calibrate": stage_calibrate, "report": stage_report}[args.stage](args)


if __name__ == "__main__":
    main()
