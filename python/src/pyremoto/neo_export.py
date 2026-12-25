"""A run as a Neo block (https://neo.readthedocs.io), for Elephant, SpikeInterface and friends.

One :class:`neo.Block` with one :class:`neo.Segment` holds the whole run:

* a :class:`neo.SpikeTrain` per neuron and per point of recording (soma, terminal, stimulus
  point), every neuron of the group included, silent ones with an empty train; each one is
  annotated with its nucleus, category, type, name and index, and the trains of one output are
  gathered in a :class:`neo.Group` named after it;
* an :class:`neo.AnalogSignal` per time series (force, EMG, joint angle, ...), with the sampling
  period of its own times: the engine keeps some series at every integration step and thins others
  to about 20 kHz;
* an :class:`neo.AnalogSignal` per column of the stored signals of a neuron (Vs, Vd and the
  conductances).

A series whose times are not evenly spaced (the mean interval of a tract with Gaussian intervals,
one sample per interval drawn) is a :class:`neo.IrregularlySampledSignal` instead.

The block's annotations carry what identifies the run: seed, engine version, scenario and its
hash, so that an analysis can always say which simulation it came from.
"""

from __future__ import annotations

from typing import Iterable

from .run import Run, sampling_interval_ms

__all__ = ["to_neo"]

# Units the engine writes, in the spelling of quantities; anything else is kept as an annotation
# of a dimensionless signal.
_UNITS = {
    "N": "N", "mV": "mV", "ms": "ms", "s": "s", "m": "m", "mm": "mm", "m/s": "m/s",
    "m/s^2": "m/s**2", "N.m": "N*m", "graus": "deg", "graus/s": "deg/s", "Hz": "Hz",
    "nS": "nS", "uS": "uS", "nA": "nA", "% CVM": "percent",
}


def to_neo(run: Run, *, spikes: Iterable[str] | None = None, series: Iterable[str] | None = None,
           signals: Iterable[str] | None = None):
    """The run as a :class:`neo.Block`.

    ``spikes``, ``series`` and ``signals`` choose outputs by name (``spikes-SOL``,
    ``force-SOL``, ``signals-SOL-S-1``); each one left as None takes every output of that kind.
    """
    import neo
    import numpy as np
    import quantities as pq

    block = neo.Block(name=run.scenario_name, description=f"ReMoto run {run.run_id}",
                      file_origin=str(run.path))
    block.annotate(**{k: v for k, v in run.provenance().items() if v is not None},
                   simulator="ReMoto", simulated=True)
    segment = neo.Segment(name="run", index=0)
    block.segments.append(segment)
    t_stop = run.duration_ms * pq.ms

    def add_signal(values, times_ms, units, **kw):
        """Adds the values to the segment as a signal of Neo, evenly sampled or not, and returns it."""
        values = np.asarray(values).reshape(-1, 1)
        interval = sampling_interval_ms(times_ms, run.step_ms)
        if interval is None:
            signal = neo.IrregularlySampledSignal(times_ms * pq.ms, values, units=units, **kw)
            segment.irregularlysampledsignals.append(signal)
        else:
            signal = neo.AnalogSignal(values, units=units, sampling_period=interval * pq.ms,
                                      t_start=(times_ms[0] if len(times_ms) else 0) * pq.ms, **kw)
            segment.analogsignals.append(signal)
        return signal

    spike_names = list(spikes) if spikes is not None else [o.name for o in run.outputs("disparos")]
    for name in spike_names:
        out = run.spikes(name)
        name = out.output.name  # that of the file, whichever was asked for
        group = neo.Group(name=name, description=out.output.label, allowed_types=[neo.SpikeTrain])
        group.annotate(nucleus=out.output.nucleus, element=out.output.element,
                       subtype=out.output.subtype, point=out.output.point)
        for neuron, times in zip(out.neurons, out.trains):
            train = neo.SpikeTrain(times * pq.ms, t_start=0 * pq.ms,
                                   t_stop=max(t_stop, (times.max() if len(times) else 0) * pq.ms),
                                   name=f"{neuron.name} ({out.output.point or 'spikes'})")
            train.annotate(output=name, nucleus=neuron.nucleus, category=neuron.category,
                           neuron_type=neuron.type, neuron_name=neuron.name, index=neuron.index,
                           point=out.output.point)
            segment.spiketrains.append(train)
            group.add(train)
        block.groups.append(group)

    series_names = list(series) if series is not None else [o.name for o in run.outputs("serie")]
    for name in series_names:
        s = run.series(name)
        name = s.output.name
        units, kept = _quantity(s.unit)
        signal = add_signal(s.values, s.times_ms, units, name=name, description=s.output.label)
        signal.annotate(output=name, element=s.output.element, nucleus=s.output.nucleus,
                        subtype=s.output.subtype, quantity=s.output.quantity, point=s.output.point,
                        index=s.output.index, **({"unit": kept} if kept else {}))

    signal_names = list(signals) if signals is not None else \
        [o.name for o in run.outputs("tabela") if o.quantity == "signals"]
    for name in signal_names:
        sig = run.signals(name)
        name = sig.output.name
        for column, values in sig.columns.items():
            units, kept = _quantity(sig.units[column])
            signal = add_signal(values, sig.times_ms, units, name=f"{name} {column}",
                                description=f"{sig.output.label}: {column}")
            signal.annotate(output=name, column=column, nucleus=sig.output.nucleus,
                            neuron_type=sig.output.subtype, index=sig.output.index,
                            **({"unit": kept} if kept else {}))
    return block


def _quantity(unit: str):
    """The quantities unit of a unit written by the engine, and the original when it has none."""
    import quantities as pq

    spelled = _UNITS.get(unit)
    if spelled is None:
        return pq.dimensionless, unit
    return pq.Quantity(1.0, spelled).units, ""
