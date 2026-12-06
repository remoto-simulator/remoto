"""pyremoto: ReMoto from Python.

Run scenarios of the ReMoto simulator, locally or on a server, read their results, export them
to Neo and to Neurodata Without Borders, sweep a parameter and calibrate a descending command.

>>> from pyremoto import Scenario, run_local, to_neo, write_nwb
>>> scenario = Scenario.load("scenarios/remoto-17-default-soleus-contraction.json")
>>> run = run_local(scenario, "results/s17", duration_ms=500)
>>> block = to_neo(run)                  # needs the extra "neo"
>>> write_nwb(run, "s17.nwb")            # needs the extra "nwb"
"""

__version__ = "0.2.0"

from .run import Neuron, Output, Run, Series, Signals, SpikeOutput  # noqa: E402
from .scenario import Scenario, Table  # noqa: E402
from .execute import Client, RunFailed, run_local  # noqa: E402
from .sweep import sweep_local  # noqa: E402
from .calibrate import (Calibration, Trial, calibrate, rate_targets, relative_error,  # noqa: E402
                        set_descending_command)
from .neo_export import to_neo  # noqa: E402
from .nwb_export import to_nwb, write_nwb  # noqa: E402

__all__ = [
    "Run", "Output", "Neuron", "SpikeOutput", "Series", "Signals",
    "Scenario", "Table", "run_local", "Client", "RunFailed",
    "sweep_local", "calibrate", "Calibration", "Trial", "rate_targets", "relative_error",
    "set_descending_command",
    "to_neo", "to_nwb", "write_nwb", "__version__",
]
