"""The predictions of ReMoto for the twelve measures of the gate: the program that runs them and writes them down.

    python predict.py check                          are the scenarios of the measures valid? Nothing is simulated
    python predict.py plan                           what will run, and how long it takes
    python predict.py run   --out FOLDER [--jobs 5]  runs what is missing; it can be stopped and run again
    python predict.py write --out FOLDER             writes FOLDER/predictions.json, with its SHA-256
    python predict.py join PART PART --out FOLDER    writes it from the parts of two machines

On two machines, each does ``run`` and ``write`` with its own ``--measures``, which leaves a part, and with the same jar.
``run``, ``write`` and ``join`` need the tag of the gate: a checkout at a tag, with no change in it, and the jar built from it.
Neither this program nor what it imports has a value of people. The one that compares is ``compare.py``, which is
run after the file is deposited (section 42.5 of ``docs/model-notes/calibration-and-person.md``).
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

import conditions as c
import experiment
from lab import Lab, _write

FORMAT = 1
#: What the analysis is made of, for its SHA-256: this folder, pyremoto and the script that applies the profile.
CODE = ("python/gate/*.py", "python/src/pyremoto/**/*.py", "scripts/calibrated-scenarios.py")
#: The seconds of clock of one simulated second at a step of 0.05 ms, with five runs together on a desktop
#: processor of 2024.
PACE = 30.0
#: The same in the search of the maximum of the comparator, where the tract goes up to 2000 spikes/s.
SEARCH_PACE = {"triceps surae": 160.0, "tibialis anterior": 40.0}


class NotReady(RuntimeError):
    """The checkout is not the frozen version of the gate."""


# ---------------------------------------------------------------------------- what is frozen


def code_sha256(root: Path = c.REPO) -> str:
    """The SHA-256 of the code of the analysis: of the path and the text of each file, in the order of the paths, with
    the line ends of Linux, so that a checkout on Windows gives the same."""
    total = hashlib.sha256()
    for path in sorted({p for pattern in CODE for p in root.glob(pattern)}, key=lambda p: p.relative_to(root).as_posix()):
        total.update(path.relative_to(root).as_posix().encode("utf-8") + b"\0")
        total.update(path.read_bytes().replace(b"\r\n", b"\n") + b"\0")
    return total.hexdigest()


def _git(root: Path, *args: str) -> str:
    done = subprocess.run(["git", "-C", str(root), *args], capture_output=True, text=True, encoding="utf-8")
    if done.returncode != 0:
        raise NotReady(f"git {' '.join(args)}: {done.stderr.strip()}")
    return done.stdout.strip()


def frozen(root: Path = c.REPO) -> dict[str, str]:
    """The tag and the commit of the checkout. It raises when there is no tag, or something changed after it."""
    changed = _git(root, "status", "--porcelain")
    if changed:
        raise NotReady(f"the checkout has changes, and the gate runs the tag as it is:\n{changed}")
    tags = _git(root, "tag", "--points-at", "HEAD").split()
    if len(tags) != 1:
        raise NotReady(f"the gate runs a commit with one tag; this one has {len(tags)}: {tags}")
    return {"tag": tags[0], "commit": _git(root, "rev-parse", "HEAD"), "code_sha256": code_sha256(root)}


def one_model() -> dict[str, Any]:
    """The profile that every calibrated scenario of the list was built with: one, and of the version that is tested."""
    said = {c.scenario_name(c.CALIBRATED, m): c.model_of(c.base(c.CALIBRATED, m)) for m in c.MEASURES}
    if None in said.values() or len({json.dumps(v, sort_keys=True) for v in said.values()}) != 1:
        lines = "\n".join(f"  {name}: {model or 'names no profile'}" for name, model in sorted(said.items()))
        raise NotReady("the gate tests one frozen model, and the calibrated scenarios are not all built with one "
                       f"version of the profile:\n{lines}")
    model = next(iter(said.values()))
    if model["version"] != c.PROFILE_VERSION:
        raise NotReady(f"the gate tests version {c.PROFILE_VERSION} of the profile, and {c.PROFILE} is version "
                       f"{model['version']}")
    return model


def engine_of(jar: Path, java: str) -> str:
    """The version of the engine in the jar, as the runner says it."""
    done = subprocess.run([java, "-jar", str(jar), "--version"], capture_output=True, text=True, encoding="utf-8",
                          errors="replace")
    if done.returncode != 0:
        raise NotReady(f"{jar} does not run: {(done.stderr or done.stdout).strip()}")
    return " ".join(done.stdout.split())


def _same_folder(out: Path, now: dict[str, Any]) -> None:
    """The runs of a folder come from one version of everything."""
    path = out / "version.json"
    if path.exists():
        before = json.loads(path.read_text(encoding="utf-8"))
        changed = [k for k in now if before.get(k) != now[k]]
        if changed:
            raise NotReady(f"{out} has runs of another version ({', '.join(changed)}): use another folder")
        return
    _write(path, lambda file: file.write(_json(now)))


def _json(data: Any) -> bytes:
    return (json.dumps(data, indent=1, ensure_ascii=False) + "\n").encode("utf-8")


# ---------------------------------------------------------------------------- the commands


def check(jar: Path, java: str) -> int:
    """Every scenario of the measures through ``remoto validate``. It gives the number of scenarios that are not valid."""
    with tempfile.TemporaryDirectory() as folder:
        names = {}
        for name, scenario in experiment.every_condition():
            names[str(scenario.save(Path(folder) / f"{name}.json"))] = name
        wrong = 0
        paths = list(names)
        for first in range(0, len(paths), 40):
            done = subprocess.run([java, "-jar", str(jar), "validate", *paths[first:first + 40]], capture_output=True,
                                  text=True, encoding="utf-8", errors="replace")
            if done.returncode != 0:
                wrong += 1
                print((done.stdout + done.stderr).strip())
    print(f"{len(paths)} scenarios, " + ("all valid" if not wrong else "some not valid"))
    return wrong


def cost() -> list[tuple[str, float, float]]:
    """The simulated seconds of each part, for the two models, in steps of 0.05 ms, where half a step counts twice, and
    the seconds of clock of each."""
    each = len(c.MODELS) * len(c.SEEDS) * sum(1.0 / f for f in c.STEP_FACTORS)
    full = {k: v for k, v in c.CONTRACTIONS.items() if k != 5}
    search = sum(v.end_ms for v in full.values()) / 1000.0
    curves = experiment.CURRENT_BLOCK * 3 * c.PULSE_END / 1000.0
    pair = c.pairs(c.base(c.CALIBRATED, 10), 1.0).duration_ms / 1000.0
    of = {"triceps surae": c.TRICEPS, "tibialis anterior": c.TIBIALIS}
    return [("maximal contractions of the calibrated model, about 30 runs each", len(full) * 30 * 2.5, PACE),
            *((f"maximal contractions of the comparator, {name}, up to 150 runs each",
               sum(v.muscles == of[name] for v in full.values()) * 150 * 2.5, pace) for name, pace in SEARCH_PACE.items()),
            ("commands: constant ones, and about 2 trials in seed 1 and 1 more in five",
             len(c.MODELS) * (len(full) * 8 * 2.5 + search * (2 + 5)), PACE),
            ("contractions measured", each * search - len(c.MODELS) * search * len(c.SEEDS), PACE),
            ("currents, about 120 for each curve", each * 3 * curves, PACE),
            ("twitches", each * c.TWITCH_END / 1000.0, PACE),
            ("pairs of reflexes", each * pair, PACE),
            ("stretches", each * c.STRETCH_END / 1000.0, PACE)]


def plan(jobs: int) -> None:
    for measure in c.MEASURES:
        contraction = c.CONTRACTIONS.get(measure)
        said = f", {contraction.kind} at {100 * contraction.level:g}% with the ankle at {contraction.angle_deg:g}°" if contraction else ""
        print(f"{measure:2}  {c.scenario_name(c.CALIBRATED, measure)}, against {c.scenario_name(c.COMPARATOR, measure)}{said}")
    parts = cost()
    print()
    for name, seconds, pace in parts:
        print(f"{seconds:7.0f} s  {name}: {seconds * pace / 3600 / jobs:.1f} h")
    total, clock = sum(s for _, s, _ in parts), sum(s * pace for _, s, pace in parts)
    print(f"{total:7.0f} s  in all: up to some {clock / 3600 / jobs:.0f} h with {jobs} runs together")
    try:
        print(f"\nmodel: {one_model()}")
    except NotReady as why:
        print(f"\nNot ready: {why}")


def write(lab: Lab, version: dict[str, Any], measures: Sequence[int] = c.MEASURES) -> Path:
    """The file of the predictions, or a part of it when not every measure is asked for. It raises while a run is missing."""
    missing = experiment.run(lab, measures)
    if missing:
        raise NotReady(f"{len(missing)} runs are missing, such as {missing[0]}: finish `predict.py run` first")
    values = [asdict(v) for v in experiment.predictions(lab, measures)]
    part = "" if set(measures) == set(c.MEASURES) else "-part-" + "-".join(str(k) for k in sorted(measures))
    return _predictions(lab.out / f"predictions{part}.json", version, values)


def _predictions(path: Path, version: dict[str, Any], values: list[dict[str, Any]], **more: Any) -> Path:
    data = {"format": FORMAT, "protocol": "docs/model-notes/calibration-and-person.md, section 42", **version,
            "written": datetime.now(timezone.utc).isoformat(timespec="seconds"), **more,
            "seeds": list(c.SEEDS), "step_factors": list(c.STEP_FACTORS),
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
        said.append({"measures": sorted({v["measure"] for v in data["values"]}), "written": data["written"],
                     "sha256": hashlib.sha256(raw).hexdigest()})
    found = sorted((v["model"], v["measure"], v["step_factor"], v["seed"]) for v in values)
    asked = sorted(experiment._asked(c.MEASURES, c.MODELS))
    if found != asked:
        raise NotReady(f"the parts do not make the whole: {len(set(asked) - set(found))} values are missing and "
                       f"{len(found) - len(set(found))} are there twice")
    return _predictions(out / "predictions.json", version, values, parts=said)


def main(argv: Sequence[str] | None = None) -> int:
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("what", choices=["check", "plan", "run", "write", "join"])
    parser.add_argument("parts", type=Path, nargs="*", help="the files to join")
    parser.add_argument("--out", type=Path, help="the folder of the runs")
    parser.add_argument("--jobs", type=int, default=5, help="simulations at the same time (default: 5)")
    parser.add_argument("--jar", type=Path, help="remoto-cli.jar built from the tag (default: that of this checkout)")
    parser.add_argument("--java", default=os.environ.get("REMOTO_JAVA", "java"), help="java 25 or newer")
    parser.add_argument("--measures", type=int, nargs="+", choices=c.MEASURES, default=c.MEASURES,
                        help="run or write only these now (default: all)")
    args = parser.parse_args(argv)
    jar = args.jar or c.REPO / "remoto-cli" / "target" / "remoto-cli.jar"
    try:
        if args.what == "plan":
            plan(args.jobs)
            return 0
        if not jar.is_file():
            raise NotReady(f"{jar} does not exist: build it with ./mvnw -pl remoto-cli -am package -DskipTests")
        if args.what == "check":
            return 1 if check(jar, args.java) else 0
        if args.out is None:
            parser.error("--out is the folder of the runs")
        version = {**frozen(), "model": one_model(), "engine": engine_of(jar, args.java),
                   "jar_sha256": hashlib.sha256(jar.read_bytes()).hexdigest()}
        out = args.out.resolve()
        if out.is_relative_to(c.REPO):
            raise NotReady("the folder of the runs must be outside the checkout, which has to stay as the tag has it")
        if args.what != "join":
            _same_folder(out, version)
        if args.what in ("write", "join"):
            path = join(args.parts, version, out) if args.what == "join" else write(Lab(out, offline=True), version, args.measures)
            failed = [v for v in json.loads(path.read_text(encoding="utf-8"))["values"]
                      if (v["why"] or "").startswith(experiment.DEFECT)]
            for v in failed:
                print(f"measure {v['measure']}, {v['model']}, seed {v['seed']}, step x{v['step_factor']:g}: {v['why']}",
                      file=sys.stderr)
            print(f"{path}\nSHA-256 {hashlib.sha256(path.read_bytes()).hexdigest()}\n")
            if failed:
                print(f"{len(failed)} values are missing by a defect of the analysis: read them before depositing the file.")
                return 3
            print("Deposit this file before running compare.py." if path.name == "predictions.json" else
                  "This is a part: join it with the others.")
            return 0
        start, lock = time.monotonic(), threading.Lock()

        def say(text: str) -> None:
            with lock:
                print(f"{(time.monotonic() - start) / 60:7.1f} min  {text}", flush=True)

        experiment.run(Lab(out, jobs=args.jobs, jar=jar, java=args.java, say=say), args.measures)
        say("done: every run asked for is in the folder")
        return 0
    except NotReady as why:
        print(why, file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
