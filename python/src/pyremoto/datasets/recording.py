"""What a reader returns: one recording of a dataset, in the objects of a run.

The trains of the units are a :class:`~pyremoto.SpikeOutput`, the force, the torque or the EMG a
:class:`~pyremoto.Series` (times in ms from the first sample, unless the reader says otherwise:
the sweeps of an evoked response keep the clock of the file, the stimulus at 0), so that
``recruitment``, ``trapezoid_phases``, ``delta_f``, ``cumulative_coherence``, ``emg_periodogram``
and ``evoked_response`` read a recording as they read a run.
"""

from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any, Sequence

import numpy as np

from ..run import Neuron, Output, Series, SpikeOutput

__all__ = ["Recording", "spike_output", "series"]


@dataclass
class Recording:
    """One recording of a dataset.

    - ``dataset``: the key of its record in ``datasets/``;
    - ``source``: the file it was read from, as the record names it, and the member inside it
      when it is read from a zip (``"zip:member"``);
    - ``subject``, ``muscle`` and ``condition``: as the dataset names them (``condition`` is the
      task or the level, for instance ``"30% MVC"``);
    - ``rate_hz``: the sampling rate of the file, or ``None``; ``info["rate_assumed"]`` is true
      where the file does not carry it and the reader assumes it;
    - ``spikes``: the discharges of the units, or ``None``;
    - ``series``: the signals by name (``"force"``, ``"torque"``, ``"emg"``, ...);
    - ``info``: what else the reader knows of the recording (units of the force, the target,
      whether the force is calibrated, ...).
    """

    dataset: str
    source: str
    subject: str
    muscle: str | None
    condition: str
    rate_hz: float | None = None
    spikes: SpikeOutput | None = None
    series: dict[str, Series] = field(default_factory=dict)
    info: dict[str, Any] = field(default_factory=dict)

    def __repr__(self) -> str:
        units = f", {len(self.spikes.trains)} units" if self.spikes is not None else ""
        return (f"Recording({self.dataset} {self.subject} {self.muscle or ''} {self.condition}{units}, "
                f"series {sorted(self.series)})")


def spike_output(dataset: str, nucleus: str, trains_ms: Sequence[Any], *, label: str = "",
                 element: str = "motoneuronios", subtype: str = "", category: str = "MN") -> SpikeOutput:
    """The trains of a recording (one array of times in ms per unit) as the spikes of a run."""
    trains = [np.sort(np.asarray(t, dtype=float).ravel()) for t in trains_ms]
    out = Output(name=f"{dataset}/disparos-{nucleus}" + (f"-{subtype}" if subtype else ""), kind="disparos",
                 group="neural", element=element, nucleus=nucleus, subtype=subtype, quantity="spikeTimes",
                 point="", unit="ms", label=label or f"{nucleus} units of {dataset}", index="")
    neurons = [Neuron(nucleus=nucleus, category=category, type=subtype, name=f"unit {i + 1}", index=i + 1,
                      spikes=int(t.size)) for i, t in enumerate(trains)]
    return SpikeOutput(output=out, neurons=neurons, trains=trains)


def series(dataset: str, name: str, values: Any, *, rate_hz: float | None = None, times_ms: Any = None,
           unit: str = "", nucleus: str = "", quantity: str = "", label: str = "", element: str = "") -> Series:
    """A signal of a recording as a series of a run: the times from ``times_ms`` or, at
    ``rate_hz``, from 0 at the first sample."""
    values = np.asarray(values, dtype=float).ravel()
    if times_ms is None:
        if not rate_hz:
            raise ValueError("a series needs its times or its rate")
        times = np.arange(values.size) * (1000.0 / rate_hz)
    else:
        times = np.asarray(times_ms, dtype=float).ravel()
    if times.shape != values.shape:
        raise ValueError(f"{name}: {times.size} times for {values.size} values")
    out = Output(name=f"{dataset}/{name}", kind="serie", group="biomecanico",
                 element=element or ("emg" if name.startswith("emg") else "musculo"), nucleus=nucleus,
                 subtype="", quantity=quantity or name, point="", unit=unit, label=label or name, index="")
    return Series(output=out, times_ms=times, values=values, unit=unit)
