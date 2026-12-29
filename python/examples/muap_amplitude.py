"""The amplitude of the surface MUAP of the triceps surae against people: the comparison of issue #217.

Five sets of amplitudes of the MUAP (``AMP_EMG1`` and ``AMP_EMG2`` of ``MOTORUNIT_TYPE``) in the soleus and
the two gastrocnemii, on version 3 of the calibrated profile of the ankle (``scenarios/calibrated/profiles/``), against the
surface MUAPs and the surface EMG of de Freitas and Kohn (2024, PLOS ONE 19(4):e0302632; data OSF MXTQG,
CC BY 4.0, ``datasets/defreitas2024.md``). It regenerates the tables of section 21.6 of ``MODEL-NOTES.md``:

    python python/examples/muap_amplitude.py scenarios --out results/muap-amplitude
    ./mvnw -pl remoto-core test -Dtest=MuapSurveyTest -Dsurefire.failIfNoSpecifiedTests=false \\
        -Dremoto.muap.survey=results/muap-amplitude/units.csv \\
        "-Dremoto.muap.scenarios=results/muap-amplitude/scenarios/profile.json;...;profile-original.json"
    python python/examples/muap_amplitude.py run    --out results/muap-amplitude
    python python/examples/muap_amplitude.py people --out results/muap-amplitude --defreitas DATA
    python python/examples/muap_amplitude.py report --out results/muap-amplitude

``scenarios`` writes the scenario of each set, and prints the list that ``MuapSurveyTest`` takes: a run stores
the MUAP of two units of each type only, and that test writes what the engine gives every unit (``units.csv``).
``run`` simulates what is missing and keeps one small JSON record per run; it can be stopped and started
again. ``people`` reads the published data in the folder ``DATA`` where ``EMG_data.zip`` was downloaded
(``pyremoto.datasets.defreitas2024.load_defreitas2024``) and writes ``people.json``. ``report`` prints the
tables. Paths in ``-Dremoto.muap.*`` are those ``scenarios`` prints, absolute.

**The sets.** Only the MUAP of the soleus and the two gastrocnemii changes:

- ``profile``: the calibrated profile as it is, with the MUAP keys of the ReMoto_AIDP scenarios (issue #82);
- ``original``: the MUAP of configuration 24, the one of the scenarios without the profile: its amplitudes,
  its durations, the thickness of each muscle and the curves of the original program;
- ``2008``: ``original`` with the amplitudes of Table 3 of Cisi and Kohn (2008);
- ``profile-2008`` and ``profile-original``: the profile with the amplitudes of those two alone.

**The runs.** A constant command of the descending tract for 12 s, read from 2 to 12 s, at the rates that give
about 0.7, 2, 5, 10 and 20% of the maximal torque of the profile (``RATES``; the first two were added after the
other three were seen, and the torque of each run is in its record), and a supramaximal pulse of the tibial
nerve for the maximal M wave. Seeds 1 to 5. The amplitude of the MUAP enters no discharge, so the spikes are
those of ``profile`` in every set, and the two weakest levels are run with ``profile`` only.

**The measures.**

- The surface MUAP of a unit: the curve of the engine (``MotorUnit.emg``) at 20 kHz, with the amplitude, the
  time constant, the attenuation and the widening that ``units.csv`` gives it, through the filter of the
  people (a zero-phase band-pass of 20 to 1000 Hz of order 4 and their notches), peak to peak.
- A unit is active at a level when it fires 10 times or more from 2 to 12 s. It is *visible* when its surface
  MUAP is at least the 10th percentile of the MUAPs of the people in that muscle.
- The EMG: ``emg-raw-<muscle>`` through the same filter, its RMS from 2 to 12 s, and its median frequency as
  in ``ankle_emg_spectrum.py``.
- The people: each MUAP as published, peak to peak; the RMS of each recording of 30 s. The unit of the files
  is not declared; the values are those of volts at the electrode (the files divided by ``G`` give 0.2 to
  0.4 V, a converter range).

On a desktop of 12 threads, five runs at a time, the 110 runs take about 1 h 40 min. It needs pyremoto with
the extra ``analysis`` (SciPy) and ``remoto-cli.jar`` (``REMOTO_JAR``, or built in the repository).
"""

from __future__ import annotations

import argparse
import collections
import csv
import importlib.util
import json
import shutil
import statistics
import subprocess
import sys
import tempfile
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np
from scipy import signal

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "python" / "src"))

from pyremoto import DE_FREITAS_NOTCHES_HZ, Scenario, emg_periodogram, run_local  # noqa: E402
from pyremoto.datasets.defreitas2024 import load_defreitas2024  # noqa: E402

MUSCLES = ("SOL", "MG", "LG")
PEOPLE_NAMES = {"SO": "SOL", "MG": "MG", "LG": "LG"}
SETS = ("profile", "original", "2008", "profile-2008", "profile-original")
AMPLITUDES_2008 = {"S": (0.105, 0.125), "FR": (0.125, 0.30), "FF": (0.30, 0.50)}  # mV, Table 3 of Cisi and Kohn (2008)
RATES = {1: 11.0, 2: 13.0, 5: 15.855, 10: 19.657, 20: 26.155}  # nominal level: rate of CM_ext (spikes/s)
WEAKEST = (1, 2)  # run with the profile only
SEEDS = (1, 2, 3, 4, 5)
START_MS, END_MS = 2000.0, 12000.0
SUPRAMAXIMAL_MA = 30.0
MAXIMAL_TORQUE_NM = 111.13  # of version 3 of the profile, the tract at 100 spikes/s (section 37.10)
ACTIVE_DISCHARGES = 10
FS_HZ = 20000.0
BAND_HZ = (20.0, 1000.0)
# the lines of section 37.9 that a set may not lose: quartiles of the maximal M wave of the soleus (mV), and
# the median frequency of the EMG (Hz), mean - SD to mean + SD of the people, at 5, 10 and 20% MVC
M_WAVE_MV = (7.6, 16.9)
MDF_HZ = {"SOL": {5: (102.8, 140.0), 10: (99.1, 141.5), 20: (107.3, 153.3)},
          "LG": {5: (110.5, 156.5), 10: (110.2, 162.0), 20: (105.6, 176.6)}}


def calibrated():
    spec = importlib.util.spec_from_file_location("calibrated", ROOT / "scripts" / "calibrated-scenarios.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def with_profile(original: str, name: str) -> Scenario:
    """The original scenario with version 3 of the profile of the ankle, that of the comparison, and nothing else."""
    return Scenario.from_json(calibrated().build_text(
        {"from": original, "profile": "ankle-3", "name": name, "description": "issue #217",
         "origin": {"name": name, "source": "ReMoto 4"}}, name))


def change(s: Scenario, table: str, values: dict, **where) -> None:
    if s.table(table).set(values, **where) != 1:
        raise SystemExit(f"{table} has not one row {where}")


def muap_set(s: Scenario, which: str) -> Scenario:
    """The MUAP of the soleus and the gastrocnemii of the set ``which``; ``profile`` is that of the profile."""
    if which == "profile":
        return s
    amplitudes_only = which.startswith("profile-")
    original = Scenario.load(ROOT / "scenarios" / "legacy-trapezoid-triceps.json")
    model = dict(s.settings.get("muapModel", {}))
    for m in MUSCLES:
        for row in original.table("MOTORUNIT_TYPE").rows(CD_NUCLEUS=m):
            kind = row["CD_MOTORUNIT_TYPE"]
            values = {"AMP_EMG1": row["AMP_EMG1"], "AMP_EMG2": row["AMP_EMG2"]}
            if which.endswith("2008"):
                values["AMP_EMG1"], values["AMP_EMG2"] = AMPLITUDES_2008[kind]
            if not amplitudes_only:
                values.update(DUR_EMG1=row["DUR_EMG1"], DUR_EMG2=row["DUR_EMG2"])
            change(s, "MOTORUNIT_TYPE", values, CD_NUCLEUS=m, CD_MOTORUNIT_TYPE=kind)
        if not amplitudes_only:
            (thickness,) = original.table("MISCELLANEOUS").rows(PROPERTY=f"thickness{m}")
            change(s, "MISCELLANEOUS", {"VALUE": thickness["VALUE"]}, PROPERTY=f"thickness{m}")
            model.pop(m, None)
    s.settings["muapModel"] = model
    return s


def contraction(which: str, level: int) -> Scenario:
    """The triceps surae with the tract constant at the rate of the level, after a ramp of 1 s."""
    s = muap_set(with_profile("legacy-trapezoid-triceps", f"217 {which} {level}"), which)
    s.duration_ms = END_MS
    s.table("CONFIGURATION").set({"TFIN": END_MS})
    change(s, "NEURON_TYPE", {"MEAN": 0}, CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext")
    series = dict(s.settings.get("tractSeries", {}))
    series["DT:CM_ext"] = [[0.0, 0.0], [1000.0, RATES[level]], [END_MS, RATES[level]]]
    s.settings["tractSeries"] = series
    change(s, "DESCENDING_COMMANDS", {"CD_SIGNAL": "series", "MOD_TYPE": "rate", "TINI": 0, "TFIN": END_MS, "AMP": 0},
           CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext")
    return s


def m_wave(which: str) -> Scenario:
    """One supramaximal pulse of 1 ms in the tibial nerve at 40 ms, as in the recruitment curve of section 37.9."""
    s = muap_set(with_profile("legacy-h-reflex-m-wave", f"217 {which} m"), which)
    s.duration_ms = 95.0
    s.table("CONFIGURATION").set({"TFIN": 95.0})
    change(s, "NERVE", {"START": 40.0, "STOP": 45.0, "PEAK": SUPRAMAXIMAL_MA}, CD_NERVE="PTN")
    return s


def scenario(which: str, level: str) -> Scenario:
    return m_wave(which) if level == "m" else contraction(which, int(level))


def people_filter(x: np.ndarray, fs: float) -> np.ndarray:
    y = signal.sosfiltfilt(signal.butter(4, BAND_HZ, btype="band", fs=fs, output="sos"), x)
    for f0 in DE_FREITAS_NOTCHES_HZ:
        b, a = signal.iirnotch(f0, 30.0, fs=fs)
        y = signal.filtfilt(b, a, y)
    return y


def record_path(folder: Path, which: str, level: str, seed: int) -> Path:
    return folder / "records" / f"{which}-l{level}-s{seed}.json"


def one(folder: Path, which: str, level: str, seed: int) -> None:
    path = record_path(folder, which, level, seed)
    if path.exists():
        return
    (folder / "runs").mkdir(parents=True, exist_ok=True)
    work = Path(tempfile.mkdtemp(prefix="run-", dir=folder / "runs"))
    start = time.perf_counter()
    try:
        r = run_local(scenario(which, level), work / "out", seed=seed, threads=2)
        out = {"set": which, "level": level, "seed": seed, "engine": r.engine_version}
        for m in MUSCLES:
            if f"emg-raw-{m}" not in r:
                continue
            e = r.series(f"emg-raw-{m}")
            t, x = np.asarray(e.times_ms, float), np.asarray(e.values, float)
            o: dict = {}
            if level == "m":
                window = (40.0, 60.0)
                f = r.series(f"emg-{m}")
                tf, y = np.asarray(f.times_ms, float), np.asarray(f.values, float)
                k, kf = (t >= 42) & (t < 60), (tf >= 42) & (tf < 60)
                o["m_p2p_mv"] = float(x[k].max() - x[k].min())
                o["m_p2p_filtered_mv"] = float(y[kf].max() - y[kf].min())
            else:
                window = (START_MS, END_MS)
                k = (t >= START_MS) & (t < END_MS)
                y = people_filter(x, 1000.0 / (t[1] - t[0]))
                o["rms_uv"] = float(np.sqrt(np.mean(y[k] ** 2)) * 1000.0)
                o["rms_raw_uv"] = float(np.sqrt(np.mean(x[k] ** 2)) * 1000.0)
                sp = emg_periodogram(e, START_MS, END_MS, notch_hz=DE_FREITAS_NOTCHES_HZ)
                o["mdf_hz"] = float(sp.median_frequency(BAND_HZ, centred=True))
            o["discharges"] = {}
            if f"spikes-{m}" in r:
                spikes = r.spikes(f"spikes-{m}")
                for neuron, train in zip(spikes.neurons, spikes.trains):
                    train = np.asarray(train, float)
                    n = int(((train >= window[0]) & (train < window[1])).sum())
                    if n:
                        o["discharges"][f"{neuron.type}:{neuron.index}"] = n
            out[m] = o
        if level != "m":
            q = r.series("torque")
            t, v = np.asarray(q.times_ms, float), np.asarray(q.values, float)
            k = (t >= START_MS) & (t < END_MS)
            out["torque_nm"], out["torque_sd_nm"] = float(v[k].mean()), float(v[k].std())
        out["seconds"] = round(time.perf_counter() - start, 1)
        if hasattr(r, "close"):
            r.close()
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(out), encoding="utf-8")
    finally:
        shutil.rmtree(work, ignore_errors=True)


def cases() -> list[tuple[str, str, int]]:
    out = [(which, "m", seed) for seed in SEEDS for which in SETS]
    for level in RATES:
        out += [(which, str(level), seed) for seed in SEEDS for which in (("profile",) if level in WEAKEST else SETS)]
    return out


def run(args) -> None:
    folder = Path(args.out)
    missing = [c for c in cases() if not record_path(folder, *c).exists()]

    def launch(c):
        p = subprocess.run([sys.executable, __file__, "one", "--out", str(folder), "--case", c[0], c[1], str(c[2])],
                           capture_output=True, text=True)
        print(*c, "done" if p.returncode == 0 else p.stderr[-600:], flush=True)

    with ThreadPoolExecutor(args.jobs) as pool:
        list(pool.map(launch, missing))


def scenarios(args) -> None:
    folder = Path(args.out) / "scenarios"
    folder.mkdir(parents=True, exist_ok=True)
    paths = []
    for which in SETS:
        paths.append((folder / f"{which}.json").resolve())
        paths[-1].write_text(contraction(which, 10).to_json(), encoding="utf-8")
    print("-Dremoto.muap.scenarios=" + ";".join(p.as_posix() for p in paths))
    print("-Dremoto.muap.survey=" + (Path(args.out) / "units.csv").resolve().as_posix())


def muap(amplitude_mv: float, lambda_ms: float, order: int, fortran: bool, attenuation: float,
         widening: float) -> np.ndarray:
    """The MUAP of a unit at the skin (mV) at ``FS_HZ``, from its discharge: the curves of ``MotorUnit.emg``."""
    tc = lambda_ms * widening
    t = np.arange(0.0, 9 * tc + 1e-9, 1000.0 / FS_HZ)
    ta = t - 3 * tc
    term = (ta / tc) ** 2
    if fortran:
        v = 1.19 * ta * np.exp(-term) / tc if order == 1 else 0.69 * (1 - 2 * term) * np.exp(-term)
    elif order == 1:
        tp = tc / np.sqrt(2)
        v = ta * np.exp(-term) / (tp * np.exp(-((tp / tc) ** 2)))
    else:
        v = (1 - 2 * term) * np.exp(-term)
    return amplitude_mv * attenuation * v


def surface_muaps(folder: Path) -> dict:
    """The peak to peak (µV) of the filtered MUAP of every unit of ``units.csv``, kept in ``p2p.csv``."""
    cache, units = folder / "p2p.csv", folder / "units.csv"
    if not units.exists():
        raise SystemExit(f"{units} is missing: run MuapSurveyTest (see the top of this file)")
    if not cache.exists() or cache.stat().st_mtime < units.stat().st_mtime:  # a new survey: compute again
        partial = folder / "p2p.csv.partial"
        with open(units, encoding="utf-8") as f, open(partial, "w", newline="", encoding="utf-8") as g:
            w = csv.writer(g)
            w.writerow(["scenario", "seed", "muscle", "unit", "type", "p2p_uv", "p2p_filtered_uv"])
            for r in csv.DictReader(f):
                x = muap(float(r["amplitude_mv"]), float(r["lambda_ms"]), int(r["order"]), r["fortran"] == "1",
                         float(r["attenuation"]), float(r["widening"]))
                z = np.zeros(int(FS_HZ))
                z[10000:10000 + x.size] = x
                y = people_filter(z, FS_HZ)
                w.writerow([r["scenario"], r["seed"], r["muscle"], r["unit"], r["type"],
                            round(float(x.max() - x.min()) * 1000, 4), round(float(y.max() - y.min()) * 1000, 4)])
        partial.replace(cache)
    with open(cache, encoding="utf-8") as f:
        return {(r["scenario"], int(r["seed"]), r["muscle"], int(r["unit"])): (r["type"], float(r["p2p_filtered_uv"]))
                for r in csv.DictReader(f)}


def people(args) -> None:
    if not args.defreitas:
        raise SystemExit("people needs --defreitas, the folder where EMG_data.zip was downloaded")
    muaps, emg = [], []
    for rec in load_defreitas2024(args.defreitas, part="muaps", muscles=PEOPLE_NAMES):
        x = np.asarray(rec.series["muap"].values, float)
        muaps.append({"participant": int(rec.subject), "muscle": PEOPLE_NAMES[rec.muscle],
                      "p2p_uv": float(x.max() - x.min()) * 1e6})
    for rec in load_defreitas2024(args.defreitas, part="emg", muscles=PEOPLE_NAMES):
        x = np.asarray(rec.series["emg"].values, float)
        emg.append({"participant": int(rec.subject), "muscle": PEOPLE_NAMES[rec.muscle], "level_pct": rec.info["level_pct"],
                    "rms_uv": float(np.sqrt(np.mean(x ** 2))) * 1e6, "at_the_converter_v": float(np.sqrt(np.mean(x ** 2)) * rec.info["gain"])})
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "people.json").write_text(json.dumps({"muaps": muaps, "emg": emg}), encoding="utf-8")
    print(f"{len(muaps)} MUAPs and {len(emg)} recordings in {folder / 'people.json'}")


def spread(values) -> str:
    values = [v for v in values if v == v]
    if not values:
        return "–"
    return f"{statistics.median(values):.3g} ({min(values):.3g}–{max(values):.3g})"


def inside(value: float, limits) -> bool:
    return limits[0] <= value <= limits[1]


def report(args) -> None:
    folder = Path(args.out)
    ppl = json.loads((folder / "people.json").read_text(encoding="utf-8"))
    p2p = surface_muaps(folder)
    records: dict = collections.defaultdict(dict)
    for f in sorted((folder / "records").glob("*.json")):
        d = json.loads(f.read_text(encoding="utf-8"))
        records[(d["set"], str(d["level"]))][d["seed"]] = d
    median = lambda v: statistics.median(v) if v else float("nan")  # noqa: E731

    # ---- the people
    muaps = {m: [r["p2p_uv"] for r in ppl["muaps"] if r["muscle"] == m] for m in MUSCLES}
    per_person = {m: sorted(collections.Counter(r["participant"] for r in ppl["muaps"] if r["muscle"] == m).values())
                  for m in MUSCLES}
    rms: dict = collections.defaultdict(dict)
    for r in ppl["emg"]:
        rms[(r["muscle"], r["participant"])][r["level_pct"]] = r["rms_uv"]
    p10 = {m: float(np.percentile(muaps[m], 10)) for m in MUSCLES}
    emg_range = {(m, lv): (min(v[lv] for (mm, _), v in rms.items() if mm == m), max(v[lv] for (mm, _), v in rms.items() if mm == m))
                 for m in MUSCLES for lv in (5, 10, 20)}
    ratio = {m: [v[20] / v[5] for (mm, _), v in rms.items() if mm == m] for m in MUSCLES}
    print("## The people (de Freitas and Kohn 2024)\n")
    print("| | soleus | medial gastrocnemius | lateral gastrocnemius |\n|---|---|---|---|")
    print("| surface MUAPs (people) | " + " | ".join(f"{len(muaps[m])} ({len(per_person[m])})" for m in MUSCLES) + " |")
    print("| MUAPs of one person, median (range) | " + " | ".join(spread(per_person[m]) for m in MUSCLES) + " |")
    print("| peak to peak, median (µV) | " + " | ".join(f"{np.median(muaps[m]):.1f}" for m in MUSCLES) + " |")
    print("| 10th to 90th percentile (µV) | " + " | ".join(f"{np.percentile(muaps[m], 10):.1f} to {np.percentile(muaps[m], 90):.1f}" for m in MUSCLES) + " |")
    print("| smallest and largest (µV) | " + " | ".join(f"{min(muaps[m]):.1f} and {max(muaps[m]):.1f}" for m in MUSCLES) + " |")
    for lv in (5, 10, 20):
        print(f"| RMS of the EMG at {lv}% MVC, median (range) (µV) | "
              + " | ".join(spread([v[lv] for (mm, _), v in rms.items() if mm == m]) for m in MUSCLES) + " |")
    print("| RMS at 20% over that at 5%, by person | " + " | ".join(spread(ratio[m]) for m in MUSCLES) + " |")

    # ---- the units that fire
    levels = [str(lv) for lv in RATES if ("profile", str(lv)) in records]
    print("\n## The contractions (the spikes of `profile`, the same in every set)\n")
    print("| nominal level | tract (spikes/s) | torque (% of the maximum) | active units: SOL | MG | LG |\n|---|---|---|---|---|---|")
    for lv in levels:
        d = records[("profile", lv)]
        active = {m: [sum(1 for n in x[m]["discharges"].values() if n >= ACTIVE_DISCHARGES) for x in d.values()] for m in MUSCLES}
        print(f"| {lv} | {RATES[int(lv)]:g} | {spread([abs(x['torque_nm']) / MAXIMAL_TORQUE_NM * 100 for x in d.values()])} | "
              + " | ".join(spread(active[m]) for m in MUSCLES) + f" | ({len(d)} seeds)")

    # ---- the visible units, the EMG and the other end
    score: dict = collections.defaultdict(lambda: {"in": 0, "of": 0, "kept": 0, "to_keep": 0})
    visible: dict = {}
    for which in SETS:
        for lv in levels:
            for m in MUSCLES:
                counts, medians, largest = [], [], []
                for seed, x in records[("profile", lv)].items():
                    other = records.get((which, lv), {}).get(seed)
                    if other is not None and other[m]["discharges"] != x[m]["discharges"]:
                        raise SystemExit(f"{which} {lv} seed {seed}: the spikes of the {m} are not those of profile")
                    units = [p2p[(which, seed, m, int(k.split(":")[1]))][1] for k, n in x[m]["discharges"].items()
                             if n >= ACTIVE_DISCHARGES]
                    seen = [u for u in units if u >= p10[m]]
                    counts.append(len(seen))
                    medians.append(median(seen))
                    largest.append(max(units) if units else float("nan"))
                visible[(which, lv, m)] = (counts, medians, largest)
    for m in MUSCLES:
        print(f"\n## {m}: active units with a surface MUAP of at least {p10[m]:.1f} µV, median of the seeds (range)\n")
        print("| set | " + " | ".join(f"{lv}" for lv in levels) + " | their median at 5 (µV) | the largest active unit at 5 (µV) |")
        print("|---|" + "---|" * (len(levels) + 2))
        for which in SETS:
            row = " | ".join(spread(visible[(which, lv, m)][0]) for lv in levels)
            print(f"| {which} | {row} | {spread(visible[(which, '5', m)][1])} | {spread(visible[(which, '5', m)][2])} |")
            # lines 1 and 2 of the criterion, at 5% MVC
            score[which]["of"] += 2
            score[which]["in"] += median(visible[(which, "5", m)][0]) >= statistics.median(per_person[m])
            score[which]["in"] += inside(median([v for v in visible[(which, "5", m)][1] if v == v]),
                                         (np.percentile(muaps[m], 10), np.percentile(muaps[m], 90)))
    print("\n## RMS of the EMG (µV), median of the seeds (range); * outside the range of the people\n")
    print("| set | " + " | ".join(f"{m} {lv}%" for m in MUSCLES for lv in (5, 10, 20)) + " | " + " | ".join(f"{m} 20/5" for m in MUSCLES) + " |")
    print("|---|" + "---|" * 12)
    print("| people, range | " + " | ".join(f"{emg_range[(m, lv)][0]:.3g}–{emg_range[(m, lv)][1]:.3g}" for m in MUSCLES for lv in (5, 10, 20))
          + " | " + " | ".join(f"{min(ratio[m]):.3g}–{max(ratio[m]):.3g}" for m in MUSCLES) + " |")
    for which in SETS:
        cells = []
        for m in MUSCLES:
            for lv in (5, 10, 20):
                v = [x[m]["rms_uv"] for x in records.get((which, str(lv)), {}).values()]
                ok = bool(v) and inside(median(v), emg_range[(m, lv)])
                score[which]["of"] += 1
                score[which]["in"] += ok
                cells.append(spread(v) + ("" if ok else " *"))
        for m in MUSCLES:
            a, b = records.get((which, "5"), {}), records.get((which, "20"), {})
            v = [b[s][m]["rms_uv"] / a[s][m]["rms_uv"] for s in a if s in b]
            ok = bool(v) and inside(median(v), (min(ratio[m]), max(ratio[m])))
            score[which]["of"] += 1
            score[which]["in"] += ok
            cells.append(spread(v) + ("" if ok else " *"))
        print(f"| {which} | " + " | ".join(cells) + " |")
    print("\n## The other end: the maximal M wave of the soleus (mV) and the median frequency of the EMG (Hz); * outside\n")
    print("| set | M wave | " + " | ".join(f"{m} {lv}%" for m in MDF_HZ for lv in (5, 10, 20)) + " |")
    print("|---|" + "---|" * 7)
    print(f"| people | {M_WAVE_MV[0]}–{M_WAVE_MV[1]} | " + " | ".join(f"{MDF_HZ[m][lv][0]}–{MDF_HZ[m][lv][1]}" for m in MDF_HZ for lv in (5, 10, 20)) + " |")
    for which in SETS:
        v = [x["SOL"]["m_p2p_filtered_mv"] for x in records.get((which, "m"), {}).values()]
        ok = bool(v) and inside(median(v), M_WAVE_MV)
        score[which]["to_keep"] += 1
        score[which]["kept"] += ok
        cells = [spread(v) + ("" if ok else " *")]
        for m in MDF_HZ:
            for lv in (5, 10, 20):
                v = [x[m]["mdf_hz"] for x in records.get((which, str(lv)), {}).values()]
                ok = bool(v) and inside(median(v), MDF_HZ[m][lv])
                score[which]["to_keep"] += 1
                score[which]["kept"] += ok
                cells.append(spread(v) + ("" if ok else " *"))
        print(f"| {which} | " + " | ".join(cells) + " |")
    print("\n## The lines\n")
    print("| set | visible units and EMG: inside | the other end: kept |\n|---|---|---|")
    for which in SETS:
        s = score[which]
        print(f"| {which} | {s['in']} of {s['of']} | {s['kept']} of {s['to_keep']} |")
    print(f"\n{sum(len(v) for v in records.values())} runs; engine "
          + ", ".join(sorted({x['engine'] for v in records.values() for x in v.values()})))


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("command", choices=["scenarios", "run", "one", "people", "report"])
    p.add_argument("--out", required=True, help="the folder of the records and the tables")
    p.add_argument("--jobs", type=int, default=5, help="runs at a time (each takes two threads)")
    p.add_argument("--defreitas", help="the folder where EMG_data.zip of OSF MXTQG was downloaded")
    p.add_argument("--case", nargs=3, metavar=("SET", "LEVEL", "SEED"), help="for one: the run to make")
    args = p.parse_args()
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")  # the tables have µ and en dashes
    if args.command == "one":
        one(Path(args.out), args.case[0], args.case[1], int(args.case[2]))
    else:
        {"scenarios": scenarios, "run": run, "people": people, "report": report}[args.command](args)


if __name__ == "__main__":
    main()
