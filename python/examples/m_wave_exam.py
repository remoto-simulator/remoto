"""The M wave measured with one function in people and in ReMoto (issue #134): the open file of an
experiment, a run of the model and, if given, the exam of a person, in EDF, EDF+, BDF or OTB+.

    python python/examples/m_wave_exam.py --krenn DIR --out results/m-wave
    python python/examples/m_wave_exam.py --krenn DIR --out results/m-wave \\
        --exam exam.edf --channel "EMG R SOL" --annotation stim

It writes ``report.md`` and ``m_wave.json`` under ``--out``. Every M wave is measured by
:func:`pyremoto.evoked_response` over the same window, from 4 to 22 ms after the stimulus, the
baseline the mean of the sweep before it: the latency (from the stimulus to the start), the duration,
the amplitude and the area of the first phase, as the CMAP is measured.

- **The people**: the open file of Krenn, Gordineer and Stokic (2026; figshare 31946604, CC BY 4.0;
  ``datasets/krenn2026.md``), the EMG of the soleus of 12 participants lying supine, read by
  ``pyremoto.datasets.krenn2026``: of each participant, among the 60 single pulses of 1000 µs on the
  tibial nerve in the popliteal fossa, the one whose response from 4.5 to 22 ms has the largest
  peak to peak, the maximal M wave. The file has the sweeps already cut, from −10 to 100 ms, the
  stimulus at 0.
- **ReMoto**: ``projectfr-h-reflex-m-wave-calibrated``, one pulse of 1 ms on the posterior tibial
  nerve at 5 ms and 40 mA, supramaximal there (its description: 20 to 40 mA give the same CMAP),
  seeds 1 to 3, the EMG without noise of the soleus (``emg-bruto-SOL``).
- **An exam**, with ``--exam``: read by :func:`pyremoto.read_exam`, the channel ``--channel``,
  and each stimulus of it: the annotations whose text contains ``--annotation`` (EDF+, BDF+), or
  where the channel ``--trigger`` rises past ``--threshold`` (an OTB+ with its trigger on an
  auxiliary input); each M wave measured on the sweep of its stimulus (:meth:`Exam.sweep`, from
  10 ms before it to 100 ms after), so that the responses before it are not in its baseline. With
  ``--neo`` it is measured on the channel of the :class:`neo.Block` of the exam instead (needs the
  extra "neo").

What it does not do: tell which phase is the negative one (an electrode over the belly of the
muscle sees a negative first phase, and so does ReMoto; in Krenn et al. some first phases are
positive), nor the H reflex, nor the recruitment curve (``h_reflex_pulse_width.py``).
"""

from __future__ import annotations

import argparse
import json
import math
import statistics
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import Scenario, evoked_response, read_exam, run_local  # noqa: E402
from pyremoto.datasets.krenn2026 import load_krenn2026  # noqa: E402

REPO = Path(__file__).resolve().parents[2]
SCENARIO = REPO / "scenarios" / "projectfr-h-reflex-m-wave-calibrated.json"
WINDOW_MS = (4.0, 22.0)  # after the stimulus
LARGEST_MS = (4.5, 22.0)  # where the largest M wave of a participant is looked for
WIDTH_US = 1000
STIMULUS_MS, AMPLITUDE_MA = 5.0, 40.0
SEEDS = (1, 2, 3)
MEASURES = ("latency_ms", "duration_ms", "amplitude", "area")


def measured(series, at_ms: float) -> dict:
    """The M wave of the stimulus at ``at_ms`` in ``series``, by evoked_response."""
    r = evoked_response(series, at_ms + WINDOW_MS[0], at_ms + WINDOW_MS[1], stimulus_ms=at_ms)
    return {k: float(getattr(r, k)) for k in MEASURES}


def people(folder: str, check: str) -> list[dict]:
    largest: dict[str, tuple[float, object]] = {}
    for rec in load_krenn2026(folder, stimuli=["PNS"], widths_us=[WIDTH_US], check=check):
        s = rec.series["emg"]
        inside = (s.times_ms >= LARGEST_MS[0]) & (s.times_ms <= LARGEST_MS[1])
        pp = float(np.ptp(s.values[inside]))
        if rec.subject not in largest or pp > largest[rec.subject][0]:
            largest[rec.subject] = (pp, rec)
    rows = []
    for subject, (pp, rec) in sorted(largest.items()):
        rows.append({"who": subject, "intensity_ma": rec.info["intensity_ma"], "peak_to_peak": pp,
                     **measured(rec.series["emg"], rec.info["stimulus_ms"])})
    return rows


def remoto(out: Path, jar: str | None, java: str | None) -> list[dict]:
    rows = []
    for seed in SEEDS:
        s = Scenario.load(SCENARIO)
        s.seed = seed
        s.table("NERVE").set({"PEAK": AMPLITUDE_MA, "START": STIMULUS_MS}, CD_NERVE="PTN")
        s.settings.setdefault("nerveStimulus", {}).setdefault("PTN", {})["pulseWidth"] = WIDTH_US / 1000
        run = run_local(s, out / "runs" / f"seed-{seed}", seed=seed, jar=jar, java=java)
        emg = run.series("emg-bruto-SOL")
        inside = (emg.times_ms >= STIMULUS_MS + LARGEST_MS[0]) & (emg.times_ms <= STIMULUS_MS + LARGEST_MS[1])
        rows.append({"who": f"seed {seed}", "intensity_ma": AMPLITUDE_MA,
                     "peak_to_peak": float(np.ptp(emg.values[inside])), **measured(emg, STIMULUS_MS)})
    return rows


def samples(sweep) -> tuple[np.ndarray, np.ndarray]:
    """The times (ms) and the values of a Series or of a neo.AnalogSignal of one channel."""
    if hasattr(sweep, "times_ms"):
        return sweep.times_ms, sweep.values
    return sweep.times.rescale("ms").magnitude, np.asarray(sweep.magnitude).ravel()


def neo_channel(block, name: str) -> list:
    """The channel ``name`` of each segment of a neo.Block made by Exam.to_neo."""
    out = []
    for segment in block.segments:
        for signal in segment.analogsignals:
            names = list(signal.array_annotations["channel_names"])
            if name in names:
                out.append(signal[:, names.index(name)])
    return out


def exam(args) -> list[dict]:
    e = read_exam(args.exam)
    if args.channel not in e.series:
        raise SystemExit(f"no channel {args.channel!r} in {args.exam}; the channels are {e.channels}")
    if args.trigger:
        stimuli = e.stimuli(channel=args.trigger, threshold=args.threshold, refractory_ms=WINDOW_MS[1])
    else:
        stimuli = e.stimuli(text=args.annotation)
    if not len(stimuli):
        raise SystemExit(f"no stimulus in {args.exam}: give --annotation TEXT or --trigger CHANNEL --threshold X")
    signals = neo_channel(e.to_neo(), args.channel) if args.neo else None
    rows = []
    for k, at in enumerate(map(float, stimuli)):
        if signals is None:
            sweep = e.sweep(args.channel, at)  # 10 ms before the stimulus to 100 ms after
        else:  # the same stretch of the segment that holds the stimulus, still a neo.AnalogSignal
            for signal in signals:
                t = samples(signal)[0]
                inside = np.flatnonzero((t >= at - 10) & (t <= at + 100))
                if inside.size and t[0] <= at <= t[-1]:
                    sweep = signal[inside[0]: inside[-1] + 1]
                    break
            else:
                raise SystemExit(f"no segment of the Neo block holds the stimulus at {at:g} ms")
        times, values = samples(sweep)
        inside = (times >= at + LARGEST_MS[0]) & (times <= at + LARGEST_MS[1])
        rows.append({"who": f"stimulus {k + 1} at {at:.1f} ms", "intensity_ma": math.nan,
                     "peak_to_peak": float(np.ptp(values[inside])) if inside.any() else math.nan,
                     **measured(sweep, at)})
    return rows


def summary(rows: list[dict]) -> dict:
    out = {}
    for k in ("peak_to_peak", *MEASURES):
        v = [r[k] for r in rows if math.isfinite(r[k])]
        out[k] = {"median": statistics.median(v) if v else math.nan, "min": min(v, default=math.nan),
                  "max": max(v, default=math.nan), "n": len(v)}
    return out


def table(title: str, rows: list[dict]) -> list[str]:
    lines = [f"### {title}", "", "| | stimulus (mA) | peak to peak (mV) | latency (ms) | duration (ms) "
             "| amplitude (mV) | area (mV·ms) |", "|---|---|---|---|---|---|---|"]
    for r in rows:
        intensity = f"{r['intensity_ma']:.1f}" if math.isfinite(r["intensity_ma"]) else "—"
        lines.append(f"| {r['who']} | {intensity} | {r['peak_to_peak']:.2f} | {r['latency_ms']:.2f} | "
                     f"{r['duration_ms']:.2f} | {r['amplitude']:.2f} | {r['area']:.2f} |")
    s = summary(rows)
    lines.append("| **median [range]** | | " + " | ".join(
        f"{s[k]['median']:.2f} [{s[k]['min']:.2f}–{s[k]['max']:.2f}]" for k in ("peak_to_peak", *MEASURES)) + " |")
    return lines + [""]


def main(argv: list[str] | None = None) -> None:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--out", required=True)
    ap.add_argument("--krenn", help="the folder with SourceData_SoleusEMG_PNS_TSS.csv")
    ap.add_argument("--check", default="hash", choices=("hash", "size", "none"))
    ap.add_argument("--exam", help="an exam in EDF, EDF+, BDF or OTB+")
    ap.add_argument("--channel", help="the channel of the exam to measure")
    ap.add_argument("--annotation", help="the text of the annotations of the stimuli (any annotation without it)")
    ap.add_argument("--trigger", help="the channel of trigger of the exam, instead of the annotations")
    ap.add_argument("--threshold", type=float, help="the threshold of --trigger, in its unit")
    ap.add_argument("--neo", action="store_true", help="measure the exam on its neo.Block")
    ap.add_argument("--skip-remoto", action="store_true")
    ap.add_argument("--jar")
    ap.add_argument("--java")
    args = ap.parse_args(argv)
    if args.exam and not args.channel:
        ap.error("--exam needs --channel")
    if args.trigger and args.threshold is None:
        ap.error("--trigger needs --threshold")
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    results: dict[str, list[dict]] = {}
    if args.krenn:
        results["people (Krenn et al. 2026, 1000 µs)"] = people(args.krenn, args.check)
    if not args.skip_remoto:
        results["ReMoto (projectfr-h-reflex-m-wave-calibrated, 1 ms at 40 mA)"] = remoto(out, args.jar, args.java)
    if args.exam:
        results[f"exam ({Path(args.exam).name}, {args.channel})"] = exam(args)
    lines = ["# The M wave of the soleus, measured by evoked_response", "",
             f"Window: {WINDOW_MS[0]:g} to {WINDOW_MS[1]:g} ms after the stimulus; the first phase of the "
             "response, its amplitude from the baseline and its area. The peak to peak is from "
             f"{LARGEST_MS[0]:g} to {LARGEST_MS[1]:g} ms.", ""]
    for title, rows in results.items():
        lines += table(title, rows)
    (out / "report.md").write_text("\n".join(lines), encoding="utf-8")
    (out / "m_wave.json").write_text(json.dumps({k: {"rows": v, "summary": summary(v)} for k, v in results.items()},
                                                indent=1) + "\n", encoding="utf-8")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
