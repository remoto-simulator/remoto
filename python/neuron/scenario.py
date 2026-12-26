"""Writes the scenario that cells.json comes from: maximal-contraction-triceps with the current version of the
profile of the ankle (issue #202). The public scenario keeps version 1 of the profile.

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
    return calibrated.build_text({**diff, "profile": "ankle"}, ID)


if __name__ == "__main__":
    Path(sys.argv[1]).write_text(text(), encoding="utf-8", newline="\n")
