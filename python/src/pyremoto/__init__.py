"""pyremoto: ReMoto from Python.

Run scenarios of the ReMoto simulator, locally or on a server, read their results, export them
to Neo and to Neurodata Without Borders, read the exams of people (EDF, BDF and OTB+), sweep a
parameter, calibrate a descending command and measure a steady contraction as an experiment does:
its force, the spectrum of its EMG and the synchrony of its units; and decompose the high-density EMG
of a grid of electrodes into the discharges of its motor units, and make the EMG of such a grid over
a muscle of a run, whose true discharges are known.

>>> from pyremoto import Scenario, run_local, to_neo, write_nwb
>>> scenario = Scenario.load("legacy-soleus-contraction")    # a public scenario, or the path of a file
>>> run = run_local(scenario, "results/s17", duration_ms=500)
>>> block = to_neo(run)                  # needs the extra "neo"
>>> write_nwb(run, "s17.nwb")            # needs the extra "nwb"
"""

# The version of ReMoto, which scripts/deploy.sh sets with that of the poms: 4.10.0.dev0 is 4.10.0-SNAPSHOT.
__version__ = "4.12.0.dev0"

from .run import Neuron, Output, Run, Series, Signals, SpikeOutput  # noqa: E402
from .scenario import Scenario, Table  # noqa: E402
from .bundled import public_scenario_ids  # noqa: E402
from .execute import Client, RunFailed, run_local  # noqa: E402
from .sweep import sweep_local  # noqa: E402
from .calibrate import (Calibration, Trial, calibrate, common_modulation, rate_targets,  # noqa: E402
                        relative_error, set_descending_command)
from .maximal import (Contraction, MaximalContraction, maximal_contraction, measure_contraction,  # noqa: E402
                      set_constant_command)
from .analysis import (DE_FREITAS_NOTCHES_HZ, Coherence, DeltaF, EvokedResponse, JointImpedance, PowerLaw,  # noqa: E402
                       Recruitment, Spectrum, Steady, Synchrony, Trapezoid, TwoPointConduction, UnitStatistics,
                       cumulative_coherence,
                       delta_f, discharge_statistics, emg_periodogram, emg_spectrum,
                       evoked_response, parallel_cascade, population_synchrony, power_law, recruitment, steady,
                       trapezoid_phases, two_point_conduction)
from .mune import (CmapScan, IncrementalMune, Munix, StaircaseMune, cmap_scan, incremental_mune,  # noqa: E402
                   munix, staircase_mune)
from .decomposition import Agreement, Decomposition, agreement, decompose, rate_of_agreement  # noqa: E402
from .hdemg import GridEMG, grid_emg  # noqa: E402
from .neo_export import to_neo  # noqa: E402
from .exams import Annotation, Exam, read_edf, read_exam, read_otb  # noqa: E402
from .nwb_export import to_nwb, write_nwb  # noqa: E402
from .tracking import Electrotonus, ThresholdTracking, threshold_tracking  # noqa: E402
from .subject import DISEASE_SETTINGS, ExamProtocol, Subject, Visit, VisitRecord, run_seed, verify_visit  # noqa: E402

__all__ = [
    "Run", "Output", "Neuron", "SpikeOutput", "Series", "Signals",
    "Scenario", "Table", "public_scenario_ids", "run_local", "Client", "RunFailed",
    "sweep_local", "calibrate", "Calibration", "Trial", "rate_targets", "relative_error",
    "set_descending_command", "common_modulation",
    "maximal_contraction", "MaximalContraction", "measure_contraction", "Contraction", "set_constant_command",
    "steady", "Steady", "emg_spectrum", "emg_periodogram", "DE_FREITAS_NOTCHES_HZ", "Spectrum", "evoked_response", "EvokedResponse",
    "two_point_conduction", "TwoPointConduction",
    "discharge_statistics", "UnitStatistics", "trapezoid_phases", "Trapezoid", "recruitment", "Recruitment",
    "delta_f", "DeltaF",
    "population_synchrony", "Synchrony", "cumulative_coherence", "Coherence", "power_law", "PowerLaw",
    "parallel_cascade", "JointImpedance",
    "threshold_tracking", "ThresholdTracking", "Electrotonus",
    "Subject", "Visit", "ExamProtocol", "VisitRecord", "DISEASE_SETTINGS", "run_seed", "verify_visit",
    "cmap_scan", "CmapScan", "incremental_mune", "IncrementalMune", "staircase_mune", "StaircaseMune",
    "munix", "Munix",
    "decompose", "Decomposition", "agreement", "Agreement", "rate_of_agreement", "grid_emg", "GridEMG",
    "to_neo", "to_nwb", "write_nwb", "read_exam", "read_edf", "read_otb", "Exam", "Annotation", "__version__",
]
