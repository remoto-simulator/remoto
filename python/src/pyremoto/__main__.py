"""Command line: ``python -m pyremoto nwb <run> <file.nwb>``, ``info <run>`` and ``version``."""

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
    args = parser.parse_args(argv)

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
