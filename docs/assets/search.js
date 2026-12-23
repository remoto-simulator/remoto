// ReMoto — the unified search: the site, the user manual, the simulator and the API in one box.
//
// The same file serves the site (loaded by site.js) and the simulator (fragments.html, barra
// "lugares"). The index is docs/assets/search/<lang>.json, generated with each release
// (scripts/search-index.mjs), so it describes the version online. It is read only when the box is
// used for the first time.
//
// The search runs here, in the browser: the words typed are matched at the start of the words of
// each entry, without accents or case ("condutancia" finds "condutância"), and every word must be
// found somewhere in the entry. A word that starts no word of the index stands for the closest ones,
// one letter off (two from eight letters on): "conductancia" finds "condutância". The title counts more than where the entry is, and that more than
// its text. Results are grouped by source, with the passage of the text where the words are.
(function () {
  'use strict';

  if (!document.querySelector || !window.fetch || document.querySelector('.busca')) {
    return;
  }

  var script = document.currentScript || document.querySelector('script[src$="assets/search.js"]');
  if (!script) {
    return;
  }
  var assets = new URL('.', script.src);
  var root = new URL('..', assets);
  var lang = /^pt/i.test(document.documentElement.lang || '') ? 'pt' : 'en';
  var WORDS = {
    pt: {
      label: 'Buscar no site, no manual, no simulador e na API', placeholder: 'Buscar',
      loading: 'Carregando o índice…', failed: 'Não foi possível carregar o índice da busca.',
      none: 'Nada encontrado para', more: 'mais', hint: 'Digite duas letras ou mais.',
      groups: { site: 'Documentação', manual: 'Manual (PDF)', simulator: 'Simulador', api: 'API' },
      page: 'p.'
    },
    en: {
      label: 'Search the site, the manual, the simulator and the API', placeholder: 'Search',
      loading: 'Loading the index…', failed: 'The search index could not be loaded.',
      none: 'Nothing found for', more: 'more', hint: 'Type two letters or more.',
      groups: { site: 'Documentation', manual: 'Manual (PDF)', simulator: 'Simulator', api: 'API' },
      page: 'p.'
    }
  }[lang];
  var ORDER = ['site', 'manual', 'simulator', 'api'];
  var SHOWN = 5; // results of each source before "more"

  // ------------------------------------------------------------ folding: no accents, no case

  /** The text with one character for each of the original, so a match there marks the original. */
  function fold(s) {
    var out = '';
    for (var i = 0; i < s.length; i++) {
      var c = s.charAt(i);
      var f = c.normalize ? c.normalize('NFD').charAt(0).toLowerCase() : c.toLowerCase();
      out += f.length === 1 ? f : c;
    }
    return out;
  }

  var WORD = /[0-9a-zÀ-ɏͰ-Ͽµ]/;

  /** Where token starts a word in folded text, from position from, or -1. */
  function wordAt(hay, token, from) {
    var i = hay.indexOf(token, from || 0);
    while (i >= 0) {
      if (i === 0 || !WORD.test(hay.charAt(i - 1))) {
        return i;
      }
      i = hay.indexOf(token, i + 1);
    }
    return -1;
  }

  var SPLIT = /[^0-9a-zÀ-ɏͰ-Ͽµ]+/;

  function tokens(query) {
    return fold(query).split(SPLIT).filter(function (t) {
      return t.length > 0;
    });
  }

  /** Edit distance of a and b, or max + 1 as soon as it cannot be max or less. */
  function distance(a, b, max) {
    if (Math.abs(a.length - b.length) > max) {
      return max + 1;
    }
    var prev = [];
    for (var j = 0; j <= b.length; j++) {
      prev[j] = j;
    }
    for (var i = 1; i <= a.length; i++) {
      var cur = [i];
      var low = i;
      for (var k = 1; k <= b.length; k++) {
        cur[k] = Math.min(prev[k] + 1, cur[k - 1] + 1, prev[k - 1] + (a.charAt(i - 1) === b.charAt(k - 1) ? 0 : 1));
        low = Math.min(low, cur[k]);
      }
      if (low > max) {
        return max + 1;
      }
      prev = cur;
    }
    return prev[b.length];
  }

  /**
   * What each word typed looks for: itself, when it starts a word of the index; otherwise the words
   * of the index closest to it, whole or as far as it was typed.
   */
  function terms(words) {
    return words.map(function (w) {
      var starts = false;
      for (var i = 0; i < vocabulary.length && !starts; i++) {
        starts = vocabulary[i].lastIndexOf(w, 0) === 0;
      }
      var max = w.length >= 8 ? 2 : w.length >= 4 ? 1 : 0;
      if (starts || !max) {
        return { alts: [w], near: false };
      }
      var close = [];
      vocabulary.forEach(function (v) {
        var whole = distance(w, v, max);
        var typed = v.length > w.length ? distance(w, v.slice(0, w.length), max) : max + 1;
        var d = Math.min(whole, typed);
        if (d <= max) {
          close.push([d, v]);
        }
      });
      close.sort(function (a, b) {
        return a[0] - b[0] || a[1].length - b[1].length;
      });
      var alts = close.slice(0, 6).map(function (c) {
        return c[1];
      });
      return { alts: alts.length ? alts : [w], near: true };
    });
  }

  // ------------------------------------------------------------ the index

  var entries = null;
  var vocabulary = null; // every word of the index, for the words typed with a slip
  var loading = null;

  function load() {
    if (!loading) {
      loading = fetch(new URL('search/' + lang + '.json', assets).href, { headers: { Accept: 'application/json' } })
        .then(function (r) {
          if (!r.ok) {
            throw new Error('HTTP ' + r.status);
          }
          return r.json();
        })
        .then(function (index) {
          var words = {};
          entries = index.entries.map(function (e) {
            var item = { e: e, t: fold(e.t), c: fold(e.c || ''), x: fold(e.x || '') };
            (item.t + ' ' + item.c + ' ' + item.x).split(SPLIT).forEach(function (w) {
              if (w.length > 2) {
                words[w] = true;
              }
            });
            return item;
          });
          vocabulary = Object.keys(words);
          return entries;
        });
      loading.catch(function () {
        loading = null; // try again on the next use
      });
    }
    return loading;
  }

  /** What one word found in the entry is worth: in the title, in where it is, or in its text. */
  function worth(item, w) {
    var inTitle = wordAt(item.t, w);
    if (inTitle >= 0) {
      var end = inTitle + w.length;
      return end === item.t.length || !WORD.test(item.t.charAt(end)) ? 14 : 10;
    }
    if (wordAt(item.c, w) >= 0) {
      return 4;
    }
    var at = wordAt(item.x, w);
    if (at < 0) {
      return 0;
    }
    var total = 1;
    for (var n = 0; n < 3 && (at = wordAt(item.x, w, at + w.length)) >= 0; n++) {
      total += 0.5;
    }
    return total;
  }

  function score(item, groups, phrase) {
    var total = 0;
    for (var i = 0; i < groups.length; i++) {
      var best = 0;
      for (var j = 0; j < groups[i].alts.length; j++) {
        best = Math.max(best, worth(item, groups[i].alts[j]));
      }
      if (!best) {
        return 0;
      }
      total += groups[i].near ? best * 0.7 : best;
    }
    if (phrase) {
      if (item.t.indexOf(phrase) >= 0) {
        total += 20;
      } else if (item.x.indexOf(phrase) >= 0) {
        total += 5;
      }
    }
    return total + 2 / (1 + item.t.length / 40);
  }

  function search(query) {
    var groups = terms(tokens(query));
    var words = [];
    groups.forEach(function (g) {
      words = words.concat(g.alts);
    });
    var exact = groups.every(function (g) {
      return !g.near;
    });
    var phrase = groups.length > 1 && exact ? groups.map(function (g) {
      return g.alts[0];
    }).join(' ') : '';
    var found = {};
    entries.forEach(function (item) {
      var s = score(item, groups, phrase);
      if (s > 0) {
        (found[item.e.s] = found[item.e.s] || []).push({ item: item, score: s });
      }
    });
    Object.keys(found).forEach(function (k) {
      found[k].sort(function (a, b) {
        return b.score - a.score;
      });
    });
    return { words: words, found: found };
  }

  // ------------------------------------------------------------ links

  // A screen of the editor opens on a scenario of one's own area: a public scenario is read-only, and
  // "Editar" in the list of the simulator copies it first. So a result of the editor opens on the
  // scenario being edited, or on the last one edited in this browser if it is still in the area;
  // without one, on the public complete model in the list of the simulator, a click away from
  // "Editar". The search never makes a copy by itself.
  var LAST = 'remoto.busca.cenario';
  var FALLBACK = 'simulator/' + lang + '/?scenario=legacy-full-model';

  function editing() {
    var m = /\/simulator\/editor\/([^/?#]+)/.exec(location.pathname);
    return m ? decodeURIComponent(m[1]) : null;
  }

  function lastEdited() {
    try {
      return localStorage.getItem(LAST);
    } catch (e) {
      return null; // storage refused (private mode, policy)
    }
  }

  (function remember() {
    var id = editing();
    if (id) {
      try {
        localStorage.setItem(LAST, id);
      } catch (e) {
        // nothing to remember with
      }
    }
  })();

  function href(e) {
    if (e.u.indexOf('{scenario}') < 0) {
      return new URL(e.u, root).href;
    }
    var id = editing() || lastEdited();
    return new URL(id ? e.u.replace('{scenario}', encodeURIComponent(id)) : FALLBACK, root).href;
  }

  /** On a result of the editor away from it: the scenario remembered may have left the area. */
  function checkScenario(a, ev) {
    var id = !editing() && lastEdited();
    if (!id || a.href.indexOf('{scenario}') >= 0) {
      return;
    }
    ev.preventDefault();
    fetch(new URL('simulator/api/scenarios/' + encodeURIComponent(id), root).href, {
      method: 'HEAD', credentials: 'same-origin'
    }).then(function (r) {
      if (!r.ok) {
        throw new Error('HTTP ' + r.status);
      }
      location.href = a.href;
    }).catch(function () {
      try {
        localStorage.removeItem(LAST);
      } catch (e) {
        // nothing to forget
      }
      location.href = new URL(FALLBACK, root).href;
    });
  }

  // ------------------------------------------------------------ drawing

  /** The text, with the words of the search marked. */
  function marked(original, folded, words) {
    var hits = [];
    words.forEach(function (w) {
      for (var at = wordAt(folded, w); at >= 0; at = wordAt(folded, w, at + w.length)) {
        hits.push([at, at + w.length]);
      }
    });
    hits.sort(function (a, b) {
      return a[0] - b[0];
    });
    var frag = document.createDocumentFragment();
    var pos = 0;
    hits.forEach(function (h) {
      if (h[0] < pos) {
        return;
      }
      frag.appendChild(document.createTextNode(original.slice(pos, h[0])));
      var mark = document.createElement('mark');
      mark.textContent = original.slice(h[0], h[1]);
      frag.appendChild(mark);
      pos = h[1];
    });
    frag.appendChild(document.createTextNode(original.slice(pos)));
    return frag;
  }

  /** The passage of the text around the first word found, about two lines. */
  function passage(item, words) {
    var x = item.e.x || '';
    if (!x) {
      return null;
    }
    var first = -1;
    words.forEach(function (w) {
      var at = wordAt(item.x, w);
      if (at >= 0 && (first < 0 || at < first)) {
        first = at;
      }
    });
    var start = first < 0 ? 0 : Math.max(0, first - 60);
    if (start > 0) {
      var space = x.indexOf(' ', start);
      start = space >= 0 && space < first ? space + 1 : start;
    }
    var end = Math.min(x.length, start + 220);
    if (end < x.length) {
      var back = x.lastIndexOf(' ', end);
      end = back > start + 120 ? back : end;
    }
    var p = document.createElement('span');
    p.className = 'busca-trecho';
    if (start > 0) {
      p.appendChild(document.createTextNode('… '));
    }
    p.appendChild(marked(x.slice(start, end), item.x.slice(start, end), words));
    if (end < x.length) {
      p.appendChild(document.createTextNode(' …'));
    }
    return p;
  }

  // ------------------------------------------------------------ the box

  var box = document.createElement('div');
  box.className = 'busca';
  box.setAttribute('role', 'search');
  var input = document.createElement('input');
  input.type = 'search';
  input.className = 'busca-campo';
  input.placeholder = WORDS.placeholder;
  input.setAttribute('aria-label', WORDS.label);
  input.setAttribute('title', WORDS.label + ' (/)');
  input.setAttribute('autocomplete', 'off');
  input.setAttribute('spellcheck', 'false');
  input.setAttribute('role', 'combobox');
  input.setAttribute('aria-expanded', 'false');
  input.setAttribute('aria-controls', 'busca-resultados');
  input.setAttribute('aria-autocomplete', 'list');
  var panel = document.createElement('div');
  panel.className = 'busca-painel';
  panel.id = 'busca-resultados';
  panel.setAttribute('role', 'listbox');
  panel.setAttribute('aria-label', WORDS.label);
  panel.hidden = true;
  box.appendChild(input);
  box.appendChild(panel);

  var options = [];
  var active = -1;
  var expanded = {};
  var timer = null;

  function open(show) {
    panel.hidden = !show;
    input.setAttribute('aria-expanded', show ? 'true' : 'false');
    box.classList.toggle('aberta', show);
  }

  function note(text) {
    panel.textContent = '';
    var p = document.createElement('p');
    p.className = 'busca-aviso';
    p.textContent = text;
    panel.appendChild(p);
    options = [];
    setActive(-1);
    open(true);
  }

  function setActive(i) {
    if (active >= 0 && options[active]) {
      options[active].classList.remove('ativa');
      options[active].setAttribute('aria-selected', 'false');
    }
    active = i;
    if (i >= 0 && options[i]) {
      options[i].classList.add('ativa');
      options[i].setAttribute('aria-selected', 'true');
      input.setAttribute('aria-activedescendant', options[i].id);
      options[i].scrollIntoView({ block: 'nearest' });
    } else {
      input.removeAttribute('aria-activedescendant');
    }
  }

  function draw() {
    var query = input.value.trim();
    if (tokens(query).join('').length < 2) {
      if (query) {
        note(WORDS.hint);
      } else {
        open(false);
      }
      return;
    }
    if (!entries) {
      note(WORDS.loading);
      load().then(draw, function () {
        note(WORDS.failed);
      });
      return;
    }
    var result = search(query);
    panel.textContent = '';
    options = [];
    var any = false;
    ORDER.forEach(function (source) {
      var list = result.found[source];
      if (!list || !list.length) {
        return;
      }
      any = true;
      var group = document.createElement('div');
      group.className = 'busca-grupo';
      group.setAttribute('role', 'group');
      var title = document.createElement('p');
      title.className = 'busca-fonte';
      title.id = 'busca-fonte-' + source;
      title.textContent = WORDS.groups[source] + ' · ' + list.length;
      group.setAttribute('aria-labelledby', title.id);
      group.appendChild(title);
      var limit = expanded[source] ? list.length : Math.min(SHOWN, list.length);
      for (var i = 0; i < limit; i++) {
        group.appendChild(option(list[i].item, result.words));
      }
      if (limit < list.length) {
        var more = document.createElement('button');
        more.type = 'button';
        more.className = 'busca-mais';
        more.textContent = '+ ' + (list.length - limit) + ' ' + WORDS.more;
        more.addEventListener('mousedown', function (ev) {
          ev.preventDefault(); // keep the focus in the box
        });
        more.addEventListener('click', function () {
          expanded[source] = true;
          draw();
          input.focus();
        });
        group.appendChild(more);
      }
      panel.appendChild(group);
    });
    if (!any) {
      note(WORDS.none + ' “' + query + '”.');
      return;
    }
    setActive(-1);
    open(true);
  }

  function option(item, words) {
    var e = item.e;
    var a = document.createElement('a');
    a.className = 'busca-item busca-' + e.s;
    a.href = href(e);
    a.id = 'busca-opcao-' + options.length;
    a.setAttribute('role', 'option');
    a.setAttribute('aria-selected', 'false');
    a.tabIndex = -1;
    if (e.s === 'manual') {
      a.target = '_blank';
      a.rel = 'noopener';
    }
    if (e.u.indexOf('{scenario}') >= 0) {
      a.addEventListener('click', function (ev) {
        checkScenario(a, ev);
      });
    }
    var t = document.createElement('span');
    t.className = 'busca-titulo';
    t.appendChild(marked(e.t, item.t, words));
    a.appendChild(t);
    var where = e.c || '';
    if (e.s === 'manual' && e.p) {
      where = (where ? where + ' · ' : '') + WORDS.page + ' ' + e.p;
    }
    if (where) {
      var c = document.createElement('span');
      c.className = 'busca-onde';
      c.textContent = where;
      a.appendChild(c);
    }
    var p = passage(item, words);
    if (p) {
      a.appendChild(p);
    }
    a.addEventListener('mousedown', function (ev) {
      ev.preventDefault(); // the click follows the link; the box keeps the focus until then
    });
    options.push(a);
    return a;
  }

  input.addEventListener('focus', function () {
    load().catch(function () {});
    if (input.value.trim()) {
      draw();
    }
  });
  input.addEventListener('input', function () {
    expanded = {};
    clearTimeout(timer);
    timer = setTimeout(draw, 80);
  });
  input.addEventListener('keydown', function (ev) {
    if (ev.key === 'ArrowDown' || ev.key === 'ArrowUp') {
      if (!options.length) {
        return;
      }
      ev.preventDefault();
      var next = ev.key === 'ArrowDown' ? active + 1 : active - 1;
      setActive(next < 0 ? options.length - 1 : next % options.length);
    } else if (ev.key === 'Enter') {
      var target = options[active >= 0 ? active : 0];
      if (target) {
        ev.preventDefault();
        target.click();
      }
    } else if (ev.key === 'Escape') {
      if (!panel.hidden) {
        ev.preventDefault();
        open(false);
      } else {
        input.value = '';
      }
    }
  });
  input.addEventListener('blur', function () {
    setTimeout(function () {
      if (!box.contains(document.activeElement)) {
        open(false);
      }
    }, 150);
  });
  document.addEventListener('keydown', function (ev) {
    var el = document.activeElement;
    var typing = el && (/^(input|textarea|select)$/i.test(el.tagName) || el.isContentEditable);
    if (!typing && (ev.key === '/' || ((ev.ctrlKey || ev.metaKey) && ev.key.toLowerCase() === 'k'))) {
      ev.preventDefault();
      input.focus();
      input.select();
    }
  });
  document.addEventListener('click', function (ev) {
    if (!box.contains(ev.target)) {
      open(false);
    }
  });

  // ------------------------------------------------------------ where the box goes

  function mount() {
    var css = document.createElement('link');
    css.rel = 'stylesheet';
    css.href = new URL('search.css', assets).href;
    document.head.appendChild(css);
    // the site: in the top bar, before the languages; the simulator: in its bar, before the languages
    var siteLang = document.querySelector('header.top .lang');
    var simLangs = document.querySelector('.barra .idiomas');
    if (siteLang) {
      siteLang.parentNode.insertBefore(box, siteLang);
    } else if (simLangs) {
      simLangs.parentNode.insertBefore(box, simLangs);
    } else {
      var top = document.querySelector('header.top, header');
      if (!top) {
        return;
      }
      top.appendChild(box);
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', mount);
  } else {
    mount();
  }
})();
