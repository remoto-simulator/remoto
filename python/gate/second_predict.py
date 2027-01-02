"""The predictions of ReMoto for the twelve measures of the second gate: the program that runs them and writes them down.

    python second_predict.py check                          are the scenarios of the measures valid? Nothing is simulated
    python second_predict.py plan                           what will run, and how long it takes
    python second_predict.py prove                          short runs outside the list, for two machines to compare
    python second_predict.py run   --out FOLDER [--jobs 5]  runs what is missing; it can be stopped and run again
    python second_predict.py write --out FOLDER             writes FOLDER/predictions.json, with its SHA-256
    python second_predict.py join PART PART --out FOLDER    writes it from the parts of several machines

It works as ``predict.py`` does, and has two rules more, of section 42.6 of ``docs/model-notes/calibration-and-person.md``: the
runner is the one of release 4.15.0 (``--jar remoto-cli-4.15.0.jar``), and the scenarios and the profile have the values that
they have in that release, whose tag the clone needs. ``run``, ``write`` and ``join`` need the tag of the second gate. The one
program that has the values of people is ``second_compare.py``.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import subprocess
import sys
import tempfile
import threading
import time
from dataclasses import asdict
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Sequence

sys.path[:0] = [str(Path(__file__).resolve().parent), str(Path(__file__).resolve().parents[1] / "src")]

import numpy as np

import conditions as c
import experiment
import second_conditions as s
import second_experiment as e
from lab import Lab, _write
from predict import FORMAT, PACE, NotReady, _git, _json, _same_folder, code_sha256, engine_of, frozen
from pyremoto import Scenario

MODELS = tuple(s.ASKED)
PROTOCOL = "docs/model-notes/calibration-and-person.md, section 42.6"
#: How long a simulated second takes, over that of ``PACE``, which is of the calibrated triceps: of the triceps and of the
#: tibialis anterior. Timed on 2027-01-02 in scenarios that are not of the list.
OF_THE_PACE = {s.CALIBRATED: (1.0, 0.2), s.COMPARATOR: (0.45, 0.05), s.FIBRES_ON: (1.4, 0.4)}


# ---------------------------------------------------------------------------- what is tested


def _values(data: dict[str, Any]) -> dict[str, Any]:
    """What a run takes from the file of a scenario or of a profile: not its texts."""
    if "legacy" in data:
        return {"version": (data.get("origin", {}).get("model") or {}).get("version"),
                **{k: v for k, v in data.items() if k not in ("name", "description", "origin")}}
    return {"version": data["version"], "settings": data.get("settings", {}),
            "tables": [{k: change[k] for k in ("table", "where", "set")} for change in data.get("tables", [])]}


def as_released(root: Path = c.REPO) -> None:
    """The scenarios and the profile have the values of the release that is tested. It raises with the names of those that do
    not."""
    paths = sorted({f"scenarios/{name}.json" for pair in s.SCENARIOS.values() for name in pair})
    paths.append(f"scenarios/calibrated/profiles/{s.PROFILE}.profile.json")
    other = [path for path in paths
             if _values(json.loads(_git(root, "show", f"{s.RELEASE}:{path}"))) != _values(json.loads((root / path).read_text(encoding="utf-8")))]
    if other:
        raise NotReady(f"the second gate tests {s.RELEASE}, and these have other values than there: {', '.join(other)}")


def one_model() -> dict[str, Any]:
    """The profile that every scenario of the calibrated model names: one, and of the version that is tested."""
    said = {(model, k): c.model_of(s.base(model, k)) for model in (s.CALIBRATED, s.FIBRES_ON) for k in s.ASKED[model]}
    if len({json.dumps(v, sort_keys=True) for v in said.values()}) != 1 or (found := next(iter(said.values()))) is None \
            or found["version"] != s.PROFILE_VERSION:
        raise NotReady(f"the second gate tests version {s.PROFILE_VERSION} of the profile, and the scenarios name "
                       + ", ".join(sorted({json.dumps(v, sort_keys=True) for v in said.values()})))
    return found


def runner_of_the_release(jar: Path) -> str:
    """The SHA-256 of the runner. It raises when it is not that of the release."""
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    if digest != s.JAR_SHA256:
        raise NotReady(f"{jar} is not the runner of {s.RELEASE}: its SHA-256 is {digest}, and that of the release {s.JAR_SHA256}")
    return digest


def version_of(jar: Path, java: str) -> dict[str, Any]:
    """Everything that decides the values. It raises when one part is not that of the protocol."""
    digest = runner_of_the_release(jar)
    version = {**frozen(), "model": one_model(), "release": s.RELEASE, "engine": engine_of(jar, java), "jar_sha256": digest}
    as_released()
    return version


# ---------------------------------------------------------------------------- the commands


def check(jar: Path, java: str) -> int:
    """Every scenario of the measures through ``remoto validate``. It gives how many groups of them have one that is not valid."""
    with tempfile.TemporaryDirectory() as folder:
        paths = [str(scenario.save(Path(folder) / f"{name}.json")) for name, scenario in e.every_condition()]
        wrong = 0
        for first in range(0, len(paths), 40):
            done = subprocess.run([java, "-jar", str(jar), "validate", *paths[first:first + 40]], capture_output=True, text=True,
                                  encoding="utf-8", errors="replace")
            if done.returncode != 0:
                wrong += 1
                print((done.stdout + done.stderr).strip())
    print(f"{len(paths)} scenarios, " + ("all valid" if not wrong else "some not valid"))
    return wrong


#: The scenarios of ``prove``, which no measure uses.
PROVED = ("legacy-trapezoid-ta", "h-reflex-depression")


def _digest(values: Any) -> str:
    """The SHA-256 of some numbers, to nine digits: the last ones of a calculation may depend on the processor."""
    text = " ".join(f"{float(x):.9g}" for x in np.ravel(np.asarray(values, dtype=float)))
    return hashlib.sha256(text.encode("ascii")).hexdigest()


def prove(jar: Path, java: str) -> list[tuple[str, str]]:
    """What two machines must give alike before they share the work: a contraction of 1.6 s, with the potentials on the skin
    and the decomposition, and three currents of a curve. No measure reads these scenarios."""
    hold, rest = (Scenario.load(c.REPO / "scenarios" / f"{name}.json") for name in PROVED)
    c.constant(hold, s.TIBIALIS, 150.0, 1600.0)
    s.pulses(rest, s.TIBIAL, 0.0, end_ms=c.PULSE_END)
    asked = {"M": "p2p(emg-raw-SOL,7,25)", "H": "p2p(emg-raw-SOL,30,60)", "units": "units(spikes-SOL,5,60)"}
    with tempfile.TemporaryDirectory() as folder:
        lab = e.GridLab(Path(folder), jar=jar, java=java)
        record, rows = experiment._together(lambda make: make(), [
            lambda: lab.run(hold, "hold", series=["torque", "emg-raw-TA", f"{e.DECOMPOSED}TA:100:1600"], muscles=["TA"]),
            lambda: lab.sweep(rest, "curve", s.current_of(s.TIBIAL), [6.0, 12.0, 24.0], asked)])
    found = [(name, _digest(record.arrays[name])) for name in sorted(record.arrays)]
    return [*found, ("curve", _digest([[row[name] for name in ("value", *asked)] for row in rows]))]


def _anterior(measure: int) -> bool:
    """Whether the tibialis anterior does the work in a measure, and not the triceps."""
    return "TA" in e.UNITS.get(measure, {}) or s.NERVES.get(measure, ("",))[0] == s.FIBULAR


def _currents(model: str, measure: int) -> float:
    """About how many currents a curve has: up to the highest threshold of a motor axon, 3 SD above the mean of the last one."""
    top = 18.0 * (1 + 3 * (0.05 if model == s.COMPARATOR else 0.15))
    if s.NERVES[measure][1] < 1 and model != s.COMPARATOR:
        top *= 2.5                                      # a pulse of 0.2 ms, by the charge of the motor axons
    return top / experiment.CURRENT_STEP


def cost() -> list[tuple[int, str, float, float]]:
    """Of each measure and model, the simulated seconds, with half a step counted twice, and the hours of one run at a time.
    Measures that read the same runs are together in the first of them."""
    each = len(s.SEEDS) * sum(1.0 / f for f in c.STEP_FACTORS)
    found = []
    for model, measures in s.ASKED.items():
        for k in measures:
            if k in s.CONTRACTIONS and experiment._shared(k) != k:
                continue
            seconds, one = 0.0, s.CONTRACTIONS.get(k)
            if one is not None:
                # the maximal contraction: about 30 runs, and one for each seed of the comparator
                seconds += 2.5 * (len(s.SEEDS) if model == s.COMPARATOR else 30)
                if one.kind != "maximal":
                    # the map, 2 trials in the first seed, and the runs measured, of which the last trial in every seed is one part
                    runs = 2 + (len(s.SEEDS) if one.kind == "background" else each)
                    seconds += (8 * (experiment.MAP_END + s.later_ms(model)) + runs * s.of(model, k).end_ms) / 1000.0
            if k in s.NERVES:
                seconds += each * _currents(model, k) * c.PULSE_END / 1000.0
            if k in (19, 20):
                seconds += each * c.TWITCH_END / 1000.0
            elif k == 21:
                seconds += each * s.V_END / 1000.0
            elif k == 22:
                seconds += each * _currents(model, k) * (s.CONTRACTION_PULSE + c.PULSE_END - c.PULSE_START) / 1000.0
            elif k == 24:
                seconds += ((8 + 2 + each) * s.BACKGROUND_END + each * s.TURNS_END) / 1000.0
            found.append((k, model, seconds, seconds * PACE * OF_THE_PACE[model][_anterior(k)] / 3600))
    return found


def plan(jobs: int) -> None:
    for measure in s.MEASURES:
        if measure in s.CONTRACTIONS:
            one = s.CONTRACTIONS[measure]
            said = f", {one.kind} at {100 * one.level:g}% with the ankle at {one.angle_deg:g}°"
        else:
            said = f", with the ankle at {s.ANGLES[measure]:g}°"
        print(f"{measure}  {s.scenario_name(s.CALIBRATED, measure)}, against {s.scenario_name(s.COMPARATOR, measure)}{said}")
    print(f"\n{s.POOL[0]} to {s.POOL[-1]} run with the sensory fibres on too, which does not count.\n")
    parts = cost()
    print(f"Hours with {jobs} runs together, of each measure and model:\n")
    for k in dict.fromkeys(k for k, *_ in parts):
        name = " and ".join(str(x) for x in s.MEASURES if x == k or x in s.CONTRACTIONS and experiment._shared(x) == k)
        print(f"{name:10s}" + ", ".join(f"{model} {hours / jobs:.1f}" for x, model, _, hours in parts if x == k))
    print("\n" + ", ".join(f"{model} {sum(h for _, x, _, h in parts if x == model) / jobs:.1f}" for model in s.ASKED)
          + f": in all, some {sum(h for *_, h in parts) / jobs:.0f} h, {sum(x for _, _, x, _ in parts):.0f} simulated seconds")
    for ready in (one_model, as_released):
        try:
            found = ready()
            print(f"\nmodel: {found}" if found else f"the scenarios and the profile have the values of {s.RELEASE}")
        except NotReady as why:
            print(f"\nNot ready: {why}")


def write(lab: Lab, version: dict[str, Any], measures: Sequence[int] = s.MEASURES, models: Sequence[str] = MODELS) -> Path:
    """The file of the predictions, or a part of it. It raises while a run is missing."""
    missing = e.run(lab, measures, models)
    if missing:
        raise NotReady(f"{len(missing)} runs are missing, such as {missing[0]}: finish `second_predict.py run` first")
    values = [asdict(v) for v in e.predictions(lab, measures, models)]
    whole = set(measures) == set(s.MEASURES) and set(models) == set(MODELS)
    part = "" if whole else "-part-" + "-".join([*(m for m in MODELS if m in models and set(models) != set(MODELS)),
                                                 *(str(k) for k in sorted(measures))])
    return _predictions(lab.out / f"predictions{part}.json", version, values)


def _predictions(path: Path, version: dict[str, Any], values: list[dict[str, Any]], **more: Any) -> Path:
    data = {"format": FORMAT, "protocol": PROTOCOL, **version, "written": datetime.now(timezone.utc).isoformat(timespec="seconds"),
            **more, "seeds": list(s.SEEDS), "step_factors": list(c.STEP_FACTORS),
            "values": sorted(values, key=lambda v: (v["measure"], v["model"], -v["step_factor"], v["seed"]))}
    _write(path, lambda file: file.write(_json(data)))
    return path


def join(parts: Sequence[Path], version: dict[str, Any], out: Path) -> Path:
    """The file of the predictions from its parts. It raises unless they are all of this version, with every value once."""
    values, said = [], []
    for path in parts:
        raw = path.read_bytes()
        data = json.loads(raw)
        changed = [k for k in version if data.get(k) != version[k]]
        if changed:
            raise NotReady(f"{path} is of another version ({', '.join(changed)})")
        values += data["values"]
        said.append({"measures": sorted({v["measure"] for v in data["values"]}), "models": sorted({v["model"] for v in data["values"]}),
                     "written": data["written"], "sha256": hashlib.sha256(raw).hexdigest()})
    found = [(v["model"], v["measure"], v["step_factor"], v["seed"]) for v in values]
    asked = e.asked()
    if sorted(found) != sorted(asked):
        raise NotReady(f"the parts do not make the whole: {len(set(asked) - set(found))} values are missing and "
                       f"{len(found) - len(set(found))} are there twice")
    return _predictions(out / "predictions.json", version, values, parts=said)


def main(argv: Sequence[str] | None = None) -> int:
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("what", choices=["check", "plan", "prove", "run", "write", "join"])
    parser.add_argument("parts", type=Path, nargs="*", help="the files to join")
    parser.add_argument("--out", type=Path, help="the folder of the runs")
    parser.add_argument("--jobs", type=int, default=5, help="simulations at the same time (default: 5)")
    parser.add_argument("--jar", type=Path, help="remoto-cli-4.15.0.jar, of the release that is tested")
    parser.add_argument("--java", default=os.environ.get("REMOTO_JAVA", "java"), help="java 25 or newer")
    parser.add_argument("--measures", type=int, nargs="+", choices=s.MEASURES, default=s.MEASURES, help="only these now (default: all)")
    parser.add_argument("--models", nargs="+", choices=MODELS, default=MODELS, help="only these now (default: all)")
    args = parser.parse_args(argv)
    try:
        if args.what == "plan":
            plan(args.jobs)
            return 0
        if args.jar is None or not args.jar.is_file():
            raise NotReady(f"--jar is the runner of {s.RELEASE}, remoto-cli-{s.RELEASE[1:]}.jar, of its page on GitHub")
        if args.what == "check":
            return 1 if check(args.jar, args.java) else 0
        if args.what == "prove":
            # it needs no tag: the two machines can compare the code by its SHA-256
            runner_of_the_release(args.jar)
            found = prove(args.jar, args.java)
            print("\n".join(f"{digest[:16]}  {name}" for name, digest in found))
            print(f"\ncode {code_sha256()}\nproof {hashlib.sha256(_json(found)).hexdigest()}")
            return 0
        if args.out is None:
            parser.error("--out is the folder of the runs")
        version = version_of(args.jar, args.java)
        out = args.out.resolve()
        if out.is_relative_to(c.REPO):
            raise NotReady("the folder of the runs must be outside the checkout, which has to stay as the tag has it")
        if args.what == "join":
            return _said(join(args.parts, version, out))
        _same_folder(out, version)
        if args.what == "write":
            return _said(write(e.GridLab(out, offline=True), version, args.measures, args.models))
        start, lock = time.monotonic(), threading.Lock()

        def say(text: str) -> None:
            with lock:
                print(f"{(time.monotonic() - start) / 60:7.1f} min  {text}", flush=True)

        e.run(e.GridLab(out, jobs=args.jobs, jar=args.jar, java=args.java, say=say), args.measures, args.models)
        say("done: every run asked for is in the folder")
        return 0
    except NotReady as why:
        print(why, file=sys.stderr)
        return 2


def _said(path: Path) -> int:
    """What is said of a file that was written: its SHA-256, and the values that are missing by a defect of the analysis."""
    failed = [v for v in json.loads(path.read_text(encoding="utf-8"))["values"] if (v["why"] or "").startswith(experiment.DEFECT)]
    for v in failed:
        print(f"measure {v['measure']}, {v['model']}, seed {v['seed']}, step x{v['step_factor']:g}: {v['why']}", file=sys.stderr)
    print(f"{path}\nSHA-256 {hashlib.sha256(path.read_bytes()).hexdigest()}\n")
    if failed:
        print(f"{len(failed)} values are missing by a defect of the analysis: read them before depositing the file.")
        return 3
    print("Deposit this file before running second_compare.py." if path.name == "predictions.json" else
          "This is a part: join it with the others.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
