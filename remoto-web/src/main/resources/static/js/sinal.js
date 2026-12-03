/*
 * The modulating signals of the editor, computed in the page as the engine computes them
 * (br.remoto.core.model.signal.Modulation, in remoto-core), for the previews that redraw as the
 * table is typed: the injected current and the imposed ankle angle. Checked value by value against
 * Modulation on 03/12/2026; CurrentPreviewTest names a shape of the editor this file does not draw.
 *
 * A signal is {shape, tini, tfin, amp, freq, width, delay, modFreq, modFactor, series}; series is
 * the text of the editor ("0 20; 1000 40"). The value is 0 outside [tini, tfin + 0.001] ms.
 */
var RemotoSinal = (function () {
  var TOL = 0.001;
  var seed = 7;
  function rnd() { seed = (seed * 16807) % 2147483647; return seed / 2147483647; }

  /** The points of a series, [t0, v0, t1, v1...], or null when the text is not a valid series. */
  function points(text) {
    if (!text || !String(text).trim()) return null;
    var out = [];
    var pairs = String(text).trim().split(/\s*[;\n]\s*/);
    for (var i = 0; i < pairs.length; i++) {
      if (!pairs[i].trim()) continue;
      var f = pairs[i].trim().split(/\s*:\s*|\s+/);
      if (f.length !== 2) return null;
      var t = Number(f[0]), v = Number(f[1]);
      if (!isFinite(t) || !isFinite(v)) return null;
      if (out.length >= 2 && t < out[out.length - 2]) return null;
      out.push(t, v);
    }
    return out.length >= 4 ? out : null;
  }

  function interpolate(p, t) {
    var n = p.length / 2, lo = 0;
    for (var i = 0; i < n; i++) { if (p[2 * i] <= t) lo = i; }
    if (lo === n - 1) return p[2 * lo + 1];
    var t0 = p[2 * lo], t1 = p[2 * lo + 2], v0 = p[2 * lo + 1], v1 = p[2 * lo + 3];
    return t1 === t0 ? v1 : v0 + (v1 - v0) * (t - t0) / (t1 - t0);
  }

  function value(r, t) {
    var tini = r.tini, tfin = r.tfin;
    var p = null;
    if (r.shape === 'series') {
      p = points(r.series);
      if (!p) return 0;              // without points, the series does not modulate
      tini = p[0]; tfin = p[p.length - 2];
    }
    if (t < tini || t > tfin + TOL) return 0;
    var d = t - tini, w = r.width, a = r.amp;
    switch (r.shape) {
      case 'constant': return a;
      case 'sine':
        var s = a * Math.sin(2 * Math.PI * r.freq * t / 1000 + 2 * Math.PI * r.freq * -r.delay / 1000);
        return t > 120000 ? s - 7 : s;
      case 'AM':
        return a * Math.sin(2 * Math.PI * r.freq * t / 1000 + 2 * Math.PI * r.freq * -r.delay / 1000)
            * (1 + r.modFactor * Math.sin(2 * Math.PI * r.modFreq * t / 1000));
      case 'square':
        if (!(r.freq > 0)) return 0;
        var period = 1000 / r.freq, start = tini + Math.floor(d / period) * period;
        return t > start && t < start + w + TOL ? a : 0;
      case 'ramp': return d > w ? a : (w > 0 ? a * d / w : a);
      case 'triangle':
        if (!(w > 0)) return 0;
        return d < w ? a * d / w : -a * d / w + 2 * a;
      case 'trapezoid':
        if (!(w > 0)) return 0;
        if (d <= w) return a * d / w;
        if (d <= 2 * w) return a;
        return -a * d / w + 3 * a;
      case 'random': return a * rnd();
      case 'series': return interpolate(p, t);
      default: return 0;
    }
  }

  /** The times to sample on [0, duration]: an even grid and the corners of each signal. */
  function times(signals, duration) {
    var out = [];
    for (var i = 0; i <= 900; i++) out.push(duration * i / 900);
    signals.forEach(function (r) {
      var corners = [r.tini, r.tfin, r.tini + r.width, r.tini + 2 * r.width, r.tini + 3 * r.width];
      if (r.shape === 'series') {
        var p = points(r.series) || [];
        corners = [];
        for (var k = 0; k < p.length; k += 2) corners.push(p[k]);
      }
      corners.forEach(function (t) { out.push(t - 1e-6, t, t + 1e-6); });
    });
    return out.filter(function (t) { return t >= 0 && t <= duration; }).sort(function (a, b) { return a - b; });
  }

  function nice(span, count) {
    var raw = span / count, p = Math.pow(10, Math.floor(Math.log10(raw))), f = raw / p;
    return (f < 1.5 ? 1 : f < 3 ? 2 : f < 7 ? 5 : 10) * p;
  }

  /**
   * Draws curves into an SVG group: box {x0, x1, y0, y1}, curves [{points: [[t, v]...], color, dash}],
   * axes labelled in ms or s and in the unit given. Returns nothing; the group is emptied first.
   */
  function plot(group, box, duration, curves, unitLabel, lang) {
    var NS = 'http://www.w3.org/2000/svg';
    function el(name, attrs, text) {
      var e = document.createElementNS(NS, name);
      for (var k in attrs) if (attrs[k] !== null && attrs[k] !== undefined) e.setAttribute(k, attrs[k]);
      if (text !== undefined) e.textContent = text;
      group.appendChild(e);
      return e;
    }
    function fmt(v) { return (Math.round(v * 1000) / 1000).toLocaleString(lang, { maximumFractionDigits: 3 }); }
    group.innerHTML = '';
    var lo = 0, hi = 0;
    curves.forEach(function (c) {
      c.points.forEach(function (p) { if (isFinite(p[1])) { lo = Math.min(lo, p[1]); hi = Math.max(hi, p[1]); } });
    });
    if (hi === lo) hi = lo + 1;
    var ystep = nice(hi - lo, 4);
    lo = Math.floor(lo / ystep) * ystep; hi = Math.ceil(hi / ystep) * ystep;
    var sx = function (t) { return box.x0 + (box.x1 - box.x0) * t / duration; };
    var sy = function (v) { return box.y1 - (box.y1 - box.y0) * (v - lo) / (hi - lo); };
    for (var v = lo; v <= hi + ystep / 2; v += ystep) {
      el('path', { 'class': Math.abs(v) < ystep / 1e6 ? 'zero' : 'grade', d: 'M' + box.x0 + ' ' + sy(v) + 'H' + box.x1 });
      el('text', { 'class': 'marca', x: box.x0 - 6, y: sy(v) + 4, 'text-anchor': 'end' }, fmt(v));
    }
    var seconds = duration >= 2000, unit = seconds ? 1000 : 1, xstep = nice(duration / unit, 6) * unit;
    for (var t = 0; t <= duration + 1e-9; t += xstep) {
      el('path', { 'class': 'grade', d: 'M' + sx(t) + ' ' + box.y1 + 'V' + (box.y1 + 4) });
      el('text', { 'class': 'marca', x: sx(t), y: box.y1 + 17, 'text-anchor': 'middle' }, fmt(t / unit));
    }
    el('text', { 'class': 'marca', x: box.x1, y: box.y1 + 31, 'text-anchor': 'end' }, seconds ? 't (s)' : 't (ms)');
    el('text', { 'class': 'marca', x: box.x0 + 4, y: box.y0 - 5 }, unitLabel);
    curves.forEach(function (c) {
      var d = c.points.map(function (p, j) {
        return (j ? 'L' : 'M') + sx(p[0]).toFixed(1) + ' ' + sy(p[1]).toFixed(1);
      }).join('');
      el('path', { 'class': 'curva', d: d, stroke: c.color, 'stroke-dasharray': c.dash || null });
    });
  }

  /** Reads a signal from the fields of a row of a form: base is "p1.i0.". */
  function read(form, base) {
    function f(name) {
      var e = form.querySelector('[name="' + base + name + '"]');
      return e ? e.value : '';
    }
    function n(name) { var v = parseFloat(String(f(name)).replace(',', '.')); return isFinite(v) ? v : 0; }
    return { shape: f('cdSignal') || 'none', tini: n('tini') || n('ini'), tfin: n('tfin') || n('fin'),
             amp: n('amp'), freq: n('freq'), width: n('width'), delay: n('delay'), modFreq: n('modFreq'),
             modFactor: n('modFactor'), series: f('seriesText') };
  }

  return { value: value, times: times, plot: plot, read: read, points: points,
           reseed: function () { seed = 7; } };
})();
