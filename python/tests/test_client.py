"""The API client against a stand-in for the server: the order of the calls, the CSRF token and
the reading of the export. The routes and bodies are those of RunController and ScenarioController."""

import pytest

pytest.importorskip("requests")

from pyremoto import Client, RunFailed, Scenario  # noqa: E402


class _Response:
    def __init__(self, status=200, json=None, content=b"", content_type="application/json"):
        self.status_code, self._json, self._content = status, json, content
        self.headers = {"Content-Type": content_type}
        self.url, self.request = "", type("R", (), {"method": "GET"})()

    def json(self):
        return self._json

    def iter_content(self, size):
        yield self._content


class _Server:
    """Answers like the simulator; ``final`` is the status the run reaches."""

    def __init__(self, export: bytes, final="DONE"):
        self.export, self.final, self.calls, self.cookies = export, final, [], {}
        self.polls = 0

    def get(self, url, timeout=None, **kw):
        path = url.split("/simulator", 1)[1]
        self.calls.append(("GET", path))
        if path == "/api/me":
            self.cookies["XSRF-TOKEN"] = "token-1"
            return _Response(json={"id": "area-1"})
        if path == "/api/runs/R1":
            self.polls += 1
            status = "RUNNING" if self.polls < 2 else self.final
            return _Response(json={"run": {"runId": "R1", "status": status, "error": None},
                                   "progress": 0.5 if status == "RUNNING" else None})
        if path == "/api/runs/R1/export.zip":
            return _Response(content=self.export, content_type="application/zip")
        if path == "/api/scenarios/public/s17":
            return _Response(json={"name": "Soleus", "seed": 17, "durationMs": 300})
        return _Response(404, json={"detail": "not here"}, content_type="application/problem+json")

    def request(self, method, url, headers=None, timeout=None, json=None):
        path = url.split("/simulator", 1)[1]
        self.calls.append((method, path, (headers or {}).get("X-XSRF-TOKEN"), json))
        if path == "/api/runs":
            return _Response(202, json={"runId": "R1", "status": "QUEUED"})
        if path == "/api/scenarios":
            return _Response(201, json={**json, "id": "new-id"})
        return _Response(404)


@pytest.fixture
def export(run_zip):
    return run_zip.read_bytes()


def test_run_submits_waits_and_downloads(export, tmp_path):
    server = _Server(export)
    client = Client("http://host/simulator/", session=server)
    seen = []
    run = client.run(public_scenario_id="s17", path=tmp_path / "r.zip", poll_s=0, progress=seen.append)
    post = next(c for c in server.calls if c[0] == "POST")
    assert post == ("POST", "/api/runs", "token-1", {"publicScenarioId": "s17"})
    assert seen == [0.5, None]
    assert run.run_id == "01TESTRUN000000000000000000" and run.spikes("disparos-SOL").count == 5


def test_inline_scenario_and_saving(export):
    server = _Server(export)
    client = Client("http://host/simulator", session=server)
    scenario = client.public_scenario("s17")
    assert isinstance(scenario, Scenario) and scenario.seed == 17
    client.submit(scenario)
    assert server.calls[-1][3] == {"scenario": scenario.data}
    assert client.save_scenario(Scenario({"id": "old", "name": "x"})) == "new-id"
    assert "id" not in server.calls[-1][3]


def test_a_failed_run_raises(export):
    client = Client("http://host/simulator", session=_Server(export, final="FAILED"))
    with pytest.raises(RunFailed):
        client.run(public_scenario_id="s17", poll_s=0)


def test_exactly_one_source(export):
    client = Client("http://host/simulator", session=_Server(export))
    with pytest.raises(ValueError):
        client.submit()
    with pytest.raises(ValueError):
        client.submit(scenario_id="a", public_scenario_id="b")


def test_problems_carry_the_detail(export):
    client = Client("http://host/simulator", session=_Server(export))
    with pytest.raises(RuntimeError, match="404 not here"):
        client.status("nope")
