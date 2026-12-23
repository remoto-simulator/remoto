"""Checks an installed pyremoto: with no Java of the machine and no copy of the repository, a short script runs a public
scenario and reads the spikes, and the results are those of the runner alone, bit for bit.

    python scripts/pyremoto-check.py --record hashes.json <folder of a run>   # the hash of each result of a run
    python scripts/pyremoto-check.py hashes.json                              # with the Python where the wheel is

The run recorded is `java -jar remoto-cli.jar run scenarios/legacy-soleus-contraction.json --duration-ms 500`.
.github/workflows/pyremoto.yml does both, the first on Linux and the second on Linux and Windows; macos.yml, on macOS.
"""
import gzip
import hashlib
import json
import os
import shutil
import sys
import tempfile
from pathlib import Path


def hashes(run):
    """The SHA-256 of each result of a run: of the text, because the bytes of a gzip file depend on who writes it."""
    found = {f.relative_to(run).as_posix(): hashlib.sha256(gzip.decompress(f.read_bytes())).hexdigest()
             for f in Path(run).rglob("*.csv.gz")}
    assert found, f"no result in {run}"
    return found


def check(recorded):
    # the machines of GitHub have a Java 25 of their own, which pyremoto would use: here there is none
    for name in ("JAVA_HOME", "REMOTO_JAVA", "REMOTO_JAR"):
        os.environ.pop(name, None)
    folders = os.environ["PATH"].split(os.pathsep)
    os.environ["PATH"] = os.pathsep.join(d for d in folders if d and not shutil.which("java", path=d))
    work = tempfile.mkdtemp(prefix="pyremoto-check-")
    os.chdir(work)

    import jdk4py
    import pyremoto
    from pyremoto.execute import _find_jar, _find_java, _java_version

    package = Path(pyremoto.__file__).parent
    assert "site-packages" in package.parts, f"pyremoto is not an installed one: {package}"
    assert _find_jar(None) == package / "bundle/remoto-cli.jar"
    assert _find_java(None) == Path(jdk4py.JAVA), f"Java is {_find_java(None)}, not the one of jdk4py"
    assert _java_version(str(_find_java(None))) == 25
    assert "legacy-soleus-contraction" in pyremoto.public_scenario_ids()

    run = pyremoto.run_local("legacy-soleus-contraction", Path(work) / "run", duration_ms=500)
    spikes = run["spikes-SOL"]
    assert spikes.count > 0
    got = hashes(run.path)
    assert got.keys() == recorded.keys(), sorted(got.keys() ^ recorded.keys())
    differ = [name for name in got if got[name] != recorded[name]]
    assert not differ, f"results that are not those of the runner alone: {differ}"
    print(f"pyremoto {pyremoto.__version__} on {sys.platform}: {spikes.count} spikes of the soleus, "
          f"{len(got)} results equal to those of the runner alone")


if __name__ == "__main__":
    if len(sys.argv) == 4 and sys.argv[1] == "--record":
        Path(sys.argv[2]).write_text(json.dumps(hashes(sys.argv[3]), indent=1), encoding="utf-8")
    elif len(sys.argv) == 2:
        check(json.loads(Path(sys.argv[1]).read_text(encoding="utf-8")))
    else:
        sys.exit(__doc__)
