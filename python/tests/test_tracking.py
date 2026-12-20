"""The reading of ``remoto threshold-tracking`` (issue #128); the command itself runs in test_engine.py."""

import math

import numpy as np
import pytest

from pyremoto import threshold_tracking
from pyremoto.tracking import _read

REPORT = {
    "kind": "MOTOR", "celsius": 34.0, "stepMs": 0.05, "testWidthMs": 1.0, "supramaximal": 3.0,
    "strengthDuration": [{"x": 0.2, "value": 2.2}, {"x": 1.0, "value": 1.0}],
    "electrotonus": [{"currentPercent": 40.0, "durationMs": 100.0, "points": [{"x": 0.0, "value": 40.1},
                                                                           {"x": 10.0, "value": 64.0}]}],
    "currentThreshold": [{"x": 50.0, "value": 55.0}, {"x": 0.0, "value": 0.0}],
    "recovery": [{"x": 2.0, "value": None}, {"x": 5.0, "value": -11.0}],
    "measures": [{"name": "superexcitability", "value": -10.6, "unit": "%", "how": "three intervals"},
                 {"name": "relativeRefractoryPeriod", "value": None, "unit": "ms", "how": "the crossing"}],
}


def test_the_report_becomes_curves_and_measures():
    t = _read(REPORT, "remoto-legacy-x")
    assert (t.axon, t.temperature_c, t.conditioning, t.engine) == ("motor", 34.0, 3.0, "remoto-legacy-x")
    np.testing.assert_array_equal(t.strength_duration[0], [0.2, 1.0])
    assert t.electrotonus[0].current_percent == 40 and t.electrotonus[0].reduction_percent[1] == 64
    assert np.isnan(t.recovery[1][0]) and t.recovery[1][1] == -11
    assert t.measures["superexcitability"] == -10.6 and t.units["superexcitability"] == "%"
    assert math.isnan(t.measures["relativeRefractoryPeriod"])


def test_an_axon_that_does_not_exist_is_refused_before_java():
    with pytest.raises(ValueError, match="motor"):
        threshold_tracking("autonomic")
