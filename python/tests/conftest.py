"""A small run written in the exact layout of ``remoto run``, so that the tests need no engine.

It has what the reader has to tell apart: motoneurons of three types (one of them silent), afferents
at two points, a descending tract, the excitatory noise of the Renshaw cells of both sides (two
groups that share their names in the summary), a force, an EMG, the stored signals of a neuron and
the summary and parameter tables.
"""

from __future__ import annotations

import csv
import gzip
import io
import json
import zipfile
from pathlib import Path

import pytest

STEP = 0.05
DURATION = 10.0
N_STEPS = int(DURATION / STEP) + 1

CATALOG = [
    ["forca-SOL", "serie", "biomecanico", "musculo", "SOL", "", "muscleForce", "", "N", "Muscle force", ""],
    ["emg-SOL", "serie", "biomecanico", "emg", "SOL", "", "EMG", "filtrado", "mV", "EMG (noise, 50-1000 Hz)", ""],
    ["musculo-comprimento-normalizado-SOL", "serie", "biomecanico", "musculo", "SOL", "", "muscleLengthNorm",
     "", "normalizado", "Muscle normalized length", ""],
    ["trato-isi-medio-CM_ext", "serie", "neural", "tratos", "DT", "CM_ext", "meanISI", "", "ms",
     "CM_ext ISI mean value", ""],
    ["disparos-SOL", "disparos", "neural", "motoneuronios", "SOL", "", "spikeTimes", "terminal", "",
     "MNs at terminal", ""],
    ["disparos-soma-SOL", "disparos", "neural", "motoneuronios", "SOL", "", "spikeTimes", "soma", "",
     "MNs at soma", ""],
    ["disparos-SOL-Ia", "disparos", "neural", "aferentes", "SOL", "Ia", "spikeTimes", "terminal", "",
     "Ia afferents at terminal", ""],
    ["disparos-DT-CM_ext", "disparos", "neural", "tratos", "DT", "CM_ext", "spikeTimes", "terminal", "",
     "CM_ext axons", ""],
    ["disparos-DT-excitatory_RC", "disparos", "neural", "tratos", "DT", "excitatory_RC", "spikeTimes",
     "terminal", "", "excitatory_RC axons", ""],
    ["sinais-SOL-S-1", "tabela", "neural", "motoneuronios", "SOL", "S", "signals", "", "",
     "Stored signals of MN S 1", "1"],
    ["tabela-resumo", "tabela", "geral", "resumo", "", "", "summary", "", "", "Summary of spikes per neuron", ""],
    ["tabela-parametros", "tabela", "geral", "parametros", "", "", "parameters", "", "",
     "Step, duration and EMG noise of the run", ""],
]

# nucleus, category, type, name, index: 3 S, 2 FR, 1 FF (index 5 never fires), 2 Ia, 2 tract axons,
# and the noise of the Renshaw cells of both sides, "excitatory_RC 1..2" twice
NEURONS = (
    [("SOL", "MN", "S", f"MN S {i + 1}", i) for i in range(3)]
    + [("SOL", "MN", "FR", f"MN FR {i + 1}", 3 + i) for i in range(2)]
    + [("SOL", "MN", "FF", "MN FF 1", 5)]
    + [("SOL", "AF", "Ia", f"AF Ia {i + 1}", i) for i in range(2)]
    + [("DT", "TR", "CM_ext", f"TR CM_ext {i + 1}", i) for i in range(2)]
    + [("DT", "Noise", "excitatory_RC", f"Noise excitatory_RC {i}", i) for i in (1, 2)] * 2
)

SPIKES = {
    "disparos-SOL": [(2.5, 0), (7.5, 0), (3.0, 1), (4.0, 3), (9.95, 4)],
    "disparos-soma-SOL": [(2.4, 0), (7.4, 0), (2.9, 1), (3.9, 3), (9.9, 4), (8.0, 2)],
    "disparos-SOL-Ia": [(1.0, 0), (6.0, 0), (1.5, 1)],
    "disparos-DT-CM_ext": [(0.0, 0), (0.0, 1), (5.0, 0)],
    "disparos-DT-excitatory_RC": [(1.0, 0), (2.0, 1), (3.0, 2), (4.0, 3), (4.0, 3)],
}


def _csv(rows: list[list]) -> str:
    out = io.StringIO()
    csv.writer(out, lineterminator="\n").writerows(rows)
    return out.getvalue()


def _results() -> dict[str, str]:
    times = [round(i * STEP, 10) for i in range(N_STEPS)]
    files = {"catalogo": _csv([["nome", "tipo", "grupo", "elemento", "nucleo", "subtipo", "grandeza", "ponto",
                                "unidade", "rotulo", "indice"]] + CATALOG)}
    files["forca-SOL"] = _csv([["t_ms", "valor[N]"]] + [[t, 2.0 * t] for t in times])
    files["emg-SOL"] = _csv([["t_ms", "valor[mV]"]] + [[t, 0.01 * (i % 7 - 3)] for i, t in enumerate(times)])
    files["musculo-comprimento-normalizado-SOL"] = _csv([["t_ms", "valor[normalizado]"]] + [[t, 1.0] for t in times])
    files["trato-isi-medio-CM_ext"] = _csv([["t_ms", "valor[ms]"]] + [[t, 5.0] for t in times])
    for name, spikes in SPIKES.items():
        files[name] = _csv([["t_ms", "unidade"]] + [[t, u] for t, u in spikes])
    files["sinais-SOL-S-1"] = _csv(
        [["t_ms", "Vd[mV]", "Vs[mV]", "gNa[nS]", "gExc-dend[nS]"]]
        + [[t, -1.0, 2.0 if i == 50 else 0.0, 0.5, 0.0] for i, t in enumerate(times)])
    counts = {}
    for name in ("disparos-SOL", "disparos-SOL-Ia", "disparos-DT-CM_ext"):
        for _, u in SPIKES[name]:
            counts[(name, u)] = counts.get((name, u), 0) + 1
    rows = []
    for nucleus, category, kind, cd, index in NEURONS:
        group = {"MN": "disparos-SOL", "AF": "disparos-SOL-Ia", "TR": "disparos-DT-CM_ext"}.get(category)
        rows.append([nucleus, category, kind, cd, index, counts.get((group, index), 0) if group else 1])
    files["tabela-resumo"] = _csv([["nucleo", "categoria", "tipo", "cd", "unidade", "disparos"]] + rows)
    files["tabela-parametros"] = _csv([["parametro", "valor"], ["passo", STEP], ["duracao", DURATION],
                                       ["ruido_emg", 0.7]])
    return files


MANIFEST = {
    "runId": "01TESTRUN000000000000000000", "ownerId": "cli", "scenarioId": None,
    "scenarioName": "Synthetic", "scenarioSha256": "ab" * 32, "seed": 17,
    "engineVersion": "remoto-legacy-test", "status": "DONE",
    "createdAt": "2026-12-04T14:36:53.619165500Z", "startedAt": "2026-12-04T14:36:53.619165500Z",
    "finishedAt": "2026-12-04T14:37:05.333292100Z", "error": None, "pinned": False,
}

SCENARIO = {
    "id": "synthetic", "name": "Synthetic", "description": "A run written by the tests", "schemaVersion": 1,
    "seed": 17, "durationMs": DURATION, "stepMs": STEP, "engine": "remoto-legacy",
    "legacy": {"format": "remoto-legacy-db-v1", "idConfiguration": 1, "tables": {
        "NEURON_TYPE": {"columns": ["CD_NUCLEUS", "CD_NEURON_TYPE", "QUANTITY"],
                        "rows": [["SOL", "S", 3], ["SOL", "FR", 2], ["SOL", "FF", 1], ["MG", "S", 4]]}}},
}


@pytest.fixture
def run_dir(tmp_path: Path) -> Path:
    """The run as ``remoto run`` leaves it: compressed results in a folder."""
    root = tmp_path / "run"
    (root / "results").mkdir(parents=True)
    (root / "manifest.json").write_text(json.dumps(MANIFEST), encoding="utf-8")
    (root / "config.json").write_text(json.dumps(SCENARIO), encoding="utf-8")
    for name, text in _results().items():
        (root / "results" / f"{name}.csv.gz").write_bytes(gzip.compress(text.encode("utf-8")))
    return root


@pytest.fixture
def run_zip(tmp_path: Path) -> Path:
    """The run as the site exports it: plain CSV in a .zip."""
    path = tmp_path / f"{MANIFEST['runId']}.zip"
    with zipfile.ZipFile(path, "w") as z:
        z.writestr("manifest.json", json.dumps(MANIFEST))
        z.writestr("config.json", json.dumps(SCENARIO))
        for name, text in _results().items():
            z.writestr(f"results/{name}.csv", text)
    return path


@pytest.fixture
def scenario_dict() -> dict:
    return json.loads(json.dumps(SCENARIO))
