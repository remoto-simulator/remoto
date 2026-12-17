"""The F wave of the soleus and of the tibialis anterior, with the recurrent discharge of issue #125.

A series of supramaximal stimuli, one pulse of 1 ms at 60 mA, on the posterior tibial nerve for
the soleus (``projectfr-h-reflex-m-wave``) and on the common peroneal nerve for the tibialis
anterior (the same scenario with the pool of the tibialis anterior on and the stimulus on that
nerve instead), with each probability of the recurrent discharge (settings ``recurrentDischarge``).
Each stimulus is a run of its own, with the seed of the run numbered by the stimulus and the seed
of the subject fixed (``--subjects``, settings ``subjectSeed``): the same subject, and stimuli as
far apart as stimuli that leave nothing of the one before.

For each stimulus, on the EMG without noise (``emg-bruto-<M>``):

- the M wave, peak to peak, from the stimulus to ``--m-window`` ms after it;
- the F wave, the units that reach the muscle again in the window of the F wave, and its peak to
  peak; its latency, from the stimulus to the first of those units at the terminal (the onset of
  its potential), and to the onset of the response on the EMG.

For each case: the minimum latency, the persistence (the share of the stimuli with an F wave: with
one unit or more, and with a peak to peak of ``--criterion-uv`` µV or more), the mean amplitude of
the F waves over the criterion, the mean amplitude of the F waves over the M wave, and the mean
number of units per F wave. Writes ``stimuli.csv`` and ``report.md`` under ``--out``; with
``--summarize`` it only writes ``report.md`` again from the ``stimuli.csv`` already there. With
``--base`` the series starts from another scenario, such as ``projectfr-h-reflex-m-wave-calibrated``
(issue #139); a probability of 0 then takes out the recurrent discharge that scenario has.

With ``--subtract`` the F wave is measured on the EMG of each stimulus minus that of the same
stimulus without the recurrent discharge (a run with the probability 0, the same seeds): the draws
of the discharge change nothing else, so the difference is the F wave alone. It is needed where the
M wave lasts into the window of the F wave, as with the MUAP keys of the ``aidp-*`` scenarios, whose
M wave of the soleus passes 20 µV at the start of the window in every stimulus. With ``--reuse`` a
run already under ``--out``/runs, finished, is read instead of run again.

    REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/f_waves.py --out ../f-waves
"""

import argparse
import csv
import statistics
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import Run, Scenario, run_local  # noqa: E402

BASE = Path(__file__).resolve().parents[2] / "scenarios" / "projectfr-h-reflex-m-wave.json"
NERVE = {"SOL": "PTN", "TA": "CPN"}
SPINAL_M = {"PTN": 0.6, "CPN": 0.66}  # STIMULUS_SPINAL_ENTRY of the two nerves in the scenario
STIMULUS_MS = 5.0
AMPLITUDE_MA = 60.0
DURATION_MS = 70.0


def scenario(muscle: str, probability: float, subject: int, seed: int, base: Path = BASE) -> Scenario:
    s = Scenario.load(base)
    s.seed = seed
    s.duration_ms = DURATION_MS
    settings = s.settings
    settings["subjectSeed"] = subject
    if probability > 0:
        settings["recurrentDischarge"] = {muscle: probability}
    else:
        settings.pop("recurrentDischarge", None)
    nerves = s.table("NERVE")
    for code in NERVE.values():
        on = code == NERVE[muscle]
        nerves.set({"ACTIVE": 1 if on else 0, "START": STIMULUS_MS if on else 0,
                    "STOP": STIMULUS_MS + 0.5 if on else 0, "PEAK": AMPLITUDE_MA if on else 0,
                    "FREQUENCY": 1.0 if on else 0}, CD_NERVE=code)
    if muscle != "SOL":
        types = s.table("NEURON_TYPE")
        types.set({"ACTIVE": 0}, CD_NUCLEUS="SOL", CD_CATEGORY="MN")
        types.set({"ACTIVE": 1}, CD_NUCLEUS=muscle, CD_CATEGORY="MN")
    return s


def peak_to_peak(times: np.ndarray, values: np.ndarray, start: float, end: float) -> float:
    inside = (times >= start) & (times < end)
    return float(values[inside].max() - values[inside].min()) if inside.any() else 0.0


def onset(times: np.ndarray, values: np.ndarray, start: float, end: float, threshold: float) -> float:
    """The first instant in the window where the EMG leaves zero by ``threshold`` (mV), or nan."""
    inside = np.flatnonzero((times >= start) & (times < end) & (np.abs(values) >= threshold))
    return float(times[inside[0]]) if inside.size else float("nan")


def invaded(run, muscle: str, step: float) -> int:
    """The somas the antidromic volley invades: those not fired before it arrives, by the reflex.

    A soma fired by the reflex before the volley sends its discharge down the axon, where it collides
    with the volley, so that soma is never invaded and gives no F wave.
    """
    distance = SPINAL_M[NERVE[muscle]]
    velocity = {int(r["unidade"]): float(r["velocidade_axonio[m/s]"]) for r in run.table(f"tabela-motoneuronios-{muscle}")}
    soma = run.spikes(f"disparos-soma-{muscle}")
    count = 0
    for neuron, train in zip(soma.neurons, soma.trains):
        if train.size:
            arrival = STIMULUS_MS + round(distance / velocity[neuron.index] * 1000 / step) * step
            count += bool(train[0] >= arrival - 1e-9)
    return count


def run_of(muscle: str, probability: float, subject: int, seed: int, folder: Path, args) -> Run:
    """The run of one stimulus: read from ``folder`` with ``--reuse`` when it is there and finished."""
    path = folder / f"{muscle}-p{probability}-s{subject}-k{seed}"
    if args.reuse and (path / "manifest.json").exists():
        run = Run(path)
        if run.status == "DONE":
            return run
    return run_local(scenario(muscle, probability, subject, seed, Path(args.base)), path, duration_ms=DURATION_MS)


def f_spike_times(run: Run, muscle: str, start: float, end: float) -> list[float]:
    """The spikes at the terminals of the pool in the window, in order."""
    spikes = run.spikes(f"disparos-{muscle}")
    return sorted(float(x) for train in spikes.trains for x in train if start <= x < end)


def stimulus(muscle: str, probability: float, subject: int, seed: int, folder: Path, args) -> dict:
    run = run_of(muscle, probability, subject, seed, folder, args)
    emg = run.series(f"emg-bruto-{muscle}")
    t, v = emg.times_ms, emg.values
    m_end = STIMULUS_MS + args.m_window
    f_start, f_end = STIMULUS_MS + args.f_window[0], STIMULUS_MS + args.f_window[1]
    spikes = run.spikes(f"disparos-{muscle}")
    m_units = sum(1 for train in spikes.trains if np.any((train >= STIMULUS_MS) & (train < m_end)))
    f_times = f_spike_times(run, muscle, f_start, f_end)
    if args.subtract:
        # the same stimulus without the recurrent discharge: what is left is the F wave alone
        without = args.without[(muscle, subject, seed)]
        base = without.series(f"emg-bruto-{muscle}")
        if not np.array_equal(base.times_ms, t):
            raise RuntimeError(f"{muscle}, stimulus {seed}: the run without the discharge has other instants")
        v = v - base.values
        rest = list(f_spike_times(without, muscle, f_start, f_end))
        kept = []
        for x in f_times:  # the spikes of the window that the run without the discharge does not have
            if x in rest:
                rest.remove(x)
            else:
                kept.append(x)
        f_times = kept
    return {"muscle": muscle, "probability": probability, "subject": subject, "stimulus": seed,
            "m_units": m_units, "invaded": invaded(run, muscle, args.step_ms),
            "m_pp_mv": peak_to_peak(t, emg.values, STIMULUS_MS, m_end),
            "f_units": len(f_times),
            "f_pp_mv": peak_to_peak(t, v, f_start, f_end),
            "f_first_unit_ms": (min(f_times) - STIMULUS_MS) if f_times else float("nan"),
            "f_onset_ms": onset(t, v, f_start, f_end, args.criterion_uv / 2000) - STIMULUS_MS}


def summary(rows: list[dict], criterion_mv: float) -> dict:
    with_unit = [r for r in rows if r["f_units"] > 0]
    with_criterion = [r for r in rows if r["f_pp_mv"] >= criterion_mv]
    m = statistics.mean(r["m_pp_mv"] for r in rows)
    ratios = [r["f_pp_mv"] / r["m_pp_mv"] for r in with_unit]
    onsets = [r["f_onset_ms"] for r in with_criterion if not np.isnan(r["f_onset_ms"])]
    amplitudes = [1000 * r["f_pp_mv"] for r in with_criterion]
    return {"stimuli": len(rows), "m_pp_mv": m, "invaded": statistics.mean(r["invaded"] for r in rows),
            "persistence_units": len(with_unit) / len(rows),
            "persistence_criterion": len(with_criterion) / len(rows),
            "units_per_f": statistics.mean(r["f_units"] for r in with_unit) if with_unit else 0.0,
            "f_pp_uv": statistics.mean(amplitudes) if amplitudes else float("nan"),
            "f_over_m_mean": statistics.mean(ratios) if ratios else float("nan"),
            "f_over_m_max": max(ratios) if ratios else float("nan"),
            "min_latency_unit_ms": min((r["f_first_unit_ms"] for r in with_unit), default=float("nan")),
            "min_latency_onset_ms": min(onsets, default=float("nan"))}


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--out", required=True)
    p.add_argument("--base", default=str(BASE), help="the scenario the series starts from")
    p.add_argument("--muscles", nargs="+", default=["SOL", "TA"], choices=sorted(NERVE))
    p.add_argument("--probabilities", type=float, nargs="+", default=[0.01, 0.02, 0.05])
    p.add_argument("--subjects", type=int, nargs="+", default=[1])
    p.add_argument("--stimuli", type=int, default=20)
    p.add_argument("--m-window", type=float, default=15.0)
    p.add_argument("--f-window", type=float, nargs=2, default=[20.0, 60.0])
    p.add_argument("--criterion-uv", type=float, default=20.0)
    p.add_argument("--jobs", type=int, default=4)
    p.add_argument("--subtract", action="store_true",
                   help="measure the F wave on the EMG minus that of the same stimulus without the discharge")
    p.add_argument("--reuse", action="store_true", help="read the runs already under --out/runs instead of running them")
    p.add_argument("--summarize", action="store_true",
                   help="only write report.md again, from the stimuli.csv already under --out")
    p.add_argument("--step-ms", type=float, default=0.05, help=argparse.SUPPRESS)
    args = p.parse_args(argv)
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)

    if args.summarize:
        with (folder / "stimuli.csv").open(newline="", encoding="utf-8") as fh:
            rows = [{k: (v if k == "muscle" else float(v)) for k, v in r.items()} for r in csv.DictReader(fh)]
        args.muscles = [m for m in args.muscles if any(r["muscle"] == m for r in rows)]
        args.probabilities = sorted({r["probability"] for r in rows})
        args.subjects = sorted({int(r["subject"]) for r in rows})
        args.stimuli = int(max(r["stimulus"] for r in rows))
    else:
        cases = [(m, pr, s, k) for m in args.muscles for pr in args.probabilities for s in args.subjects
                 for k in range(1, args.stimuli + 1)]
        with ThreadPoolExecutor(args.jobs) as pool:
            if args.subtract:  # the runs without the discharge first, each once
                keys = [(m, s, k) for m in args.muscles for s in args.subjects for k in range(1, args.stimuli + 1)]
                args.without = dict(zip(keys, pool.map(
                    lambda c: run_of(c[0], 0.0, c[1], c[2], folder / "runs", args), keys)))
            rows = list(pool.map(lambda c: stimulus(*c, folder / "runs", args), cases))
        with (folder / "stimuli.csv").open("w", newline="", encoding="utf-8") as fh:
            w = csv.DictWriter(fh, fieldnames=list(rows[0]))
            w.writeheader()
            w.writerows(rows)

    criterion = args.criterion_uv / 1000
    lines = ["# The F wave with the recurrent discharge (issue #125)", "",
             f"Scenario: {Path(args.base).stem}. "
             + ("The F wave on the EMG minus that of the same stimulus without the discharge. " if args.subtract else "")
             + f"One pulse of 1 ms at {AMPLITUDE_MA:g} mA, {args.stimuli} stimuli per case, each a run of its own; "
             f"seeds of the subject {args.subjects}. EMG without noise. M wave: the first {args.m_window:g} ms; "
             f"F wave: {args.f_window[0]:g} to {args.f_window[1]:g} ms after the stimulus. Persistence: the share of "
             f"the stimuli with one unit or more in the window, and with a peak to peak of {args.criterion_uv:g} µV "
             "or more. Latencies from the stimulus.", "",
             "| Muscle | Probability | Somas invaded | M wave (mV) | Persistence: units / criterion "
             "| Units per F wave | F wave over the criterion (µV) | F/M: mean / largest "
             "| Minimum latency: first unit / onset (ms) |",
             "|---|---|---|---|---|---|---|---|---|"]
    for m in args.muscles:
        for pr in args.probabilities:
            g = summary([r for r in rows if r["muscle"] == m and r["probability"] == pr], criterion)
            lines.append(f"| {m} | {pr:g} | {g['invaded']:.0f} | {g['m_pp_mv']:.2f} | "
                         f"{g['persistence_units']:.2f} / {g['persistence_criterion']:.2f} | {g['units_per_f']:.1f} | "
                         f"{g['f_pp_uv']:.0f} | "
                         f"{g['f_over_m_mean']:.3f} / {g['f_over_m_max']:.3f} | "
                         f"{g['min_latency_unit_ms']:.2f} / {g['min_latency_onset_ms']:.2f} |")
    (folder / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
