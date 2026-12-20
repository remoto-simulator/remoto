"""The subject and the visits, without the engine: a runner that writes a run folder as ``remoto run``
does, with an M wave, an H reflex and an F wave put where the stimulus and the settings ask for them.
"""

import gzip
import hashlib
import json
import math
from pathlib import Path

import numpy as np
import pytest

from pyremoto import ExamProtocol, Run, Scenario, Subject, VisitRecord, run_seed, verify_visit

BASE = Path(__file__).resolve().parents[2] / "scenarios" / "projectfr-h-reflex-m-wave-calibrated.json"
DISEASE = {"motoneuronLoss": {"SOL": 0.4}, "reinnervation": {"SOL": 0.5}}


class Runner:
    """Takes the place of ``run_local``. The M wave (a whole sine at 6 ms) falls with the loss of
    motoneurons, the H reflex (at 32 ms) is largest at 10 mA, and the F wave comes at 35 ms in the
    runs of even seed."""

    def __init__(self):
        self.folders = []

    def __call__(self, scenario: Scenario, path: Path) -> Run:
        self.folders.append(path)
        path.mkdir(parents=True)
        (path / "results").mkdir()
        text = json.dumps({**scenario.data, "runnerAdds": True}).encode("utf-8")
        (path / "config.json").write_bytes(text)
        (path / "manifest.json").write_text(json.dumps({
            "runId": "x", "status": "DONE", "engineVersion": "fake-1", "seed": scenario.seed,
            "subjectSeed": scenario.settings["subjectSeed"],
            "scenarioSha256": hashlib.sha256(text).hexdigest()}), encoding="utf-8")
        on = [r for r in scenario.table("NERVE") if r["ACTIVE"]]
        assert len(on) == 1
        muscle = {"PTN": "SOL", "CPN": "TA"}[on[0]["CD_NERVE"]]
        at, peak = on[0]["START"], on[0]["PEAK"]
        assert on[0]["STOP"] < at + 1000 / on[0]["FREQUENCY"]  # one pulse
        t = np.arange(0, scenario.duration_ms, 0.05)
        m = min(peak / 40, 1) * 10 * (1 - scenario.settings.get("motoneuronLoss", {}).get("SOL", 0))
        v = -m * np.sin(2 * np.pi * (t - at - 6) / 8) * ((t > at + 6) & (t < at + 14))
        late, size = None, 0.0
        if peak < 40:
            late, size = 32, max(0.0, 2 - 2 * abs(peak - 10))
        elif scenario.seed % 2 == 0:
            late, size = 35, 0.1
        v = v + size * np.sin(2 * np.pi * (t - at - late) / 4) * ((t > at + late) & (t < at + late + 4)) if late else v
        spikes = ([(at + 5, 0)] if peak > 5 else []) + ([(at + late - 1, 1)] if size else [])
        # a pool that did not fire has no file of spikes, as in the runs of ReMoto
        write(path, "catalogo", "nome,tipo,grupo,elemento,nucleo,subtipo,grandeza,ponto,unidade,rotulo,indice", [
            f"emg-bruto-{muscle},serie,biomecanico,emg,{muscle},,EMG,bruto,mV,EMG,"] + [
            f"disparos-{muscle},disparos,neural,motoneuronios,{muscle},,spikeTimes,terminal,,MNs at terminal,"
            for _ in spikes[:1]])
        write(path, f"emg-bruto-{muscle}", "t_ms,valor[mV]", [f"{a:.2f},{b:.9g}" for a, b in zip(t, v)])
        write(path, "tabela-resumo", "nucleo,categoria,tipo,cd,unidade,disparos", [
            f"{muscle},MN,S,MN S {i + 1},{i},{sum(k == i for _, k in spikes)}" for i in range(2)])
        write(path, f"disparos-{muscle}", "t_ms,unidade", [f"{a},{k}" for a, k in spikes])
        return Run(path)


def write(path: Path, name: str, header: str, rows: list[str]) -> None:
    with gzip.open(path / "results" / f"{name}.csv.gz", "wt", encoding="utf-8", newline="") as f:
        f.write("\n".join([header, *rows]) + "\n")


def subject(**kwargs) -> Subject:
    s = Subject(BASE, "S01", subject_seed=7, **kwargs)
    exams = [ExamProtocol.m_wave("SOL"), ExamProtocol.h_reflex("SOL", [9, 10, 11]), ExamProtocol.f_wave("SOL", 4)]
    s.add_visit("2026-07-15", exams=exams, disease=DISEASE)
    s.add_visit("2026-01-15", exams=exams)
    return s


def test_the_visits_come_in_the_order_of_the_dates_and_one_per_date():
    s = subject()
    assert [v.date for v in s.visits] == ["2026-01-15", "2026-07-15"]
    with pytest.raises(ValueError, match="already has a visit"):
        s.add_visit("2026-01-15", exams=[ExamProtocol.m_wave()])
    with pytest.raises(ValueError, match="at least one exam"):
        s.add_visit("2026-02-15", exams=[])
    with pytest.raises(ValueError, match="same name"):
        s.add_visit("2026-02-15", exams=[ExamProtocol.m_wave(), ExamProtocol.m_wave(amplitude_ma=40)])
    with pytest.raises(KeyError, match="not a setting of a disease"):
        s.add_visit("2026-02-15", exams=[ExamProtocol.m_wave()], disease={"gammaStatic": {"SOL": 1}})


def test_the_scenarios_have_the_person_the_disease_and_the_stimulus():
    s = subject(height_m=1.87)
    first, second = s.visits
    cases = s.scenarios(second)
    assert [(e.kind, k) for e, k, _ in cases] == (
        [("m-wave", 1)] + [("h-reflex", k) for k in range(1, 5)] + [("f-wave", k) for k in range(1, 5)])
    for exam, k, scenario in cases:
        assert scenario.settings["subjectSeed"] == 7
        assert scenario.settings["motoneuronLoss"] == {"SOL": 0.4}
        ptn = scenario.table("NERVE").rows(CD_NERVE="PTN")[0]
        assert ptn["STIMULUS_END_PLATE"] == pytest.approx(0.22)
        assert ptn["PEAK"] == exam.amplitudes_ma[k - 1]
        assert scenario.seed == run_seed(7, "2026-07-15", exam.name, k)
    assert "motoneuronLoss" not in s.scenarios(first)[0][2].settings
    assert "motoneuronLoss" not in s.base.settings and "subjectSeed" not in s.base.settings


def test_a_nucleus_the_visit_does_not_name_keeps_what_the_base_says():
    s = Subject(BASE, "S01", subject_seed=1)
    base = s.base.settings["axonVelocityDistribution"]
    slow = {"mean": 40.0, "sd": 3.3, "min": 35.0, "max": 45.0}
    v = s.add_visit("2026-01-15", exams=[ExamProtocol.m_wave()], disease={"axonVelocityDistribution": {"SOL": slow}},
                    skin_temperature_c=28)
    settings = s.scenario(v).settings
    assert settings["axonVelocityDistribution"] == {**base, "SOL": slow}
    assert settings["skinTemperature"] == 28


def test_the_seeds_do_not_move_when_something_is_added():
    s = subject()
    before = {(e.name, k): sc.seed for e, k, sc in s.scenarios(s.visits[0])}
    other = Subject(BASE, "S01", subject_seed=7)
    other.add_visit("2025-12-01", exams=[ExamProtocol.m_wave()])
    other.add_visit("2026-01-15", exams=[ExamProtocol.m_wave("TA"), ExamProtocol.f_wave("SOL", 9), ExamProtocol.m_wave("SOL")])
    after = {(e.name, k): sc.seed for e, k, sc in other.scenarios(other.visits[1])}
    shared = set(before) & set(after)
    assert len(shared) == 5 and all(before[key] == after[key] for key in shared)
    assert len(set(before.values())) == len(before)
    assert all(0 <= seed < 2 ** 31 for seed in before.values())


def test_the_visits_run_into_a_folder_each_with_the_measures_and_the_hashes(tmp_path):
    runner = Runner()
    s = subject()
    healthy, ill = s.run(tmp_path, runner=runner, jobs=3)
    assert len(runner.folders) == 18 and (tmp_path / "2026-01-15" / "f-wave-SOL" / "004").is_dir()

    m = healthy.measures["m-wave-SOL"]
    assert m["m_amplitude_mv"] == pytest.approx(10, abs=0.01)
    assert m["m_peak_to_peak_mv"] == pytest.approx(20, abs=0.02)
    assert 6 < m["m_latency_ms"] < 6.2
    assert ill.measures["m-wave-SOL"]["m_amplitude_mv"] == pytest.approx(6, abs=0.01)

    h = healthy.measures["h-reflex-SOL"]
    assert h["h_max_mv"] == pytest.approx(4, abs=0.01) and h["h_max_amplitude_ma"] == 10
    assert h["m_max_mv"] == pytest.approx(20, abs=0.02) and h["h_max_over_m_max"] == pytest.approx(0.2, abs=1e-3)
    assert h["h_latency_ms"] == pytest.approx(31)

    f = healthy.measures["f-wave-SOL"]
    even = [r for r in healthy.data["results"]["f-wave-SOL"]["runs"] if r["seed"] % 2 == 0]
    assert f["f_persistence"] == len(even) / 4
    if even:
        assert f["f_min_latency_ms"] == pytest.approx(34) and f["f_over_m"] == pytest.approx(0.01, abs=1e-4)

    runs = healthy.runs("h-reflex-SOL")
    assert [r.seed for r in runs] == [r["seed"] for r in healthy.data["results"]["h-reflex-SOL"]["runs"]]
    assert healthy.data["subject"]["subject_seed"] == 7 and healthy.data["visit"]["disease"] == {}
    assert ill.data["visit"]["disease"] == DISEASE
    rows = s.measures(tmp_path)
    assert {(r["date"], r["exam"]) for r in rows} == {(d, e.name) for d in ("2026-01-15", "2026-07-15")
                                                      for e in s.visits[0].exams}


def test_a_finished_run_is_read_again_and_a_changed_one_is_run_again(tmp_path):
    runner = Runner()
    s = subject()
    first = s.run_visit(s.visits[0], tmp_path, runner=runner)
    s.run_visit(s.visits[0], tmp_path, runner=runner)
    assert len(runner.folders) == 9
    changed = Subject(BASE, "S01", subject_seed=8)
    changed.add_visit("2026-01-15", exams=s.visits[0].exams)
    again = changed.run_visit(changed.visits[0], tmp_path, runner=runner)
    assert len(runner.folders) == 18 and again.measures.keys() == first.measures.keys()


def test_the_subject_comes_back_from_its_folder(tmp_path):
    s = subject(height_m=1.8, nerve_distances={"PTN": {"end_plate": 0.21}})
    s.add_visit("2026-12-15", exams=[ExamProtocol.f_wave("TA", 2, criterion_uv=100)], skin_temperature_c=30)
    s.save(tmp_path)
    back = Subject.load(tmp_path)
    assert back.visits == s.visits and back.subject_seed == 7 and back.name == "S01"
    assert all(a[2].data == b[2].data for v, w in zip(s.visits, back.visits)
               for a, b in zip(s.scenarios(v), back.scenarios(w)))
    (tmp_path / "base.json").write_text(Scenario.load(BASE).to_json().replace("calibrated", "other"), encoding="utf-8")
    with pytest.raises(ValueError, match="not the base scenario"):
        Subject.load(tmp_path)


def test_the_files_of_a_visit_are_checked_against_its_record(tmp_path):
    s = subject()
    record = s.run_visit(s.visits[0], tmp_path, runner=Runner())
    assert verify_visit(record.path) == []
    config = record.path / "m-wave-SOL" / "001" / "config.json"
    config.write_text(config.read_text(encoding="utf-8") + " ", encoding="utf-8")
    (record.path / "f-wave-SOL" / "002" / "manifest.json").unlink()
    problems = verify_visit(record.path)
    assert len(problems) == 2
    assert problems[0].startswith("m-wave-SOL/001: SHA-256") and problems[1] == "f-wave-SOL/002: no finished run"


def test_a_measure_that_does_not_exist_is_null_in_the_file_and_nan_in_python(tmp_path):
    s = Subject(BASE, "S01", subject_seed=7)
    s.add_visit("2026-01-15", exams=[ExamProtocol.h_reflex("SOL", [4, 30])])
    record = s.run_visit(s.visits[0], tmp_path, runner=Runner())
    assert '"h_latency_ms": null' in (record.path / "visit.json").read_text(encoding="utf-8")
    assert math.isnan(VisitRecord(record.path).measures["h-reflex-SOL"]["h_latency_ms"])


@pytest.mark.parametrize("build, message", [
    (lambda: ExamProtocol.h_reflex("SOL", []), "at least one amplitude"),
    (lambda: ExamProtocol.f_wave("SOL", 0), "whole number from 1"),
    (lambda: ExamProtocol.m_wave("BIC"), "muscles with a nerve"),
    (lambda: ExamProtocol.m_wave(window_ms=(20, 5)), "later instant"),
    (lambda: ExamProtocol.m_wave(name="a/b"), "name of its folder"),
    (lambda: ExamProtocol.m_wave(amplitude_ma=0), "above 0"),
    (lambda: Subject(BASE, "S", subject_seed=-1), "whole number"),
    (lambda: Subject(BASE, "S", subject_seed=1, height_m=180), "height in m"),
])
def test_what_is_refused(build, message):
    with pytest.raises(ValueError, match=message):
        build()
