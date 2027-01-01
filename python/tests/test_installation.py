"""Where pyremoto finds the runner, Java and the public scenarios (issue #182), without running any of them."""

import re
import sys
from pathlib import Path
from types import SimpleNamespace

import pytest

from pyremoto import Scenario, bundled, execute, public_scenario_ids
from pyremoto.__main__ import main

SCENARIO = '{"seed": 7, "durationMs": 10}'


@pytest.fixture(autouse=True)
def nothing_of_the_machine(monkeypatch, tmp_path):
    for name in ("REMOTO_JAR", "REMOTO_JAVA", "JAVA_HOME"):
        monkeypatch.delenv(name, raising=False)
    monkeypatch.setenv("PATH", "")
    monkeypatch.chdir(tmp_path)


@pytest.fixture
def bundle(monkeypatch, tmp_path):
    folder = tmp_path / "installed" / "bundle"
    (folder / "scenarios").mkdir(parents=True)
    (folder / "remoto-cli.jar").write_bytes(b"the one of the package")
    for name in ("legacy-soleus-contraction", "ankle-perturbations"):
        (folder / "scenarios" / f"{name}.json").write_text(SCENARIO, encoding="utf-8")
    monkeypatch.setattr(bundled, "BUNDLE", folder)
    return folder


def _file(path: Path) -> Path:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"")
    return path


# ---------------------------------------------------------------- the runner


def test_the_runner_of_the_package_is_the_last_one(bundle, monkeypatch, tmp_path):
    assert execute._find_jar(None) == bundle / "remoto-cli.jar"
    built = _file(tmp_path / "remoto-cli" / "target" / "remoto-cli.jar")
    assert execute._find_jar(None).resolve() == built.resolve(), "who develops keeps using their own build"
    monkeypatch.setenv("REMOTO_JAR", str(_file(tmp_path / "of-the-variable.jar")))
    assert execute._find_jar(None).name == "of-the-variable.jar"
    assert execute._find_jar(_file(tmp_path / "given.jar")).name == "given.jar"


def test_a_runner_asked_for_and_not_there_is_an_error(bundle, monkeypatch):
    with pytest.raises(FileNotFoundError, match="jar is no-such.jar"):
        execute._find_jar("no-such.jar")
    monkeypatch.setenv("REMOTO_JAR", "no-such.jar")
    with pytest.raises(FileNotFoundError, match="REMOTO_JAR is no-such.jar"):
        execute._find_jar(None)


def test_with_no_runner_the_error_says_how_to_get_one(monkeypatch, tmp_path):
    monkeypatch.setattr(bundled, "BUNDLE", tmp_path / "none")
    with pytest.raises(FileNotFoundError, match="install pyremoto from PyPI"):
        execute._find_jar(None)


# ---------------------------------------------------------------- Java


@pytest.fixture
def javas(monkeypatch, tmp_path):
    """Javas by the name of their folder: java-17/bin/java says that it is 17; jdk4py's is 25."""
    def version(java):
        folder = Path(java).parent.parent.name
        return int(folder.removeprefix("java-")) if folder.startswith("java-") else None

    monkeypatch.setattr(execute, "_java_version", version)
    monkeypatch.setitem(sys.modules, "jdk4py", SimpleNamespace(JAVA=tmp_path / "java-25" / "of-the-package"))
    return lambda n: _file(tmp_path / f"java-{n}" / "bin" / "java")


def test_an_old_java_of_the_machine_is_passed_over(javas, monkeypatch):
    assert execute._find_java(None).name == "of-the-package"
    old = javas(17)
    monkeypatch.setenv("JAVA_HOME", str(old.parent.parent))
    assert execute._find_java(None).name == "of-the-package"
    monkeypatch.setenv("JAVA_HOME", str(javas(26).parent.parent))
    assert execute._find_java(None) == javas(26), "a Java new enough that is already there is used"


def test_a_java_asked_for_has_to_run_and_to_be_new_enough(javas, monkeypatch):
    with pytest.raises(FileNotFoundError, match="needs Java 25 or newer: java is .*, Java 17"):
        execute._find_java(javas(17))
    monkeypatch.setenv("REMOTO_JAVA", "no-such-java")
    with pytest.raises(FileNotFoundError, match="REMOTO_JAVA is no-such-java, which does not run"):
        execute._find_java(None)


def test_with_no_java_the_error_says_what_was_found(javas, monkeypatch):
    monkeypatch.setitem(sys.modules, "jdk4py", None)  # as if it were not installed
    monkeypatch.setenv("JAVA_HOME", str(javas(17).parent.parent))
    with pytest.raises(FileNotFoundError, match=r"pip install jdk4py.*is Java 17\)"):
        execute._find_java(None)


@pytest.mark.parametrize("said, version", [
    ('openjdk version "25.0.5" 2026-10-20\n', 25), ('java version "1.8.0_401"\n', 8),
    ('openjdk version "25-ea" 2025-09-16\n', 25), ("The operation couldn't be completed.\n", None)])
def test_the_version_of_java(monkeypatch, said, version):
    monkeypatch.setattr(execute.subprocess, "run",
                        lambda *a, **k: SimpleNamespace(stderr=said, stdout="", returncode=0))
    assert execute._java_version.__wrapped__("java") == version


def test_a_java_that_does_not_exist_has_no_version():
    assert execute._java_version.__wrapped__("no-such-java") is None


# ---------------------------------------------------------------- the public scenarios


def test_a_public_scenario_goes_by_its_id(bundle, tmp_path):
    assert public_scenario_ids() == ["ankle-perturbations", "legacy-soleus-contraction"]
    assert Scenario.load("ankle-perturbations").seed == 7
    (tmp_path / "legacy-soleus-contraction").mkdir()
    assert Scenario.load("legacy-soleus-contraction").seed == 7, "a folder of results with the same name is no file"
    (tmp_path / "ankle-perturbations").write_text('{"seed": 8}', encoding="utf-8")
    assert Scenario.load("ankle-perturbations").seed == 8, "a file of that name comes first"


def test_what_is_not_there_says_what_to_write(bundle):
    with pytest.raises(FileNotFoundError, match="give only its id, 'ankle-perturbations'"):
        Scenario.load("scenarios/ankle-perturbations.json")
    with pytest.raises(FileNotFoundError, match="The closest ones: legacy-soleus-contraction"):
        Scenario.load("legacy-soleus-contracton")
    with pytest.raises(FileNotFoundError, match="is now called legacy-soleus-contraction"):
        Scenario.load("remoto-17-default-soleus-contraction")
    with pytest.raises(FileNotFoundError, match=r"mine\.json: no such file\.$"):
        Scenario.load("mine.json")


def test_from_the_repository_the_scenarios_are_those_of_the_repository(monkeypatch, tmp_path):
    monkeypatch.setattr(bundled, "BUNDLE", tmp_path / "none")
    ids = public_scenario_ids()
    if not ids:
        pytest.skip("pyremoto is installed, and not run from the repository")
    assert "legacy-soleus-contraction" in ids and Scenario.load("legacy-soleus-contraction").duration_ms > 0


# ---------------------------------------------------------------- python -m pyremoto version


def test_version_says_what_is_missing(monkeypatch, tmp_path, capsys):
    monkeypatch.setattr(bundled, "BUNDLE", tmp_path / "none")
    assert main(["version"]) == 1
    said = capsys.readouterr()
    assert said.out.startswith("pyremoto ") and "remoto-cli.jar not found" in said.err


def test_the_version_is_that_of_remoto():
    """pip install pyremoto==X.Y.Z installs ReMoto X.Y.Z, and a -SNAPSHOT is the .dev0 of Python."""
    pom = (Path(__file__).resolve().parents[2] / "pom.xml").read_text(encoding="utf-8")
    remoto = re.search(r"<artifactId>remoto-parent</artifactId>\s*<version>([^<]+)</version>", pom)[1]
    init = Path(__file__).resolve().parents[1] / "src/pyremoto/__init__.py"
    assert f'__version__ = "{remoto.replace("-SNAPSHOT", ".dev0")}"' in init.read_text(encoding="utf-8")


# ---------------------------------------------------------------- the documentation


def test_the_scenarios_of_the_examples_are_public_ones():
    """The examples name a scenario by its id, so none of them needs a copy of the repository."""
    repo = Path(__file__).resolve().parents[2]
    pages = [repo / "python/README.md", repo / "README.md", *(repo / "docs/guide").rglob("scripting/index.html"),
             *(repo / "scripts/docs-pdf").glob("*/*.md"), *(repo / "python/src/pyremoto").glob("*.py")]
    named = [(page.name, name) for page in pages
             for name in re.findall(r'(?:Scenario\.load|run_local|sweep_local|Subject)\("([\w./-]+)"',
                                    page.read_text(encoding="utf-8"))]
    ids = [n for n in named if not n[1].endswith(".json")]
    assert len(ids) > 40
    public = {f.stem for f in (repo / "scenarios").glob("*.json")}
    assert [n for n in ids if n[1] not in public] == []
    assert [n for n in named if n[1].startswith("scenarios/")] == [], "the files of the reader have no such folder"
