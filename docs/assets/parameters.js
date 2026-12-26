// ReMoto — the table of the parameters of the scenarios (guide/scenarios/, section "parameters",
// issue #225): everything one scenario is made of, or up to four side by side.
//
// No value is in the page: they come from the simulator of the same site (api/scenarios/public/{id}/
// parameters), which reads the scenario through the screens of the editor. So the names, the units and
// the values are those of the version online. Without an answer (a copy of the site with no server) the
// place of the table says so, and the rest of the page is as it was.
//
// The scenarios to choose from are the entries of the page itself, with their codes and names. The
// choice is kept in the address (?compare=id,id&rows=all), so a comparison can be linked to.
(function () {
  'use strict';
  var place = document.getElementById('pm');
  var api = document.querySelector('nav a.api');
  if (!place || !api || !window.fetch || !window.URLSearchParams || !window.Promise) return;

  var MOST = 4;
  var pt = /^pt/i.test(document.documentElement.lang || '');
  var T = pt ? {
    scenario: 'Cenário', choose: 'Escolha um cenário', add: 'Comparar com outro', remove: 'Tirar da comparação',
    only: 'Mostrar só o que muda', csv: 'Baixar em CSV', copy: 'Copiar o endereço', copied: 'Endereço copiado',
    loading: 'Lendo os parâmetros…', failed: 'O simulador não respondeu, e sem ele não há o que mostrar aqui. Tente de novo daqui a pouco.',
    main: 'Principais parâmetros', mainNote: 'Os que os artigos costumam trazer. Onde há dois valores, eles vão da menor unidade motora para a maior.',
    every: 'Todos os parâmetros, por tela do editor', symbol: 'Símbolo', name: 'Descrição', unit: 'Unidade', where: 'Onde',
    count: '{n} parâmetros', differ: '{d} de {n} parâmetros mudam', equal: 'nenhum dos {n} parâmetros muda',
    screen: '{n} parâmetros', screenDiffer: '{d} mudam', oneDiffers: '1 muda', noneDiffers: 'nenhum muda',
    noMain: 'Nenhum dos principais parâmetros muda. O que muda está na lista abaixo.',
    places: 'em {n} lugares', none: 'não há', off: 'desligado neste cenário', offIn: 'desligado em {s}', idle: 'sem efeito', idleIn: 'sem efeito em {s}',
    points: '{n} pontos', whole: 'cenário inteiro', version: 'Valores do ReMoto {v}.', link: 'parâmetros', changes: 'muda',
    file: 'parametros', columns: ['tela', 'onde', 'bloco', 'item', 'parâmetro', 'unidade'], note: 'observação'
  } : {
    scenario: 'Scenario', choose: 'Choose a scenario', add: 'Compare with another', remove: 'Remove from the comparison',
    only: 'Show only what differs', csv: 'Download as CSV', copy: 'Copy the address', copied: 'Address copied',
    loading: 'Reading the parameters…', failed: 'The simulator did not answer, and without it there is nothing to show here. Try again in a while.',
    main: 'Main parameters', mainNote: 'The ones articles usually print. Where there are two values, they go from the smallest motor unit to the largest.',
    every: 'Every parameter, by screen of the editor', symbol: 'Symbol', name: 'Description', unit: 'Unit', where: 'Where',
    count: '{n} parameters', differ: '{d} of {n} parameters differ', equal: 'none of the {n} parameters differs',
    screen: '{n} parameters', screenDiffer: '{d} differ', oneDiffers: '1 differs', noneDiffers: 'none differs',
    noMain: 'None of the main parameters differs. What differs is in the list below.',
    places: 'in {n} places', none: 'not there', off: 'off in this scenario', offIn: 'off in {s}', idle: 'no effect', idleIn: 'no effect in {s}',
    points: '{n} points', whole: 'whole scenario', version: 'Values of ReMoto {v}.', link: 'parameters', changes: 'differs',
    file: 'parameters', columns: ['screen', 'where', 'block', 'item', 'parameter', 'unit'], note: 'note'
  };
  function say(text, values) {
    return text.replace(/\{(\w)\}/g, function (all, k) { return k in values ? values[k] : all; });
  }
  function whole(n) { return n.toLocaleString(pt ? 'pt-BR' : 'en'); }

  /** An element with its class, its text and its children. */
  function el(tag, cls, text) {
    var e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text !== undefined && text !== null) e.textContent = text;
    for (var i = 3; i < arguments.length; i++) if (arguments[i]) e.appendChild(arguments[i]);
    return e;
  }

  // ---- the scenarios of the page: {id: {code, name, theme}}, in its order
  var known = {};
  var themes = [];
  Array.prototype.forEach.call(document.querySelectorAll('.cat > li[id]'), function (li) {
    var title = li.querySelector('b');
    var section = li.closest('section');
    var heading = section && section.querySelector('h2');
    if (!title || !heading) return;
    var parts = title.textContent.replace(/\s+/g, ' ').trim().split(' · ');
    var theme = heading.textContent.trim();
    known[li.id] = { code: parts.length > 1 ? parts[0] : '', name: parts.slice(1).join(' · ') || parts[0], theme: theme };
    if (themes.indexOf(theme) < 0) themes.push(theme);
    var line = li.querySelector('i');
    if (line) {
      line.appendChild(document.createTextNode(' · '));
      var a = el('a', '', T.link);
      a.href = '?compare=' + li.id + '#parameters';
      line.appendChild(a);
    }
  });
  if (!themes.length) return;

  var languages = Array.prototype.map.call(document.querySelectorAll('a[data-lang]'), function (a) {
    return { a: a, href: a.getAttribute('href') };
  });

  // ---- what is chosen, and the address
  var chosen = [''];
  var all = false;

  function fromAddress(search) {
    var asked = new URLSearchParams(search);
    var ids = (asked.get('compare') || '').split(',').filter(function (id, i, list) {
      return Object.prototype.hasOwnProperty.call(known, id) && list.indexOf(id) === i;
    }).slice(0, MOST);
    chosen = ids.length ? ids : [''];
    all = asked.get('rows') === 'all';
  }
  function ids() { return chosen.filter(Boolean); }
  function address() {
    var query = new URLSearchParams(location.search);
    query.delete('compare');
    query.delete('rows');
    var rest = query.toString();
    var mine = ids().length ? 'compare=' + ids().join(',') + (all && ids().length > 1 ? '&rows=all' : '') : '';
    var search = [rest, mine].filter(Boolean).join('&');
    return location.pathname + (search ? '?' + search : '') + (ids().length ? '#parameters' : '');
  }

  // ---- the values, asked once for each scenario
  var base = new URL('api/scenarios/public/', api.href).toString();
  var asked = {};
  function read(id) {
    if (!asked[id]) {
      asked[id] = fetch(base + encodeURIComponent(id) + '/parameters',
        { headers: { Accept: 'application/json', 'X-ReMoto-Lang': pt ? 'pt' : 'en' } })
        .then(function (r) {
          if (!r.ok) throw new Error(String(r.status));
          return r.json();
        });
      asked[id].catch(function () { delete asked[id]; });
    }
    return asked[id];
  }

  // ---- how a value is written
  /** Numbers with the decimal mark of the language and at most six digits, unless "exact". */
  function written(value, exact) {
    return value.replace(/(^|[\s(±])(-?)(\d+)(\.\d+)?(?=$|[\s;,)])/g, function (m, before, minus, i, f) {
      var n = i + (f || '');
      if (f && !exact && (i + f).replace(/^0*\.?0*/, '').replace('.', '').length > 6) n = String(Number(Number(n).toPrecision(6)));
      return before + (minus ? '−' : '') + (pt ? n.replace('.', ',') : n);
    });
  }
  /** The values of a row, as text: exact when rounding would make two different ones look the same. */
  function row(values) {
    var short = values.map(function (v) { return v === null ? T.none : v === '' ? '—' : written(v); });
    var hides = values.some(function (v, i) {
      return values.some(function (w, j) { return v !== w && short[i] === short[j]; });
    });
    return hides ? values.map(function (v) { return v === null ? T.none : v === '' ? '—' : written(v, true); }) : short;
  }
  function differ(values) { return values.some(function (v) { return v !== values[0]; }); }

  /** A long series is closed under its number of points; any other text is written as it is. */
  function put(place, text) {
    var points = text.split(';').length;
    if (points > 4 && text.length > 60) {
      place.appendChild(el('details', 'pm-long', null, el('summary', '', say(T.points, { n: whole(points) })), el('span', '', text)));
    } else {
      place.appendChild(document.createTextNode(text));
    }
    return place;
  }
  /** "types" are those that the note is of, when the others of the same value count. */
  function valueCell(text, notes, types) {
    var td = put(el('td', 'pm-v'), text);
    if (notes) {
      td.classList.add(types ? 'pm-part' : 'pm-idle');
      td.appendChild(el('small', '', types ? say(T.idleIn, { s: types }) : T.idle, el('sup', '', String(notes))));
    }
    return td;
  }
  /** A value of the summary: "SOL, MG: 330; TA: 120" has a line for each group of muscles. */
  function byPlace(text) {
    if (!/^[A-Z][\w, ]*: /.test(text)) return valueCell(text);
    var td = el('td', 'pm-v');
    text.split(/; (?=[A-Z][\w, ]*: )/).forEach(function (part) {
      var cut = part.indexOf(': ') + 2;
      td.appendChild(put(el('span', 'pm-place', part.slice(0, cut)), part.slice(cut)));
    });
    return td;
  }
  /** "g_Na" with its subscript. */
  function symbol(text) {
    var td = el('td', 'pm-s');
    var cut = text.indexOf('_');
    td.appendChild(el('i', '', cut < 0 ? text : text.slice(0, cut)));
    if (cut >= 0) td.appendChild(el('sub', '', text.slice(cut + 1)));
    return td;
  }

  function head(columns, scenarios) {
    var tr = el('tr');
    columns.forEach(function (c) { var th = el('th', '', c); th.scope = 'col'; tr.appendChild(th); });
    scenarios.forEach(function (id) {
      var th = el('th', 'pm-h');
      th.scope = 'col';
      th.appendChild(el('b', '', known[id].code));
      th.appendChild(el('span', '', known[id].name));
      tr.appendChild(th);
    });
    return el('thead', '', null, tr);
  }
  function titleRow(text, note, columns) {
    var th = el('th', 'pm-t', text);
    th.colSpan = columns;
    th.scope = 'rowgroup';
    if (note) th.appendChild(el('small', '', ' · ' + note));
    return el('tr', '', null, th);
  }
  function wrapped(table, label) {
    var box = el('div', 'tbl-wrap pm-wrap', null, table);
    box.tabIndex = 0;
    box.setAttribute('role', 'region');
    box.setAttribute('aria-label', label);
    return box;
  }
  /** The name of a row, under its item; "again" when the row before has written the item already. */
  function nameCell(name, item, changes, again) {
    var th = el('th', 'pm-n');
    th.scope = 'row';
    if (item) th.appendChild(el('small', again ? 'pm-hide' : '', item + (again ? ' ' : '')));
    th.appendChild(el('span', '', name));
    if (changes) th.appendChild(el('span', 'pm-hide', ' (' + T.changes + ')'));
    return th;
  }

  // ---- the two parts of the answer
  function summary(data, scenarios, only) {
    var table = el('table', 'pm-table');
    table.appendChild(el('caption', '', null, el('b', '', T.main), document.createTextNode(T.mainNote)));
    table.appendChild(head([T.symbol, T.name, T.unit], scenarios));
    var any = false;
    data[0].summary.forEach(function (topic, t) {
      var body = el('tbody');
      topic.lines.forEach(function (line, l) {
        var values = data.map(function (d) { return d.summary[t].lines[l].value; });
        var changes = differ(values);
        if (values.every(function (v) { return v === ''; }) || only && !changes) return;
        if (!body.childNodes.length) body.appendChild(titleRow(topic.title, '', 3 + scenarios.length));
        var tr = el('tr', changes ? 'pm-d' : '', null, symbol(line.symbol), nameCell(line.name, '', changes && !only),
          el('td', 'pm-u', line.unit));
        row(values).forEach(function (v) { tr.appendChild(byPlace(v)); });
        body.appendChild(tr);
        any = true;
      });
      if (body.childNodes.length) table.appendChild(body);
    });
    return any ? wrapped(table, T.main) : el('p', 'pm-none', T.noMain);
  }

  /** Every parameter of the scenarios, in the order of the first: one row for each key. */
  function rows(data) {
    var screens = [];
    data[0].screens.forEach(function (first) {
      var order = [];
      var found = {};
      data.forEach(function (d, k) {
        var screen = d.screens.filter(function (s) { return s.id === first.id; })[0];
        (screen ? screen.blocks : []).forEach(function (block) {
          block.parameters.forEach(function (p) {
            var key = block.key + '/' + p.key;
            if (!found[key]) {
              found[key] = { block: block, p: p, off: [], values: data.map(function () { return null; }), idle: [], idleIn: [] };
              order.push(found[key]);
            }
            found[key].values[k] = p.value;
            found[key].idle[k] = p.idle;
            found[key].idleIn[k] = p.idleIn;
            if (block.off) found[key].off.push(k);
          });
        });
      });
      order.forEach(function (r) { r.changes = differ(r.values); });
      screens.push({ group: first.group, title: first.title, rows: order,
        changes: order.filter(function (r) { return r.changes; }).length });
    });
    return screens;
  }

  /** The notes of a table: why the engine does not read a field, numbered in the order they appear. */
  function Notes() {
    var list = [];
    this.number = function (note) {
      if (!note) return 0;
      if (list.indexOf(note) < 0) list.push(note);
      return list.indexOf(note) + 1;
    };
    this.element = function () {
      if (!list.length) return null;
      var ol = el('ol', 'pm-notes');
      list.forEach(function (n) { ol.appendChild(el('li', '', n)); });
      return ol;
    };
  }
  function cells(tr, r, notes) {
    row(r.values).forEach(function (v, k) { tr.appendChild(valueCell(v, notes.number(r.idle[k]), r.idleIn[k])); });
    return tr;
  }

  function everyRow(screen, scenarios) {
    var table = el('table', 'pm-table');
    var notes = new Notes();
    table.appendChild(head([T.name, T.unit], scenarios));
    var block = null;
    var item = null;
    var body;
    screen.rows.forEach(function (r) {
      if (block !== r.block.key) {
        block = r.block.key;
        body = table.appendChild(el('tbody'));
        var off = !r.off.length ? '' : r.off.length === scenarios.length ? T.off
          : say(T.offIn, { s: r.off.map(function (k) { return known[scenarios[k]].code; }).join(', ') });
        body.appendChild(titleRow([r.block.place.join(' · '), r.block.title].filter(Boolean).join(' · ') || screen.title,
          off, 2 + scenarios.length));
        item = null;
      }
      var tr = el('tr', r.changes ? 'pm-d' : '', null, nameCell(r.p.name, r.p.item, r.changes, r.p.item === item),
        el('td', 'pm-u', r.p.unit));
      item = r.p.item;
      body.appendChild(cells(tr, r, notes));
    });
    return el('div', '', null, wrapped(table, screen.title), notes.element());
  }

  /** Only what differs: the same change in several places (the synapses of one kind) is one row. */
  function changedRows(screen, scenarios) {
    var table = el('table', 'pm-table');
    var notes = new Notes();
    table.appendChild(head([T.name, T.where, T.unit], scenarios));
    var body = table.appendChild(el('tbody'));
    var same = [];
    var found = {};
    screen.rows.forEach(function (r) {
      if (!r.changes) return;
      var key = JSON.stringify([r.block.title, r.p.name, r.p.unit, r.values, r.idle, r.idleIn]);
      if (!found[key]) same.push(found[key] = { r: r, places: [] });
      var where = [r.block.place.join(' · '), r.p.item].filter(Boolean).join(': ') || T.whole;
      if (found[key].places.indexOf(where) < 0) found[key].places.push(where);
    });
    same.forEach(function (s) {
      var where = el('td', 'pm-w');
      if (s.places.length > 4) {
        where.appendChild(el('details', '', null, el('summary', '', say(T.places, { n: whole(s.places.length) })),
          el('span', '', s.places.join('; '))));
      } else {
        where.textContent = s.places.join('; ');
      }
      var tr = el('tr', 'pm-d', null, nameCell(s.r.p.name, s.r.block.title), where, el('td', 'pm-u', s.r.p.unit));
      body.appendChild(cells(tr, s.r, notes));
    });
    return el('div', '', null, wrapped(table, screen.title), notes.element());
  }

  // ---- the table in a file
  function csv(screens, scenarios, only) {
    var comma = pt ? ';' : ','; // as the spreadsheets of each language open it, with its decimal mark
    var field = function (v) {
      v = String(v);
      if (/^[=+@]/.test(v)) v = "'" + v; // a spreadsheet would take it for a formula
      return /["\n\r;,]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
    };
    var lines = [T.columns.concat(scenarios, [T.note])];
    screens.forEach(function (s) {
      s.rows.forEach(function (r) {
        if (only && !r.changes) return;
        var note = r.idle.map(function (n, k) { return n ? scenarios[k] + ': ' + (r.idleIn[k] ? r.idleIn[k] + ': ' : '') + n : ''; }).filter(Boolean).join(' | ');
        lines.push([s.title, r.block.place.join(' · '), r.block.title || '', r.p.item, r.p.name, r.p.unit]
          .concat(r.values.map(function (v) { return v === null ? T.none : written(v, true).replace(/−/g, '-'); }), [note]));
      });
    });
    var text = '\ufeff' + lines.map(function (l) { return l.map(field).join(comma); }).join('\r\n') + '\r\n';
    var a = el('a');
    a.href = URL.createObjectURL(new Blob([text], { type: 'text/csv;charset=utf-8' }));
    a.download = 'remoto-' + (version() ? version() + '-' : '') + T.file + '-' + scenarios.join('-') + '.csv';
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(function () { URL.revokeObjectURL(a.href); }, 1000);
  }
  /** The version online, which site.js writes beside the name. */
  function version() {
    var tag = document.querySelector('header.top .brand .versao');
    return tag ? tag.textContent.trim() : '';
  }

  // ---- the controls
  var form = el('form', 'pm-form');
  var status = el('p', 'pm-status');
  status.setAttribute('role', 'status');
  var result = el('div', 'pm-result');
  form.addEventListener('submit', function (e) { e.preventDefault(); });

  function button(text, act, cls) {
    var b = el('button', 'pm-button' + (cls ? ' ' + cls : ''), text);
    b.type = 'button';
    b.addEventListener('click', act);
    return b;
  }
  function selector(index) {
    var select = el('select');
    select.id = 'pm-' + index;
    select.appendChild(new Option(T.choose, ''));
    themes.forEach(function (theme) {
      var group = el('optgroup');
      group.label = theme;
      Object.keys(known).forEach(function (id) {
        if (known[id].theme !== theme) return;
        var option = new Option((known[id].code ? known[id].code + ' · ' : '') + known[id].name, id);
        option.disabled = chosen.indexOf(id) >= 0 && chosen[index] !== id;
        group.appendChild(option);
      });
      select.appendChild(group);
    });
    select.value = chosen[index];
    select.addEventListener('change', function () {
      chosen[index] = select.value;
      update('pm-' + index);
    });
    var label = el('label', '', T.scenario + (chosen.length > 1 ? ' ' + (index + 1) : ''));
    label.htmlFor = select.id;
    var line = el('div', 'pm-pick', null, label, select);
    if (chosen.length > 1) {
      var out = button('×', function () {
        chosen.splice(index, 1);
        update('pm-' + Math.min(index, chosen.length - 1));
      }, 'pm-out');
      out.setAttribute('aria-label', T.remove + ': ' + (chosen[index] ? known[chosen[index]].name : T.scenario + ' ' + (index + 1)));
      out.title = T.remove;
      line.appendChild(out);
    }
    return line;
  }
  function controls(ready) {
    form.textContent = '';
    chosen.forEach(function (id, i) { form.appendChild(selector(i)); });
    var line = el('div', 'pm-actions');
    if (ids().length && ids().length === chosen.length && chosen.length < MOST) {
      line.appendChild(button(T.add, function () { chosen.push(''); update('pm-' + (chosen.length - 1)); }));
    }
    if (ids().length > 1) {
      var box = el('input');
      box.type = 'checkbox';
      box.id = 'pm-only';
      box.checked = !all;
      box.addEventListener('change', function () { all = !box.checked; update('pm-only'); });
      line.appendChild(el('label', 'pm-check', null, box, document.createTextNode(T.only)));
    }
    if (ready) {
      line.appendChild(button(T.csv, ready));
      if (navigator.clipboard) {
        line.appendChild(button(T.copy, function () {
          navigator.clipboard.writeText(new URL(address(), location.href).toString())
            .then(function () { status.textContent = T.copied; }, function () { });
        }));
      }
    }
    if (line.childNodes.length) form.appendChild(line);
  }

  /** The controls are written again at each change: the focus goes back to the one that had it. */
  function focusOn(id) {
    var control = id && document.getElementById(id);
    if (control) control.focus({ preventScroll: true });
  }

  var turn = 0;
  /** Everything again for what is chosen; the focus stays on the control that asked. */
  function update(focus) {
    var mine = ++turn;
    var scenarios = ids();
    if (window.history && history.replaceState) history.replaceState(null, '', address());
    // the EN / PT switch takes the comparison to the other language
    Array.prototype.forEach.call(languages, function (l) { l.a.href = l.href + (scenarios.length ? location.search + '#parameters' : ''); });
    controls(null);
    focusOn(focus);
    if (!scenarios.length) {
      status.textContent = '';
      result.textContent = '';
      return;
    }
    status.textContent = T.loading;
    Promise.all(scenarios.map(read)).then(function (data) {
      if (mine === turn) show(data, scenarios);
    }).catch(function () {
      if (mine !== turn) return;
      status.textContent = T.failed;
      result.textContent = '';
    });
  }

  function show(data, scenarios) {
    var many = scenarios.length > 1;
    var only = many && !all;
    var screens = rows(data);
    var total = screens.reduce(function (n, s) { return n + s.rows.length; }, 0);
    var changes = screens.reduce(function (n, s) { return n + s.changes; }, 0);
    var focused = form.contains(document.activeElement) ? document.activeElement.id : '';
    controls(function () { csv(screens, scenarios, only); });
    focusOn(focused);
    status.textContent = (!many ? say(T.count, { n: whole(total) })
      : say(changes ? T.differ : T.equal, { d: whole(changes), n: whole(total) })) + '.'
      + (version() ? ' ' + say(T.version, { v: version() }) : '');

    result.textContent = '';
    result.appendChild(summary(data, scenarios, only));
    result.appendChild(el('h3', '', T.every));
    screens.forEach(function (s) {
      if (only && !s.changes) return;
      var box = el('details', 'pm-screen');
      box.appendChild(el('summary', '', null, el('b', '', s.title), el('span', '', many
        ? (!s.changes ? T.noneDiffers : s.changes === 1 ? T.oneDiffers : say(T.screenDiffer, { d: whole(s.changes) }))
        : say(T.screen, { n: whole(s.rows.length) }))));
      // the rows are thousands: each screen is written when it is opened
      var written = false;
      var write = function () {
        if (written) return;
        written = true;
        box.appendChild(only ? changedRows(s, scenarios) : everyRow(s, scenarios));
      };
      box.addEventListener('toggle', function () { if (box.open) write(); });
      if (only && changes <= 150) {
        write();
        box.open = true;
      }
      result.appendChild(box);
    });
  }

  // the links of the page that ask for a comparison, without loading the page again
  document.addEventListener('click', function (e) {
    var a = e.target.closest && e.target.closest('a[href^="?compare="]');
    if (!a || e.defaultPrevented || e.button || e.ctrlKey || e.metaKey || e.shiftKey || e.altKey) return;
    e.preventDefault();
    fromAddress(a.search);
    update('pm-0');
    // at once: the page is long, and the table changes its height on the way
    form.scrollIntoView({ behavior: 'instant' });
  });

  place.textContent = '';
  place.appendChild(form);
  place.appendChild(status);
  place.appendChild(result);
  fromAddress(location.search);
  update();
})();
