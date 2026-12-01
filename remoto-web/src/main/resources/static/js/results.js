// ReMoto — tela de resultados do motor original, no modelo da tela do site antigo (results.jsp):
// tipo, músculo, elemento neural, neurônio, gráfico e especificação; opções de EMG; análise
// (estatísticas e FFT); e os ajustes avançados (subgráficos, sobreposição, eixos, rótulos, cores).
// Os cálculos são do servidor (/api/runs/{id}/view); aqui ficam os menus e os gráficos uPlot.
(() => {
  'use strict';

  // textos no idioma da página (/js/i18n.js)
  const T = (key, ...args) => (window.T ? window.T(key, ...args) : key);

  // caminho base da aplicação (o context-path, p. ex. /simulator/), publicado por /js/i18n.js
  const API = (window.ReMotoBase || '/') + 'api';

  // Colours with a contrast of at least 3:1 on the background of the chart, light or dark (Phase 5:
  // four colours of the old palette were below 3:1 on white, and red came right after green). The
  // order keeps red and green apart, and each series after the first also has its own dash, so
  // series are told apart without telling colours apart.
  const COLORS = { red: '#c62828', blue: '#1f5f99', green: '#2e7d32', yellow: '#857800', black: '#222222', cyan: '#00838f' };
  const DARK = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
  const PALETTE = DARK
    ? ['#5aa2e6', '#f0883e', '#c297e6', '#3fb8a5', '#ff7b72', '#a5b1bd', '#d2a06d', '#6cc070']
    : ['#1f5f99', '#b35900', '#7b3fa0', '#00796b', '#c0392b', '#5d6d7e', '#8c564b', '#2e7d32'];
  const DASHES = [undefined, [8, 4], [2, 3], [10, 3, 2, 3], [4, 4], [1, 3], [12, 4, 4, 4], [6, 2, 2, 2]];
  const NUMBERS = ['fcLow', 'fcHigh', 'emgDecimation', 'fftPoints', 'xmin', 'xmax', 'ymin', 'ymax',
    'fftXmin', 'fftXmax', 'fftYmin', 'fftYmax'];

  // the statistics offered, in the order of the original screen: form field and text key
  // the statistics lines come from the server by these names, which tell them apart; shown in the page language
  const STAT_SERIES = { 'Mean': 'r.series.mean', 'Mean - SD': 'r.series.meanMinusSd', 'Mean + SD': 'r.series.meanPlusSd' };
  const STATS = [['sPoints', 'r.stat.points'], ['sMean', 'r.stat.mean'], ['sVariance', 'r.stat.variance'],
    ['sStd', 'r.stat.std'], ['sCv', 'r.stat.cv'], ['sMin', 'r.stat.min'], ['sMax', 'r.stat.max']];

  let state = null;

  function el(tag, attrs = {}, ...children) {
    const e = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs)) {
      if (k === 'class') e.className = v;
      else if (k === 'text') e.textContent = v;
      else if (k.startsWith('on')) e.addEventListener(k.substring(2), v);
      else if (v === true) e.setAttribute(k, '');
      else if (v !== false && v != null) e.setAttribute(k, v);
    }
    for (const c of children) if (c != null) e.append(c);
    return e;
  }

  function select(name, options, value) {
    const s = el('select', { name });
    for (const o of options) s.append(el('option', { value: o.value, text: o.label }));
    if (value != null && options.some((o) => o.value === value)) s.value = value;
    return s;
  }

  function labeled(text, control) {
    return el('label', { class: 'campo-resultado' }, el('span', { text }), control);
  }

  function input(name, value, attrs = {}) {
    return el('input', Object.assign({ name, value: value ?? '', size: 6 }, attrs));
  }

  function checkbox(name, checked) {
    return el('input', { type: 'checkbox', name, checked: !!checked });
  }

  // ---- montagem ----------------------------------------------------------------------------

  // manifest: the run's RunManifest (seed, engine version, scenario SHA), stamped on the PNG
  async function show(runId, root, manifest) {
    const menu = await (await fetch(`${API}/runs/${runId}/menu`)).json();
    if (!menu.types || menu.types.length === 0) return false;
    state = { runId, menu, root, subplots: [], current: 0, manifest: manifest || {} };
    root.replaceChildren();
    root.hidden = false;
    root.append(el('h3', { text: T('r.heading') }));
    if (!menu.complete) {
      root.append(el('p', { class: 'vazio',
        text: T('oldRun') }));
    }
    const form = el('form', { class: 'form-resultados', onsubmit: (e) => { e.preventDefault(); plot(); } });
    state.form = form;
    root.append(form, el('div', { class: 'aviso-resultado', 'data-r': 'aviso' }), el('div', { 'data-r': 'graficos', class: 'subgraficos' }));
    // when uPlot does not load (a damaged copy, a failed request), say so, instead of a screen with no chart and
    // no reason (Phase 5, "robustness"); the tables and the CSV downloads still work
    if (typeof uPlot === 'undefined') {
      root.insertBefore(el('p', { class: 'detalhe-erro', role: 'alert', text: T('r.noChartLibrary') }), form);
    }
    rebuild();
    await plot();
    return true;
  }

  // valores atuais do formulário, para reconstruir os menus sem perder as escolhas
  function values() {
    const v = {};
    if (!state.form) return v;
    for (const e of state.form.elements) {
      if (!e.name) continue;
      v[e.name] = e.type === 'checkbox' ? e.checked : e.value;
    }
    return v;
  }

  function rebuild(changed) {
    const v = values();
    const m = state.menu;
    const f = state.form;
    // on the first build, the graphic the scenario is about (InitialGraphic on the server), not the
    // first entry of each menu, which opened every run on a flat "Muscle Velocity" (Phase 5)
    const first = (!f.elements.length && m.initial) || {};
    f.replaceChildren();
    const type = v.type ?? first.type ?? m.types[0].value;
    const row = el('div', { class: 'linha-resultado' });
    row.append(labeled(T('r.type'), select('type', m.types, type)));
    f.append(row);

    let graphic = null;
    let current = null;
    if (type === 'biomechanical') {
      const muscle = pick(v.nucleus ?? first.nucleus, m.muscles);
      row.append(labeled(T('r.muscle'), select('nucleus', m.muscles, muscle)));
      const graphics = m.biomechanical[muscle] || [];
      graphic = pick(v.graphic ?? first.graphic, graphics);
      const g = graphics.find((x) => x.value === graphic);
      row.append(labeled(T('r.graphic'), select('graphic', graphics, graphic)));
      if (['muscleForce', 'EMG', 'MUsPosition', 'twitchPeak', 'contractionTime', 'halfRelaxation', 'amplitudeMUAP'].includes(graphic)) {
        const units = (m.motorUnits[muscle] || []).filter((u) => graphic === 'muscleForce' || graphic === 'EMG'
          ? !/^(S|FR|FF)$/.test(u.value) : !u.value.includes(':'));
        row.append(labeled(T('r.motorUnits'), select('neuron', units, pick(v.neuron, units))));
      }
      if (graphic === 'EMG') f.append(emgOptions(v));
      current = g;
    } else if (type === 'neural') {
      const elements = m.neural.map((e) => ({ value: e.value, label: e.label }));
      const element = pick(v.element, elements);
      const e = m.neural.find((x) => x.value === element);
      row.append(labeled(T('r.element'), select('element', elements, element)));
      const nucleus = pick(v.nucleus, e.nuclei);
      if (e.nuclei.length > 1 || element !== 'dts') row.append(labeled(element === 'ins' ? T('r.pool') : T('r.muscle'), select('nucleus', e.nuclei, nucleus)));
      else f.append(el('input', { type: 'hidden', name: 'nucleus', value: nucleus }));
      const graphics = e.graphics[nucleus] || [];
      graphic = pick(v.graphic, graphics);
      const g = graphics.find((x) => x.value === graphic);
      let neurons = e.neurons[nucleus] || [];
      if (g && g.stored) neurons = neurons.filter((n) => n.value.includes(':'));
      row.append(labeled(element === 'mns' ? T('r.motoneuron') : element === 'afs' ? T('r.afferent') : element === 'dts' ? T('r.tract') : T('r.interneuron'),
        select('neuron', neurons, pick(v.neuron, neurons))));
      row.append(labeled(T('r.graphic'), select('graphic', graphics, graphic)));
      if (g && g.specs.length) row.append(labeled(T('r.spec'), select('spec', g.specs, pick(v.spec, g.specs))));
      current = g;
    } else if (type === 'properties') {
      const tables = m.properties;
      row.append(labeled(T('r.table'), select('table', tables, pick(v.table, tables))));
    }
    if (type === 'neural' || type === 'biomechanical') {
      f.append(analysisOptions(v, current));
      f.append(advancedOptions(v));
    }
    const buttons = el('div', { class: 'acoes acoes-resultado' },
      el('button', { type: 'submit', text: T('r.plot') }),
      el('a', { href: '#', class: 'botao secundario', text: T('r.csv'), onclick: (ev) => { ev.preventDefault(); download(); } }),
      el('a', { href: '#', class: 'botao secundario', text: T('r.png'), onclick: (ev) => { ev.preventDefault(); png(); } }));
    f.append(buttons);
    for (const e of f.elements) {
      if (['type', 'nucleus', 'element', 'graphic', 'neuron', 'analysis', 'analysisOn', 'advanced', 'numSubplots', 'emgFiltering'].includes(e.name)) {
        e.addEventListener('change', () => {
          rebuild(e.name);
          if (['type', 'nucleus', 'element', 'graphic', 'neuron'].includes(e.name) && !values().holdOn) plot();
          if (e.name === 'numSubplots') layoutSubplots();
        });
      }
    }
    void changed;
  }

  function pick(value, options) {
    if (!options || options.length === 0) return '';
    return options.some((o) => o.value === value) ? value : options[0].value;
  }

  function emgOptions(v) {
    const box = el('fieldset', { class: 'opcoes-resultado' }, el('legend', { text: 'EMG' }));
    const filtering = v.emgFiltering ?? true;
    box.append(labeled(T('r.sampling'), select('emgDecimation',
      [{ value: '1', label: T('r.allSamples') }, { value: '2', label: T('r.oneOf', 2) }, { value: '5', label: T('r.oneOf', 5) }],
      v.emgDecimation ?? '1')));
    box.append(labeled(T('r.emgFiltering'), checkbox('emgFiltering', filtering)));
    if (filtering) {
      box.append(labeled(T('r.fromHz'), input('fcLow', v.fcLow ?? '50')), labeled(T('r.toHz'), input('fcHigh', v.fcHigh ?? '1000')));
      box.append(labeled(T('r.filter'), select('emgFilter', [
        { value: '1st2nd', label: T('r.filter.1st2nd') },
        { value: '3rd3rd', label: T('r.filter.3rd3rd') }], v.emgFilter ?? '1st2nd')));
    }
    box.append(labeled(T('r.emgNoise'), checkbox('emgNoise', v.emgNoise ?? true)));
    box.append(labeled(T('r.emgAttenuation'), checkbox('emgAttenuation', v.emgAttenuation ?? true)));
    return box;
  }

  // The FFT is offered only for series sampled at a constant time step (graphic.uniform, from the
  // server): on spike times, rates, intervals or phase plots it shows frequencies that are not in
  // the signal (interface risk 8).
  function analysisOptions(v, graphic) {
    const box = el('fieldset', { class: 'opcoes-resultado' });
    box.append(labeled(T('r.analysis'), checkbox('analysisOn', v.analysisOn)));
    if (v.analysisOn) {
      const fft = !!(graphic && graphic.uniform);
      const kinds = [{ value: 'parameters', label: T('r.basicStats') }];
      if (fft) kinds.push({ value: 'fft', label: 'FFT' });
      const kind = fft && v.analysis === 'fft' ? 'fft' : 'parameters';
      box.append(labeled(T('r.analysisKind'), select('analysis', kinds, kind)));
      if (kind === 'parameters') {
        for (const [name, key] of STATS) {
          box.append(labeled(T(key), checkbox(name, v[name] ?? true)));
        }
      } else {
        box.append(labeled(T('r.fftPoints'), input('fftPoints', v.fftPoints ?? '')),
          labeled(T('r.periodic'), checkbox('periodic', v.periodic)),
          labeled(T('r.xAxis'), input('fftXmin', v.fftXmin)), labeled(T('r.to'), input('fftXmax', v.fftXmax)),
          labeled(T('r.yAxis'), input('fftYmin', v.fftYmin)), labeled(T('r.to'), input('fftYmax', v.fftYmax)));
      }
    }
    return box;
  }

  function advancedOptions(v) {
    const box = el('fieldset', { class: 'opcoes-resultado' });
    box.append(labeled(T('r.advanced'), checkbox('advanced', v.advanced)));
    if (!v.advanced) return box;
    const n = Number(v.numSubplots || 1);
    const subplots = Array.from({ length: n }, (_, i) => ({ value: String(i), label: String(i + 1) }));
    box.append(labeled(T('r.numSubplots'), select('numSubplots', [1, 2, 3, 4, 5, 6, 7, 8].map((i) => ({ value: String(i), label: String(i) })), String(n))),
      labeled(T('r.subplot'), select('cdSubplot', subplots, pick(v.cdSubplot, subplots))),
      labeled(T('r.holdOn'), checkbox('holdOn', v.holdOn)),
      labeled(T('r.xAxis'), input('xmin', v.xmin)), labeled(T('r.to'), input('xmax', v.xmax)),
      labeled(T('r.yAxis'), input('ymin', v.ymin)), labeled(T('r.to'), input('ymax', v.ymax)),
      labeled(T('r.title'), input('titleLabel', v.titleLabel, { size: 24 })),
      labeled(T('r.xLabel'), input('xLabel', v.xLabel, { size: 16 })),
      labeled(T('r.yLabel'), input('yLabel', v.yLabel, { size: 16 })),
      labeled(T('r.legend'), input('legendLabel', v.legendLabel, { size: 16 })),
      labeled(T('r.randomColors'), checkbox('randomColors', v.randomColors)),
      labeled(T('r.plotColor'), select('graphColor', Object.keys(COLORS).map((c) => ({ value: c, label: T(`r.color.${c}`) })), v.graphColor ?? 'blue')),
      labeled(T('r.darker'), checkbox('darker', v.darker)),
      labeled(T('r.chartHeight'), input('chartHeight', v.chartHeight ?? '300')),
      labeled(T('r.fontSize'), input('fontSize', v.fontSize ?? '12')));
    return box;
  }

  // ---- consulta ----------------------------------------------------------------------------

  function query(v) {
    const p = new URLSearchParams();
    const type = v.type;
    if (type === 'properties') {
      const [element, nucleus] = (v.table || '').split(':');
      p.set('type', 'properties'); p.set('element', element); p.set('nucleus', nucleus);
      return p;
    }
    p.set('type', type);
    for (const k of ['element', 'nucleus', 'neuron', 'graphic', 'spec']) if (v[k]) p.set(k, v[k]);
    if (v.graphic === 'EMG') {
      p.set('emgFilter', v.emgFiltering === false ? 'noFiltering' : (v.emgFilter || '1st2nd'));
      p.set('emgNoise', !!v.emgNoise); p.set('emgAttenuation', !!v.emgAttenuation);
    }
    if (v.analysisOn) {
      p.set('analysis', v.analysis || 'parameters');
      p.set('periodic', !!v.periodic);
    }
    for (const k of NUMBERS) {
      if (v[k] != null && String(v[k]).trim() !== '' && (v.advanced || !['xmin', 'xmax', 'ymin', 'ymax'].includes(k))) {
        p.set(k, String(v[k]).replace(',', '.'));
      }
    }
    return p;
  }

  async function fetchView(params) {
    let r;
    try {
      r = await fetch(`${API}/runs/${state.runId}/view?${params}`);
    } catch (e) {
      return { error: T('sseOffline') };
    }
    if (!r.ok) {
      const problem = await r.json().catch(() => ({}));
      return { error: problem.detail || `erro ${r.status}` };
    }
    return r.json();
  }

  async function plot() {
    const v = values();
    const aviso = state.root.querySelector('[data-r="aviso"]');
    aviso.textContent = '';
    if (v.type && v.type.startsWith('preset:')) return plotPreset(v.type.substring(7));
    if (v.type === 'summary' || v.type === 'properties') {
      const view = await fetchView(v.type === 'summary' ? new URLSearchParams({ type: 'summary' }) : query(v));
      return showTable(view);
    }
    const n = Number(v.advanced ? (v.numSubplots || 1) : 1);
    ensureSubplots(n);
    const index = v.advanced ? Math.min(Number(v.cdSubplot || 0), n - 1) : 0;
    const view = await fetchView(query(v));
    if (view.error) { aviso.textContent = view.error; return; }
    if (view.message) aviso.textContent = view.message;
    const slot = state.subplots[index];
    const overlay = v.advanced && v.holdOn && slot.views.length > 0;
    // Hold On draws the new graphic on the axes of the first one. With other units (a potential in
    // mV over a force in N, or a frequency axis over a time axis) the numbers were drawn against a
    // scale that is not theirs (interface risk 10): the overlay is refused, and the graphic is
    // left as it was.
    if (overlay && !sameAxes(slot.views[0], view)) {
      aviso.textContent = T('holdOn.otherUnits', `${view.xLabel} × ${view.yLabel}`,
        `${slot.views[0].xLabel} × ${slot.views[0].yLabel}`);
      return;
    }
    slot.views = overlay ? slot.views.concat([view]) : [view];
    slot.params = query(v);
    render(slot, v);
    state.current = index;
  }

  function sameAxes(a, b) {
    return a.xLabel === b.xLabel && a.yLabel === b.yLabel;
  }

  async function plotPreset(name) {
    const preset = state.menu.presets.find((p) => p.value === name);
    if (!preset) return;
    ensureSubplots(preset.subplots.length);
    const v = values();
    await Promise.all(preset.subplots.map(async (s, i) => {
      const p = new URLSearchParams();
      for (const k of ['type', 'element', 'nucleus', 'neuron', 'graphic', 'spec']) if (s[k]) p.set(k, s[k]);
      const view = await fetchView(p);
      const slot = state.subplots[i];
      slot.views = view.error ? [] : [view];
      slot.params = p;
      slot.title = s.label;
      render(slot, v, s.label);
    }));
  }

  function ensureSubplots(n) {
    const box = state.root.querySelector('[data-r="graficos"]');
    // a tela de propriedades ou de resumo deixa uma tabela no lugar dos gráficos
    if (box.querySelector('.tabela-resultados')) box.replaceChildren();
    while (state.subplots.length < n) {
      const div = el('div', { class: 'grafico' });
      box.append(div);
      state.subplots.push({ div, views: [], chart: null, params: null });
    }
    while (state.subplots.length > n) {
      const s = state.subplots.pop();
      if (s.chart) s.chart.destroy();
      s.div.remove();
    }
  }

  function layoutSubplots() {
    const v = values();
    ensureSubplots(Number(v.numSubplots || 1));
  }

  // ---- desenho -----------------------------------------------------------------------------

  function color(v, i) {
    if (v.advanced && v.randomColors) return PALETTE[Math.floor(Math.random() * PALETTE.length)];
    const base = v.advanced && v.graphColor ? COLORS[v.graphColor] : null;
    if (i === 0 && base) return v.darker ? shade(base) : base;
    const c = PALETTE[i % PALETTE.length];
    return v.advanced && v.darker ? shade(c) : c;
  }

  function shade(hex) {
    const n = parseInt(hex.slice(1), 16);
    const f = (x) => Math.max(0, Math.round(x * 0.6));
    return '#' + [(n >> 16) & 255, (n >> 8) & 255, n & 255].map((x) => f(x).toString(16).padStart(2, '0')).join('');
  }

  function render(slot, v, presetTitle) {
    if (slot.chart) { slot.chart.destroy(); slot.chart = null; }
    slot.div.replaceChildren();
    if (typeof uPlot === 'undefined') return;
    const views = slot.views.filter((x) => x && x.series);
    // no series, or series without a single point: only the notice
    if (views.length === 0 || views.every((x) => x.series.every((s) => s.x.length === 0))) {
      const msg = slot.views[0] && slot.views[0].message;
      slot.div.append(el('p', { class: 'vazio', text: presetTitle ? `${presetTitle}: ${msg || T('r.noData')}` : (msg || T('r.noData')) }));
      return;
    }
    const first = views[0];
    const adv = !!v.advanced;
    const title = (adv && v.titleLabel) || presetTitle || first.title;
    const xLabel = (adv && v.xLabel) || first.xLabel;
    const yLabel = (adv && v.yLabel) || first.yLabel;
    const font = `${Number((adv && v.fontSize) || 12)}px system-ui, sans-serif`;
    const height = Number((adv && v.chartHeight) || 300);
    const series = [{}];
    const data = [null];
    let k = 0;
    for (const view of views) {
      const points = view.kind === 'pontos';
      const bars = view.kind === 'histograma';
      for (const s of view.series) {
        const c = color(v, k);
        const isStat = /^Mean/.test(s.label);
        series.push({
          label: (adv && v.legendLabel && k === 0) ? v.legendLabel : STAT_SERIES[s.label] ? T(STAT_SERIES[s.label]) : s.label,
          stroke: isStat ? '#888' : c,
          fill: bars ? c + '99' : undefined,
          width: isStat ? 1 : 1.5,
          dash: isStat ? (s.label !== 'Mean' ? [4, 4] : undefined) : bars || points ? undefined : DASHES[k % DASHES.length],
          // dispersão: o construtor de pontos do uPlot desenha todos os pontos, sem esconder os densos
          paths: points && !isStat ? uPlot.paths.points() : bars ? uPlot.paths.bars({ size: [0.95, Infinity], align: 0 }) : uPlot.paths.linear(),
          points: points && !isStat ? { show: false, size: 3, fill: c, stroke: c } : { show: false },
        });
        data.push([s.x, s.y]);
        k++;
      }
    }
    const axis = { font, labelFont: font, stroke: getComputedStyle(document.documentElement).getPropertyValue('--texto').trim() || '#222' };
    const scales = { x: { time: false }, y: {} };
    if (adv) {
      const num = (x) => (x != null && String(x).trim() !== '' ? Number(String(x).replace(',', '.')) : null);
      const [x0, x1, y0, y1] = [num(v.xmin), num(v.xmax), num(v.ymin), num(v.ymax)];
      if (x0 != null && x1 != null && x0 < x1) scales.x.range = [x0, x1];
      if (y0 != null && y1 != null && y0 < y1) scales.y.range = [y0, y1];
    }
    // Um ponto só (a propriedade de um único neurônio), ou todos na mesma abscissa: no modo de
    // dispersão o uPlot não abre o eixo sozinho, e com mínimo igual ao máximo ele entra em laço ao
    // calcular as divisões — a aba inteira trava. O eixo então é aberto aqui, em volta do valor.
    const extent = (i) => {
      let min = Infinity;
      let max = -Infinity;
      for (const d of data) {
        if (!d) continue;
        for (const value of d[i]) {
          if (value == null || !Number.isFinite(value)) continue;
          if (value < min) min = value;
          if (value > max) max = value;
        }
      }
      return min <= max ? [min, max] : null;
    };
    const around = (e) => { const pad = Math.abs(e[0]) * 0.05 || 1; return [e[0] - pad, e[1] + pad]; };
    const ex = extent(0);
    const ey = extent(1);
    if (!scales.x.range && ex && ex[0] === ex[1]) scales.x.range = around(ex);
    if (!scales.y.range && ey && ey[0] === ey[1]) scales.y.range = around(ey);
    const opts = {
      mode: 2,
      title,
      width: Math.max(320, slot.div.clientWidth || 600),
      height,
      scales,
      axes: [Object.assign({ label: xLabel }, axis), Object.assign({ label: yLabel }, axis)],
      series,
    };
    slot.chart = new uPlot(opts, data, slot.div);
    const stats = first.stats;
    if (stats && v.analysisOn && (v.analysis || 'parameters') === 'parameters') {
      const items = [];
      const fmt = (x) => (Number.isFinite(x) ? Number(x.toPrecision(6)) : x);
      const value = { sPoints: stats.points, sMean: fmt(stats.mean), sVariance: fmt(stats.variance), sStd: fmt(stats.std),
        sCv: fmt(stats.cv), sMin: fmt(stats.min), sMax: fmt(stats.max) };
      for (const [name, key] of STATS) if (v[name] ?? true) items.push(`${T(key)}: ${value[name]}`);
      slot.div.append(el('ul', { class: 'estatisticas' }, ...items.map((t) => el('li', { text: t }))));
    }
  }

  function showTable(view) {
    const box = state.root.querySelector('[data-r="graficos"]');
    state.subplots.forEach((s) => s.chart && s.chart.destroy());
    state.subplots = [];
    box.replaceChildren();
    const aviso = state.root.querySelector('[data-r="aviso"]');
    if (view.error || view.message) aviso.textContent = view.error || view.message;
    if (!view.table) return;
    const limit = 2000;
    const table = el('table', { class: 'tabela tabela-resultados' });
    table.append(el('thead', {}, el('tr', {}, ...view.table.columns.map((c) => el('th', { scope: 'col', text: c })))));
    const body = el('tbody');
    for (const row of view.table.rows.slice(0, limit)) body.append(el('tr', {}, ...row.map((c) => el('td', { text: c }))));
    table.append(body);
    box.append(el('h4', { text: view.title }), el('div', { class: 'tabela-rolavel' }, table));
    if (view.table.rows.length > limit) {
      aviso.textContent = T('r.showing', limit, view.table.rows.length);
    }
    state.tableParams = view.title === 'Summary' ? new URLSearchParams({ type: 'summary' }) : query(values());
  }

  function download() {
    const v = values();
    let params;
    if (v.type === 'summary' || v.type === 'properties') params = state.tableParams || query(v);
    else {
      const slot = state.subplots[state.current] || state.subplots[0];
      params = slot && slot.params ? slot.params : query(v);
    }
    window.location.href = `${API}/runs/${state.runId}/view.csv?${params}`;
  }

  // The exported figure must say which run made it (interface risk 5). It used to be always
  // "chart.png" with only the plot area: two figures of two runs were indistinguishable and
  // overwrote each other. Now the file is named <graphic>-<runId>.png, and the image carries the
  // chart title above the plot and the run, seed, engine version and scenario SHA below it.
  function pngName(params, runId) {
    const graphic = (params && params.get('graphic')) || 'chart';
    return `${graphic.replace(/[^A-Za-z0-9_-]/g, '_')}-${runId}.png`;
  }

  function provenanceLine() {
    const m = state.manifest || {};
    const parts = [`ReMoto run ${state.runId}`, `seed ${m.seed ?? '?'}`, `engine ${m.engineVersion ?? '?'}`];
    if (m.scenarioSha256) parts.push(`scenario sha256 ${m.scenarioSha256.slice(0, 12)}`);
    return parts.join(' · ');
  }

  function png() {
    const slot = state.subplots[state.current] || state.subplots[0];
    if (!slot || !slot.chart) return;
    const plotArea = slot.chart.ctx.canvas;
    const titleNode = slot.chart.root.querySelector('.u-title');
    const title = titleNode ? titleNode.textContent : '';
    const ratio = plotArea.width / Math.max(1, plotArea.clientWidth || plotArea.width);
    const size = Math.round(12 * ratio);
    const band = Math.round(size * 2);
    const out = document.createElement('canvas');
    out.width = plotArea.width;
    out.height = plotArea.height + 2 * band;
    const g = out.getContext('2d');
    g.fillStyle = '#ffffff';
    g.fillRect(0, 0, out.width, out.height);
    g.drawImage(plotArea, 0, band);
    g.textBaseline = 'middle';
    const write = (text, y, bold, color) => {
      let px = bold ? Math.round(size * 1.15) : size;
      g.font = `${bold ? 'bold ' : ''}${px}px system-ui, sans-serif`;
      // shrink a long line until it fits instead of cutting the run id off the image
      while (px > 6 && g.measureText(text).width > out.width - 2 * size) {
        px--;
        g.font = `${bold ? 'bold ' : ''}${px}px system-ui, sans-serif`;
      }
      g.fillStyle = color;
      g.fillText(text, size, y);
    };
    if (title) write(title, band / 2, true, '#222222');
    write(provenanceLine(), plotArea.height + band + band / 2, false, '#444444');
    const a = el('a', { href: out.toDataURL('image/png'), download: pngName(slot.params, state.runId) });
    document.body.append(a);
    a.click();
    a.remove();
  }

  function clear() {
    if (state) {
      state.subplots.forEach((s) => s.chart && s.chart.destroy());
      state.root.replaceChildren();
      state.root.hidden = true;
    }
    state = null;
  }

  window.ReMotoResults = { show, clear };
})();
