"""A later version of the profile on the twelve measures of the gate, which had been seen when it was made.

    python seen.py check   --profile ankle-5                                  are the scenarios valid? Nothing is simulated
    python seen.py plan    --profile ankle-5                                  what will run, and how long it takes
    python seen.py same    --first FOLDER --predictions FILE [--out FOLDER]   does the engine still give the runs of the gate?
    python seen.py run     --profile ankle-5 --tag TAG --out FOLDER           runs what is missing; it can be stopped and run again
    python seen.py write   --profile ankle-5 --tag TAG --out FOLDER           writes FOLDER/seen-ankle-5.json
    python seen.py compare --predictions FILE FOLDER/seen-ankle-5.json        beside version 3 and the model before the calibration

It is a comparison, and not a gate: it gives hits by the rule of section 42.3 and no verdict, and its files say so. The measures, the
tasks, the calculations and the rules are those of the gate, read from the same code. Only the profile is another. The command of
each level is found again from the torque alone, as in the gate.

The model before the calibration does not run again. Its values, and those of version 3, are the ones deposited before the comparison
of the gate, and ``same`` says whether the engine of today still gives them bit for bit.
"""

from __future__ import annotations

import argparse
import copy
import hashlib
import json
import os
import sys
import threading
import time
from contextlib import contextmanager
from dataclasses import asdict
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Callable, Iterator, Sequence

import numpy as np

sys.path[:0] = [str(Path(__file__).resolve().parent), str(Path(__file__).resolve().parents[1] / "src")]

import compare
import conditions as c
import experiment
import predict
from lab import Lab, NoValue, _write

#: The predictions of the gate, deposited before their comparison (doi:10.5281/zenodo.25788777, section 42.5).
DEPOSITED = "1800c182286d37a0e8a55614b4f2bfef7ad543c7b728b46800cb56cf73b629e0"
PURPOSE = ("comparison only: these twelve measures had been seen when this version of the profile was made, so this is not a gate, "
           "proves nothing about the model and does not count in the second gate")
#: What may differ between the tag whose model runs and the checkout: the programs of the gate, their tests and the notes.
NOT_THE_MODEL = ("python/gate/", "python/tests/", "docs/", "CHANGELOG.md", "MODEL-NOTES.md")
#: But the tasks of the measures, which are in the first of them, decide the results.
TASKS = "python/gate/tasks/"
#: How far the value of a measure, calculated again from the same run, may be from the deposited one: the regression of measure 1 has
#: an iterative solver, and its last digits depend on the library.
SAME_VALUE = 1e-6


# ---------------------------------------------------------------------------- what runs


def frozen(tag: str, root: Path = c.REPO) -> dict[str, str]:
    """The tag whose model runs, and the commit of these programs. It raises when the checkout has changes, or when something that
    decides a result is not as the tag has it."""
    changed = predict._git(root, "status", "--porcelain")
    if changed:
        raise predict.NotReady(f"the checkout has changes:\n{changed}")
    tagged = predict._git(root, "rev-parse", f"refs/tags/{tag}^{{commit}}")
    # without renames, a file that left its place is listed there too
    moved = [p for p in predict._git(root, "diff", "--name-only", "--no-renames", tagged, "HEAD").splitlines()
             if p.startswith(TASKS) or not p.startswith(NOT_THE_MODEL)]
    if moved:
        raise predict.NotReady(f"the model is not that of {tag}: {len(moved)} files differ, such as {moved[0]}")
    return {"tag": tag, "tag_commit": tagged, "commit": predict._git(root, "rev-parse", "HEAD"),
            "code_sha256": predict.code_sha256(root)}


def engine_of_tag(jar: Path, java: str, tag: str) -> str:
    """The version of the engine in the jar, which has to be the release of the tag."""
    engine = predict.engine_of(jar, java)
    if not engine.startswith(f"ReMoto {tag.removeprefix('v')} "):
        raise predict.NotReady(f"the jar is not that of {tag}: {engine}")
    return engine


def write(lab: Lab, version: dict[str, Any]) -> Path:
    """The file of the values. It raises while a run is missing."""
    missing = experiment.run(lab, c.MEASURES, (c.CALIBRATED,))
    if missing:
        raise predict.NotReady(f"{len(missing)} runs are missing, such as {missing[0]}: finish `seen.py run` first")
    values = [asdict(v) for v in experiment.predictions(lab, c.MEASURES, (c.CALIBRATED,))]
    data = {"format": predict.FORMAT, "purpose": PURPOSE, "protocol": "docs/model-notes/calibration-and-person.md, section 42",
            **version, "written": datetime.now(timezone.utc).isoformat(timespec="seconds"),
            "seeds": list(c.SEEDS), "step_factors": list(c.STEP_FACTORS),
            "values": sorted(values, key=lambda v: (v["measure"], -v["step_factor"], v["seed"]))}
    path = lab.out / f"seen-{c.PROFILE}.json"
    _write(path, lambda file: file.write(predict._json(data)))
    return path


def defects(data: dict[str, Any]) -> int:
    """How many values are missing by a defect of the analysis, which is no miss of the model. It says each one."""
    failed = [v for v in data["values"] if (v["why"] or "").startswith(experiment.DEFECT)]
    for v in failed:
        print(f"measure {v['measure']}, seed {v['seed']}, step x{v['step_factor']:g}: {v['why']}", file=sys.stderr)
    if failed:
        print(f"{len(failed)} values are missing by a defect of the analysis: mend it before comparing.", file=sys.stderr)
    return len(failed)


# ---------------------------------------------------------------------------- does the engine still give the runs of the gate?


class Reader(Lab):
    """The folder of the runs of the gate, only read. It remembers what each value asked for."""

    def __init__(self, folder: Path):
        super().__init__(folder, offline=True)
        self.asked: dict[str, tuple[str, tuple, dict]] = {}

    def run(self, scenario, label, **what):
        self.asked[label] = ("run", (copy.deepcopy(scenario), label), what)
        return super().run(scenario, label, **what)

    def sweep(self, scenario, label, *what):
        self.asked[label] = ("sweep", (copy.deepcopy(scenario), label, *what), {})
        return super().sweep(scenario, label, *what)


@contextmanager
def as_labelled(model: dict[str, Any]) -> Iterator[None]:
    """The calibrated scenarios with the label of the profile that the runs of a folder have. Its status was "under test" in the gate and
    is another after it. The engine does not read the label, but a run is found by the hash of all the scenario."""
    built, name = c.builder(), "model"
    before = built.model

    def then(profile: dict[str, Any]) -> dict[str, Any]:
        now = before(profile)
        if {**now, "status": None} != {**model, "status": None}:
            raise predict.NotReady(f"the folder has the runs of {model}, and {c.PROFILE} is {now}")
        return dict(model)

    setattr(built, name, then)
    c._with_profile.cache_clear()
    try:
        yield
    finally:
        setattr(built, name, before)
        c._with_profile.cache_clear()


def values_again(lab: Lab, deposited: dict[str, Any], measures: Sequence[int] = c.MEASURES) -> list[dict[str, Any]]:
    """The values of the gate calculated from its runs by the code of today, and how far each is from the deposited one."""
    given = {(v["model"], v["measure"], v["step_factor"], v["seed"]): v for v in deposited["values"]}
    found = []
    for value in experiment.predictions(lab, measures):
        key = (value.model, value.measure, value.step_factor, value.seed)
        then, now = given[key]["value"], value.value
        both = then is not None and now is not None
        found.append({"key": key, "deposited": then, "again": now, "equal": then == now,
                      "same": then == now or both and abs(now - then) <= SAME_VALUE * max(abs(then), 1e-3)})
    return found


def runs_again(reader: Reader, lab: Lab, say: Callable[[str], None] = print) -> list[dict[str, Any]]:
    """What the reader was asked for, run again in another folder, and whether it is the same bit for bit."""
    def result(where: Lab, kind: str, args: tuple, more: dict) -> Any:
        try:
            return getattr(where, kind)(*args, **more)
        except NoValue:
            return None

    def one(label: str) -> dict[str, Any]:
        kind, args, more = asked[label]
        then, now = (result(where, kind, args, more) for where in (reader, lab))
        if then is None or now is None or kind == "sweep":
            same = then == now
        else:
            same = set(then.arrays) == set(now.arrays) and all(
                then.arrays[k].dtype == now.arrays[k].dtype and np.array_equal(then.arrays[k], now.arrays[k]) for k in then.arrays)
        say(f"{label}: {'the same' if same else 'ANOTHER RESULT'}")
        return {"label": label, "kind": kind, "same": bool(same)}

    asked = dict(reader.asked)
    return experiment._together(one, list(asked))


# ---------------------------------------------------------------------------- the comparison

NOW, THEN, ORIGINAL = "this version", "version 3, at the gate", "before the calibration"


def compared(data: dict[str, Any], deposited: dict[str, Any]) -> dict[str, Any]:
    """The hits of this version by the rule of the gate, beside those of the two models of the gate. It has no verdict."""
    if data.get("purpose") != PURPOSE:
        raise ValueError("this is not a file of seen.py")
    now = compare.compare({"values": data["values"] + [v for v in deposited["values"] if v["model"] == c.COMPARATOR]})
    then = compare.compare(deposited)
    measures = []
    for a, b in zip(now["measures"], then["measures"]):
        measures.append({**{k: a[k] for k in ("measure", "group", "name", "unit", "people")},
                         NOW: a[c.CALIBRATED], THEN: b[c.CALIBRATED], ORIGINAL: b[c.COMPARATOR]})
    groups = {name: {"of": g["of"], NOW: g["hits"], THEN: then["groups"][name]["hits"], ORIGINAL: g["hits_of_the_comparator"]}
              for name, g in now["groups"].items()}
    return {"measures": measures, "groups": groups}


def text(found: dict[str, Any], head: dict[str, Any]) -> str:
    """The comparison as a page in Markdown."""
    def number(value: float | None) -> str:
        return "none" if value is None else f"{value:.3g}"

    models = (NOW, THEN, ORIGINAL)
    lines = [f"# The twelve measures of the gate with {head['profile']}, {head['tag']}", "",
             "**These measures had been seen when this version was made.** This is a comparison, and not a gate: it proves nothing about the "
             "model, gives no verdict and does not count in the second gate.", "",
             f"Engine: `{head['engine']}`. Programs: commit `{head['commit']}`. Seeds: {', '.join(map(str, head['seeds']))}. The values of "
             f"version 3 and of the model before the calibration are the deposited ones, SHA-256 `{DEPOSITED}`.", "",
             "The values are medians over the seeds, at the step of the scenario / at half of it. A hit is a median inside the quartiles of "
             "the people at both steps.", "",
             "| # | Measure | People | " + " | ".join(f"{name[0].upper()}{name[1:]} | Hit" for name in models) + " |",
             "|---|---|---|" + "---|---|" * len(models)]
    for r in found["measures"]:
        low, middle, high = r["people"]
        lines.append(f"| {r['measure']} | {r['name']} | {middle:g} ({low:g} to {high:g}) {r['unit']} | " + " | ".join(
            f"{number(r[x]['value'])} / {number(r[x]['value_at_half_step'])} | {'yes' if r[x]['hit'] else 'no'}" for x in models) + " |")
    lines += ["", "| Group | " + " | ".join(f"Hits, {name}" for name in models) + " |", "|---|" + "---|" * len(models)]
    lines += [f"| {name} | " + " | ".join(f"{g[x]} of {g['of']}" for x in models) + " |" for name, g in found["groups"].items()]
    lines.append("| all | " + " | ".join(f"{sum(g[x] for g in found['groups'].values())} of {len(found['measures'])}" for x in models) + " |")
    whys = [(r["measure"], why) for r in found["measures"] for why in r[NOW]["why"]]
    if whys:
        lines += ["", "Values that this version does not give:", ""]
        lines += [f"- measure {k}: {' '.join(why.split())[:400]}" for k, why in whys]
    return "\n".join(lines) + "\n"


# ---------------------------------------------------------------------------- the commands


def _deposited(path: Path) -> dict[str, Any]:
    raw = path.read_bytes()
    if hashlib.sha256(raw).hexdigest() != DEPOSITED:
        raise predict.NotReady(f"{path} is not the deposited file of the gate")
    return json.loads(raw)


def _same(args: argparse.Namespace, jar: Path, say: Callable[[str], None]) -> int:
    """Version 3 and the model before the calibration, by the code and the engine of today. The folder of the gate is only read."""
    deposited = _deposited(args.predictions)
    out = args.out and args.out.resolve()
    if out and out.is_relative_to(args.first.resolve()):
        raise predict.NotReady("--out has to be another folder: that of the gate is only read, and has the runs to compare with")
    with as_labelled(json.loads((args.first / "version.json").read_text(encoding="utf-8"))["model"]):
        values = values_again(Reader(args.first), deposited, args.measures)
        wrong = [v for v in values if not v["same"]]
        say(f"values from the runs of the gate: {len(values)}, {sum(v['equal'] for v in values)} equal, "
            f"{len(values) - len(wrong)} equal to one part in a million")
        for v in wrong:
            say(f"  {v}")
        if args.out is None:
            return 1 if wrong else 0
        reader = Reader(args.first)
        for model in c.MODELS:
            one = experiment.Experiment(reader, model)
            for measure in args.measures:
                one.value(measure, args.step_factor, args.seed)
        predict._same_folder(out, {"engine": predict.engine_of(jar, args.java), "jar_sha256": hashlib.sha256(jar.read_bytes()).hexdigest()})
        runs = runs_again(reader, Lab(out, jobs=args.jobs, jar=jar, java=args.java), say)
    other = [r["label"] for r in runs if not r["same"]]
    _write(out / "same.json", lambda file: file.write(predict._json({"values": values, "runs": runs})))
    say(f"runs made again: {len(runs)}, {len(runs) - len(other)} the same bit for bit")
    return 1 if wrong or other else 0


def main(argv: Sequence[str] | None = None) -> int:
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("what", choices=["check", "plan", "same", "run", "write", "compare"])
    parser.add_argument("file", type=Path, nargs="?", help="the file of `write`, to compare")
    parser.add_argument("--profile", choices=sorted(c.SEEN), help="the version of the profile")
    parser.add_argument("--tag", help="the release whose model runs")
    parser.add_argument("--out", type=Path, help="the folder of the runs")
    parser.add_argument("--first", type=Path, help="the folder of the runs of the gate, which is only read")
    parser.add_argument("--predictions", type=Path, help="the deposited predictions of the gate")
    parser.add_argument("--jobs", type=int, default=5, help="simulations at the same time (default: 5)")
    parser.add_argument("--jar", type=Path, help="remoto-cli.jar of the release (default: that of this checkout)")
    parser.add_argument("--java", default=os.environ.get("REMOTO_JAVA", "java"), help="java 25 or newer")
    parser.add_argument("--measures", type=int, nargs="+", choices=c.MEASURES, default=c.MEASURES, help="only these now (default: all)")
    parser.add_argument("--seed", type=int, choices=c.SEEDS, default=1, help="same: the seed of the runs made again (default: 1)")
    parser.add_argument("--step-factor", type=float, choices=c.STEP_FACTORS, default=1.0, help="same: and their step (default: 1)")
    args = parser.parse_args(argv)
    jar = args.jar or c.REPO / "remoto-cli" / "target" / "remoto-cli.jar"
    needs = {"check": ["profile"], "plan": ["profile"], "same": ["first", "predictions"], "run": ["profile", "tag", "out"],
             "write": ["profile", "tag", "out"], "compare": ["file", "predictions"]}[args.what]
    absent = [name for name in needs if getattr(args, name) is None]
    if absent:
        parser.error(f"{args.what} needs {', '.join(absent)}")
    start, lock = time.monotonic(), threading.Lock()

    def say(line: str) -> None:
        with lock:
            print(f"{(time.monotonic() - start) / 60:7.1f} min  {line}", flush=True)

    try:
        if args.what == "compare":
            data = json.loads(args.file.read_text(encoding="utf-8"))
            if data.get("code_sha256") != (now := predict.code_sha256()):
                raise predict.NotReady(f"the values came from another version of the analysis ({data.get('code_sha256')}), and this one is {now}")
            found = compared(data, _deposited(args.predictions))
            head = {"purpose": PURPOSE, "profile": data["profile"], **{k: data[k] for k in ("tag", "commit", "engine", "seeds")}}
            page, stem = text(found, head), args.file.with_suffix("")
            _write(Path(f"{stem}-compared.json"), lambda file: file.write(predict._json({**head, **found})))
            _write(Path(f"{stem}-compared.md"), lambda file: file.write(page.encode("utf-8")))
            print(page)
            return 0
        needs_jar = args.what in ("check", "run", "write") or args.what == "same" and args.out is not None
        if needs_jar and not jar.is_file():
            raise predict.NotReady(f"{jar} does not exist")
        if args.what == "same":
            return _same(args, jar, say)
        c.use(args.profile)
        if args.what == "plan":
            parts = predict.cost((c.CALIBRATED,))
            for name, seconds, pace in parts:
                print(f"{seconds:7.0f} s  {name}")
            print(f"{sum(s for _, s, _ in parts):7.0f} s  in all: up to some "
                  f"{sum(s * p for _, s, p in parts) / 3600 / args.jobs:.0f} h with {args.jobs} runs together\nmodel: {predict.one_model()}")
            return 0
        if args.what == "check":
            return 1 if predict.check(jar, args.java, (c.CALIBRATED,)) else 0
        version = {"profile": args.profile, **frozen(args.tag), "model": predict.one_model(),
                   "engine": engine_of_tag(jar, args.java, args.tag), "jar_sha256": hashlib.sha256(jar.read_bytes()).hexdigest()}
        out = args.out.resolve()
        if out.is_relative_to(c.REPO):
            raise predict.NotReady("the folder of the runs must be outside the checkout")
        predict._same_folder(out, version)
        if args.what == "write":
            path = write(Lab(out, offline=True), version)
            print(f"{path}\nSHA-256 {hashlib.sha256(path.read_bytes()).hexdigest()}\n{PURPOSE}")
            return 3 if defects(json.loads(path.read_text(encoding="utf-8"))) else 0
        experiment.run(Lab(out, jobs=args.jobs, jar=jar, java=args.java, say=say), args.measures, (c.CALIBRATED,))
        say("done: every run asked for is in the folder")
        return 0
    except predict.NotReady as why:
        print(why, file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
