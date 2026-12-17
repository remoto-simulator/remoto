"""The H reflex and the M wave of the soleus against the width of the pulse (issues #98 and #148): the
people's side, with pyremoto.

Running this file measures, in the people, what sections 14 and 14.2 of ``MODEL-NOTES.md`` compare
with ``projectfr-h-reflex-m-wave`` and its variants, the numbers of the rows of the validity matrix
with Krenn, Gordineer and Stokic (2026): the maximal M wave, the chronaxies of the M wave and of the
H reflex, the threshold of the H reflex over that of the M wave against the width, Hmax/Mmax against
the width and the M wave at Hmax:

    python python/examples/h_reflex_pulse_width.py people --out results/h-reflex --krenn DIR

``people`` reads ``SourceData_SoleusEMG_PNS_TSS.csv`` from ``DIR`` (checked against
``datasets/krenn2026.md``) and writes ``people.json`` under ``--out``: the curves of each
participant, what the processing gives for each, the summary of the group and the people's numbers
of the rows of the matrix.

**The people.** Krenn, Gordineer and Stokic (2026; figshare 31946604, CC BY 4.0;
``datasets/krenn2026.md``): the EMG of the soleus of 12 participants lying supine, for single
pulses on the tibial nerve in the popliteal fossa (``PNS``) every 5 s, 60 intensities at each of
eight widths from 50 to 2000 µs. Only those responses are read; the spinal stimuli (``TSS``) of the
same file are not.

**The processing** is that of section 14, which follows the article (its sections 2.3.1 to 2.3.3)
where it can be followed without the eye of whoever analysed it:

- **the windows**, from the mean waveform of each participant over all widths: the M wave in the
  responses whose peak to peak from 4.5 to 22 ms is at least 0.9 of the largest; the H reflex in
  those whose M wave is under 0.3 of it, and whose peak to peak from the end of the M window plus
  1 ms to 55 ms is at least 0.8 of the largest of them. Each window runs from the largest absolute
  value of the mean waveform out to where its envelope (the largest absolute value within ±0.5 ms)
  falls below 10% of that value. The article chose the windows by eye;
- **the amplitudes**: the peak to peak in the window, mV;
- **the curve of each width**: the responses in order of intensity; the M wave fitted by the
  logistic ``A / (1 + exp(−(I − I50) / s))`` by least squares, ``Mmax`` = ``A``; ``Hmax`` the largest
  value of the median of three neighbouring stimuli; the M wave at Hmax, the logistic at the
  intensity of Hmax over ``A``;
- **the criterion**: half of the participant's Hmax, averaged over the widths, and in % of their
  Mmax averaged likewise;
- **the threshold** of each response at each width: the intensity where its non-decreasing
  (isotonic) fit first reaches the criterion, interpolated linearly; for the H reflex, on the rising
  branch up to the stimulus of Hmax. The article used logistic curves;
- **the strength–duration curves**: the Weiss curve ``S = Rh (1 + Cx / D)`` fitted to the thresholds
  by orthogonal distance, unweighted (``D`` in µs, ``S`` in mA), with ``Rh`` at least 0.8 times the
  threshold at the longest width that has one, as in the article; and the exponential of the
  threshold by charge of ReMoto, ``S = Rh / (1 − exp(−D / τ))``, by least squares of the relative
  error (where the threshold falls as 1/D up to 2000 µs, as the H reflex of one participant does,
  that curve has no finite τ, and only the median and the quartiles of τ are given);
- **the group**: means with the 95% interval of Student's t, as the article's Table 2; medians and
  quartiles of the 12 by ``statistics.quantiles`` with its default (exclusive) method, which is
  NumPy's ``"weibull"``: the order statistic at ``p (n + 1)``. A width where the H reflex never
  reaches the criterion is left out of the median of its ratio.

:func:`pyremoto.evoked_response` is not used: it measures the first phase of a response from its
baseline (``amp`` of the runner), where the article and section 14 measure the peak to peak in a
window, and its onset is where the response leaves the baseline by 5% of its largest distance, where
the windows here come from the envelope of the mean waveform. The measures are not the same.

The model's side of sections 14 and 14.2 is not run here.
"""

from __future__ import annotations

import argparse
import json
import math
import statistics
import sys
from pathlib import Path

import numpy as np
from scipy import optimize, special, stats

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto.datasets.krenn2026 import load_krenn2026  # noqa: E402

SOURCE = ("Krenn, Gordineer and Stokic (2026), figshare 10.6084/m9.figshare.31946604 (CC BY 4.0), "
          "SourceData_SoleusEMG_PNS_TSS.csv, the responses to the stimulus of the tibial nerve (PNS); "
          "datasets/krenn2026.md")
WIDTHS_US = (50, 100, 200, 300, 500, 700, 1000, 2000)
SEARCH_M_MS = (4.5, 22.0)     # where the M wave is looked for, ms after the pulse
SEARCH_H_END_MS = 55.0        # the H reflex, from the end of the M window plus 1 ms to here
ENVELOPE_FRACTION = 0.10      # a window ends where the envelope falls below this fraction of its peak
ENVELOPE_HALF_MS = 0.5        # the envelope: the largest absolute value within this of each sample
RHEOBASE_FLOOR = 0.8          # Rh >= this times the threshold at the longest width (the article)
#: Krenn et al. (2026), their Table 2: mean and 95% interval over the 12.
ARTICLE = {"M": {"rheobase_ma": [12.5, 8.9, 16.1], "chronaxie_us": [545, 488, 601]},
           "H": {"rheobase_ma": [6.7, 4.3, 9.1], "chronaxie_us": [874, 759, 990]}}


# ---------------------------------------------------------------------------- the responses


class Responses:
    """The responses of one participant to the stimulus of the nerve, on the grid of the file."""

    def __init__(self, recordings: list):
        grid = recordings[0].series["emg"].times_ms
        for r in recordings:
            if not np.array_equal(r.series["emg"].times_ms, grid):
                raise ValueError(f"{r.subject}: the responses are not on one grid of times")
        self.times = np.asarray(grid)
        self.step = float(self.times[1] - self.times[0])
        self.emg = np.array([r.series["emg"].values for r in recordings])        # mV
        self.width = np.array([r.info["pulse_width_us"] for r in recordings])
        self.intensity = np.array([r.info["intensity_ma"] for r in recordings])
        self.clock = np.array([r.info["real_time_s"] for r in recordings])

    def index(self, t_ms: float) -> int:
        return int(round((t_ms - self.times[0]) / self.step))

    def p2p(self, rows, lo_ms: float, hi_ms: float) -> np.ndarray:
        """The peak to peak of the responses ``rows`` from ``lo_ms`` to ``hi_ms``, both included."""
        i = max(0, self.index(lo_ms))
        j = min(self.times.size - 1, self.index(hi_ms))
        w = self.emg[rows, i:j + 1]
        return w.max(axis=1) - w.min(axis=1)


def window_of_shape(r: Responses, trace: np.ndarray, lo_ms: float, hi_ms: float, lowest_ms: float) -> tuple:
    """The window around the largest |trace| from ``lo_ms`` to ``hi_ms``: out to where the envelope
    falls below :data:`ENVELOPE_FRACTION` of it, not before ``lowest_ms``. (start, end, peak), ms."""
    i0, i1 = r.index(lo_ms), r.index(hi_ms)
    k = int(round(ENVELOPE_HALF_MS / r.step))
    a = np.abs(trace)
    n = a.size
    env = np.array([a[max(0, i - k):min(n, i + k + 1)].max() for i in range(n)])
    peak = i0 + int(np.argmax(a[i0:i1 + 1]))
    cut = ENVELOPE_FRACTION * a[peak]
    start, floor = peak, r.index(lowest_ms)
    while start > floor and env[start - 1] >= cut:
        start -= 1
    end = peak
    while end < n - 1 and env[end + 1] >= cut:
        end += 1
    return float(r.times[start]), float(r.times[end]), float(r.times[peak])


def windows(r: Responses) -> dict:
    """The windows of the M wave and of the H reflex of one participant, from all their responses."""
    every = np.arange(r.emg.shape[0])
    m = r.p2p(every, *SEARCH_M_MS)
    big = every[m >= 0.9 * m.max()]
    m_lo, m_hi, m_peak = window_of_shape(r, r.emg[big].mean(axis=0), *SEARCH_M_MS, SEARCH_M_MS[0])
    small = every[m < 0.3 * m.max()]   # the H reflex where the M wave is small, so that its tail stays out
    h = r.p2p(small, m_hi + 1.0, SEARCH_H_END_MS)
    reflex = small[h >= 0.8 * h.max()]
    h_lo, h_hi, h_peak = window_of_shape(r, r.emg[reflex].mean(axis=0), m_hi + 1.0, SEARCH_H_END_MS, m_hi)
    return {"M": [m_lo, m_hi], "M_peak_ms": m_peak, "M_responses": int(big.size),
            "H": [h_lo, h_hi], "H_peak_ms": h_peak, "H_responses": int(reflex.size)}


# ---------------------------------------------------------------------------- the curves


def logistic(x, a, x0, s):
    return a * special.expit((np.asarray(x, dtype=float) - x0) / s)


def fit_logistic(x: np.ndarray, y: np.ndarray) -> tuple[float, float, float]:
    """(A, I50, s) of the logistic through the points, by least squares (Levenberg–Marquardt)."""
    a0 = float(y.max())
    order = np.argsort(x, kind="stable")
    x0 = next((float(x[i]) for i in order if y[i] >= a0 / 2), float(x[order[order.size // 2]]))
    s0 = (float(x.max()) - float(x.min())) / 10 or 1.0
    p, _ = optimize.curve_fit(logistic, x, y, p0=[a0, x0, s0], method="lm", maxfev=20000,
                              ftol=1e-14, xtol=1e-14, gtol=0.0)
    return float(p[0]), float(p[1]), abs(float(p[2]))


def curve(x: np.ndarray, m: np.ndarray, h: np.ndarray) -> dict:
    """The recruitment curve of one width: the M wave and the H reflex (mV) by intensity (in order)."""
    a, x0, s = fit_logistic(x, m)
    hs = np.array([np.median(h[max(0, i - 1):i + 2]) for i in range(h.size)])
    ipeak = int(np.argmax(hs))
    return {"intensity_ma": x.tolist(), "M_mv": m.tolist(), "H_mv": h.tolist(), "M_logistic": [a, x0, s],
            "Mmax_mv": a, "Hmax_mv": float(hs[ipeak]), "Hmax_index": ipeak, "Hmax_intensity_ma": float(x[ipeak]),
            "Hmax_Mmax": float(hs[ipeak]) / a, "M_at_Hmax_pct": 100.0 * float(logistic(x[ipeak], a, x0, s)) / a}


def crossing(x, y, criterion: float) -> float | None:
    """The first intensity where the non-decreasing fit of ``y`` reaches ``criterion``, interpolated;
    ``None`` if it never does; the first intensity if it starts above."""
    iso = optimize.isotonic_regression(np.asarray(y, dtype=float), increasing=True).x
    above = np.flatnonzero(iso >= criterion)
    if above.size == 0:
        return None
    i = int(above[0])
    if i == 0:
        return float(x[0])
    return float(x[i - 1] + (criterion - iso[i - 1]) * (x[i] - x[i - 1]) / (iso[i] - iso[i - 1]))


# ---------------------------------------------------------------------------- strength and duration


def weiss(d, rh, cx):
    return rh * (1.0 + cx / np.asarray(d, dtype=float))


def _relative_error(model, ds, ss) -> float:
    return float(np.sqrt(np.mean((model / ss - 1.0) ** 2)))


def fit_weiss_relative(ds: np.ndarray, ss: np.ndarray) -> tuple[float, float, float]:
    """(Rh, Cx, error) of the Weiss curve by least squares of the relative error, unconstrained, from
    the line ``S = Rh + Rh Cx / D``."""
    b, a = np.polyfit(1.0 / ds, ss, 1)
    rh0 = max(a, ss.min() * 0.5)
    cx0 = max(b / rh0, ds.min() * 0.1)
    p = optimize.least_squares(lambda p: weiss(ds, *p) / ss - 1.0, [rh0, cx0], method="lm",
                               xtol=1e-15, ftol=1e-15, gtol=1e-15, max_nfev=20000).x
    return float(p[0]), float(p[1]), _relative_error(weiss(ds, *p), ds, ss)


def _orthogonal_sq(rh: float, cx: float, d: float, s: float) -> float:
    """The squared distance from (d, s) to the Weiss curve, in the raw units: the stationary points
    of ``(x − d)² + (Rh + a/x − s)²``, ``a = Rh Cx``, are the roots of
    ``x⁴ − d x³ − a (Rh − s) x − a²``."""
    a = rh * cx
    best = (rh + a / d - s) ** 2
    for root in np.roots([1.0, -d, 0.0, -a * (rh - s), -a * a]):
        x = root.real
        if x > 0 and abs(root.imag) <= 1e-7 * max(1.0, abs(root)):
            best = min(best, (x - d) ** 2 + (rh + a / x - s) ** 2)
    return best


def fit_weiss_orthogonal(ds: np.ndarray, ss: np.ndarray) -> tuple[float, float, float]:
    """(Rh, Cx, relative error) of the Weiss curve as the article fits it: orthogonal distance,
    unweighted, ``Rh, Cx >= 0`` and ``Rh >=`` :data:`RHEOBASE_FLOOR` times the threshold at the
    longest width. Nelder–Mead from the relative fit and from four chronaxies, the best kept."""
    floor = RHEOBASE_FLOOR * float(ss[np.argmax(ds)])

    def proj(p):
        return max(p[0], floor), max(p[1], 0.0)

    def cost(p):
        rh, cx = proj(p)
        return sum(_orthogonal_sq(rh, cx, d, s) for d, s in zip(ds, ss))

    rh0, cx0, _ = fit_weiss_relative(ds, ss)
    best = None
    for r0, c0 in [proj([rh0, cx0])] + [(max(floor, 1e-9), c) for c in (100.0, 300.0, 1000.0, 3000.0)]:
        c0 = min(max(c0, 1.0), 1e5)
        simplex = [[r0, c0], [r0 + 0.1 * r0 + 0.01, c0], [r0, c0 + 0.1 * c0 + 1.0]]
        res = optimize.minimize(cost, [r0, c0], method="Nelder-Mead",
                                options={"initial_simplex": simplex, "xatol": 1e-9, "fatol": 1e-13,
                                         "maxiter": 20000, "maxfev": 40000})
        if best is None or res.fun < best.fun:
            best = res
    rh, cx = proj(best.x)
    return rh, cx, _relative_error(weiss(ds, rh, cx), ds, ss)


def fit_exponential(ds: np.ndarray, ss: np.ndarray) -> tuple[float, float, float]:
    """(Rh, τ, relative error) of ``S = Rh / (1 − exp(−D / τ))``, the threshold by charge of ReMoto."""
    def model(p):
        return p[0] / -np.expm1(-ds / p[1])
    p = optimize.least_squares(lambda p: model(p) / ss - 1.0, [ss.min(), float(np.sort(ds)[ds.size // 2])],
                               method="lm", xtol=1e-15, ftol=1e-15, gtol=1e-15, max_nfev=20000).x
    return float(p[0]), abs(float(p[1])), _relative_error(model(p), ds, ss)


def strength_duration(thresholds: dict) -> dict:
    """The fits of the strength–duration curve to the thresholds of the widths that have one."""
    pairs = [(int(w), s) for w, s in thresholds.items() if s is not None and s > 0]
    ds = np.array([w for w, _ in pairs], dtype=float)
    ss = np.array([s for _, s in pairs], dtype=float)
    rh, cx, e = fit_weiss_orthogonal(ds, ss)
    out = {"widths": len(pairs), "weiss_article": {"rheobase_ma": rh, "chronaxie_us": cx, "relative_error": e}}
    rh, cx, e = fit_weiss_relative(ds, ss)
    out["weiss_relative"] = {"rheobase_ma": rh, "chronaxie_us": cx, "relative_error": e}
    rh, tau, e = fit_exponential(ds, ss)
    # where the threshold falls as 1/D up to the longest width, the exponential has no finite τ: the
    # fit stops anywhere far beyond the widths, and only its rank among the participants means anything
    out["exponential"] = {"rheobase_ma": rh, "tau_us": tau, "chronaxie_us": tau * math.log(2), "relative_error": e,
                          "unbounded": bool(tau > 100.0 * ds.max())}
    return out


def analyse(curves: dict) -> dict:
    """The criterion, the thresholds and the strength–duration curves of one participant (or of a
    model, whose curves come the same way): ``curves`` is ``{width_us: curve(...)}``."""
    criterion = 0.5 * float(np.mean([c["Hmax_mv"] for c in curves.values()]))
    mmax = float(np.mean([c["Mmax_mv"] for c in curves.values()]))
    thresholds = {"M": {}, "H": {}}
    for w, c in curves.items():
        x, top = c["intensity_ma"], c["Hmax_index"]
        thresholds["M"][str(w)] = crossing(x, c["M_mv"], criterion)
        thresholds["H"][str(w)] = crossing(x[:top + 1], c["H_mv"][:top + 1], criterion)
    return {"criterion_mv": criterion, "criterion_pct_Mmax": 100.0 * criterion / mmax, "thresholds_ma": thresholds,
            "strength_duration": {k: strength_duration(thresholds[k]) for k in ("M", "H")},
            "curves": {str(w): c for w, c in curves.items()}}


def participant(recordings: list) -> dict:
    r = Responses(recordings)
    win = windows(r)
    curves = {}
    for w in WIDTHS_US:
        rows = np.flatnonzero(r.width == w)
        rows = rows[np.lexsort((r.clock[rows], r.intensity[rows]))]
        curves[w] = curve(r.intensity[rows], r.p2p(rows, *win["M"]), r.p2p(rows, *win["H"]))
    return {"windows_ms": win, **analyse(curves)}


# ---------------------------------------------------------------------------- the group


def mean_ci(values) -> dict:
    """The mean, the 95% interval of Student's t and the SD over the participants."""
    v = np.asarray(values, dtype=float)
    n = v.size
    sd = float(v.std(ddof=1))
    half = float(stats.t.ppf(0.975, n - 1)) * sd / math.sqrt(n)
    return {"n": n, "mean": float(v.mean()), "ci95": [float(v.mean()) - half, float(v.mean()) + half], "sd": sd}


def median_quartiles(values) -> dict:
    """The median and the quartiles of ``statistics.quantiles`` (exclusive), over the values given."""
    v = [float(x) for x in values if x is not None and math.isfinite(x)]
    q = statistics.quantiles(v, n=4)
    return {"n": len(v), "median": statistics.median(v), "q1": q[0], "q3": q[2]}


def ratio(thresholds: dict, w: str) -> float | None:
    h, m = thresholds["H"][w], thresholds["M"][w]
    return None if h is None or m is None else h / m


def group(people: dict) -> dict:
    P = list(people.values())
    out: dict = {"participants": len(P)}
    for k in ("M", "H"):
        out[f"window_{k}_ms"] = {"start": mean_ci([p["windows_ms"][k][0] for p in P]),
                                 "end": mean_ci([p["windows_ms"][k][1] for p in P])}
    out["criterion_mv"] = mean_ci([p["criterion_mv"] for p in P])
    out["criterion_pct_Mmax"] = {**mean_ci([p["criterion_pct_Mmax"] for p in P]),
                                 "quartiles": median_quartiles(p["criterion_pct_Mmax"] for p in P)}
    out["strength_duration"] = {}
    for k in ("M", "H"):
        sd = [p["strength_duration"][k] for p in P]
        out["strength_duration"][k] = {
            "weiss_article": {c: {**mean_ci([s["weiss_article"][c] for s in sd]),
                                  "quartiles": median_quartiles(s["weiss_article"][c] for s in sd)}
                              for c in ("rheobase_ma", "chronaxie_us")},
            # no mean of τ: a participant whose threshold falls as 1/D has none (see strength_duration)
            "exponential": {"tau_us": {"quartiles": median_quartiles(s["exponential"]["tau_us"] for s in sd)},
                            "unbounded": sum(s["exponential"]["unbounded"] for s in sd)},
            "weiss_relative_rheobase_below_half_the_threshold_at_2000_us": sum(
                s["weiss_relative"]["rheobase_ma"] < 0.5 * p["thresholds_ma"][k]["2000"]
                for s, p in zip(sd, P) if p["thresholds_ma"][k]["2000"] is not None),
        }
    sdg = out["strength_duration"]
    rheobase = {k: sdg[k]["weiss_article"]["rheobase_ma"]["mean"] for k in ("M", "H")}
    tau = {k: sdg[k]["exponential"]["tau_us"]["quartiles"]["median"] for k in ("M", "H")}
    out["H_over_M"] = {"rheobase_of_the_means": rheobase["H"] / rheobase["M"], "tau_of_the_medians": tau["H"] / tau["M"]}
    out["by_width"] = {}
    for w in map(str, WIDTHS_US):
        out["by_width"][w] = {
            "H_threshold_over_M_threshold": median_quartiles(ratio(p["thresholds_ma"], w) for p in P),
            "Hmax_Mmax": median_quartiles(p["curves"][w]["Hmax_Mmax"] for p in P),
            "M_at_Hmax_pct": median_quartiles(p["curves"][w]["M_at_Hmax_pct"] for p in P),
            "Mmax_mv": median_quartiles(p["curves"][w]["Mmax_mv"] for p in P),
            "Hmax_mv": median_quartiles(p["curves"][w]["Hmax_mv"] for p in P),
        }
    return out


def _span(g: dict, measure: str, key: str, digits: int) -> str:
    v = [g["by_width"][str(w)][measure][key] for w in WIDTHS_US]
    return f"{min(v):.{digits}f} to {max(v):.{digits}f}"


def _mq(d: dict, digits: int = 0) -> str:
    return f"{d['median']:.{digits}f} (quartiles {d['q1']:.{digits}f} to {d['q3']:.{digits}f})"


def _mci(d: dict, digits: int = 0) -> str:
    return f"{d['mean']:.{digits}f} [{d['ci95'][0]:.{digits}f}, {d['ci95'][1]:.{digits}f}]"


def matrix_rows(g: dict) -> list[dict]:
    """The people's numbers of the rows of the matrix with Krenn et al., as the matrix writes them."""
    bw = g["by_width"]
    sd = g["strength_duration"]
    per_width = {w: {"ratio": bw[str(w)]["H_threshold_over_M_threshold"], "Hmax_Mmax": bw[str(w)]["Hmax_Mmax"],
                     "M_at_Hmax_pct": bw[str(w)]["M_at_Hmax_pct"], "Mmax_mv": bw[str(w)]["Mmax_mv"]}
                 for w in WIDTHS_US}
    return [
        {"row": "Maximal M wave of the soleus, peak to peak", "sections": "14 and 14.2",
         "number": f"medians of {_span(g, 'Mmax_mv', 'median', 1)} mV over the widths "
                   f"({bw['50']['Mmax_mv']['median']:.1f} at 50 µs, {bw['2000']['Mmax_mv']['median']:.1f} at 2000 µs); "
                   f"quartiles from "
                   f"{min(bw[str(w)]['Mmax_mv']['q1'] for w in WIDTHS_US):.1f} to "
                   f"{max(bw[str(w)]['Mmax_mv']['q3'] for w in WIDTHS_US):.1f} mV"},
        {"row": "Chronaxie of the M wave", "sections": "14 and 14.2",
         "number": f"{_mci(sd['M']['weiss_article']['chronaxie_us'])} µs (mean [95% CI]); median "
                   f"{_mq(sd['M']['weiss_article']['chronaxie_us']['quartiles'])} µs; the article: 545 [488, 601]"},
        {"row": "Chronaxie of the H reflex", "sections": "14 and 14.2",
         "number": f"{_mci(sd['H']['weiss_article']['chronaxie_us'])} µs (mean [95% CI]); median "
                   f"{_mq(sd['H']['weiss_article']['chronaxie_us']['quartiles'])} µs; the article: 874 [759, 990]"},
        {"row": "Threshold of the H reflex over that of the M wave, against the width of the pulse",
         "sections": "14 and 14.2",
         "number": f"medians of {_span(g, 'H_threshold_over_M_threshold', 'median', 2)} over the widths "
                   f"({bw['50']['H_threshold_over_M_threshold']['median']:.2f} at 50 µs, "
                   f"{bw['2000']['H_threshold_over_M_threshold']['median']:.2f} at 2000 µs)"},
        {"row": "Hmax/Mmax against the width of the pulse", "sections": "14 and 14.2",
         "number": f"medians of {_span(g, 'Hmax_Mmax', 'median', 2)} over the widths"},
        {"row": "M wave at Hmax, against the width of the pulse", "sections": "14.2",
         "number": f"medians of {_span(g, 'M_at_Hmax_pct', 'median', 0)}% of Mmax over the widths"},
        {"row": "(the eight widths)", "sections": "14 and 14.2", "by_width": per_width},
    ]


def people(args) -> None:
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)
    by_subject: dict[str, list] = {}
    for rec in load_krenn2026(args.krenn, stimuli=["PNS"], check=args.check):
        by_subject.setdefault(rec.subject, []).append(rec)
    results = {s: participant(recs) for s, recs in sorted(by_subject.items())}
    g = group(results)
    out = {
        "source": SOURCE,
        "condition": "the soleus, single pulses on the tibial nerve every 5 s, 60 intensities at each of eight widths "
                     "from 50 to 2000 µs, 12 participants; the processing of MODEL-NOTES section 14 (see the "
                     "docstring of this file)",
        "article_table_2": ARTICLE,
        "group": g,
        "matrix": matrix_rows(g),
        "participants": results,
    }
    path = folder / "people.json"
    path.write_text(json.dumps(out, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
    print(path)
    for k in ("M", "H"):
        w = g[f"window_{k}_ms"]
        print(f"window {k}: {w['start']['mean']:.1f} to {w['end']['mean']:.1f} ms (means)")
    print(f"criterion: {g['criterion_mv']['mean']:.2f} mV, {g['criterion_pct_Mmax']['mean']:.1f}% of Mmax (means); "
          f"{_mq(g['criterion_pct_Mmax']['quartiles'], 1)}% (median)")
    for k in ("M", "H"):
        sd = g["strength_duration"][k]
        print(f"{k}: rheobase {_mci(sd['weiss_article']['rheobase_ma'], 1)} mA, chronaxie "
              f"{_mci(sd['weiss_article']['chronaxie_us'])} µs; median chronaxie "
              f"{_mq(sd['weiss_article']['chronaxie_us']['quartiles'])}; τ "
              f"{_mq(sd['exponential']['tau_us']['quartiles'])} µs")
    print(f"H over M: the mean rheobases {g['H_over_M']['rheobase_of_the_means']:.2f}, the median τ "
          f"{g['H_over_M']['tau_of_the_medians']:.2f}")
    print("width  H/M threshold        Hmax/Mmax            M at Hmax (%)     Mmax (mV)")
    for w in WIDTHS_US:
        b = g["by_width"][str(w)]
        print(f"{w:5d}  {_mq(b['H_threshold_over_M_threshold'], 2):20s} {_mq(b['Hmax_Mmax'], 2):20s} "
              f"{_mq(b['M_at_Hmax_pct']):17s} {_mq(b['Mmax_mv'], 1)}")


def main(argv: list[str] | None = None) -> None:
    if hasattr(sys.stdout, "reconfigure"):  # Δ, τ and µ on a console that has no code for them
        sys.stdout.reconfigure(errors="replace")
    p = argparse.ArgumentParser(description=" ".join(__doc__.split("\n\n")[0].split()))
    sub = p.add_subparsers(dest="command", required=True)
    pp = sub.add_parser("people", help="process the responses of Krenn et al. (2026) and write people.json")
    pp.add_argument("--out", required=True, help="the folder of the results")
    pp.add_argument("--krenn", required=True, help="the folder where krenn2026 was downloaded")
    pp.add_argument("--check", default="hash", choices=("hash", "size", "none"),
                    help="how the file is checked against the record")
    args = p.parse_args(argv)
    if args.command == "people":
        people(args)


if __name__ == "__main__":
    main()
