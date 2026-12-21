"""The decomposition of high-density surface EMG into the discharges of motor units (issue #116).

Several open datasets give only the raw EMG of grids of electrodes, and those that give discharges
used different programs. This module decomposes the EMG of one grid with one method, the same for the
data of people and for the EMG that ReMoto may one day simulate, so that both go through the same
processing ("The decomposition of high-density EMG" in MODEL-NOTES.md).

The method is the convolutive blind source separation of Negro, Muceli, Castronovo, Holobar and
Farina (2016, J Neural Eng 13:026027, doi:10.1088/1741-2560/13/2/026027), the method of MUedit
(Avrillon, Hug, Baker, Gibbs and Farina, 2024, J Electromyogr Kinesiol 77:102886,
doi:10.1016/j.jelekin.2024.102886), written here from the description of the method, not from the code
of MUedit, whose repository declares the GPL-3.0 license (pyremoto is MIT). Its settings default to those that MUedit stored with the files of Avrillon et al. (2024,
eLife 13:RP97085): 1000 extended channels, 200 iterations, the contrast function ``log cosh`` and a
silhouette of at least 0.88. The steps:

1. **Filter** each channel, a zero-phase Butterworth band-pass of 20 to 500 Hz of order 2 (this
   module's choice), and keep the samples of the window to decompose.
2. **Extend** the channels with ``R - 1`` delayed copies of each, ``R`` the extended channels over the
   channels, rounded (16 for a grid of 64), so that the convolutive mixture becomes instantaneous.
3. **Whiten** the extended channels: the eigenvectors of their covariance, each scaled by one over
   the square root of its eigenvalue, those whose eigenvalue is below the mean of the smaller half
   left out (the regularisation of Negro et al.).
4. **Find one source per iteration**, from the instant of largest activity (the sum of the squares
   of the whitened channels) not yet used: the fixed-point iteration of FastICA with ``log cosh``,
   the separation vector kept orthogonal to those of the iterations before (deflation), until it
   changes by less than ``tolerance``. The sign is that whose source has a positive skewness.
5. **Detect the discharges**: the peaks of ``s |s|``, ``s`` the source, at least 20 ms apart,
   split in two classes by their height (k-means); the higher class are the discharges.
6. **Refine** the separation vector as the mean of the whitened channels at the discharges, as long as
   that lowers the coefficient of variation (CoV) of the intervals between discharges.
7. **Keep** the unit when the silhouette (SIL) of the two classes reaches ``sil_threshold``.
8. **Remove the duplicates**: of two units that share ``duplicates_threshold`` of the discharges of the
   one with fewer (within one sample, at the best lag of up to ``max_lag_ms``), the one with the lower
   CoV stays.

**The lag.** Two decompositions of one unit can mark its discharges at different points of its
motor unit action potential (MUAP): a reference made from the onsets, or a separation vector that
took a delayed copy of the channels. So two trains are compared at the lag that gives the most common
discharges, of up to 15 ms either way (``max_lag_ms``, the span of a MUAP; 31 samples at 2048 Hz), and
of the lags that give the most, at the one where they are closest. Between this module and MUedit, in
the file at 10% MVC of Avrillon et al., the lags of the matches go from -8 to 15 samples; against the
onsets of the MUAPs of 30 samples of the mixtures of the tests they reach 33 samples, so the tests
allow 40.

Peel-off, the manual editing of MUedit and the merging of several grids are not here. The agreement
of two decompositions is their rate of agreement (RoA), as Negro et al. (2016) use it: the common
discharges over all those of the two units, counted once, at the lag that gives the most
(:func:`rate_of_agreement`, :func:`agreement`).

Needs SciPy (``pip install "pyremoto[analysis]"``).
"""

from __future__ import annotations

import math
from dataclasses import dataclass, field
from typing import Any, Sequence

import numpy as np

__all__ = ["Decomposition", "Agreement", "decompose", "rate_of_agreement", "common_discharges", "agreement",
           "DEFAULTS"]

#: The settings of the decomposition, those that MUedit stored with the files of Avrillon et al. (2024)
#: (``parameters``), but the band of the filter and the stops of the iterations, which are this module's.
DEFAULTS: dict[str, Any] = {
    "extended_channels": 1000,     # nbextchan
    "iterations": 200,             # NITER
    "sil_threshold": 0.88,         # silthr
    "duplicates_threshold": 0.3,   # duplicatesthresh
    "band_hz": (20.0, 500.0),
    "min_interval_ms": 20.0,
    "tolerance": 1e-4,
    "max_fixed_point": 100,
    "max_refinements": 30,
    "max_lag_ms": 15.0,
}


@dataclass
class Decomposition:
    """The units found in the EMG of one grid.

    ``discharges`` holds, for each unit, its discharge times in samples, counted from 0 at the first
    sample of the EMG given (not of the window); ``sil`` and ``cov`` the silhouette of each and the
    coefficient of variation of its intervals. ``window`` is the samples decomposed, ``[start, stop)``.
    ``found`` counts the units that reached the silhouette before the duplicates were removed."""

    rate_hz: float
    window: tuple[int, int]
    extension: int
    whitened: int
    discharges: list[np.ndarray]
    sil: np.ndarray
    cov: np.ndarray
    found: int
    duplicates: list[tuple[int, int, float]] = field(default_factory=list)
    settings: dict[str, Any] = field(default_factory=dict)

    @property
    def units(self) -> int:
        return len(self.discharges)


@dataclass
class Agreement:
    """The agreement of the units found with those of a reference, one to one.

    ``pairs`` holds ``(found, reference, roa, lag)`` for each pair of the assignment with a RoA above
    0, ``roa`` the RoA of each unit of the reference with its pair (0 without one)."""

    found: int
    reference: int
    pairs: list[tuple[int, int, float, int]]
    roa: np.ndarray

    def matched(self, threshold: float = 0.3) -> int:
        """The units of the reference whose pair has a RoA of at least ``threshold``."""
        return int((self.roa >= threshold).sum())

    def median_roa(self, threshold: float = 0.3) -> float:
        """The median RoA of the pairs of at least ``threshold``."""
        r = self.roa[self.roa >= threshold]
        return float(np.median(r)) if r.size else math.nan


def _signal():
    try:
        from scipy import signal
    except ImportError as e:  # pragma: no cover - depends on the installation
        raise ImportError('the decomposition needs SciPy: pip install "pyremoto[analysis]" '
                          '(or "./python[analysis]" from the repository)') from e
    return signal


def _extend(x: np.ndarray, r: int) -> np.ndarray:
    """The channels with ``r - 1`` delayed copies of each: row ``k * n + c`` is channel ``c`` delayed by
    ``k`` samples, zero before its start."""
    n, t = x.shape
    out = np.zeros((n * r, t))
    for k in range(r):
        out[k * n:(k + 1) * n, k:] = x[:, :t - k]
    return out


def _whiten(x: np.ndarray) -> np.ndarray:
    x = x - x.mean(axis=1, keepdims=True)
    cov = (x @ x.T) / x.shape[1]
    d, e = np.linalg.eigh(cov)
    reg = d[: max(1, d.size // 2)].mean()
    keep = d > reg
    w = (e[:, keep] / np.sqrt(d[keep])).T
    return w @ x


def _kmeans_high(h: np.ndarray) -> tuple[np.ndarray, float]:
    """Two classes of the peak heights ``h`` (k-means, from the lowest and the highest): the mask of the
    higher class and the silhouette of the two."""
    lo, hi = float(h.min()), float(h.max())
    if hi <= lo:
        return np.zeros(h.size, dtype=bool), 0.0
    high = h > (lo + hi) / 2
    for _ in range(100):
        c_hi, c_lo = h[high].mean(), h[~high].mean() if (~high).any() else lo
        new = np.abs(h - c_hi) < np.abs(h - c_lo)
        if np.array_equal(new, high):
            break
        high = new
        if not high.any() or high.all():
            break
    if not high.any() or high.all():
        return high, 0.0
    c_hi, c_lo = h[high].mean(), h[~high].mean()
    within = float(((h[high] - c_hi) ** 2).sum())
    between = float(((h[high] - c_lo) ** 2).sum())
    return high, (between - within) / max(within, between)


def _cov(spikes: np.ndarray) -> float:
    d = np.diff(spikes)
    return float(d.std(ddof=1) / d.mean()) if d.size > 2 else math.inf


def common_discharges(a: Sequence[float], b: Sequence[float], *, tolerance: float = 1,
                      max_lag: int = 31) -> tuple[int, int]:
    """The discharges of ``a`` that have one of ``b`` within ``tolerance`` samples, at the lag of
    ``-max_lag`` to ``max_lag`` whole samples added to ``b`` that gives the most (of those, the one
    where the common discharges are closest, then the smallest), and that lag."""
    a, b = np.sort(np.asarray(a, dtype=float)), np.sort(np.asarray(b, dtype=float))
    if a.size == 0 or b.size == 0:
        return 0, 0
    best, best_lag = (-1, 0.0), 0
    for lag in sorted(range(-max_lag, max_lag + 1), key=abs):
        c = b + lag
        if c.size == 1:
            dist = np.abs(a - c[0])
        else:
            i = np.clip(np.searchsorted(c, a), 1, c.size - 1)
            dist = np.minimum(np.abs(a - c[i - 1]), np.abs(a - c[i]))
        near = dist <= tolerance
        score = (int(near.sum()), -float(dist[near].sum()))
        if score > best:
            best, best_lag = score, lag
    return best[0], best_lag


def rate_of_agreement(a: Sequence[float], b: Sequence[float], *, tolerance: float = 1,
                      max_lag: int = 31) -> tuple[float, int]:
    """The rate of agreement of two trains, in samples: the common discharges (:func:`common_discharges`)
    over those of ``a`` and ``b`` together, counted once; and the lag."""
    a, b = np.asarray(a, dtype=float), np.asarray(b, dtype=float)
    c, lag = common_discharges(a, b, tolerance=tolerance, max_lag=max_lag)
    total = a.size + b.size - c
    return (c / total if total else 0.0), lag


def agreement(found: Sequence[Sequence[float]], reference: Sequence[Sequence[float]], *,
              window: tuple[float, float] | None = None, tolerance: float = 1, max_lag: int = 31) -> Agreement:
    """The units ``found`` against those of a ``reference``, one to one: each unit of the reference
    is paired with the unit found that maximises the sum of the RoA (the Hungarian assignment), both
    trains cut to ``window`` (samples, ``[start, stop)``) first. ``tolerance`` and ``max_lag`` are in
    samples (31, 15 ms at 2048 Hz)."""
    from scipy.optimize import linear_sum_assignment

    def cut(t):
        t = np.sort(np.asarray(t, dtype=float).ravel())
        return t if window is None else t[(t >= window[0]) & (t < window[1])]

    f, r = [cut(t) for t in found], [cut(t) for t in reference]
    roa = np.zeros((len(f), len(r)))
    lags = np.zeros((len(f), len(r)), dtype=int)
    for i, a in enumerate(f):
        for j, b in enumerate(r):
            roa[i, j], lags[i, j] = rate_of_agreement(a, b, tolerance=tolerance, max_lag=max_lag)
    best = np.zeros(len(r))
    pairs = []
    if f and r:
        rows, cols = linear_sum_assignment(-roa)
        for i, j in zip(rows, cols):
            if roa[i, j] > 0:
                pairs.append((int(i), int(j), float(roa[i, j]), int(lags[i, j])))
                best[j] = roa[i, j]
    return Agreement(found=len(f), reference=len(r), pairs=pairs, roa=best)


def decompose(emg, rate_hz: float, *, window: tuple[int, int] | None = None, channels: Sequence[int] | None = None,
              extended_channels: int = DEFAULTS["extended_channels"], iterations: int = DEFAULTS["iterations"],
              sil_threshold: float = DEFAULTS["sil_threshold"],
              duplicates_threshold: float = DEFAULTS["duplicates_threshold"],
              band_hz: tuple[float, float] | None = DEFAULTS["band_hz"],
              min_interval_ms: float = DEFAULTS["min_interval_ms"], tolerance: float = DEFAULTS["tolerance"],
              max_fixed_point: int = DEFAULTS["max_fixed_point"],
              max_refinements: int = DEFAULTS["max_refinements"],
              max_lag_ms: float = DEFAULTS["max_lag_ms"]) -> Decomposition:
    """Decompose the EMG of one grid (the module gives the steps).

    ``emg`` is channels by samples, at ``rate_hz``; ``channels`` the rows to use (all by default);
    ``window`` the samples to decompose, ``[start, stop)`` (all by default). ``band_hz`` ``None``
    leaves the EMG unfiltered."""
    signal = _signal()
    x = np.asarray(emg, dtype=float)
    if x.ndim != 2:
        raise ValueError(f"emg must be channels by samples, not of shape {x.shape}")
    if channels is not None:
        x = x[list(channels)]
    if band_hz is not None:
        sos = signal.butter(2, band_hz, btype="bandpass", fs=rate_hz, output="sos")
        x = signal.sosfiltfilt(sos, x, axis=1)
    start, stop = (0, x.shape[1]) if window is None else (int(window[0]), int(window[1]))
    if not 0 <= start < stop <= x.shape[1]:
        raise ValueError(f"window {window} is not within the {x.shape[1]} samples of the EMG")
    x = x[:, start:stop]
    r = max(1, int(round(extended_channels / x.shape[0])))
    z = _whiten(_extend(x, r))
    del x
    m, t = z.shape
    distance = max(1, int(round(min_interval_ms * rate_hz / 1000.0)))

    def detect(w):
        s = w @ z
        s = s * np.abs(s)
        peaks, _ = signal.find_peaks(s, distance=distance)
        if peaks.size < 3:
            return peaks[:0], 0.0
        high, sil = _kmeans_high(s[peaks])
        return peaks[high], sil

    activity = (z * z).sum(axis=0)
    basis = np.zeros((m, 0))
    units: list[tuple[np.ndarray, float, float]] = []
    for _ in range(min(iterations, m)):
        best = int(np.argmax(activity))
        w = z[:, best].copy()
        activity[best] = 0.0
        if basis.shape[1]:
            w -= basis @ (basis.T @ w)
        norm = np.linalg.norm(w)
        if norm == 0:
            continue
        w /= norm
        for _ in range(max_fixed_point):
            u = w @ z
            g = np.tanh(u)
            new = (z @ g) / t - (1.0 - g * g).mean() * w
            if basis.shape[1]:
                new -= basis @ (basis.T @ new)
            new /= np.linalg.norm(new)
            done = abs(abs(float(new @ w)) - 1.0) < tolerance
            w = new
            if done:
                break
        if np.mean((w @ z) ** 3) < 0:
            w = -w
        basis = np.column_stack([basis, w])
        spikes, sil = detect(w)
        cov = _cov(spikes)
        for _ in range(max_refinements):
            if spikes.size < 3:
                break
            v = z[:, spikes].mean(axis=1)
            v /= np.linalg.norm(v)
            spikes2, sil2 = detect(v)
            cov2 = _cov(spikes2)
            if not cov2 < cov:
                break
            spikes, sil, cov = spikes2, sil2, cov2
        if sil >= sil_threshold and spikes.size >= 3:
            units.append((spikes + start, sil, cov))

    found = len(units)
    removed: set[int] = set()
    duplicates = []
    for i in range(found):
        for j in range(i + 1, found):
            if i in removed or j in removed:
                continue
            a, b = units[i][0], units[j][0]
            c, _ = common_discharges(a, b, tolerance=1, max_lag=int(round(max_lag_ms * rate_hz / 1000.0)))
            share = c / min(a.size, b.size)
            if share >= duplicates_threshold:
                kept, gone = (i, j) if units[i][2] <= units[j][2] else (j, i)
                removed.add(gone)
                duplicates.append((kept, gone, share))
    kept = [u for k, u in enumerate(units) if k not in removed]
    settings = {"extended_channels": extended_channels, "iterations": iterations, "sil_threshold": sil_threshold,
                "duplicates_threshold": duplicates_threshold, "band_hz": band_hz, "min_interval_ms": min_interval_ms,
                "tolerance": tolerance, "max_fixed_point": max_fixed_point, "max_refinements": max_refinements,
                "max_lag_ms": max_lag_ms}
    return Decomposition(rate_hz=float(rate_hz), window=(start, stop), extension=r, whitened=m,
                         discharges=[u[0].astype(np.int64) for u in kept], sil=np.array([u[1] for u in kept]),
                         cov=np.array([u[2] for u in kept]), found=found, duplicates=duplicates, settings=settings)
