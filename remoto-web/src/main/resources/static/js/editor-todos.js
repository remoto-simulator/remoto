// ReMoto — the page with every parameter of a scenario and a single Save (templates/editor-todos.html,
// AllParameters, issue #227).
//
// The page is written by the server with the values stored, and each control keeps its stored value as
// its default one: what changed is what differs from it, and only that is sent, as JSON. After a save
// the page is read again and its values take the place of the ones here, so what is on the screen is
// always what the server has, with the same blocks open and at the same height.
//
// The names of the fields have the position of the item on its screen, so they hold only for the
// version of the scenario the page was made from (data-etag). When it was changed elsewhere the server
// writes nothing, and the changes are put again on the new values where their field is still the same.
//
// Which fields have no effect is said by the server too: a change of a model, or of the cells of the
// network, asks for it again without saving. Nothing here repeats a rule of the editor, except the
// range of a number, which every control carries, and the three fields of the notice of the calcium.

(function () {
  'use strict';
  const root = document.getElementById('todos');
  if (!root) return;
  const T = root.dataset;
  const $ = (id) => document.getElementById(id);
  const search = $('todos-busca');
  const showAll = $('todos-sem-efeito');
  const saveButton = $('todos-salvar');
  const undoButton = $('todos-desfazer');
  const count = $('todos-conta');
  const changesBox = $('todos-mudancas');
  const changesList = changesBox.querySelector('ul');
  const notices = $('todos-avisos');
  const nothingFound = $('todos-sem-resultado');

  const say = (model, ...args) => String(model || '').replace(/\{(\d)\}/g, (m, d) => args[+d]);
  const plain = (text) => String(text || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  const cookie = (name) => {
    const entry = document.cookie.split('; ').find((c) => c.startsWith(name + '='));
    return entry ? decodeURIComponent(entry.substring(name.length + 1)) : '';
  };
  const element = (tag, className, text) => {
    const e = document.createElement(tag);
    if (className) e.className = className;
    if (text !== undefined) e.textContent = text;
    return e;
  };

  // ---- the fields of the page, by name; a choice shown as radios is one field of several controls ----
  let values = $('todos-valores');
  let fields = new Map();
  let changed = new Map();
  let idle = new Map(); // name → place of the reason in `reasons`
  let reasons = [];
  let storedIdle = new Map();
  let storedReasons = [];
  let sections = [];
  let leaving = false;
  let saving = false;

  const isBox = (f) => f.controls[0].type === 'checkbox';
  const isRadio = (f) => f.controls[0].type === 'radio';

  function valueOf(f) {
    if (isBox(f)) return String(f.controls[0].checked);
    if (isRadio(f)) return (f.controls.find((c) => c.checked) || { value: '' }).value;
    return f.controls[0].value;
  }

  function storedOf(f) {
    const c = f.controls[0];
    if (isBox(f)) return String(c.defaultChecked);
    if (isRadio(f)) return (f.controls.find((r) => r.defaultChecked) || { value: '' }).value;
    if (c.tagName === 'SELECT') {
      const option = [...c.options].find((o) => o.defaultSelected) || c.options[0];
      return option ? option.value : '';
    }
    return c.defaultValue;
  }

  function put(f, value) {
    if (isBox(f)) f.controls[0].checked = value === 'true';
    else if (isRadio(f)) f.controls.forEach((r) => { r.checked = r.value === value; });
    else f.controls[0].value = value;
  }

  /** Whether two texts are one value: "50.0" and "50" are, in a field of number. */
  function same(f, a, b) {
    if (a === b) return true;
    if (!f.controls[0].classList.contains('numero') || !a.trim() || !b.trim()) return false;
    return Number(a.trim().replace(',', '.')) === Number(b.trim().replace(',', '.'));
  }

  /** A value as a person reads it: the name of the option, yes or no, a text not too long. */
  function shown(f, value) {
    if (isBox(f)) return value === 'true' ? T.tSim : T.tNao;
    if (isRadio(f)) {
      const radio = f.controls.find((r) => r.value === value);
      return radio ? radio.closest('label').textContent.trim() : value;
    }
    const c = f.controls[0];
    if (c.tagName === 'SELECT') {
      const option = [...c.options].find((o) => o.value === value);
      return option ? option.text : value;
    }
    if (value === '') return T.tVazio;
    return value.length > 60 ? value.slice(0, 59) + '…' : value;
  }

  function labelOf(f) {
    const c = f.controls[0];
    if (isRadio(f)) return c.closest('[role=radiogroup]').getAttribute('aria-label');
    return c.getAttribute('aria-label') || c.closest('label').querySelector('span').textContent;
  }

  const topicOf = (f) => f.controls[0].closest('.bloco-todos');

  function read() {
    values = $('todos-valores');
    fields = new Map();
    storedIdle = new Map();
    values.querySelectorAll('input[name], select[name], textarea[name]').forEach((c) => {
      if (c.disabled) return; // what only the file of the scenario has
      const f = fields.get(c.name) || { name: c.name, controls: [] };
      f.controls.push(c);
      fields.set(c.name, f);
      if (c.dataset.parado !== undefined) storedIdle.set(c.name, Number(c.dataset.parado));
    });
    storedReasons = [...$('todos-motivos').children].map((li) => li.textContent);
    // what the search looks at in each row: its label, the titles above it and the names of its columns
    sections = [...values.querySelectorAll('.secao-todos')].map((e) => {
      const place = e.closest('.lugar-todos');
      const title = [e.closest('.bloco-todos').querySelector('h3'), place && place.querySelector('h4'),
        e.querySelector('h5'), e.querySelector('thead')].map((t) => (t ? t.textContent : '')).join(' ');
      let group = '';
      const rows = [];
      e.querySelectorAll('tbody tr, .linha-todos').forEach((row) => {
        const own = [...new Set([...row.querySelectorAll('[name]')].map((c) => c.name))];
        if (!own.length) { group = row.textContent; rows.push({ row, header: true }); return; }
        rows.push({ row, names: own, text: plain(title + ' ' + group + ' '
          + (row.querySelector('th, label') || row).textContent) });
      });
      return { element: e, rows, table: e.querySelector('.tabela-rolavel'), note: e.querySelector('.motivo-todos') };
    });
    idle = storedIdle;
    reasons = storedReasons;
  }

  // ---- what has no effect ----
  function markIdle() {
    const list = $('todos-motivos');
    list.replaceChildren(...reasons.map((r, i) => { const li = element('li', '', r); li.id = 'motivo-' + i; return li; }));
    fields.forEach((f) => {
      const why = idle.get(f.name);
      f.controls.forEach((c) => {
        c.classList.toggle('sem-efeito', why !== undefined);
        if (why === undefined) { c.removeAttribute('aria-describedby'); c.removeAttribute('title'); return; }
        c.setAttribute('aria-describedby', 'motivo-' + why);
        c.title = reasons[why];
      });
    });
    sections.forEach((s) => {
      if (!s.note) return;
      s.element.querySelectorAll('.marca-sem-efeito').forEach((m) => m.remove());
      const names = s.rows.flatMap((r) => r.names || []).filter((n) => fields.has(n));
      const distinct = [...new Set(names.map((n) => idle.get(n)).filter((w) => w !== undefined))];
      const all = distinct.length === 1 && names.every((n) => idle.get(n) !== undefined);
      s.distinct = distinct;
      s.note.replaceChildren(...distinct.map((w, i) => element('span', '', all ? say(T.tBloco, reasons[w])
        : distinct.length === 1 ? say(T.tEsmaecidos, reasons[w]) : say(T.tMarcados, i + 1, reasons[w]))));
      if (distinct.length > 1) {
        names.forEach((n) => {
          if (!idle.has(n)) return;
          const c = fields.get(n).controls;
          const last = isRadio(fields.get(n)) ? c[0].closest('[role=radiogroup]') : c[0];
          last.insertAdjacentElement('afterend', element('sup', 'marca-sem-efeito', String(distinct.indexOf(idle.get(n)) + 1)));
        });
      }
    });
  }

  // ---- the search, and the fields without effect left out until they are asked for ----
  let openBefore = null;

  function filter() {
    const words = plain(search.value).split(/\s+/).filter(Boolean);
    const all = showAll.checked;
    let found = 0;
    let left = 0;
    sections.forEach((s) => {
      let header = null;
      let any = false;
      s.rows.forEach((r) => {
        if (r.header) { header = r.row; header.hidden = true; return; }
        const asked = words.every((w) => r.text.includes(w));
        // a row that only the file has is shown with the others without effect
        const counts = all || r.names.some((n) => fields.has(n) && (!idle.has(n) || changed.has(n)));
        r.row.hidden = !(asked && counts);
        if (asked && !counts) left++;
        if (!r.row.hidden) { any = true; found++; if (header) header.hidden = false; }
      });
      s.element.hidden = !any;
      // only the reasons of the fields that are in view
      if (s.note) {
        const seen = new Set(s.rows.filter((r) => r.names && !r.row.hidden).flatMap((r) => r.names.map((n) => idle.get(n))));
        [...s.note.children].forEach((line, i) => { line.hidden = !seen.has(s.distinct[i]); });
        s.note.hidden = ![...s.note.children].some((line) => !line.hidden);
      }
    });
    values.querySelectorAll('.lugar-todos').forEach((p) => { p.hidden = !p.querySelector('.secao-todos:not([hidden])'); });
    values.querySelectorAll('.bloco-todos').forEach((b) => {
      b.hidden = words.length > 0 && !b.querySelector('.secao-todos:not([hidden])');
    });
    // the blocks with something found open, and go back to how they were when the search is cleared
    const boxes = [...values.querySelectorAll('.bloco-todos, .lugar-todos')];
    if (words.length) {
      if (!openBefore) openBefore = new Set(boxes.filter((d) => d.open).map((d) => d.id));
      boxes.forEach((d) => { d.open = !d.hidden; });
    } else if (openBefore) {
      boxes.forEach((d) => { d.open = openBefore.has(d.id); });
      openBefore = null;
    }
    nothingFound.hidden = found > 0 || !words.length;
    nothingFound.textContent = left ? T.tSemNomeVisivel : T.tSemNome;
    counts();
  }

  /** How many fields each block has, those without effect only when they are shown, and how many changed. */
  function counts() {
    const total = new Map();
    const add = (box, key) => {
      if (!box) return;
      const n = total.get(box) || { fields: 0, changed: 0 };
      n[key]++;
      total.set(box, n);
    };
    fields.forEach((f) => {
      const boxes = [topicOf(f), f.controls[0].closest('.lugar-todos')];
      if (showAll.checked || !idle.has(f.name) || changed.has(f.name)) boxes.forEach((b) => add(b, 'fields'));
      if (changed.has(f.name)) boxes.forEach((b) => add(b, 'changed'));
    });
    values.querySelectorAll('.bloco-todos, .lugar-todos').forEach((box) => {
      const n = total.get(box) || { fields: 0, changed: 0 };
      const summary = box.querySelector('summary');
      summary.querySelector('.conta-campos').textContent = n.fields === 1 ? T.tCampo : say(T.tCampos, n.fields);
      const mark = summary.querySelector('.conta-mudados');
      mark.hidden = !n.changed;
      mark.textContent = say(T.tMudados, n.changed);
    });
  }

  // ---- what changed ----
  function checkRange(f) {
    const c = f.controls[0];
    if (c.dataset.min === undefined && c.dataset.max === undefined && !c.dataset.recusado) return;
    const text = c.value.trim().replace(',', '.');
    const v = Number(text);
    const min = c.dataset.min === undefined ? -Infinity : Number(c.dataset.min);
    const max = c.dataset.max === undefined ? Infinity : Number(c.dataset.max);
    const out = c.dataset.recusado === 'sim' || text !== '' && !Number.isNaN(v)
      && (v > max || (c.dataset.minExclusiva === 'sim' ? v <= min : v < min));
    f.controls.forEach((e) => {
      e.classList.toggle('fora-da-faixa', out);
      if (out) e.setAttribute('aria-invalid', 'true'); else e.removeAttribute('aria-invalid');
    });
  }

  /** The mark of a changed field, with the value it had. */
  function mark(f) {
    const was = storedOf(f);
    const now = valueOf(f);
    const last = f.controls[f.controls.length - 1];
    const holder = last.closest('td, .linha-todos');
    let note = holder.querySelector('.era-todos');
    const differs = !same(f, was, now);
    f.controls.forEach((c) => c.classList.toggle('mudado', differs));
    if (!differs) {
      changed.delete(f.name);
      if (note) note.remove();
      return;
    }
    changed.set(f.name, { was, now });
    if (!note) holder.append(note = element('small', 'era-todos'));
    note.textContent = say(T.tEra, shown(f, was));
  }

  function summary() {
    const n = changed.size;
    count.textContent = n === 0 ? T.tNada : n === 1 ? T.tUm : say(T.tVarios, n);
    saveButton.disabled = undoButton.disabled = n === 0 || saving;
    changesBox.hidden = n === 0;
    if (n === 0) changesBox.open = false;
    changesList.replaceChildren(...[...fields.values()].filter((f) => changed.has(f.name)).map((f) => {
      const li = document.createElement('li');
      const go = element('button', 'ir-todos', labelOf(f));
      go.type = 'button';
      go.addEventListener('click', () => goTo(f.name));
      const undo = element('button', 'secundario', T.tDesfazer);
      undo.type = 'button';
      undo.setAttribute('aria-label', T.tDesfazer + ': ' + labelOf(f));
      undo.addEventListener('click', () => { restore([f]); });
      const c = changed.get(f.name);
      li.append(element('small', '', topicOf(f).querySelector('h3').textContent.trim()), go,
        element('span', 'de-para', shown(f, c.was) + ' → ' + shown(f, c.now)), undo);
      return li;
    }));
  }

  /** The number that a reference fills, or the references of a number (opcao-preenche.js), or nothing. */
  function pairOf(f) {
    const at = f.name.slice(0, f.name.lastIndexOf('.') + 1);
    const fills = f.controls.find((c) => c.dataset.campo);
    if (fills) return fields.get(at + fills.dataset.campo);
    return [...fields.values()].find((g) => g.name.startsWith(at) && g.controls.some((c) => c.dataset.campo && at + c.dataset.campo === f.name));
  }

  function restore(chosen) {
    // a reference and the number it fills are one value, and go back together
    const some = new Set(chosen.flatMap((f) => [f, pairOf(f)]).filter(Boolean));
    some.forEach((f) => { put(f, storedOf(f)); unrefuse(f); mark(f); checkRange(f); });
    summary();
    counts();
    calcium();
    askWhatCounts();
  }

  function goTo(name) {
    const f = fields.get(name);
    if (!f) return;
    const row = f.controls[0].closest('tr, .linha-todos');
    if (row.hidden || row.closest('[hidden]')) {
      search.value = '';
      if (idle.has(name)) showAll.checked = true;
      filter();
    }
    for (let d = row.closest('details'); d && root.contains(d); d = d.parentElement.closest('details')) d.open = true;
    f.controls[0].scrollIntoView({ block: 'center', inline: 'nearest' });
    f.controls[0].focus({ preventScroll: true });
  }

  function unrefuse(f) {
    f.controls.forEach((c) => { delete c.dataset.recusado; c.removeAttribute('aria-invalid'); c.classList.remove('fora-da-faixa'); });
  }

  // The notice of the original rule of the persistent calcium current (issue #222), by the rule of the
  // server (CalciumNotice): the pulse membrane, that rule, and a neuromodulation level above 0.
  function calcium() {
    const notice = $('todos-calcio');
    if (!notice) return;
    const of = (name) => (fields.has(name) ? valueOf(fields.get(name)) : '');
    notice.hidden = !(of(notice.dataset.modelo) === notice.dataset.modeloAviso
      && of(notice.dataset.regra) === notice.dataset.regraAviso
      && Number(of(notice.dataset.nivel).replace(',', '.')) > 0);
  }

  // ---- the server ----
  const post = (check) => fetch(T.salvar, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json', 'X-XSRF-TOKEN': cookie('XSRF-TOKEN'), 'X-ReMoto-Lang': document.documentElement.lang,
    },
    body: JSON.stringify({
      etag: values.dataset.etag, check, changes: Object.fromEntries([...changed].map(([name, c]) => [name, c.now])),
    }),
  });

  // what the choices on the screen leave without effect: only a choice of model, or the cells of the
  // network, changes it, and the server says it without saving
  let asked = 0;
  let timer = 0;
  let askedFor = '';
  const decides = (name) => name.startsWith('network/') || fields.get(name).controls[0].dataset.decide === 'sim';

  function askWhatCounts() {
    const key = JSON.stringify([...changed].filter(([name]) => decides(name)).map(([name, c]) => [name, c.now]));
    if (key === askedFor) return;
    askedFor = key;
    clearTimeout(timer);
    const mine = ++asked;
    if (key === '[]') { idle = storedIdle; reasons = storedReasons; markIdle(); filter(); return; }
    timer = setTimeout(async () => {
      try {
        const r = await post(true);
        const answer = r.ok ? await r.json() : null;
        if (mine !== asked || !answer || !answer.idle) return;
        idle = new Map(Object.entries(answer.idle));
        reasons = answer.reasons;
        markIdle();
        filter();
      } catch (e) {
        askedFor = ''; // no connection: the dimmed fields stay as they were, and the next change asks again
      }
    }, 350);
  }

  function notice(kind, text, items) {
    const box = element('div', 'aviso-todos ' + kind);
    box.append(element('p', '', text));
    if (items && items.length) {
      const ul = document.createElement('ul');
      items.forEach((i) => { const li = document.createElement('li'); li.append(i); ul.append(li); });
      box.append(ul);
    }
    notices.append(box);
  }

  /** The page as the server has it now; its values take the place of the ones here. */
  async function reload() {
    const r = await fetch(T.pagina, { headers: { 'X-ReMoto-Lang': document.documentElement.lang } });
    if (!r.ok) throw Object.assign(new Error('page'), { status: r.status });
    const page = new DOMParser().parseFromString(await r.text(), 'text/html');
    const fresh = page.getElementById('todos-valores');
    if (!fresh) throw Object.assign(new Error('page'), { status: r.status });
    const open = [...values.querySelectorAll('details[open]')].map((d) => d.id);
    const at = window.scrollY;
    values.replaceWith(document.adoptNode(fresh));
    open.forEach((id) => { const d = $(id); if (d) d.open = true; });
    const name = page.querySelector('.barra-cenario strong');
    const here = document.querySelector('.barra-cenario strong');
    if (name && here) here.textContent = name.textContent;
    document.title = page.title;
    changed = new Map();
    askedFor = '[]';
    asked++;
    clearTimeout(timer);
    read();
    markIdle();
    filter();
    calcium();
    window.scrollTo(0, at);
  }

  /** The changes made on the old values, on the new ones: only where the field is still the same. */
  function putAgain(mine) {
    const byLabel = new Map();
    fields.forEach((f) => {
      const key = f.name.slice(0, f.name.lastIndexOf('/') + 1) + '|' + labelOf(f);
      byLabel.set(key, byLabel.has(key) ? null : f); // a label twice in one table says no field
    });
    const lost = [];
    mine.forEach((c) => {
      const f = byLabel.get(c.key);
      const known = f && (!isRadio(f) && f.controls[0].tagName !== 'SELECT'
        || [...(isRadio(f) ? f.controls : f.controls[0].options)].some((o) => o.value === c.now));
      if (!known) { lost.push(c.text); return; }
      put(f, c.now);
      mark(f);
      checkRange(f);
    });
    summary();
    counts();
    calcium();
    askWhatCounts();
    return lost;
  }

  async function save() {
    if (!changed.size || saving) return;
    saving = true;
    root.setAttribute('aria-busy', 'true');
    notices.replaceChildren();
    summary();
    count.textContent = T.tSalvando;
    // the values do not move under a save that is on its way
    values.inert = true;
    let answer = null;
    let failure = T.tSemConexao;
    try {
      const r = await post(false);
      failure = say(T.tFalhou, r.status);
      if (r.ok) answer = await r.json();
    } catch (e) {
      answer = null;
    }
    try {
      if (!answer) {
        notice('erro-todos', failure);
      } else if (answer.saved) {
        // written: what is here is no longer a change, even if the page cannot be read again
        leaving = true;
        await reload();
        leaving = false;
        notice(answer.adjusted.length ? 'ajuste-todos' : 'salvo-todos', answer.adjusted.length ? T.tAjustado : T.tSalvo,
          answer.adjusted);
      } else if (answer.conflict) {
        const mine = [...changed].map(([name, c]) => {
          const f = fields.get(name);
          return { now: c.now, key: name.slice(0, name.lastIndexOf('/') + 1) + '|' + labelOf(f),
            text: labelOf(f) + ': ' + shown(f, c.now) };
        });
        await reload();
        const lost = putAgain(mine);
        notice('erro-todos', T.tConflito);
        if (lost.length) notice('erro-todos', T.tPerdidas, lost);
      } else {
        refuse(answer);
      }
    } catch (e) {
      // only the reading of the page again can fail here; after a save, the browser shows it
      if (answer && answer.saved) { location.reload(); return; }
      notice('erro-todos', e.status ? say(T.tFalhou, e.status) : T.tSemConexao);
    } finally {
      saving = false;
      values.inert = false;
      root.removeAttribute('aria-busy');
      summary();
    }
    if (!answer || !answer.refused || !answer.refused.length) notices.focus({ preventScroll: true });
  }

  function refuse(answer) {
    if (answer.errors.length) notice('erro-todos', T.tInvalido, answer.errors);
    if (!answer.refused.length) return;
    notice('erro-todos', T.tRecusado, answer.refused.map((r) => {
      const go = element('button', 'ir-todos', r.message);
      go.type = 'button';
      go.addEventListener('click', () => goTo(r.field));
      return go;
    }));
    answer.refused.forEach((r) => {
      const f = fields.get(r.field);
      if (!f) return;
      f.controls.forEach((c) => { c.dataset.recusado = 'sim'; });
      checkRange(f);
    });
    values.inert = false; // or the field cannot take the focus
    goTo(answer.refused[0].field);
  }

  // ---- the person ----
  function edited(e) {
    const f = e.target.name && fields.get(e.target.name);
    if (!f) return;
    notices.querySelectorAll('.salvo-todos').forEach((n) => n.remove()); // it was of the save before
    unrefuse(f);
    mark(f);
    checkRange(f);
    summary();
    counts();
    calcium();
    if (e.type === 'change' || changed.has(f.name) !== f.wasChanged) askWhatCounts();
    f.wasChanged = changed.has(f.name);
  }
  root.addEventListener('input', edited);
  root.addEventListener('change', edited);

  let typing = 0;
  search.addEventListener('input', () => { clearTimeout(typing); typing = setTimeout(filter, 120); });
  search.addEventListener('keydown', (e) => { if (e.key === 'Escape' && search.value) { search.value = ''; filter(); } });
  showAll.addEventListener('change', filter);
  const openAll = (open) => values.querySelectorAll('.bloco-todos, .lugar-todos').forEach((d) => { d.open = open; });
  $('todos-abrir').addEventListener('click', () => openAll(true));
  $('todos-fechar').addEventListener('click', () => openAll(false));
  undoButton.addEventListener('click', () => { restore([...changed.keys()].map((n) => fields.get(n))); notices.replaceChildren(); });
  saveButton.addEventListener('click', save);

  // the sheet and the file are made by the server, with the values stored: with a change not saved they
  // would not be what is on the screen, under the name of this scenario
  const print = $('todos-imprimir');
  [print, $('todos-exportar')].forEach((a) => a.addEventListener('click', (e) => {
    if (a === print) {
      const address = new URL(a.href);
      address.searchParams.set('idle', showAll.checked);
      a.href = address;
    }
    if (!changed.size) return;
    e.preventDefault();
    e.stopPropagation(); // or the page asks whether to leave
    notices.replaceChildren();
    notice('erro-todos', T.tSalveAntes);
    notices.focus({ preventScroll: true });
  }));

  // what was typed and not saved is not lost in silence, as on the screens (editor.js)
  const mayLeave = (text) => {
    if (!changed.size || leaving) return true;
    leaving = window.confirm(text);
    return leaving;
  };
  window.addEventListener('beforeunload', (e) => {
    if (changed.size && !leaving) { e.preventDefault(); e.returnValue = ''; }
  });
  window.addEventListener('pageshow', () => { leaving = false; });
  document.addEventListener('click', (e) => {
    const a = e.target.closest ? e.target.closest('a[href]') : null;
    if (!a || a.getAttribute('href').charAt(0) === '#' || a.target === '_blank' || e.ctrlKey || e.metaKey || e.shiftKey) return;
    if (!mayLeave(T.tSair)) e.preventDefault();
  });
  document.querySelectorAll('form').forEach((f) => f.addEventListener('submit', (e) => {
    if (!mayLeave(f.id === 'rodar-cenario' ? T.tRodar : T.tSair)) e.preventDefault();
  }));

  read();
  markIdle();
  filter();
  summary();
  calcium();
  askedFor = '[]';
})();
