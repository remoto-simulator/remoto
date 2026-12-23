"""The English names of the outputs of a run.

The engine writes the outputs with Portuguese names (``forca-SOL``, ``disparos-soma-SOL``), which are
part of the format of the results and do not change. pyremoto takes each output by that name or by an
English one (``force-SOL``, ``spikes-soma-SOL``). The table of the two names is data,
``output_names.json``, which the guide publishes; what comes after the muscle or the pool in a name is
the same in both.

>>> english_name("disparos-SOL-Ia"), file_name("emg-raw-TA")
('spikes-SOL-Ia', 'emg-bruto-TA')
"""

from __future__ import annotations

import json
import re
from pathlib import Path
from typing import Iterable

__all__ = ["OUTPUTS", "KINDS", "english_name", "file_name", "english_kind", "file_kind", "file_measure"]

_TABLE = json.loads(Path(__file__).with_name("output_names.json").read_text(encoding="utf-8"))

#: The names of the outputs, English and of the file: ``("force-<M>", "forca-<M>")``.
OUTPUTS: list[tuple[str, str]] = [(row["english"], row["file"]) for row in _TABLE["outputs"]]

#: The kinds of the catalog, English and of the file: ``("series", "serie")``.
KINDS: list[tuple[str, str]] = [(row["english"], row["file"]) for row in _TABLE["kinds"]]

# a measure: an optional name of its own, the function, the output (or two joined by +) and the rest
_MEASURE = re.compile(r"^(\s*(?:[^=()\s]+\s*=\s*)?\w+\(\s*)([^,()]+)([,)].*)$", re.DOTALL)


def _rules(pairs: Iterable[tuple[str, str]]) -> list[tuple[re.Pattern, str]]:
    """What a name has to match, and the start it gets in the other language, the longest first."""
    rules = []
    for name, other in pairs:
        start, bracket, rest = name.partition("<")
        # a muscle and a pool start with a capital (SOL, IN_ext, DT), so "emg-bruto-SOL" is not the EMG
        # of a muscle "bruto-SOL"; a source of noise is a tract that does not ("excitatory_RC")
        end = "$" if not bracket else "(?=.)" if rest.startswith("tract>") else "(?=[A-Z])"
        rules.append((re.compile(re.escape(start) + end), other.partition("<")[0]))
    return sorted(rules, key=lambda rule: -len(rule[0].pattern))


_TO_ENGLISH = _rules((file, english) for english, file in OUTPUTS)
_TO_FILE = _rules(OUTPUTS)


def _renamed(name: str, rules: list[tuple[re.Pattern, str]]) -> str:
    # an output of a recording of people has the key of its dataset in front ("krenn2026/disparos-SOL")
    folder, slash, own = name.rpartition("/")
    for pattern, start in rules:
        m = pattern.match(own)
        if m:
            return folder + slash + start + own[m.end():]
    return name


def english_name(name: str) -> str:
    """The English name of an output, from the one of its file. A name that is not in the table, or is
    already in English, comes back as it is."""
    return _renamed(name, _TO_ENGLISH)


def file_name(name: str) -> str:
    """The name of an output in the files of a run, from its English one. A name that is not in the
    table, or is already that of the file, comes back as it is."""
    return _renamed(name, _TO_FILE)


def english_kind(kind: str) -> str:
    """``"series"``, ``"spikes"`` or ``"table"``, from the kind as the catalog of the run writes it."""
    return next((english for english, file in KINDS if file == kind), kind)


def file_kind(kind: str) -> str:
    """The kind as the catalog of the run writes it (``"serie"``, ``"disparos"``, ``"tabela"``), from
    either name. Another kind is an error."""
    for english, file in KINDS:
        if kind in (english, file):
            return file
    raise ValueError(f"no kind {kind!r} of output: there are {', '.join(repr(english) for english, _ in KINDS)}")


def file_measure(measure: str) -> str:
    """A measure with the outputs by the names of the files, as ``remoto sweep --measure`` takes them:
    ``"mean(force-SOL,1000,5000)"`` becomes ``"mean(forca-SOL,1000,5000)"``. A text that is not a
    measure comes back as it is, for the runner to refuse."""
    m = _MEASURE.match(measure)
    if not m:
        return measure
    outputs = re.sub(r"[^+\s]+", lambda one: file_name(one.group()), m.group(2))
    return m.group(1) + outputs + m.group(3)
