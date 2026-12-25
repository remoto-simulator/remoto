"""A run as a Neurodata Without Borders file (https://nwb.org), next to recorded data.

The file holds:

* the **units table**: one row per neuron and per point of recording (soma, terminal, stimulus
  point), every neuron of the group included, with its spike times in seconds and the columns
  ``output``, ``nucleus``, ``category``, ``neuron_type``, ``neuron_name``, ``neuron_index`` and
  ``recording_point``;
* one :class:`pynwb.TimeSeries` per time series of the run, with the values as the engine wrote
  them and the factor to SI units in ``conversion``: the biomechanical ones (force, EMG, joint
  angle, ...) in the processing module ``behavior``, the neural ones (the mean interval of a
  tract) in ``misc``;
* in ``misc`` as well, one TimeSeries per column of the stored signals of a neuron (Vs, Vd and
  the conductances);
* the ``rate`` of each TimeSeries is that of its own times: the engine keeps some series at every
  integration step and thins others to about 20 kHz. One whose times are not evenly spaced (the mean
  interval of a tract with Gaussian intervals, one sample per interval drawn) has ``timestamps``;
* the provenance: the seed, the engine version and the hash of the scenario in ``notes``, and the
  scenario itself, in full, in ``protocol``.

Everything in it is simulated: ``data_collection`` says so, with the engine version, and the
subject is the model, not a person. The resolution of the spike times is the integration step:
two spikes of one source in the same step can share a time.
"""

from __future__ import annotations

import json
import re
import uuid
from datetime import datetime, timezone
from pathlib import Path
from typing import Iterable

from . import __version__
from .run import Run, sampling_interval_ms

__all__ = ["to_nwb", "write_nwb"]

# unit written by the engine -> (unit in NWB, factor to that unit)
_SI = {
    "mV": ("volts", 1e-3), "N": ("newtons", 1.0), "N.m": ("newton meters", 1.0),
    "m": ("meters", 1.0), "mm": ("meters", 1e-3), "m/s": ("meters/second", 1.0),
    "m/s^2": ("meters/second^2", 1.0), "ms": ("seconds", 1e-3), "Hz": ("hertz", 1.0),
    "nS": ("siemens", 1e-9), "uS": ("siemens", 1e-6), "nA": ("amperes", 1e-9),
    "graus": ("degrees", 1.0), "graus/s": ("degrees/second", 1.0), "% CVM": ("percent of MVC", 1.0),
}


def to_nwb(run: Run, *, spikes: Iterable[str] | None = None, series: Iterable[str] | None = None,
           signals: Iterable[str] | None = None, session_start_time: datetime | None = None,
           **nwbfile_kwargs):
    """The run as a :class:`pynwb.NWBFile` (in memory; :func:`write_nwb` writes it).

    ``spikes``, ``series`` and ``signals`` choose outputs by name, as in :func:`pyremoto.to_neo`.
    The session starts when the run started, unless ``session_start_time`` says otherwise.
    Other keyword arguments go to :class:`pynwb.NWBFile` (``experimenter``, ``institution``,
    ``lab``, ``subject``, ...). The file passes the schema validation of pynwb as it is; the NWB
    Inspector still asks for an experimenter, an institution and the age of the subject, which a
    simulation does not have and which DANDI asks for: pass them here when depositing.
    """
    import numpy as np
    from pynwb import NWBFile, TimeSeries
    from pynwb.file import Subject
    from pynwb.misc import Units

    prov = run.provenance()
    start = session_start_time or _parse_time(run.manifest.get("startedAt")) or datetime.now(timezone.utc)
    nwb = NWBFile(
        session_description=f"ReMoto simulation of the scenario '{run.scenario_name}'",
        identifier=run.run_id or str(uuid.uuid4()),
        session_start_time=start,
        experiment_description=run.scenario.get("description") or run.scenario_name,
        data_collection=f"Simulated with ReMoto, engine {run.engine_version}; no data was recorded.",
        notes=json.dumps(prov, ensure_ascii=False),
        protocol=json.dumps(run.scenario, ensure_ascii=False),
        keywords=["simulation", "ReMoto", "spinal cord", "motor units"],
        source_script=f"ReMoto, exported by pyremoto {__version__}",
        source_script_file_name="pyremoto",
        subject=nwbfile_kwargs.pop("subject", None) or Subject(
            subject_id="remoto-model", species="Homo sapiens", sex="U",
            description="No subject: the data are simulated by ReMoto, a model of the human spinal "
                        "cord circuits and ankle muscles."),
        **nwbfile_kwargs,
    )
    modules: dict[str, object] = {}

    def module(name: str, description: str):
        if name not in modules:
            modules[name] = nwb.create_processing_module(name, description)
        return modules[name]

    def sampling(times_ms) -> dict[str, object]:
        """When the samples were taken, in seconds: the start and the rate, or every time."""
        interval = sampling_interval_ms(times_ms, run.step_ms)
        if interval is None:
            return {"timestamps": times_ms * 1e-3}
        return {"starting_time": float(times_ms[0]) * 1e-3 if len(times_ms) else 0.0,
                "rate": 1.0 / (interval * 1e-3)}

    spike_names = list(spikes) if spikes is not None else [o.name for o in run.outputs("disparos")]
    if spike_names:
        nwb.units = Units(name="units", description="Spikes of the simulated neurons, one row per neuron "
                                                    "and point of recording", resolution=run.step_ms * 1e-3)
        for column, description in (
                ("output", "the ReMoto output the spikes come from"),
                ("nucleus", "motor nucleus, interneuron side (IN_ext, IN_flex) or DT for descending tracts"),
                ("category", "MN motoneuron, AF afferent, IN interneuron, TR descending tract, Noise"),
                ("neuron_type", "S, FR, FF, Ia, II, Ib, IaIn, IbIn, gII, RC, or the name of a tract"),
                ("neuron_name", "the name of the neuron in ReMoto"),
                ("neuron_index", "the number of the neuron in the files of the run"),
                ("recording_point", "where the spikes were taken: soma, terminal or stimulus point")):
            nwb.add_unit_column(name=column, description=description)
        interval = [[0.0, run.duration_ms * 1e-3]]
        for name in spike_names:
            out = run.spikes(name)
            name = out.output.name  # that of the file, whichever was asked for
            for neuron, times in zip(out.neurons, out.trains):
                nwb.add_unit(spike_times=np.asarray(times, dtype=float) * 1e-3, obs_intervals=interval,
                             output=name, nucleus=neuron.nucleus, category=neuron.category,
                             neuron_type=neuron.type, neuron_name=neuron.name,
                             neuron_index=neuron.index, recording_point=out.output.point or "")

    series_names = list(series) if series is not None else [o.name for o in run.outputs("serie")]
    for name in series_names:
        s = run.series(name)
        name = s.output.name
        unit, factor = _SI.get(s.unit, (s.unit or "n.a.", 1.0))
        if s.output.group == "biomecanico":
            target = module("behavior", "Biomechanical outputs of the ReMoto run: force, EMG, joint")
        else:
            target = module("misc", "Other outputs of the ReMoto run")
        target.add(TimeSeries(name=name, data=s.values, unit=unit, conversion=factor,
                              description=s.output.label, comments=f"unit in the run: {s.unit or 'none'}",
                              **sampling(s.times_ms)))

    signal_names = list(signals) if signals is not None else \
        [o.name for o in run.outputs("tabela") if o.quantity == "signals"]
    for name in signal_names:
        sig = run.signals(name)
        name = sig.output.name
        when = sampling(sig.times_ms)
        target = module("misc", "Other outputs of the ReMoto run")
        for column, values in sig.columns.items():
            unit, factor = _SI.get(sig.units[column], (sig.units[column] or "n.a.", 1.0))
            target.add(TimeSeries(name=f"{name}_{_safe(column)}", data=values, unit=unit,
                                  conversion=factor, description=f"{sig.output.label}: {column}",
                                  comments=f"unit in the run: {sig.units[column] or 'none'}", **when))
    return nwb


def write_nwb(run: Run, path: str | Path, **kw) -> Path:
    """Writes the run to an NWB file (HDF5) and returns its path."""
    from pynwb import NWBHDF5IO

    path = Path(path)
    with NWBHDF5IO(str(path), "w") as io:
        io.write(to_nwb(run, **kw))
    return path


def _parse_time(text: str | None) -> datetime | None:
    if not text:
        return None
    # Java writes up to nine digits of fraction, Python before 3.11 reads at most six
    text = re.sub(r"(\.\d{6})\d+", r"\1", text.replace("Z", "+00:00"))
    try:
        value = datetime.fromisoformat(text)
    except ValueError:
        return None
    return value if value.tzinfo else value.replace(tzinfo=timezone.utc)


def _safe(column: str) -> str:
    """NWB names cannot hold a slash."""
    return column.replace("/", "_")
