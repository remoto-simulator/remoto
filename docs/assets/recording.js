// ReMoto — the crosshair of the recording in Fig. 1 of the home page: the pointer or the arrow keys
// move it, and the readout below shows the values. The series come from the JSON in #rec-data; the
// labels of the readout and the decimal separator come in the attributes of the figure
// (data-label-time, data-label-force, data-label-units, data-decimal), so the same file serves both
// languages. It was an inline script; it is a file so that the Content-Security-Policy of the
// server can say script-src 'self' (SiteConfig). The line starts hidden by site.css (.xh).
(function () {
  var fig = document.getElementById('rec');
  var dataEl = document.getElementById('rec-data');
  if (!fig || !dataEl) return;
  var svg = fig.querySelector('svg'), xh = fig.querySelector('.xh'), out = fig.querySelector('.readout');
  if (!svg || !xh || !out) return;
  var d = JSON.parse(dataEl.textContent);
  var n = d.force.length, cur = -1, idle = out.innerHTML;
  var dec = fig.getAttribute('data-decimal') || '.';
  var labels = [['t', fig.getAttribute('data-label-time')], ['force', fig.getAttribute('data-label-force')],
    ['units', fig.getAttribute('data-label-units')]];
  var cell = {};
  function build() {
    out.textContent = '';
    labels.forEach(function (k) {
      var s = document.createElement('span'), b = document.createElement('b');
      cell[k[0]] = b;
      s.appendChild(b); s.appendChild(document.createTextNode(' ' + k[1]));
      out.appendChild(s);
    });
  }
  function show(i) {
    cur = Math.max(0, Math.min(n - 1, i));
    if (!cell.t) build();
    var t = (cur + 1) * d.dt, x = d.x0 + t / d.t1 * (d.x1 - d.x0);
    xh.setAttribute('x1', x); xh.setAttribute('x2', x); xh.style.display = 'inline';
    cell.t.textContent = (t / 1000).toFixed(2).replace('.', dec) + ' s';
    cell.force.textContent = d.force[cur].toFixed(1).replace('.', dec) + ' N';
    cell.units.textContent = String(d.units[cur]);
  }
  function hide() { cur = -1; cell = {}; xh.style.display = 'none'; out.innerHTML = idle; }
  svg.addEventListener('pointermove', function (e) {
    var p = svg.createSVGPoint(); p.x = e.clientX; p.y = e.clientY;
    var q = p.matrixTransform(svg.getScreenCTM().inverse());
    var t = (q.x - d.x0) / (d.x1 - d.x0) * d.t1;
    if (t < 0 || t > d.t1) { hide(); return; }
    show(Math.round(t / d.dt) - 1);
  });
  svg.addEventListener('pointerleave', hide);
  svg.addEventListener('blur', hide);
  svg.addEventListener('keydown', function (e) {
    var step = e.shiftKey ? 10 : 1;
    if (e.key === 'ArrowRight') { show(cur < 0 ? 0 : cur + step); e.preventDefault(); }
    else if (e.key === 'ArrowLeft') { show(cur < 0 ? n - 1 : cur - step); e.preventDefault(); }
    else if (e.key === 'Escape') { hide(); }
  });
})();
