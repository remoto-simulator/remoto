"""Builds the package of pyremoto for PyPI: the Python code, the runner, the public scenarios and the licences.

    ./mvnw -B -pl remoto-cli -am package -DskipTests
    python scripts/pyremoto-wheel.py -o dist

The runner is remoto-cli/target/remoto-cli.jar, or the one of --jar. What the package carries besides the code goes to
the folder pyremoto/bundle of a temporary copy (python/src/pyremoto/bundled.py reads it), so python/ stays as it is, and
an installation from the repository uses the runner built there. Needs pip, and the local Maven repository of the machine
that built the runner (scripts/third-party.py).
"""
import argparse
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--jar", default=REPO / "remoto-cli/target/remoto-cli.jar", type=Path)
    ap.add_argument("-o", "--output", default="dist", type=Path, help="folder of the wheel (default: dist)")
    o = ap.parse_args()
    if not o.jar.is_file():
        sys.exit(f"{o.jar} not found: build it with ./mvnw -B -pl remoto-cli -am package -DskipTests")
    with tempfile.TemporaryDirectory(prefix="pyremoto-") as tmp:
        copy = Path(tmp) / "python"
        shutil.copytree(REPO / "python/src", copy / "src",
                        ignore=shutil.ignore_patterns("__pycache__", "*.egg-info", "bundle"))
        for file in ("python/README.md", "python/pyproject.toml", "LICENSE"):
            shutil.copy(REPO / file, copy)
        # the libraries inside the runner are under the Apache licence
        project = copy / "pyproject.toml"
        text = project.read_text(encoding="utf-8")
        assert text.count('license = "MIT"\n') == 1
        project.write_text(text.replace('license = "MIT"\n', 'license = "MIT AND Apache-2.0"\n'), encoding="utf-8")

        bundle = copy / "src/pyremoto/bundle"
        (bundle / "scenarios").mkdir(parents=True)
        shutil.copy(o.jar, bundle / "remoto-cli.jar")
        for scenario in sorted((REPO / "scenarios").glob("*.json")):
            shutil.copy(scenario, bundle / "scenarios")
        subprocess.run([sys.executable, REPO / "scripts/third-party.py", "-o", bundle / "third-party",
                        bundle / "remoto-cli.jar"], check=True)
        subprocess.run([sys.executable, "-m", "pip", "wheel", "--quiet", "--no-deps", "-w", o.output, copy], check=True)
    for wheel in sorted(o.output.glob("pyremoto-*.whl")):
        print(f"{wheel} ({wheel.stat().st_size / 1e6:.1f} MB)")


if __name__ == "__main__":
    main()
