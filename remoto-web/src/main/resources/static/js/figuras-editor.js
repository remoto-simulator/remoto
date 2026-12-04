// ReMoto — the figures of the editor screens (templates/figuras-editor.html) that follow the
// form as it is typed. Each block was an inline script inside its fragment; they live here so
// that the Content-Security-Policy can say script-src 'self' (SecurityConfig). Each block looks
// for its own figure and does nothing on a screen without it. editor.html loads this file with
// defer, after sinal.js (RemotoSinal), so the page is parsed when it runs and the
// DOMContentLoaded handlers still fire after it.

// ---- estimulacao (#esquema-estimulo, screen "Stimulation") ----
// The sketch follows the table as it is typed: the nerve shown, whether it is on, where the
// stimulus sits between the two distances, and whether its muscles have Ia fibers (the H
// reflex) and motoneurons (the M wave) in the scenario.
// the table comes after the sketch: wait for the page
document.addEventListener('DOMContentLoaded', function () {
  var fig = document.getElementById('esquema-estimulo');
  var form = document.getElementById('form-tela');
  if (!fig || !form) return;
  var lang = document.documentElement.lang || 'en';
  function linhas() {
    var out = {};
    form.querySelectorAll('input[name$=".stimulusSpinalEntry"]').forEach(function (inp) {
      var tr = inp.closest('tr');
      var code = (tr.querySelector('th').textContent.trim().match(/^(CPN|PTN)/) || [])[1];
      if (!code || out[code]) return;
      var base = inp.name.replace(/stimulusSpinalEntry$/, '');
      out[code] = {
        active: form.querySelector('input[name="' + base + 'active"]'),
        spinal: inp,
        plate: form.querySelector('input[name="' + base + 'stimulusEndPlate"]')
      };
    });
    return out;
  }
  var rows = linhas();
  var codes = Object.keys(rows);
  if (codes.length === 0) return;
  var shown = ['PTN', 'CPN'].filter(function (c) { return rows[c] && rows[c].active && rows[c].active.checked; })[0]
      || (rows.PTN ? 'PTN' : codes[0]);
  var escolha = fig.querySelector('.nervo-escolha');
  if (codes.length > 1) escolha.hidden = false;
  escolha.querySelectorAll('button').forEach(function (b) {
    if (!rows[b.dataset.nervo]) b.hidden = true;
    b.addEventListener('click', function () { shown = b.dataset.nervo; draw(); });
  });
  function num(inp) {
    var v = inp ? parseFloat(String(inp.value).replace(',', '.')) : NaN;
    return isFinite(v) && v >= 0 ? v : NaN;
  }
  function meters(v) {
    return isFinite(v) ? ': ' + v.toLocaleString(lang, { maximumFractionDigits: 3 }) + ' m' : '';
  }
  function fade(sel, on) {
    fig.querySelectorAll(sel).forEach(function (e) { e.classList.toggle('ausente', !on); });
  }
  function draw() {
    var r = rows[shown];
    var key = shown.toLowerCase();
    var on = !r.active || r.active.checked;
    var spinal = num(r.spinal), plate = num(r.plate);
    // the stimulus between the spinal entry (x 108) and the end plate (x 652), kept off the ends
    var share = isFinite(spinal) && isFinite(plate) && spinal + plate > 0 ? spinal / (spinal + plate) : 0.75;
    var x = Math.max(150, Math.min(610, 108 + 544 * share));
    fig.querySelectorAll('.fe-movel').forEach(function (g) {
      g.setAttribute('transform', 'translate(' + (x - 515).toFixed(1) + ' 0)');
    });
    fig.querySelector('.fe-cota-medula').setAttribute('d', 'M110 208H' + (x - 2).toFixed(1));
    fig.querySelector('.fe-cota-placa').setAttribute('d', 'M' + (x + 2).toFixed(1) + ' 208H650');
    var lm = fig.querySelector('.fe-rotulo-medula'), lp = fig.querySelector('.fe-rotulo-placa');
    lm.setAttribute('x', ((108 + x) / 2).toFixed(1));
    lp.setAttribute('x', Math.min(700, Math.max((x + 652) / 2, x + 70)).toFixed(1));
    lm.querySelector('.fe-valor').textContent = meters(spinal);
    lp.querySelector('.fe-valor').textContent = meters(plate);
    fig.querySelector('.fe-nome').textContent = fig.dataset['nome' + key.charAt(0).toUpperCase() + key.slice(1)]
        + (on ? '' : ' — ' + fig.dataset.desligado);
    fig.querySelector('.fe-musculo').textContent = fig.dataset['musculo' + key.charAt(0).toUpperCase() + key.slice(1)];
    var reach = fig.dataset['alcance' + key.charAt(0).toUpperCase() + key.slice(1)];
    var has = function (what) { return reach === undefined || (' ' + reach + ' ').indexOf(' ' + what + ' ') >= 0; };
    fade('.fe-movel, .fe-nervo', on);
    fade('.fe-ia', on && has('Ia'));
    fade('.fe-mn', has('MN'));
    escolha.querySelectorAll('button').forEach(function (b) {
      b.setAttribute('aria-pressed', b.dataset.nervo === shown ? 'true' : 'false');
    });
  }
  form.addEventListener('input', draw);
  form.addEventListener('change', draw);
  draw();
});

// ---- corrente (#previa-corrente, screen "Injected Current") ----
// the current of each active type: the amplitude (IMAX) for the whole run plus the signal
// (InjectedCurrent.value), redrawn as the table is typed
document.addEventListener('DOMContentLoaded', function () {
  var fig = document.getElementById('previa-corrente');
  var form = document.getElementById('form-tela');
  if (!fig || !form || typeof RemotoSinal === 'undefined') return;
  var lang = document.documentElement.lang || 'en';
  var duration = parseFloat(fig.dataset.duracao) || 1000;
  var colors = ['var(--serie)', 'var(--rodando)', 'var(--ok)', 'var(--erro)'];
  function rows() {
    var out = [];
    form.querySelectorAll('input[type=checkbox][name$=".active"]').forEach(function (cb) {
      var base = cb.name.replace(/active$/, '');
      var r = RemotoSinal.read(form, base);
      var imax = parseFloat(String((form.querySelector('[name="' + base + 'imax"]') || {}).value).replace(',', '.'));
      r.imax = isFinite(imax) ? imax : 0;
      r.active = cb.checked;
      r.type = cb.closest('tr').querySelector('th').textContent.trim();
      out.push(r);
    });
    return out;
  }
  function current(r, t) { return r.imax + RemotoSinal.value(r, t); }
  function draw() {
    var on = rows().filter(function (r) { return r.active; });
    fig.querySelector('.vazio-previa').textContent = on.length ? '' : fig.dataset.nenhuma;
    var ts = RemotoSinal.times(on, duration);
    var curves = on.map(function (r, k) {
      RemotoSinal.reseed();
      return { points: ts.map(function (t) { return [t, current(r, t)]; }),
               color: colors[k % colors.length],
               // the same current on several types draws one line over the other: dash the later ones
               dash: k ? (4 + 2 * k) + ' ' + (3 + k) : null };
    });
    RemotoSinal.plot(fig.querySelector('.grafico'), { x0: 64, x1: 708, y0: 14, y1: 176 }, duration, curves, 'nA', lang);
    var legend = fig.querySelector('.legenda-corrente');
    legend.innerHTML = '';
    on.forEach(function (r, k) {
      var item = document.createElement('span'), sw = document.createElement('i');
      sw.style.background = colors[k % colors.length];
      item.appendChild(sw);
      item.appendChild(document.createTextNode(r.type + (r.shape === 'random' ? ' (' + fig.dataset.sorteio + ')' : '')));
      legend.appendChild(item);
    });
  }
  form.addEventListener('input', draw);
  form.addEventListener('change', draw);
  draw();
  window.remotoCorrente = function (row, t) { return current(rows()[row], t); };
});

// ---- articulacao (#esquema-articulacao, screen "Joint") ----
// The sketch follows the table as it is typed: the knee and the foot at their angles, the GM and
// the GL faded where the model has no geometry for them (MusculotendonGeometry: knee 0, or 90 in
// the position task and the inverted pendulum, which keep the knee in degrees), the load of the
// position task, and the imposed angle over the scenario.
document.addEventListener('DOMContentLoaded', function () {
  var fig = document.getElementById('esquema-articulacao');
  var form = document.getElementById('form-tela');
  if (!fig || !form) return;
  var lang = document.documentElement.lang || 'en';
  var duration = parseFloat(fig.dataset.duracao) || 1000;
  function field(suffix) { return form.querySelector('[name$=".' + suffix + '"]'); }
  function num(suffix) {
    var e = field(suffix), v = e ? parseFloat(String(e.value).replace(',', '.')) : NaN;
    return isFinite(v) ? v : 0;
  }
  function fmt(v, digits) { return v.toLocaleString(lang, { maximumFractionDigits: digits === undefined ? 2 : digits }); }
  function fade(sel, on) { fig.querySelectorAll(sel).forEach(function (e) { e.classList.toggle('ausente', !on); }); }
  var signalField = field('seriesText') || field('modFactor');
  var signalBase = signalField ? signalField.name.replace(/[^.]+$/, '') : null;
  function draw() {
    var modelField = field('cdJointModel');
    var model = modelField ? modelField.value : 'isometric';
    var modelName = modelField && modelField.selectedOptions.length ? modelField.selectedOptions[0].textContent.trim() : model;
    var ankle = num('jointAngle'), knee = num('kneeAngle'), load = num('percentageOfMVC');
    // the drawing keeps the joints within what a body does; the labels say the number typed
    var kneeShown = Math.max(-30, Math.min(150, knee)), ankleShown = Math.max(-60, Math.min(60, ankle));
    fig.querySelector('.fa-coxa').setAttribute('transform', 'rotate(' + kneeShown + ' 120 104)');
    fig.querySelector('.fa-joelho-valor').textContent = ': ' + fmt(knee) + '°';
    fig.querySelector('.fa-pe').setAttribute('transform', 'rotate(' + (-ankleShown) + ' 120 214)');
    var zero = fig.querySelector('.fa-pe-zero');
    zero.setAttribute('transform', 'rotate(0 120 214)');
    zero.style.display = ankle === 0 ? 'none' : '';
    fig.querySelector('.fa-tornozelo-valor').textContent = fmt(ankle) + '°';
    var degrees = model === 'position' || model === 'pendulum';
    var geometry = knee === 0 || knee === 90 && degrees;
    fade('.fa-gastro, .fa-gastro-rotulo', geometry);
    var warn = fig.querySelector('.aviso-joelho');
    warn.hidden = geometry;
    warn.textContent = geometry ? '' : fig.dataset.avisoJoelho.replace('{0}', fmt(knee)).replace('{1}', modelName);
    var position = model === 'position';
    fade('.fa-carga, .fa-pedal', position);
    fig.querySelector('.fa-carga-texto').textContent =
        fig.dataset.carga.replace('{0}', fmt(load, 3)).replace('{1}', fmt(load * 79, 1));
    var imposed = model === 'imposed';
    fig.querySelector('.fa-so-imposto').style.display = imposed ? 'none' : '';
    fade('.fa-esboco', imposed);
    var chart = fig.querySelector('.fa-grafico');
    var live = imposed && signalBase && typeof RemotoSinal !== 'undefined';
    chart.hidden = !live;
    fig.querySelector('.fa-esboco').style.display = live ? 'none' : '';
    if (live) {
      var r = RemotoSinal.read(form, signalBase);
      RemotoSinal.reseed();
      var pts = RemotoSinal.times([r], duration).map(function (t) { return [t, ankle + RemotoSinal.value(r, t)]; });
      RemotoSinal.plot(chart, { x0: 470, x1: 700, y0: 74, y1: 196 }, duration,
          [{ points: pts, color: 'var(--serie)' }], fig.dataset.graus, lang);
    }
  }
  form.addEventListener('input', draw);
  form.addEventListener('change', draw);
  draw();
});

// ---- vias (#esquema-vias, screen "Synapse", pathways) ----
(function () {
  var fig = document.getElementById('esquema-vias');
  if (!fig) return;
  var svg = fig.querySelector('svg');
  var vias = svg.querySelectorAll('.via');
  fig.querySelectorAll('.caixa-via').forEach(function (box) {
    box.addEventListener('mouseenter', function () {
      var id = box.getAttribute('data-id');
      svg.classList.add('foco');
      box.classList.add('ligada');
      vias.forEach(function (v) {
        var pre = v.getAttribute('data-pre'), post = v.getAttribute('data-post');
        if (pre === id || post === id) {
          v.classList.add('ligada');
          var other = svg.querySelector('.caixa-via[data-id="' + (pre === id ? post : pre) + '"]');
          if (other) other.classList.add('ligada');
        }
      });
    });
    box.addEventListener('mouseleave', function () {
      svg.classList.remove('foco');
      svg.querySelectorAll('.ligada').forEach(function (e) { e.classList.remove('ligada'); });
    });
  });
  var off = fig.querySelector('.mostrar-desligadas input');
  if (off) off.addEventListener('change', function () { fig.classList.toggle('sem-desligadas', !off.checked); });
})();
