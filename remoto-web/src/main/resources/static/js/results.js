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

  // Every request of the page says the language of the page. The language cookie is of the whole
  // browser, and another tab in another language changed the parts that this one fetched after
  // loading (issue #72, S8); the server reads this header before the cookie, and does not store it.
  const send = (url, init = {}) => fetch(url, { ...init,
    headers: { ...(init.headers || {}), 'X-ReMoto-Lang': document.documentElement.lang } });

  // Numbers on screen in the decimal mark of the page (issue #72, details: the Portuguese page
  // wrote "0,5" in the editor and "0.5" here). uPlot numbers its axes in the language of the
  // browser, not of the page; the CSV keeps the point.
  const LANG = document.documentElement.lang || 'en';
  const NUMBER = new Intl.NumberFormat(LANG);
  const MARK = NUMBER.format(1.5).charAt(1);
  // only the mark changes, not the digits: "12.3456" becomes "12,3456", and a text stays as it is
  const decimal = (c) => {
    const s = typeof c === 'number' ? String(c) : c;
    return typeof s === 'string' && /^-?[0-9]+[.][0-9]+([eE][-+]?[0-9]+)?$/.test(s) ? s.replace('.', MARK) : s;
  };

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
    'fftXmin', 'fftXmax', 'fftYmin', 'fftYmax', 'unitFrom', 'unitTo', 'unitMaxIsi'];

  // The discharge statistics of each unit (issue #22): the graphics, and what in the header of a
  // reference file says that a column is the quantity of each one. A column is preselected only
  // when its name says so or when it is the only one: comparing with the wrong column draws a
  // plausible figure of the wrong data.
  const UNIT_GRAPHICS = { unitRate: /rate|taxa|freq|hz/i, unitIsiCv: /cv(?![\s_-]*[2₂])/i, unitCv2: /cv[\s_-]*[2₂]/i };

  // The layered noise of the EMG (issue #21): form field, the name of its label and its default,
  // the one of LayeredEmgNoise.Profile.DEFAULT on the server (LayeredNoiseParamsTest keeps the two
  // equal). The mains frequency is a menu of its own, after the level of the mains. An empty SNR is
  // sent as "none": the levels as given, absolute.
  const LAYERS = [['emgSnrDb', 'snrDb', '20'], ['emgFloorUv', 'floorUv', '5'], ['emgSlope', 'slope', '-0.5'],
    ['emgAcHz', 'acCouplingHz', '10'], ['emgFloorUpToHz', 'floorUpToHz', '1000'], ['emgMainsUv', 'mainsUv', '2'],
    ['emgDriftUv', 'driftUv', '20']];
  const MAINS_HZ = '60';

  // the statistics offered, in the order of the original screen: form field and text key
  // the statistics lines come from the server by these names, which tell them apart; shown in the page language
  const STAT_SERIES = { 'Mean': 'r.series.mean', 'Mean - SD': 'r.series.meanMinusSd', 'Mean + SD': 'r.series.meanPlusSd' };
  const STATS = [['sPoints', 'r.stat.points'], ['sMean', 'r.stat.mean'], ['sVariance', 'r.stat.variance'],
    ['sStd', 'r.stat.std'], ['sCv', 'r.stat.cv'], ['sMin', 'r.stat.min'], ['sMax', 'r.stat.max']];

  const SYNC_KEY = 'remoto-tempo';
  // the ranges accepted for the two free numbers of the advanced settings, in px (interface risk 15)
  const HEIGHT = [100, 2000];
  const FONT = [6, 40];

  let state = null;
  // a run opened while another was still loading takes the panel (interface risk 14)
  let showing = 0;

  // The charts follow the width of the panel: uPlot draws at the width it is given, and a window
  // made narrower or wider kept the width of the last Plot, with the title cut or a scroll bar under
  // the chart until Plot was clicked again (issue #72, S12). One observer, on the box of the
  // subplots of the panel shown; the new widths are applied once per frame.
  let resizeFrame = 0;
  const resizeWatcher = typeof ResizeObserver === 'function'
    ? new ResizeObserver(() => {
      if (resizeFrame) return;
      resizeFrame = requestAnimationFrame(() => { resizeFrame = 0; resizeCharts(); });
    })
    : null;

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
    const ticket = ++showing;
    const menu = await (await send(`${API}/runs/${runId}/menu`)).json();
    // superseded: null, not false, which means a run of another engine and draws the plain graphics
    if (ticket !== showing) return null;
    if (!menu.types || menu.types.length === 0) return false;
    state = { runId, menu, root, subplots: [], current: 0, manifest: manifest || {}, tableGen: 0, tableController: null };
    root.replaceChildren();
    root.hidden = false;
    root.append(el('h3', { text: T('r.heading') }));
    if (!menu.complete) {
      root.append(el('p', { class: 'vazio',
        text: T('oldRun') }));
    }
    const form = el('form', { class: 'form-resultados', onsubmit: (e) => { e.preventDefault(); plot(); } });
    state.form = form;
    root.append(form, el('div', { class: 'aviso-resultado', 'data-r': 'aviso' }),
      el('p', { class: 'nota-subgraficos', 'data-r': 'nota', hidden: true }),
      el('div', { 'data-r': 'graficos', class: 'subgraficos' }));
    if (resizeWatcher) {
      resizeWatcher.disconnect();
      resizeWatcher.observe(root.querySelector('[data-r="graficos"]'));
    }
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
      if (UNIT_GRAPHICS[graphic]) f.append(unitOptions(v, graphic));
      current = g;
    } else if (type === 'properties') {
      const tables = m.properties;
      row.append(labeled(T('r.table'), select('table', tables, pick(v.table, tables))));
    }
    if (type === 'neural' || type === 'biomechanical') {
      f.append(analysisOptions(v, current));
      f.append(advancedOptions(v));
    }
    const csv = el('a', { href: '#', class: 'botao secundario', text: T('r.csv'), onclick: (ev) => { ev.preventDefault(); download(); } });
    const png = el('a', { href: '#', class: 'botao secundario', text: T('r.png'), onclick: (ev) => { ev.preventDefault(); downloadPng(); } });
    state.buttons = { csv, png };
    f.append(el('div', { class: 'acoes acoes-resultado' }, el('button', { type: 'submit', text: T('r.plot') }), csv, png));
    for (const e of f.elements) {
      if (e.name === 'cdSubplot') e.addEventListener('change', () => selectSubplot(Number(e.value)));
      if (['type', 'nucleus', 'element', 'graphic', 'neuron', 'analysis', 'analysisOn', 'advanced', 'numSubplots', 'emgFiltering',
        'emgNoise', 'emgNoiseModel'].includes(e.name)) {
        e.addEventListener('change', () => {
          rebuild(e.name);
          if (['type', 'nucleus', 'element', 'graphic', 'neuron'].includes(e.name) && !values().holdOn) plot();
          if (e.name === 'numSubplots') layoutSubplots();
        });
      }
    }
    markCurrent();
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
      box.append(labeled(T('r.fromHz'), input('fcLow', v.fcLow ?? '50', { inputmode: 'decimal' })),
        labeled(T('r.toHz'), input('fcHigh', v.fcHigh ?? '1000', { inputmode: 'decimal' })),
        el('p', { class: 'nota-campo', text: T('r.band.hint') }));
      box.append(labeled(T('r.filter'), select('emgFilter', [
        { value: '1st2nd', label: T('r.filter.1st2nd') },
        { value: '3rd3rd', label: T('r.filter.3rd3rd') }], v.emgFilter ?? '1st2nd')));
    }
    const noise = v.emgNoise ?? true;
    box.append(labeled(T('r.emgNoise'), checkbox('emgNoise', noise)));
    if (noise) {
      const model = v.emgNoiseModel === 'layered' ? 'layered' : 'white';
      box.append(labeled(T('r.emgNoiseModel'), select('emgNoiseModel', [
        { value: 'white', label: T('r.emgNoise.white') },
        { value: 'layered', label: T('r.emgNoise.layered') }], model)));
      if (model === 'layered') {
        for (const [name, label, value] of LAYERS) {
          box.append(labeled(T(`r.emgLayer.${label}`), input(name, v[name] ?? value, { inputmode: 'decimal' })));
          if (name === 'emgMainsUv') {
            box.append(labeled(T('r.emgLayer.mainsHz'), select('emgMainsHz',
              [{ value: '60', label: '60 Hz' }, { value: '50', label: '50 Hz' }], v.emgMainsHz ?? MAINS_HZ)));
          }
        }
        box.append(el('p', { class: 'nota-campo', text: T('r.emgLayers.hint') }));
      }
    }
    box.append(labeled(T('r.emgAttenuation'), checkbox('emgAttenuation', v.emgAttenuation ?? true)));
    return box;
  }

  // The window and the pause rule of the statistics of each unit, and the reference their
  // distribution is compared with. The reference is read from a CSV in this browser and kept in
  // state, not in a form field, which a rebuild of the menus would empty: only the values of the
  // chosen column go with a request, and nothing of it is stored on the server.
  function unitOptions(v, graphic) {
    const box = el('fieldset', { class: 'opcoes-resultado' }, el('legend', { text: T('r.units.legend') }));
    box.append(labeled(T('r.units.from'), input('unitFrom', v.unitFrom, { inputmode: 'decimal' })),
      labeled(T('r.units.to'), input('unitTo', v.unitTo, { inputmode: 'decimal' })),
      labeled(T('r.units.maxIsi'), input('unitMaxIsi', v.unitMaxIsi, { inputmode: 'decimal' })),
      el('p', { class: 'nota-campo', text: T('r.units.hint') }));
    box.append(labeled(T('r.units.reference'), el('input', { type: 'file', accept: '.csv,.tsv,.txt,text/csv,text/plain',
      'data-r': 'referencia', onchange: (e) => loadReference(e.target.files[0], graphic) })));
    const ref = state.reference;
    if (ref) {
      // another graphic is another quantity: the column chosen for the rate is not the one of the CV₂
      if (ref.graphic !== graphic) {
        ref.column = referenceColumn(ref.columns, graphic);
        ref.graphic = graphic;
      }
      const columns = ref.columns.map((c, i) => ({ value: String(i), label: c.name }));
      if (ref.column < 0) columns.unshift({ value: '-1', label: '—' });
      const column = select('referenceColumn', columns, String(ref.column));
      column.addEventListener('change', () => { ref.column = Number(column.value); rebuild(); plot(); });
      box.append(labeled(T('r.units.column'), column));
      if (ref.column >= 0) {
        box.append(el('span', { class: 'campo-resultado', 'data-r': 'referencia-lida',
          text: T('r.units.loaded', ref.name, ref.columns[ref.column].values.length) }));
      }
      box.append(el('button', { type: 'button', class: 'secundario', text: T('r.units.remove'),
        onclick: () => { state.reference = null; rebuild(); plot(); } }));
    }
    box.append(el('p', { class: 'nota-campo', text: T('r.units.reference.hint') }));
    return box;
  }

  // The columns of numbers of a reference file: comma, semicolon or tab between columns, lines
  // that start with # skipped, a first line that is not all numbers taken as the header. A column
  // with a cell that is not a number is not offered (a decimal comma would be read as another value).
  function referenceColumns(text) {
    const rows = [];
    for (const raw of text.replace(/^\uFEFF/, '').split(/\r?\n/)) {
      const line = raw.trim();
      if (!line || line.startsWith('#')) continue;
      const separator = raw.includes('\t') ? '\t' : raw.includes(';') ? ';' : ',';
      rows.push(raw.split(separator).map((c) => c.trim().replace(/^"|"$/g, '')));
    }
    if (rows.length === 0) return [];
    const numeric = (c) => c !== '' && Number.isFinite(Number(c));
    const header = rows[0].some((c) => c !== '' && !numeric(c)) ? rows.shift() : null;
    const width = Math.max(header ? header.length : 0, ...rows.map((r) => r.length));
    const columns = [];
    for (let i = 0; i < width; i++) {
      const cells = rows.map((r) => r[i]).filter((c) => c != null && c !== '');
      if (cells.length < 2 || !cells.every(numeric)) continue;
      columns.push({ name: header && header[i] ? header[i] : T('r.units.columnNumber', i + 1), values: cells.map(Number) });
    }
    return columns;
  }

  // The column of a reference for a graphic: the one its name says, or the only one; otherwise
  // none (-1), and the reference is not sent until the person chooses.
  function referenceColumn(columns, graphic) {
    const named = columns.findIndex((c) => UNIT_GRAPHICS[graphic].test(c.name));
    return named >= 0 ? named : columns.length === 1 ? 0 : -1;
  }

  async function loadReference(file, graphic) {
    if (!file) return;
    const ticket = showing;
    const columns = referenceColumns(await file.text());
    if (ticket !== showing || !state) return;
    if (columns.length === 0) {
      state.root.querySelector('[data-r="aviso"]').textContent = T('r.units.badFile', file.name);
      return;
    }
    state.reference = { name: file.name, columns, column: referenceColumn(columns, graphic), graphic };
    rebuild();
    plot();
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
      if (v.emgNoise && v.emgNoiseModel === 'layered') {
        p.set('emgNoiseModel', 'layered');
        for (const [name] of LAYERS) {
          if (v[name] != null && String(v[name]).trim() !== '') p.set(name, String(v[name]).trim().replace(',', '.'));
          else if (name === 'emgSnrDb') p.set(name, 'none');
        }
        p.set('emgMainsHz', v.emgMainsHz || MAINS_HZ);
      }
    }
    if (type === 'neural' && UNIT_GRAPHICS[v.graphic] && state.reference && state.reference.column >= 0) {
      p.set('reference', state.reference.columns[state.reference.column].values.join(','));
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

  // A reference distribution may be longer than a URL can be: a view with one is asked by POST,
  // with the same fields in the body. It reads all the same, and the CSRF token goes with it as
  // with every POST of the page.
  function request(path, params, signal) {
    const url = `${API}/runs/${state.runId}/${path}`;
    if (!params.has('reference')) return send(`${url}?${params}`, { signal });
    const token = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='));
    return send(url, { method: 'POST', body: new URLSearchParams(params), signal,
      headers: { 'X-XSRF-TOKEN': token ? decodeURIComponent(token.substring('XSRF-TOKEN='.length)) : '' } });
  }

  async function fetchView(params, signal) {
    let r;
    try {
      r = await request('view', params, signal);
    } catch (e) {
      return e.name === 'AbortError' ? { aborted: true } : { error: T('sseOffline') };
    }
    if (!r.ok) {
      const problem = await r.json().catch(() => ({}));
      return { error: problem.detail || `erro ${r.status}` };
    }
    return r.json().catch((e) => (e.name === 'AbortError' ? { aborted: true } : { error: T('sseOffline') }));
  }

  // ---- the last request asked for wins -------------------------------------------------------
  // Interface risk 14: every change of a menu sent a request, with no way to cancel it nor to tell
  // an old answer from a new one. A slow answer that arrived last was drawn under menus that
  // already showed another choice, and a figure saved then had the legend of one choice and the
  // data of another. Now a request for a subplot cancels the one it was still waiting for, an
  // answer that is no longer the last one asked for is dropped, and a subplot waiting says so.
  function claim(slot) {
    dropTable();
    if (slot.controller) slot.controller.abort();
    const ticket = { state, n: ++slot.gen, controller: new AbortController() };
    slot.controller = ticket.controller;
    slot.div.classList.add('carregando');
    slot.div.setAttribute('aria-busy', 'true');
    return ticket;
  }

  function holds(slot, ticket) {
    return state === ticket.state && state.subplots.includes(slot) && slot.gen === ticket.n;
  }

  function settle(slot) {
    slot.controller = null;
    slot.div.classList.remove('carregando');
    slot.div.removeAttribute('aria-busy');
  }

  // a table takes the place of every subplot: asking for one cancels what they wait for, and a
  // graphic asked for after it cancels the table
  function dropTable() {
    if (state.tableController) state.tableController.abort();
    state.tableController = null;
    state.tableGen++;
  }

  function claimTable() {
    dropTable();
    for (const s of state.subplots) {
      if (s.controller) s.controller.abort();
      s.gen++;
      settle(s);
    }
    const ticket = { state, n: state.tableGen, controller: new AbortController() };
    state.tableController = ticket.controller;
    return ticket;
  }

  function holdsTable(ticket) {
    return state === ticket.state && state.tableGen === ticket.n;
  }

  // Interface risk 15: chart height and font size were free numbers, and a word or an absurd value
  // went straight into the chart. A value out of range is refused with the range, not replaced in
  // silence by another: a value that changes with no reason given is a defect of its own.
  function advancedNumbers(v) {
    if (!v.advanced) return null;
    for (const [name, [min, max], key] of [['chartHeight', HEIGHT, 'r.chartHeight.range'], ['fontSize', FONT, 'r.fontSize.range']]) {
      const text = String(v[name] ?? '').trim();
      if (text === '') continue;
      const x = Number(text.replace(',', '.'));
      if (!(x >= min && x <= max)) return T(key, min, max, text);
    }
    return null;
  }

  function size(v, name, fallback) {
    const text = String((v.advanced && v[name]) || '').trim();
    return text === '' ? fallback : Number(text.replace(',', '.'));
  }

  async function plot() {
    const v = values();
    const aviso = state.root.querySelector('[data-r="aviso"]');
    aviso.textContent = '';
    if (v.type && v.type.startsWith('preset:')) return plotPreset(v.type.substring(7));
    if (v.type === 'summary' || v.type === 'properties') {
      const params = v.type === 'summary' ? new URLSearchParams({ type: 'summary' }) : query(v);
      const ticket = claimTable();
      const view = await fetchView(params, ticket.controller.signal);
      if (view.aborted || !holdsTable(ticket)) return;
      state.tableController = null;
      return showTable(view, params);
    }
    const invalid = advancedNumbers(v);
    if (invalid) { aviso.textContent = invalid; return; }
    const n = Number(v.advanced ? (v.numSubplots || 1) : 1);
    ensureSubplots(n);
    const index = v.advanced ? Math.min(Number(v.cdSubplot || 0), n - 1) : 0;
    const slot = state.subplots[index];
    selectSubplot(index);
    const params = query(v);
    const ticket = claim(slot);
    const view = await fetchView(params, ticket.controller.signal);
    if (view.aborted || !holds(slot, ticket)) return;
    settle(slot);
    const overlay = v.advanced && v.holdOn && slot.views.length > 0;
    if (view.error) {
      aviso.textContent = view.error;
      // The graphic drawn before is not the one the menus now ask for, and it stayed on screen as
      // the source of the downloads: it goes, and the reason takes its place. With Hold On the
      // graphics already drawn stay, and nothing is added to them.
      if (!overlay) {
        slot.views = [];
        slot.error = view.error;
        slot.params = null;
        render(slot, v);
        syncAxes();
      }
      return;
    }
    if (view.message) aviso.textContent = view.message;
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
    slot.error = null;
    slot.params = params;
    render(slot, v);
    syncAxes();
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
      const slot = state.subplots[i];
      const ticket = claim(slot);
      const view = await fetchView(p, ticket.controller.signal);
      if (view.aborted || !holds(slot, ticket)) return;
      settle(slot);
      slot.views = view.error ? [] : [view];
      slot.error = view.error || null;
      slot.params = view.error ? null : p;
      slot.title = s.label;
      render(slot, v, s.label);
      syncAxes();
    }));
  }

  function ensureSubplots(n) {
    const box = state.root.querySelector('[data-r="graficos"]');
    // a tela de propriedades ou de resumo deixa uma tabela no lugar dos gráficos
    if (box.querySelector('.tabela-resultados')) box.replaceChildren();
    while (state.subplots.length < n) {
      const i = state.subplots.length;
      const head = el('button', { type: 'button', class: 'cabeca-subgrafico', title: T('r.subplot.pick'), onclick: () => selectSubplot(i) });
      const body = el('div', { class: 'corpo-subgrafico' });
      const div = el('div', { class: 'grafico' }, head, body);
      box.append(div);
      state.subplots.push({ div, head, body, views: [], chart: null, params: null, error: null, gen: 0, controller: null });
    }
    while (state.subplots.length > n) {
      const s = state.subplots.pop();
      if (s.controller) s.controller.abort();
      if (s.chart) s.chart.destroy();
      s.div.remove();
    }
    markCurrent();
    syncAxes();
  }

  // Interface risk 13: with several subplots nothing said which one was the "current", the one
  // Download CSV and Download PNG take (and after a ready-made layout it was never updated: the
  // downloads came from the first subplot whatever one was looked at). The current subplot is
  // marked, its number is on the download buttons, and a click on the heading of another makes
  // that one the current (and, with the advanced settings, the one Plot draws on).
  function markCurrent() {
    if (!state) return;
    const n = state.subplots.length;
    if (state.current >= n) state.current = Math.max(0, n - 1);
    state.subplots.forEach((s, i) => {
      const on = n > 1 && i === state.current;
      s.div.classList.toggle('atual', on);
      s.head.hidden = n < 2;
      s.head.setAttribute('aria-pressed', String(on));
      s.head.replaceChildren(el('strong', { text: T('r.subplot.n', i + 1) }));
      if (on) s.head.append(el('span', { class: 'rotulo-atual', text: ` — ${T('r.subplot.current')}` }));
    });
    if (state.buttons) {
      state.buttons.csv.textContent = n > 1 ? T('r.csv.of', state.current + 1) : T('r.csv');
      state.buttons.png.textContent = n > 1 ? T('r.png.of', state.current + 1) : T('r.png');
    }
  }

  function selectSubplot(i) {
    if (!state || !state.subplots[i]) return;
    state.current = i;
    const field = state.form && state.form.elements.namedItem('cdSubplot');
    if (field) field.value = String(i);
    markCurrent();
  }

  // Interface risk 13: stacked subplots each scaled time to their own data, and the cursor moved in
  // one of them only, so a spike at 120 ms in one stood above 150 ms of the force in the next.
  // Reading cause and effect between firing, force and angle on time axes that do not line up is
  // the mistake the classic figure of the ReMoto exists to avoid. The subplots against time now
  // share the range of time (the union of their data), the cursor and the zoom; a subplot with
  // its own X axis limits keeps them, and shares only the cursor.
  function syncAxes() {
    if (!state) return;
    // one width for all: a subplot drawn before the page grew a scroll bar was wider than the
    // ones drawn after it, and the same instant fell a few pixels apart
    resizeCharts();
    const group = state.subplots.filter((s) => s.chart && s.timeAxis && !s.ownX && s.extentX);
    let range = null;
    if (group.length > 1) {
      const min = Math.min(...group.map((s) => s.extentX[0]));
      const max = Math.max(...group.map((s) => s.extentX[1]));
      if (max > min) range = [min, max];
    }
    for (const s of state.subplots) s.sharedX = range && group.includes(s) ? range : null;
    if (range) for (const s of group) s.chart.setScale('x', { min: range[0], max: range[1] });
    const note = state.root.querySelector('[data-r="nota"]');
    const linked = state.subplots.filter((s) => s.chart && s.timeAxis).length > 1;
    if (note) {
      note.hidden = !linked;
      note.textContent = linked ? T('r.sharedX') : '';
    }
  }

  // The axis the subplots share is the time of the simulation. Its label comes in the language of
  // the page ("Time [ms]", "Tempo [ms]"), but not its unit: of the x axes of the graphics, only time
  // and the ISI of a histogram are in ms (ResultsScreenRisksTest checks it against Graphics).
  function againstTime(view) {
    return view.kind !== 'histograma' && /\[ms\]\s*$/.test(view.xLabel || '');
  }

  // a zoom in one subplot against time is the zoom of all of them
  function followZoom(from, u) {
    if (!state || !from.timeAxis || from.ownX) return;
    const { min, max } = u.scales.x;
    if (min == null || max == null) return;
    const close = (a, b) => Math.abs(a - b) <= 1e-9 * Math.max(1, Math.abs(max - min));
    for (const s of state.subplots) {
      if (s === from || !s.chart || !s.timeAxis || s.ownX) continue;
      const x = s.chart.scales.x;
      if (close(x.min, min) && close(x.max, max)) continue;
      s.chart.setScale('x', { min, max });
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
    slot.body.replaceChildren();
    slot.timeAxis = false;
    if (typeof uPlot === 'undefined') return;
    const views = slot.views.filter((x) => x && x.series);
    // no series, or series without a single point: only the notice
    if (views.length === 0 || views.every((x) => x.series.every((s) => s.x.length === 0))) {
      const msg = slot.error || (slot.views[0] && slot.views[0].message);
      slot.body.append(el('p', { class: 'vazio', text: presetTitle ? `${presetTitle}: ${msg || T('r.noData')}` : (msg || T('r.noData')) }));
      return;
    }
    const first = views[0];
    const adv = !!v.advanced;
    const title = (adv && v.titleLabel) || presetTitle || first.title;
    const xLabel = (adv && v.xLabel) || first.xLabel;
    const yLabel = (adv && v.yLabel) || first.yLabel;
    const font = `${size(v, 'fontSize', 12)}px system-ui, sans-serif`;
    const height = size(v, 'chartHeight', 300);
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
    const axis = { font, labelFont: font, stroke: getComputedStyle(document.documentElement).getPropertyValue('--texto').trim() || '#222',
      values: (u, splits) => splits.map((s) => (s == null ? '' : NUMBER.format(s))) };
    const scales = { x: { time: false }, y: {} };
    if (adv) {
      const num = (x) => (x != null && String(x).trim() !== '' ? Number(String(x).replace(',', '.')) : null);
      const [x0, x1, y0, y1] = [num(v.xmin), num(v.xmax), num(v.ymin), num(v.ymax)];
      if (x0 != null && x1 != null && x0 < x1) scales.x.range = [x0, x1];
      if (y0 != null && y1 != null && y0 < y1) scales.y.range = [y0, y1];
    }
    const ownX = !!scales.x.range;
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
    // against time, the subplots share the range of time (syncAxes), the cursor and the zoom; a
    // double click goes back to the shared range, not to the data of this subplot alone
    slot.timeAxis = againstTime(first);
    slot.ownX = ownX;
    slot.extentX = ex && ex[0] < ex[1] ? ex : null;
    const fixedX = scales.x.range;
    if (slot.timeAxis && !ownX) {
      scales.x.range = (u, min, max) => (slot.sharedX ? slot.sharedX.slice() : fixedX ? fixedX.slice() : [min, max]);
    }
    const opts = {
      mode: 2,
      title,
      width: Math.max(320, slot.body.clientWidth || slot.div.clientWidth || 600),
      height,
      scales,
      axes: [Object.assign({ label: xLabel }, axis), Object.assign({ label: yLabel }, axis)],
      series,
    };
    if (slot.timeAxis) {
      // the same width for the y axis of every subplot against time: with the width of their own
      // numbers the plot areas began a few pixels apart, and one instant was not on one vertical
      opts.axes[1].size = Math.round(size(v, 'fontSize', 12) * 6.5);
      opts.cursor = { sync: { key: SYNC_KEY, scales: ['x', null] } };
      opts.hooks = { setScale: [(u, key) => { if (key === 'x') followZoom(slot, u); }] };
    }
    slot.chart = new uPlot(opts, data, slot.body);
    const stats = first.stats;
    if (stats && v.analysisOn && (v.analysis || 'parameters') === 'parameters') {
      // Interface risk 15: "Mean: 12.3456" had no unit, and went into the notebook without a
      // dimension. The quantity heads the list, and each number carries the unit of the y axis
      // (the variance its square; the coefficient of variation has none).
      const unit = /\[([^\]]+)\]\s*$/.exec(first.yLabel || '');
      const u = unit ? ` [${unit[1]}]` : '';
      const items = [];
      // NaN arrives as the string "NaN" (no points, or a CV with a mean of zero): undefined, a dash
      const fmt = (x) => (Number.isFinite(x) ? decimal(Number(x.toPrecision(6))) : '—');
      const value = { sPoints: stats.points, sMean: `${fmt(stats.mean)}${u}`,
        sVariance: `${fmt(stats.variance)}${unit ? `${u}²` : ''}`, sStd: `${fmt(stats.std)}${u}`,
        sCv: `${fmt(stats.cv)} ${T('r.stat.cv.unit')}`, sMin: `${fmt(stats.min)}${u}`, sMax: `${fmt(stats.max)}${u}` };
      for (const [name, key] of STATS) if (v[name] ?? true) items.push(`${T(key)}: ${value[name]}`);
      slot.body.append(el('p', { class: 'estatisticas-de', text: T('r.statsOf', `${first.title} — ${first.yLabel}`) }),
        el('ul', { class: 'estatisticas' }, ...items.map((t) => el('li', { text: t }))));
    }
  }

  function showTable(view, params) {
    const box = state.root.querySelector('[data-r="graficos"]');
    state.subplots.forEach((s) => s.chart && s.chart.destroy());
    state.subplots = [];
    box.replaceChildren();
    markCurrent();
    syncAxes();
    const aviso = state.root.querySelector('[data-r="aviso"]');
    if (view.error || view.message) aviso.textContent = view.error || view.message;
    if (!view.table) return;
    const limit = 2000;
    const table = el('table', { class: 'tabela tabela-resultados' });
    // the heads in the language of the page; the CSV keeps the names of the columns (issue #73, G64)
    const heads = view.table.labels || view.table.columns;
    table.append(el('thead', {}, el('tr', {}, ...heads.map((c) => el('th', { scope: 'col', text: c })))));
    const body = el('tbody');
    for (const row of view.table.rows.slice(0, limit)) body.append(el('tr', {}, ...row.map((c) => el('td', { text: decimal(c) }))));
    table.append(body);
    box.append(el('h4', { text: view.title }), el('div', { class: 'tabela-rolavel' }, table));
    if (view.table.rows.length > limit) {
      aviso.textContent = T('r.showing', limit, view.table.rows.length);
    }
    // the table that is on screen, not what the menus show by the time it arrives
    state.tableParams = params;
  }

  function download() {
    const v = values();
    let params;
    if (v.type === 'summary' || v.type === 'properties') params = state.tableParams || query(v);
    else {
      // what is drawn in the current subplot: never what the menus show now, which may not be on
      // screen at all (interface risks 13 and 14)
      const slot = state.subplots[state.current];
      if (!slot || !slot.params) { nothingToDownload(); return; }
      params = slot.params;
    }
    if (params.has('reference')) { downloadWithReference(params); return; }
    window.location.href = `${API}/runs/${state.runId}/view.csv?${params}`;
  }

  // The CSV of a view with a reference: asked by POST as the view was, and saved from the answer
  // under the name the server gives it.
  async function downloadWithReference(params) {
    const aviso = state.root.querySelector('[data-r="aviso"]');
    let r;
    try {
      r = await request('view.csv', params);
    } catch (e) {
      aviso.textContent = T('sseOffline');
      return;
    }
    if (!r.ok) {
      const problem = await r.json().catch(() => ({}));
      aviso.textContent = problem.detail || `erro ${r.status}`;
      return;
    }
    const name = /filename="([^"]+)"/.exec(r.headers.get('Content-Disposition') || '');
    const url = URL.createObjectURL(await r.blob());
    const a = el('a', { href: url, download: name ? name[1] : 'view.csv' });
    document.body.append(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 10000);
  }

  function nothingToDownload() {
    state.root.querySelector('[data-r="aviso"]').textContent = T('r.nothingToDownload', state.current + 1);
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

  function downloadPng() {
    const slot = state.subplots[state.current];
    if (!slot || !slot.chart) { nothingToDownload(); return; }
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

  // each chart as wide as its subplot is now (syncAxes, and the observer of the width above)
  function resizeCharts() {
    if (!state) return;
    for (const s of state.subplots) {
      const width = Math.max(320, s.body.clientWidth || s.div.clientWidth || 600);
      if (s.chart && s.chart.width !== width) s.chart.setSize({ width, height: s.chart.height });
    }
  }

  function clear() {
    showing++;
    if (resizeWatcher) resizeWatcher.disconnect();
    if (state) {
      for (const s of state.subplots) {
        if (s.controller) s.controller.abort();
        if (s.chart) s.chart.destroy();
      }
      if (state.tableController) state.tableController.abort();
      state.root.replaceChildren();
      state.root.hidden = true;
    }
    state = null;
  }

  window.ReMotoResults = { show, clear };
})();
