"""Readers of the public datasets of ``datasets/`` (issue #142): one function per record.

Each reader takes the folder where the dataset was downloaded, laid out as its source lays it out,
checks the files it needs against the record (their size and hash) and says which is missing or
changed, and returns the recordings in the objects of a run (:class:`Recording`, with a
:class:`~pyremoto.SpikeOutput` and :class:`~pyremoto.Series`), so that the measures of pyremoto
read a dataset as they read a run. Nothing is downloaded and nothing is extracted: the zips are
read in place.

>>> from pyremoto import datasets, cumulative_coherence
>>> print(datasets.verify("hug2021jap", "data/hug2021jap", ["Raw_S1_to_S6.zip"]))
>>> for rec in datasets.load_hug2021("data/hug2021jap", subjects=[1], conditions=["10% MVC"]):
...     print(rec.muscle, len(rec.spikes.trains), rec.rate_hz)

The readers need SciPy for the MAT files and h5py for those of MAT v7.3: the extra ``datasets``
(``pip install "./python[datasets]"``).
"""

from .registry import FileEntry, Record, record, records
from .files import (DatasetError, DatasetFolder, FileCheck, Verification, load_mat, load_npy, number,
                    read_csv_table, read_xlsx, verify)
from .recording import Recording
from .ankleimage2024 import load_ankleimage2024
from .avrillon2024 import Grids, load_avrillon2024, load_avrillon2024_grids
from .blum2017 import load_blum2017
from .blum2020 import load_blum2020
from .bradford2023 import load_bradford2023
from .caillet2023 import load_caillet2023
from .crouzier import CrouzierSubject, load_crouzier
from .defreitas2024 import load_defreitas2024
from .hug2021jap import load_hug2021
from .krenn2026 import load_krenn2026
from .osf_3maut import MotorUnit3maut, load_osf_3maut
from .vantveld2021 import load_vantveld2021a, load_vantveld2021b

__all__ = ["FileEntry", "Record", "record", "records", "DatasetError", "DatasetFolder", "FileCheck",
           "Verification", "verify", "load_mat", "load_npy", "number", "read_csv_table", "read_xlsx",
           "Recording", "load_ankleimage2024", "load_avrillon2024", "load_avrillon2024_grids", "Grids", "load_blum2017", "load_blum2020",
           "load_bradford2023", "load_caillet2023", "CrouzierSubject", "load_crouzier", "load_defreitas2024",
           "load_hug2021", "load_krenn2026", "MotorUnit3maut", "load_osf_3maut", "load_vantveld2021a",
           "load_vantveld2021b"]
