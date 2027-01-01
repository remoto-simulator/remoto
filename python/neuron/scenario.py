"""Writes the scenario that cells.json comes from: maximal-contraction-triceps with version 2 of the
profile of the ankle (issue #202). The public scenario is on version 5 (issue #194), whose slow
potassium channel closes at other rates in the S and FR units, so these cells are not its cells.

    python scenario.py FILE.json
"""

import importlib.util
import json
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
ID = "maximal-contraction-triceps"


def text() -> str:
    script = REPO / "scripts" / "calibrated-scenarios.py"
    spec = importlib.util.spec_from_file_location("calibrated_scenarios", script)
    calibrated = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(calibrated)
    diff = json.loads((calibrated.DIFFS / f"{ID}{calibrated.SUFFIX}").read_text(encoding="utf-8"))
    return calibrated.build_text({**diff, "profile": "ankle-2"}, ID)


if __name__ == "__main__":
    Path(sys.argv[1]).write_text(text(), encoding="utf-8", newline="\n")
