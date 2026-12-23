"""What the package installed from PyPI carries besides its Python code (issue #182): the runner, the public
scenarios and the licences of the libraries inside the runner.

They are in the folder ``bundle``, which ``scripts/pyremoto-wheel.py`` puts in the wheel. A copy installed from the
repository does not have it: there, the runner is the one built in ``remoto-cli/target``, and the public
scenarios are found when pyremoto runs from the repository itself (``pip install -e ./python``).
"""

from __future__ import annotations

from pathlib import Path

__all__ = ["public_scenario_ids"]

BUNDLE = Path(__file__).with_name("bundle")


def bundled_jar() -> Path | None:
    """The runner that came in the package, or None."""
    jar = BUNDLE / "remoto-cli.jar"
    return jar if jar.is_file() else None


def _scenarios_folder() -> Path | None:
    if (BUNDLE / "scenarios").is_dir():
        return BUNDLE / "scenarios"
    above = Path(__file__).resolve().parents
    repository = above[3] if len(above) > 3 else None
    if repository and (repository / "remoto-cli").is_dir() and (repository / "scenarios").is_dir():
        return repository / "scenarios"
    return None


def public_scenario(scenario_id: str) -> Path | None:
    """The file of a public scenario, or None when there is none with that id at hand."""
    folder = _scenarios_folder()
    # a list of the folder, and not is_file(): an id is a name, never a path, and its case counts on any system
    if folder and scenario_id in public_scenario_ids():
        return folder / f"{scenario_id}.json"
    return None


def public_scenario_ids() -> list[str]:
    """The ids of the public scenarios that came with the package, in alphabetical order.

    Any of them goes where a scenario file goes: ``Scenario.load("legacy-soleus-contraction")``,
    ``run_local("legacy-soleus-contraction")``. Empty in a copy installed from the repository without ``-e``.
    """
    folder = _scenarios_folder()
    return sorted(f.stem for f in folder.glob("*.json")) if folder else []
