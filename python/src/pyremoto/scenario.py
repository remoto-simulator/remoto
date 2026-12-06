"""A ReMoto scenario: the JSON file the site, the API and ``remoto run`` all read.

A scenario carries its name, seed, duration and step, and, for the original engine, the rows of
each table of the old database (``legacy.tables``: columns and rows), plus the optional
``settings`` with the choices the old database never stored (``cdMotoneuronModel``, ...). This
module reads and edits that file without interpreting the model: what a row means is documented
on the site and in ``docs/current-version.md``.
"""

from __future__ import annotations

import copy
import json
from pathlib import Path
from typing import Any, Iterator, Mapping

__all__ = ["Scenario", "Table"]


class Table:
    """One table of the scenario: rows of values under named columns, edited in place."""

    def __init__(self, name: str, data: dict):
        self.name = name
        self._data = data

    @property
    def columns(self) -> list[str]:
        return list(self._data["columns"])

    def __len__(self) -> int:
        return len(self._data["rows"])

    def __iter__(self) -> Iterator[dict[str, Any]]:
        """Each row as a dict (a copy: change rows with :meth:`set`)."""
        cols = self._data["columns"]
        for row in self._data["rows"]:
            yield dict(zip(cols, row))

    def rows(self, **where: Any) -> list[dict[str, Any]]:
        """The rows whose columns equal the given values, e.g. ``rows(CD_NUCLEUS="SOL")``."""
        return [r for r in self if _matches(r, where)]

    def set(self, values: Mapping[str, Any], **where: Any) -> int:
        """Sets columns of the rows that match ``where``; returns how many rows changed.

        >>> scenario.table("NEURON_TYPE").set({"QUANTITY": 400}, CD_NUCLEUS="SOL", CD_NEURON_TYPE="S")
        """
        cols = self._data["columns"]
        unknown = [c for c in list(values) + list(where) if c not in cols]
        if unknown:
            raise KeyError(f"table {self.name} has no column {unknown[0]!r}; columns: {cols}")
        changed = 0
        for row in self._data["rows"]:
            if _matches(dict(zip(cols, row)), where):
                for col, value in values.items():
                    row[cols.index(col)] = value
                changed += 1
        return changed

    def __repr__(self) -> str:
        return f"Table({self.name!r}, {len(self)} rows, columns={self.columns})"


class Scenario:
    """A scenario file, loaded to be read, changed and run.

    >>> s = Scenario.load("scenarios/remoto-17-default-soleus-contraction.json")
    >>> s.duration_ms = 500
    >>> s.seed = 3
    >>> s.table("NEURON_TYPE").rows(CD_NUCLEUS="SOL")
    >>> s.save("my-scenario.json")
    """

    def __init__(self, data: dict):
        self.data = data

    @classmethod
    def load(cls, path: str | Path) -> "Scenario":
        return cls(json.loads(Path(path).read_text(encoding="utf-8")))

    @classmethod
    def from_json(cls, text: str) -> "Scenario":
        return cls(json.loads(text))

    def copy(self) -> "Scenario":
        return Scenario(copy.deepcopy(self.data))

    def to_json(self) -> str:
        return json.dumps(self.data, ensure_ascii=False, indent=2)

    def save(self, path: str | Path) -> Path:
        path = Path(path)
        path.write_text(self.to_json(), encoding="utf-8")
        return path

    # ---------------------------------------------------------------- top-level fields

    @property
    def name(self) -> str:
        return self.data.get("name") or ""

    @name.setter
    def name(self, value: str) -> None:
        self.data["name"] = value

    @property
    def seed(self) -> int:
        return int(self.data["seed"])

    @seed.setter
    def seed(self, value: int) -> None:
        self.data["seed"] = int(value)

    @property
    def duration_ms(self) -> float:
        return float(self.data["durationMs"])

    @duration_ms.setter
    def duration_ms(self, value: float) -> None:
        self.data["durationMs"] = float(value)

    @property
    def step_ms(self) -> float:
        return float(self.data.get("stepMs", 0.05))

    @step_ms.setter
    def step_ms(self, value: float) -> None:
        self.data["stepMs"] = float(value)

    @property
    def settings(self) -> dict[str, Any]:
        """The optional choices outside the tables; created empty when the file has none.

        They are the ``settings`` of the original engine, next to its tables (``legacy.settings``
        in the file): a ``settings`` at the top of the file is not a field of the scenario, and
        the runner drops it without a word.
        """
        try:
            legacy = self.data["legacy"]
        except KeyError as e:
            raise ValueError("this scenario has no settings of the original engine") from e
        return legacy.setdefault("settings", {})

    # ---------------------------------------------------------------- tables

    @property
    def tables(self) -> list[str]:
        return list(self._tables())

    def table(self, name: str) -> Table:
        tables = self._tables()
        if name not in tables:
            raise KeyError(f"no table {name!r}; tables: {sorted(tables)}")
        return Table(name, tables[name])

    def _tables(self) -> dict:
        try:
            return self.data["legacy"]["tables"]
        except KeyError as e:
            raise ValueError("this scenario has no tables of the original engine") from e

    def __repr__(self) -> str:
        return f"Scenario({self.name!r}, seed={self.data.get('seed')}, duration_ms={self.data.get('durationMs')})"


def _matches(row: Mapping[str, Any], where: Mapping[str, Any]) -> bool:
    return all(row.get(k) == v for k, v in where.items())
