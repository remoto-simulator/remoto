"""Command line: ``python -m pyremoto nwb <run> <file.nwb>``, ``info <run>``, ``maximal <scenario>`` and ``version``."""

from __future__ import annotations

import argparse
import subprocess
import sys

from . import __version__
from .execute import _find_jar, _find_java
from .output_names import KINDS
from .run import Run


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(prog="python -m pyremoto", description="ReMoto runs from Python.")
    sub = parser.add_subparsers(dest="command", required=True)
    info = sub.add_parser("info", help="what a run holds: provenance and outputs")
    info.add_argument("run", help="run folder (remoto run) or exported .zip")
    nwb = sub.add_parser("nwb", help="export a run to Neurodata Without Borders")
    nwb.add_argument("run", help="run folder (remoto run) or exported .zip")
    nwb.add_argument("out", help="the .nwb file to write")
    sub.add_parser("version", help="the versions of pyremoto and of the engine, and where the runner and Java are")
    maximal = sub.add_parser("maximal", help="the maximal contraction of the muscles of a scenario, and the levels "
                                             "in %% of it")
    maximal.add_argument("scenario", help="scenario file, or the id of a public scenario")
    maximal.add_argument("--muscle", action="append", required=True, help="a muscle of the contraction; repeat for more")
    maximal.add_argument("--tract", required=True, help="the descending tract that drives them, such as CM_ext or CM_flex")
    maximal.add_argument("--seeds", type=int, default=5, help="seeds 1 to this number (default: 5)")
    maximal.add_argument("--from-hz", type=float, default=100.0, help="the lowest rate of the grid (default: 100)")
    maximal.add_argument("--to-hz", type=float, default=1000.0, help="the highest rate of the grid (default: 1000)")
    maximal.add_argument("--parallel", type=int, default=1, help="simulations at the same time (default: 1)")
    maximal.add_argument("--torque", type=float, action="append", default=[],
                         help="a torque, N·m, to give in %% of the maximum; repeat for more")
    args = parser.parse_args(argv)

    if args.command == "maximal":
        return _maximal(args)

    if args.command == "version":
        return _version()
    with Run(args.run) as run:
        if args.command == "info":
            for key, value in run.provenance().items():
                print(f"{key}: {value}")
            for kind, _ in KINDS:
                # the English name, and that of the file when it is another
                names = [o.english_name + (f" ({o.name})" if o.name != o.english_name else "")
                         for o in run.outputs(kind)]
                print(f"{kind} ({len(names)}): {', '.join(names)}")
        else:
            from .nwb_export import write_nwb

            print(write_nwb(run, args.out))
    return 0


def _maximal(args: argparse.Namespace) -> int:
    from .maximal import Contraction, maximal_contraction

    if args.seeds < 1:
        print("--seeds must be 1 or more", file=sys.stderr)
        return 2

    def line(run: Contraction) -> None:
        units = "; ".join(f"{muscle} " + ", ".join(
            f"{kind} {active}/{total}" + (f" at {run.rates[muscle][kind]:.1f}/s" if active else "")
            for kind, (active, total) in types.items()) for muscle, types in run.active.items())
        print(f"  {run.rate_hz:g} spikes/s, seed {run.seed}: {run.torque:.2f} N·m; {units}", flush=True)

    found = maximal_contraction(args.scenario, args.muscle, tract=args.tract, seeds=range(1, args.seeds + 1),
                                from_hz=args.from_hz, to_hz=args.to_hz, parallel=args.parallel, progress=line)
    if found.command_hz is None:
        print(f"no rate up to {args.to_hz:g} spikes/s has every motoneuron active in most of the seeds", file=sys.stderr)
        return 1
    low, high = found.torque_range
    print(f"maximal contraction: {found.torque:.2f} N·m ({low:.2f} to {high:.2f}), {args.tract} at "
          f"{found.command_hz:g} spikes/s")
    for muscle, types in found.rates.items():
        print(f"  {muscle}: {found.forces[muscle]:.0f} N; median rate "
              + ", ".join(f"{kind} {rate:.1f}/s" for kind, rate in types.items()))
    for torque in args.torque:
        print(f"  {torque:g} N·m is {found.percent(torque):.1f}% of it")
    return 0


def _version() -> int:
    print(f"pyremoto {__version__}")
    try:
        jar, java = _find_jar(None), _find_java(None)
    except FileNotFoundError as missing:
        print(missing, file=sys.stderr)
        return 1
    said = subprocess.run([str(java), "-jar", str(jar), "--version"], capture_output=True, text=True,
                          encoding="utf-8", errors="replace")
    print(said.stdout.strip() or said.stderr.strip())
    print(f"runner: {jar}\nJava: {java}")
    return said.returncode


if __name__ == "__main__":
    sys.exit(main())
