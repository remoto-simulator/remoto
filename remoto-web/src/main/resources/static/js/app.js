// ReMoto — interações da página principal.
// htmx atualiza as listas; aqui ficam o token CSRF, o progresso via SSE e os gráficos uPlot.
(() => {
  'use strict';

  // textos no idioma da página (/js/i18n.js, montado a partir de messages*.properties)
  const T = (key, ...args) => (window.T ? window.T(key, ...args) : key);

  // caminho base da aplicação (o context-path, p. ex. /simulator/), publicado por /js/i18n.js
  const API = (window.ReMotoBase || '/') + 'api';

  // Every request of the page says the language of the page. The language cookie is of the whole
  // browser, and another tab in another language changed the parts that this one fetched after
  // loading (issue #72, S8); the server reads this header before the cookie, and does not store it.
  const send = (url, init = {}) => fetch(url, { ...init,
    headers: { ...(init.headers || {}), 'X-ReMoto-Lang': document.documentElement.lang } });

  // what is kept and for how long (index.html, data-console); an inline script said it before the
  // Content-Security-Policy (SecurityConfig, script-src 'self')
  if (document.body.dataset.console) console.info(document.body.dataset.console);

  const cookie = (name) => {
    const entry = document.cookie.split('; ').find((c) => c.startsWith(name + '='));
    return entry ? decodeURIComponent(entry.substring(name.length + 1)) : null;
  };

  // Spring Security (csrf.spa()) grava o token no cookie XSRF-TOKEN; o htmx o envia no cabeçalho.
  document.body.addEventListener('htmx:configRequest', (event) => {
    const token = cookie('XSRF-TOKEN');
    if (token) event.detail.headers['X-XSRF-TOKEN'] = token;
    // the lists that come back every few seconds, in the language of this page (see send above)
    event.detail.headers['X-ReMoto-Lang'] = document.documentElement.lang;
  });

  // ---- avisos de erro: o htmx não troca o conteúdo quando o servidor responde com erro ----
  const notices = document.createElement('div');
  notices.className = 'avisos';
  notices.setAttribute('role', 'alert');
  document.body.append(notices);
  function notify(message) {
    if ([...notices.querySelectorAll('p')].some((p) => p.textContent === message)) return; // sem repetir
    const close = document.createElement('button');
    close.type = 'button';
    close.textContent = '×';
    close.setAttribute('aria-label', T('close'));
    const text = document.createElement('p');
    text.textContent = message;
    const box = document.createElement('div');
    box.className = 'aviso-flutuante';
    box.append(text, close);
    close.addEventListener('click', () => box.remove());
    notices.append(box);
    setTimeout(() => box.remove(), 12000);
  }
  window.ReMotoNotify = notify;

  // "What to save", closed and with every box ticked again
  function saveEverything(form) {
    form.querySelectorAll('.o-que-salvar').forEach((d) => {
      d.open = false;
      d.querySelectorAll('input[name=saved]').forEach((box) => { box.checked = true; });
    });
  }

  const offline = document.createElement('div');
  offline.className = 'aviso-offline';
  offline.textContent = T('offline');
  offline.hidden = true;
  document.body.append(offline);

  document.body.addEventListener('htmx:responseError', (event) => {
    const xhr = event.detail.xhr;
    const text = (xhr.responseText || '').replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ').trim();
    notify(text && text.length < 300 ? text : T('requestFailed', xhr.status));
  });
  document.body.addEventListener('htmx:sendError', () => { offline.hidden = false; });
  document.body.addEventListener('htmx:afterRequest', (event) => {
    if (event.detail.successful) offline.hidden = true;
    // the "Importar…" of the simulations is outside what htmx draws again: its form is emptied
    // after each import, or choosing the same file again would change nothing and send nothing
    const form = event.detail.elt;
    if (form instanceof HTMLFormElement && form.querySelector('input[type="file"]')) form.reset();
    // each run starts with everything ticked (issue #255): what one run left out is not carried to the next.
    // Only once it started: a refused one is asked for again, with the choice as it was
    const started = (event.detail.xhr && event.detail.xhr.getResponseHeader('HX-Trigger') || '').includes('abrir-execucao');
    if (started && form instanceof HTMLFormElement && form.querySelector('.o-que-salvar')) saveEverything(form);
  });

  // ---- three tabs, each with the whole width (approved from a mock-up, 23/12/2026) ----
  // "Cenários", where the work starts, "Minhas simulações" and "Resultados". The address says what is
  // in view (?scenario=, ?view=runs, ?run=), so a reload, a link and the Back button of the browser
  // come back to it.
  let tab = 'cenarios';
  let chosen = null;     // the scenario whose text is in view
  let chosenLine = null; // the line it was chosen by: a main scenario has two, in "Start here" and in its theme
  let current = null;    // the run open in "Resultados"
  function showTab(name) {
    tab = name;
    // what had the focus goes away with its panel: the keyboard goes on from the tab now open
    const from = document.activeElement && document.activeElement.closest('[data-painel]');
    const focusLost = from && from.dataset.painel !== name;
    document.querySelectorAll('.aba').forEach((t) => {
      const on = t.dataset.aba === name;
      t.setAttribute('aria-selected', String(on));
      t.tabIndex = on ? 0 : -1;
    });
    document.querySelectorAll('[data-painel]').forEach((p) => { p.hidden = p.dataset.painel !== name; });
    if (focusLost) document.querySelector(`.aba[data-aba="${name}"]`).focus({ preventScroll: true });
    if (name !== 'resultados') closePreview();
    // a chart drawn while its tab was hidden had no width to take
    else if (window.ReMotoResults) window.ReMotoResults.fit();
  }
  // the address of what is in view; a new entry in the history only when it changes
  function recordAddress() {
    const p = new URLSearchParams();
    if (tab === 'resultados' && current) p.set('run', current);
    else if (tab === 'cenarios' && chosen) p.set('scenario', chosen);
    else if (tab !== 'cenarios') p.set('view', tab === 'simulacoes' ? 'runs' : 'results');
    const to = location.pathname + (p.toString() ? `?${p}` : '');
    if (to !== location.pathname + location.search) history.pushState(null, '', to);
    languageLinksFollowAddress();
  }
  function goTo(name) {
    showTab(name);
    recordAddress();
  }
  // what the address asks for: when the page opens, and on Back and Forward
  function followAddress() {
    const p = new URLSearchParams(location.search);
    const run = p.get('run');
    if (run) {
      showTab('resultados');
      if (run !== current) showRun(run);
    } else if (p.get('view') === 'runs') showTab('simulacoes');
    else if (p.get('view') === 'results') showTab('resultados');
    else {
      showTab('cenarios');
      choose(p.get('scenario'));
    }
    languageLinksFollowAddress();
  }
  window.addEventListener('popstate', followAddress);
  document.addEventListener('click', (event) => {
    const plain = !event.ctrlKey && !event.metaKey && !event.shiftKey;
    const button = event.target.closest('.aba');
    if (button) { goTo(button.dataset.aba); return; }
    // "Escolher um cenário": the list, with the search ready to type in
    if (event.target.closest('[data-escolher-cenario]')) {
      if (stacked()) choose(null);   // on a phone the text of a scenario is in the place of the list
      goTo('cenarios');
      const search = document.querySelector('#cenarios .busca');
      if (search) search.focus({ preventScroll: !stacked() });
      return;
    }
    if (event.target.closest('[data-ver-simulacoes]') && plain) {
      event.preventDefault();
      showAllRuns();
      goTo('simulacoes');
      return;
    }
    // a line of the list: the text of its scenario. A link, so it opens in another tab too
    const line = event.target.closest('a[data-escolher]');
    if (line && plain) {
      event.preventDefault();
      chosenLine = line.closest('.cenario');
      choose(chosenLine.dataset.scenarioId);
      recordAddress();
      if (stacked()) atTheTop(true);
      return;
    }
    if (event.target.closest('[data-voltar-lista]')) {
      const same = chosenLine && chosenLine.isConnected && chosenLine.dataset.scenarioId === chosen;
      const li = same ? chosenLine : cardOf(chosen);
      choose(null);
      recordAddress();
      if (li) {
        li.scrollIntoView({ block: 'center' });
        li.querySelector('a').focus({ preventScroll: true });
      }
      return;
    }
    // a recent run, on the home page: its results, without loading the page again
    const recent = event.target.closest('a[data-abrir-run]');
    if (recent && plain) {
      event.preventDefault();
      openRun(recent.dataset.abrirRun);
    }
  });
  document.addEventListener('keydown', (event) => {
    // the arrows, Home and End move between the tabs, as on any tab list
    const at = event.target.closest && event.target.closest('.aba');
    if (!at) return;
    const tabs = [...document.querySelectorAll('.aba')];
    const i = tabs.indexOf(at);
    const to = { ArrowLeft: (i + tabs.length - 1) % tabs.length, ArrowRight: (i + 1) % tabs.length,
      Home: 0, End: tabs.length - 1 }[event.key];
    if (to === undefined) return;
    event.preventDefault();
    tabs[to].focus();
    goTo(tabs[to].dataset.aba);
  });
  // whether a run is running or waiting, on the tab of the simulations, so it is in view from the
  // others; the tab no longer counts the runs (06/12/2026, asked by the user)
  function showBusy(list) {
    const dot = document.querySelector('.aba [data-rodando]');
    if (dot) dot.hidden = !list.querySelector('.status.RUNNING, .status.QUEUED');
  }
  // on one column (a phone) the page scrolls, not the panels: a panel just opened starts at its top
  function atTheTop(focusTitle) {
    window.scrollTo({ top: 0 });
    const title = focusTitle && fichaOf(chosen) && fichaOf(chosen).querySelector('.titulo-ficha');
    if (title) title.focus({ preventScroll: true });
  }

  const panel = document.getElementById('detalhe');
  const welcome = document.getElementById('boas-vindas');
  const noRun = document.getElementById('sem-resultado');
  const field = (name) => panel.querySelector(`[data-campo="${name}"]`);
  const FINISHED = ['DONE', 'FAILED', 'CANCELED'];
  const stacked = () => window.matchMedia('(max-width: 900px)').matches;
  let source = null;
  let charts = [];
  let lastStatus = null;
  let queuePoll = null;

  // ---- simulações: a linha inteira abre os resultados (os botões da linha fazem só o que dizem) ----
  document.addEventListener('click', (event) => {
    const row = event.target.closest('[data-run-id]');
    if (!row) return;
    // the button of the card says what the row does (04/12/2026); the other buttons do only theirs
    if (event.target.closest('[data-abrir-execucao]')) openRun(row.dataset.runId);
    else if (!event.target.closest('a, button, form, input, label')) openRun(row.dataset.runId);
  });
  document.addEventListener('keydown', (event) => {
    const row = event.target.closest && event.target.closest('[data-run-id]');
    if (row && event.target === row && (event.key === 'Enter' || event.key === ' ')) {
      event.preventDefault();
      openRun(row.dataset.runId);
    }
  });
  // o servidor pede para abrir a simulação que acabou de criar (botão Rodar)
  document.body.addEventListener('abrir-execucao', (event) => openStarted(event.detail.value));

  // a run just started ("Rodar", "Rodar de novo", "Abrir um exemplo") or chosen in a list: its
  // results, in their tab, with the progress while it runs
  function openRun(runId) {
    showTab('resultados');
    showRun(runId);
    recordAddress();
    if (stacked()) atTheTop(false);
  }

  // a run just started is in the list, whatever the list was filtered to before; its row may come
  // after the results are open
  let started = null;
  function openStarted(runId) {
    started = runId;
    openRun(runId);
    showStarted();
  }
  function showStarted() {
    const row = started && runRow(started);
    if (!row) return;
    if (row.hidden) showAllRuns();
    started = null;
  }

  function markSelected() {
    document.querySelectorAll('.linha-execucao').forEach((tr) =>
      tr.classList.toggle('selecionada', tr.dataset.runId === current));
    decorateCards();
  }

  // the row of a run in "Minhas simulações": what it is (its scenario, its code, its copy) is said there
  const runRow = (runId) => [...document.querySelectorAll('#execucoes .linha-execucao')]
    .find((tr) => tr.dataset.runId === runId);
  const runsOf = (scenarioId) => [...document.querySelectorAll('#execucoes .linha-execucao')]
    .filter((tr) => tr.dataset.scenario === scenarioId);
  // the line of a scenario in the list, and its text. One with two lines (a main one, one of a course) has the
  // first that is in view, in an open group, or else the first
  const cardOf = (scenarioId) => {
    const lines = [...document.querySelectorAll('#cenarios .cenario[data-scenario-id]')]
      .filter((li) => li.dataset.scenarioId === scenarioId);
    return lines.find((li) => !li.hidden && li.closest('details[open]')) || lines[0];
  };
  const fichaOf = (scenarioId) => [...document.querySelectorAll('#cenarios .ficha')]
    .find((x) => x.dataset.ficha === scenarioId);

  // ---- one text at a time, beside the list ----
  // With no scenario chosen, the top of the home page takes its place. The list comes from the
  // server after the page: a scenario asked for before that is shown when it arrives (setupScenarios)
  function choose(id) {
    chosen = id || null;
    const ficha = chosen && fichaOf(chosen);
    document.querySelectorAll('#cenarios .ficha').forEach((x) => { x.hidden = x !== ficha; });
    document.querySelectorAll('#cenarios .cenario').forEach((li) => {
      const on = !!ficha && li.dataset.scenarioId === chosen;
      li.classList.toggle('escolhido', on);
      const line = li.querySelector('.linha-cenario');
      if (on) line.setAttribute('aria-current', 'true'); else line.removeAttribute('aria-current');
    });
    const texts = document.querySelector('#cenarios .fichas');
    if (texts) { texts.hidden = !ficha; if (ficha) texts.scrollTop = 0; }
    if (welcome) welcome.hidden = !!ficha;
    // on a phone the text takes the place of the list (app.css)
    document.getElementById('painel-cenarios').classList.toggle('com-ficha', !!ficha);
    decorateCards();
    return !!ficha;
  }

  // ---- the text of a scenario shows its last runs (06/12/2026, from a mock-up approved by the user) ----
  // "Rodar" left no trace on the scenario that was clicked: the run went to the other list, among
  // runs told apart by their time and an id. Beside the text are its last runs, each a click from its
  // results. Drawn from the rows of the list of runs, which the page reads again every few seconds,
  // so the status of each run follows.
  const RUNS_OF_A_SCENARIO = 6;
  function decorateCards() {
    const ficha = chosen && fichaOf(chosen);
    if (!ficha) return;
    const lang = window.ReMotoLang || undefined;
    const rows = runsOf(chosen);
    const box = ficha.querySelector('.ultimas');
    ficha.querySelector('.sem-simulacoes').hidden = rows.length > 0;
    box.hidden = !rows.length;
    const chips = rows.slice(0, RUNS_OF_A_SCENARIO).map((tr) => {
      const time = tr.querySelector('time[datetime]');
      const when = time ? new Date(time.getAttribute('datetime')) : null;
      const full = when && !Number.isNaN(when.getTime())
        ? when.toLocaleString(lang, { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' }) : '—';
      const status = tr.dataset.status || '';
      const chip = document.createElement('button');
      chip.type = 'button';
      chip.className = `chip-execucao ${status}`;
      chip.dataset.abrirFicha = tr.dataset.runId;
      if (tr.dataset.runId === current) chip.setAttribute('aria-current', 'true');
      const mark = Object.assign(document.createElement('span'), { className: 'marca-status', textContent: T(`chip.${status}`) });
      mark.setAttribute('aria-hidden', 'true');
      chip.append(T('run.words', full, tr.dataset.semente), mark);
      const words = T('card.run', T('run.words', full, tr.dataset.semente), T(`status.${status}`));
      chip.title = words;
      chip.setAttribute('aria-label', words);
      return chip;
    });
    // drawn again only when something changed: every few seconds the keyboard would lose its place
    const signature = chips.map((c) => c.outerHTML).join('') + rows.length;
    if (box.dataset.assinatura === signature) return;
    box.dataset.assinatura = signature;
    box.replaceChildren(...chips);
    if (rows.length > RUNS_OF_A_SCENARIO) {
      const more = document.createElement('button');
      more.type = 'button';
      more.className = 'botao-texto mais-execucoes';
      more.dataset.filtrarCenario = chosen;
      more.textContent = T('card.more', rows.length - RUNS_OF_A_SCENARIO);
      more.title = T('card.more.title', rows.length);
      box.append(more);
    }
  }
  document.addEventListener('click', (event) => {
    const chip = event.target.closest('[data-abrir-ficha]');
    if (chip) { openRun(chip.dataset.abrirFicha); return; }
    const filter = event.target.closest('[data-filtrar-cenario]');
    if (filter) { filterRuns(filter.dataset.filtrarCenario); return; }
    if (event.target.closest('[data-limpar-filtro]')) { filterRuns(null); return; }
    const show = event.target.closest('[data-mostrar-cenario]');
    if (show) revealScenario(show.dataset.mostrarCenario);
    const kept = event.target.closest('[data-so-guardadas]');
    if (kept) {
      keepOnly(!onlyKept);
      applyRunFilter();
    }
  });

  // ---- "Simulações deste cenário": the list shows the runs of one scenario only ----
  // and "Só as guardadas", with the runs kept by the pin
  let runFilter = null;
  let onlyKept = false;
  function filterRuns(scenarioId) {
    runFilter = scenarioId;
    if (scenarioId) keepOnly(false);   // all the runs of the scenario, as the button that asks says
    applyRunFilter();
    if (scenarioId) goTo('simulacoes');
  }
  function keepOnly(on) {
    onlyKept = on;
    document.querySelector('[data-so-guardadas]').setAttribute('aria-pressed', String(on));
  }
  function showAllRuns() {
    runFilter = null;
    keepOnly(false);
    applyRunFilter();
  }
  function applyRunFilter() {
    const rows = [...document.querySelectorAll('#execucoes .linha-execucao')];
    // the runs of the scenario were all deleted: the whole list again
    if (runFilter && !rows.some((tr) => tr.dataset.scenario === runFilter)) runFilter = null;
    rows.forEach((tr) => {
      tr.hidden = (!!runFilter && tr.dataset.scenario !== runFilter) || (onlyKept && !tr.dataset.guardada);
    });
    document.querySelector('[data-nenhuma-guardada]').hidden = !onlyKept || !rows.length || rows.some((tr) => !tr.hidden);
    document.querySelectorAll('#execucoes .linha-lote').forEach((li) => {
      li.hidden = onlyKept || (!!runFilter && li.dataset.scenario !== runFilter);
    });
    const bar = document.querySelector('[data-filtro]');
    if (!bar) return;
    bar.hidden = !runFilter;
    if (runFilter) {
      const first = rows.find((tr) => tr.dataset.scenario === runFilter);
      bar.querySelector('[data-filtro-nome]').textContent = T('runs.filter', scenarioWords(first));
    }
  }
  // "B1 Curva do reflexo H e da onda M", or the name of one's own, with whose copy it is
  function scenarioWords(tr) {
    const name = tr.querySelector('.nome-texto');
    const text = name ? name.textContent.trim() : '';
    if (tr.dataset.codigo) return `${tr.dataset.codigo} ${text}`;
    return tr.dataset.copia ? `${text} (${T('copyOf', tr.dataset.copia)})` : text;
  }

  // after the list of runs is drawn again (htmx, or "Run again")
  function afterRuns(list) {
    localTimes(list);
    showBusy(list);
    applyRunFilter();
    showStarted();
    markSelected();
    showContext();
    fillSelectors();
    checkOpenRun();
    enableDeletes();
  }

  // The language links carry the address as the page has it now: the server wrote them for the
  // address the page was loaded with, and a change of language closed the run opened since (issue
  // #72, S9). A link that names its language (lang=) keeps it.
  function languageLinksFollowAddress() {
    document.querySelectorAll('a.idioma').forEach((a) => {
      const url = new URL(a.href, location.href);
      const lang = url.searchParams.get('lang');
      const params = new URLSearchParams(location.search);
      params.delete('lang');
      if (lang) params.set('lang', lang);
      url.search = params.toString();
      a.href = url.toString();
    });
  }

  function showRun(runId) {
    current = runId;
    closePreview();
    markSelected();
    noRun.hidden = true;
    panel.hidden = false;
    compared = null;
    field('nome').textContent = T('simulation');
    field('codigo').hidden = true;
    field('contexto').textContent = '';
    field('meta').textContent = '';
    showContext();
    field('origem').replaceChildren();
    field('nao-salvas').hidden = true;
    clearFiles();
    field('amostra').hidden = true;
    field('erro').hidden = true;
    field('fila').hidden = true;
    field('restante').textContent = '';
    field('cancelar').hidden = true;
    field('cancelar').disabled = false;
    // the label of the run open before stayed until the first event of this one, and for good when
    // this one no longer existed (interface risk 17)
    field('status').textContent = '';
    field('status').className = 'status';
    showOnTab(null);
    clearCharts();
    // after the charts are gone, or the run just left would be asked for once more
    fillSelectors();
    showCompared();
    stopQueuePoll();
    if (source) source.close();
    let startedAt = null;
    const refresh = () => send(`${API}/runs/${runId}`).then((r) => {
      if (r.status === 404) { gone(runId); return null; }
      return r.ok ? r.json() : null;
    }).then((view) => {
      if (!view || current !== runId) return null;
      // the name in the language of the page for a run of a public scenario; the provenance keeps the stored one
      field('nome').textContent = view.displayName || view.run.scenarioName;
      startedAt = view.run.startedAt ? Date.parse(view.run.startedAt) : null;
      showQueue(view.queue);
      return view;
    });
    refresh().then((view) => { if (view) showOrigin(view); });

    const bar = panel.querySelector('progress');
    bar.hidden = false;
    bar.value = 0;
    lastStatus = null;
    source = new EventSource(`${API}/runs/${runId}/events`);
    source.addEventListener('progresso', (event) => {
      const p = JSON.parse(event.data);
      const status = field('status');
      lastStatus = p.status;
      status.textContent = T(`status.${p.status}`);
      status.className = `status ${p.status}`;
      bar.value = Math.round(p.fraction * 100);
      showOnTab(FINISHED.includes(p.status) ? null : p.status === 'RUNNING' ? `${bar.value}%` : T(`status.${p.status}`));
      // while it waits, where it stands in the queue; once it runs, the time left
      if (p.status === 'QUEUED' && !queuePoll) {
        queuePoll = setInterval(() => { if (current !== runId) clearInterval(queuePoll); else refresh(); }, 4000);
      }
      if (p.status !== 'QUEUED' && queuePoll) { clearInterval(queuePoll); queuePoll = null; field('fila').hidden = true; }
      if (p.status === 'RUNNING' && startedAt == null) refresh();
      field('restante').textContent = p.status === 'RUNNING' ? remaining(startedAt, p.fraction) : '';
      field('cancelar').hidden = p.status !== 'RUNNING' && p.status !== 'QUEUED';
      if (FINISHED.includes(p.status)) {
        if (queuePoll) { clearInterval(queuePoll); queuePoll = null; }
        field('fila').hidden = true;
        source.close();
        bar.hidden = true;
        // "Run again" is offered once the run has ended: read the run again to show it
        refresh().then((view) => { if (view) showOrigin(view); });
        if (p.status === 'DONE') {
          loadResults(runId).catch(() => notify(T('loadResultsFailed')));
        }
        if (p.status === 'FAILED') showFailure(runId);
      }
    });
    source.onerror = () => {
      source.close();
      if (current !== runId || FINISHED.includes(lastStatus) || lastStatus === 'GONE') return;
      const lost = () => {
        if (current !== runId || lastStatus === 'GONE') return;
        const status = field('status');
        status.textContent = T('noConnection');
        status.className = 'status FAILED';
        notify(T('progressLost'));
      };
      // a run that no longer exists ends the stream too, and said "no connection": ask first
      send(`${API}/runs/${runId}`).then((r) => { if (r.status === 404) gone(runId); else lost(); }).catch(lost);
    };
    document.getElementById('painel-resultados').scrollTop = 0;
  }

  // the tab "Resultados" says which run is open, by the code of its scenario, and how far it is while
  // it runs: the text of another scenario can be read meanwhile
  let progressOnTab = null;
  function showOnTab(progress) {
    progressOnTab = progress;
    const chip = document.querySelector('.aba [data-aberta]');
    const tr = current && runRow(current);
    const code = tr ? tr.dataset.codigo || tr.dataset.copia || '' : '';
    chip.textContent = [code, progress].filter(Boolean).join(' ');
    chip.hidden = !chip.textContent;
    chip.classList.toggle('em-andamento', !!progress);
  }

  // what a finished run offers under its chart, taken away with it
  function clearFiles() {
    for (const name of ['links', 'levar', 'proveniencia', 'proveniencia-comparada']) field(name).replaceChildren();
    field('proveniencia').hidden = true;
    field('proveniencia-comparada').hidden = true;
    field('arquivos').hidden = true;
    panel.querySelector('[data-imprimir]').hidden = true;
  }

  function stopQueuePoll() {
    if (queuePoll) clearInterval(queuePoll);
    queuePoll = null;
  }

  // ---- a run that no longer exists (interface risk 17) ----
  // Deleting the run open on the panel answered with the list only, and nothing cleared the
  // panel: its graphics, downloads and provenance stayed on screen for a run that was gone,
  // inviting to download and compare numbers of nothing. And opening a deleted run (a link, a
  // reload, another tab) said "no connection" instead of saying it was not there any more.
  function gone(runId) {
    if (current !== runId) return;
    lastStatus = 'GONE';
    stopQueuePoll();
    if (source) source.close();
    closePreview();
    clearCharts();
    clearFiles();
    showOnTab(null);
    compared = null;
    showCompared();
    fillSelectors();
    field('origem').replaceChildren();
    field('nao-salvas').hidden = true;
    field('fila').hidden = true;
    field('restante').textContent = '';
    field('cancelar').hidden = true;
    panel.querySelector('progress').hidden = true;
    const status = field('status');
    status.textContent = T('run.gone.status');
    status.className = 'status GONE';
    const box = field('erro');
    box.textContent = T('run.gone');
    box.hidden = false;
  }

  // after the list is drawn again: the open run is not in it when it was deleted, here or in
  // another tab, or taken by the automatic cleanup; the server says whether it is gone
  function checkOpenRun() {
    const runId = current;
    if (!runId || lastStatus === 'GONE') return;
    if ([...document.querySelectorAll('#execucoes [data-run-id]')].some((tr) => tr.dataset.runId === runId)) return;
    send(`${API}/runs/${runId}`).then((r) => { if (r.status === 404) gone(runId); }).catch(() => {});
  }

  // ---- the time left, from the progress so far: shown once the run has gone long enough for the
  // estimate to mean something (Phase 5: nothing said how long a run would take) ----
  function remaining(startedAt, fraction) {
    if (startedAt == null || !(fraction >= 0.02)) return '';
    const elapsed = (Date.now() - startedAt) / 1000;
    if (elapsed < 3) return '';
    const left = Math.max(0, elapsed * (1 - fraction) / fraction);
    const text = left >= 90 ? T('remaining.min', Math.round(left / 60)) : T('remaining.s', Math.max(1, Math.round(left)));
    return T('remaining', text);
  }

  // where a waiting run stands: the queue is shared in turns between browsers, so the page says
  // what is true (slots busy, runs waiting, own runs before this one), not a position in one line
  function showQueue(q) {
    const box = field('fila');
    if (!q) { box.hidden = true; return; }
    box.textContent = T('queue.place', q.running, q.slots, q.waiting, q.ownAhead);
    box.hidden = false;
  }

  // the ways on from a run (Phase 5, "research loop": from a run there was no way to the scenario
  // that made it, nor to run it again): the same run again; to change its scenario (one's own in
  // the editor, a public one through a copy); the scenario in the list; and its other runs. A row of
  // buttons of their own under the name: beside the codes they were small and close, and a click
  // meant for one started another (06/12/2026)
  function showOrigin(view) {
    const box = field('origem');
    box.replaceChildren();
    const m = view.run;
    showLeftOut(m, !view.queue && FINISHED.includes(m.status));
    const button = (text, title, act) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'secundario pequeno';
      b.textContent = text;
      b.title = title;
      if (act) b.addEventListener('click', () => act(b));
      box.append(b);
      return b;
    };
    if (!view.queue && FINISHED.includes(m.status)) {
      button(T('run.again'), T('run.again.title'), (b) => rerun(m.runId, b));
      // the same configuration with the seed plus one, another sample (issue #76): "Run again"
      // repeats the seed, and its results are the same, bit for bit
      button(T('run.nextSeed'), T('run.nextSeed.title'), (b) => rerun(m.runId, b, true))
        .dataset.proximaSemente = '';
      // a batch of repetitions from this configuration (issue #76): how many, then the page of the
      // batch, with the summary across the seeds
      const several = button(T('run.batch'), T('run.batch.title'), () => {
        if (box.querySelector('.repeticoes-lote')) return;
        const span = document.createElement('span');
        span.className = 'repeticoes-lote';
        const input = document.createElement('input');
        input.type = 'number';
        input.min = '2';
        input.step = '1';
        input.value = '10';
        input.setAttribute('aria-label', T('run.batch.count'));
        const go = document.createElement('button');
        go.type = 'button';
        go.className = 'pequeno';
        go.textContent = T('run.batch.go');
        go.dataset.rodarLote = '';
        go.addEventListener('click', () => batch(m.runId, input.value, go, span));
        input.addEventListener('keydown', (e) => { if (e.key === 'Enter') go.click(); });
        // what the runs save, starting from what this one saved (issue #255)
        const save = document.getElementById('modelo-o-que-salvar').content.firstElementChild.cloneNode(true);
        save.querySelectorAll('input[name=saved]').forEach((c) => { c.checked = !(m.without || []).includes(c.value); });
        span.append(input, save, go);
        several.after(span);
        input.focus();
      });
      several.dataset.variasSementes = '';
    }
    if (m.batchId) {
      // a run of a batch leads back to the page of its batch
      button(T('run.batch.open'), T('run.batch.open.title'), () => {
        location.href = `${window.ReMotoBase || '/'}batches/${encodeURIComponent(m.batchId)}`;
      }).dataset.abrirLote = m.batchId;
    }
    field('amostra').hidden = !(!view.queue && m.status === 'DONE');
    // view.scenarioId is the id its scenario has now: m.scenarioId is the one it ran under (issue #193)
    if (view.scenarioOrigin === 'mine') {
      button(T('run.edit'), T('run.scenario.mine.title'), () => {
        location.href = `${window.ReMotoBase || '/'}editor/${encodeURIComponent(view.scenarioId)}`;
      });
    } else if (view.scenarioOrigin === 'public') {
      // a public scenario is read only: "Edit" makes a copy, and the button says so
      // data-editar-copia: the hook of scripts/guide-screenshots.mjs, which opens the editor from here
      button(T('run.edit.copy'), T('run.edit.public.title'), () => editPublic(view.scenarioId, m.runId))
        .dataset.editarCopia = '';
    }
    if (view.scenarioOrigin === 'mine' || view.scenarioOrigin === 'public') {
      button(T('run.show'), T('run.show.title')).dataset.mostrarCenario = view.scenarioId;
    } else if (view.scenarioOrigin === 'imported') {
      // a run brought back from a .zip of another area: its scenario was never in this list, so it
      // is not called deleted (issue #72, S37); the copy is made the same way
      button(T('run.edit.imported'), T('run.edit.imported.title'), (b) => editRunCopy(m.runId, b));
    } else if (view.scenarioOrigin === 'former') {
      // a public scenario that is not in this version any more: nobody deleted it (issue #195)
      button(T('run.edit.former'), T('run.edit.former.title'), (b) => editRunCopy(m.runId, b));
    } else {
      // one's own scenario, deleted: its runs keep it as they ran it, and a copy of that goes to
      // "Meus cenários" and to the editor (07/12/2026)
      button(T('run.edit.gone'), T('run.edit.gone.title'), (b) => editRunCopy(m.runId, b));
    }
    const list = button(T('run.list', runsOf(view.scenarioId).length || 1), T('run.list.title'));
    list.dataset.filtrarCenario = view.scenarioId;
    list.dataset.contarSimulacoes = '';
    showContext();
  }

  // what the run did not save, by choice (issue #255): without this the page looked broken, with graphics
  // missing and no reason. The same run saving everything has them, and the rest of it is the same
  function showLeftOut(m, finished) {
    const box = field('nao-salvas');
    const without = m.without || [];
    box.hidden = without.length === 0;
    box.replaceChildren();
    if (box.hidden) return;
    box.append(`${T('run.notSaved', without.map((g) => T(`run.save.${g}`)).join('; '))} `);
    if (!finished) return;
    const again = document.createElement('button');
    again.type = 'button';
    again.className = 'secundario pequeno';
    again.textContent = T('run.again.complete');
    again.title = T('run.again.complete.title');
    again.dataset.rodarCompleta = '';
    again.addEventListener('click', () => rerun(m.runId, again, false, true));
    box.append(again);
  }

  // What the open run is, from its row in the list: where its scenario is, its code and name, when
  // it was made and how much it simulates. Called again when the list is drawn again, which may
  // arrive after the run was opened (a page opened on ?run=)
  function showContext() {
    if (!current) return;
    const tr = runRow(current);
    if (!tr) return;
    showOnTab(progressOnTab);
    const d = tr.dataset;
    const code = field('codigo');
    code.textContent = d.codigo || '';
    code.hidden = !d.codigo;
    const name = tr.querySelector('.nome-texto');
    if (name) field('nome').textContent = name.textContent.trim();
    field('contexto').textContent = d.origem === 'public'
      ? (d.tema ? T('run.context.public.theme', d.tema) : T('run.context.public'))
      : d.origem === 'mine'
        ? (d.copia ? T('run.context.copy', d.copia) : T('run.context.mine'))
        : d.origem === 'imported' ? T('run.context.imported')
          : d.origem === 'former' ? T('run.context.former') : T('run.context.gone');
    // a run of a legacy scenario says what it is for, and which calibrated ones to use (issue #169):
    // data-legado is there only for a public scenario that is not calibrated, and data-calibradas
    // has the codes of its calibrated versions, if it has any
    const legacy = field('legado');
    const isLegacy = d.origem === 'public' && d.legado === 'true';
    legacy.hidden = !isLegacy;
    legacy.textContent = !isLegacy ? ''
      : d.calibradas ? T('run.context.legacy.versions', d.calibradas) : T('run.context.legacy');
    const time = tr.querySelector('time.hora-local');
    const simulated = tr.querySelector('.duracao-simulada');
    const when = time ? time.textContent.replace(/\s+/g, ' ').trim() : '';
    field('meta').textContent = simulated
      ? T('run.meta.simulated', when, simulated.textContent.trim()) : T('run.meta', when);
    const count = panel.querySelector('[data-contar-simulacoes]');
    if (count) count.textContent = T('run.list', runsOf(d.scenario).length || 1);
  }

  // "Deleted scenario - edit a copy": the server copies the scenario kept with the run and says
  // where the editor of the copy is
  async function editRunCopy(runId, button) {
    button.disabled = true;
    try {
      const r = await send(`${window.ReMotoBase || '/'}ui/runs/${encodeURIComponent(runId)}/edit-copy`, {
        method: 'POST', headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') || '', 'HX-Request': 'true' },
      });
      const to = r.ok && r.headers.get('HX-Redirect');
      if (to) { location.href = to; return; }
      // the run is gone (deleted in another tab or by the retention), not a failed request
      notify(r.status === 404 ? T('run.gone') : T('requestFailed', r.status));
    } catch (e) {
      notify(T('requestFailed', '—'));
    }
    button.disabled = false;
  }

  // "Several seeds": the server makes the batch from the configuration kept with the run (the seed
  // past 2^53 would lose digits here) and says where its page is
  async function batch(runId, repetitions, button, form) {
    const body = new URLSearchParams({ repetitions: String(repetitions), choice: 'true' });
    form.querySelectorAll('input[name=saved]:checked').forEach((c) => body.append('saved', c.value));
    button.disabled = true;
    try {
      const r = await send(`${window.ReMotoBase || '/'}ui/runs/${encodeURIComponent(runId)}/batch`, {
        method: 'POST',
        headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') || '', 'Content-Type': 'application/x-www-form-urlencoded' },
        body,
      });
      const to = r.ok && r.headers.get('HX-Redirect');
      if (to) { location.href = to; return; }
      const text = r.ok ? '' : await r.text();
      notify(text || T('requestFailed', r.status));
    } catch (e) {
      notify(T('requestFailed', '—'));
    }
    button.disabled = false;
  }

  // "Run again", or "Next seed" with nextSeed: the server works out the seed, which past 2^53 a
  // number here would round
  async function rerun(runId, button, nextSeed, complete) {
    button.disabled = true;
    try {
      const path = nextSeed ? 'rerun-next-seed' : complete ? 'rerun?complete=true' : 'rerun';
      const r = await send(`${window.ReMotoBase || '/'}ui/runs/${encodeURIComponent(runId)}/${path}`, {
        method: 'POST', headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') || '', 'HX-Request': 'true' },
      });
      if (!r.ok) { notify(T('requestFailed', r.status)); return; }
      const list = document.getElementById('execucoes');
      list.innerHTML = await r.text();
      if (window.htmx) window.htmx.process(list);
      afterRuns(list);
      const trigger = r.headers.get('HX-Trigger');
      const next = trigger && JSON.parse(trigger)['abrir-execucao'];
      if (next) openStarted(next);
      else { const err = list.querySelector('.erro'); if (err) notify(err.textContent); }
    } catch (e) {
      notify(T('requestFailed', '—'));
    } finally {
      button.disabled = false;
    }
  }

  // "Cancel", beside the progress: stops the open run after asking, and never deletes it (the ✕ of
  // its row deletes a run that has ended). The stream of progress then says it was cancelled, and
  // the panel offers "Run again"
  field('cancelar').addEventListener('click', async () => {
    const button = field('cancelar');
    const runId = current;
    if (!runId || !confirm(button.dataset.confirmar)) return;
    button.disabled = true;
    try {
      const r = await send(`${window.ReMotoBase || '/'}ui/runs/${encodeURIComponent(runId)}/cancel`, {
        method: 'POST', headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') || '', 'HX-Request': 'true' },
      });
      if (!r.ok) { notify(T('requestFailed', r.status)); button.disabled = false; return; }
      const list = document.getElementById('execucoes');
      list.innerHTML = await r.text();
      if (window.htmx) window.htmx.process(list);
      afterRuns(list);
    } catch (e) {
      notify(T('requestFailed', '—'));
      button.disabled = false;
    }
  });

  // ?scenario=<id>: the scenario in the list, open and in view (a link to a scenario can be sent)
  let asked = new URLSearchParams(location.search).get('scenario');

  // the link is of a public scenario that is not in this version any more, or that has another name: the
  // page opened on the list and said nothing; the API says what to use now (issues #195 and #193)
  async function sayFormer(id) {
    try {
      const r = await send(`${window.ReMotoBase || '/'}api/scenarios/public/${encodeURIComponent(id)}`);
      if (r.status === 410) notify((await r.json()).detail);
    } catch (e) {
      // no answer: the list is there all the same
    }
  }

  // Edit of a public scenario from a run: the "Edit" of its text, which makes the copy (or asks,
  // when there are copies already), with the run, so the copy is the scenario as that run ran it
  function editPublic(scenarioId, runId) {
    const ficha = fichaOf(scenarioId);
    const form = ficha && ficha.querySelector('form[action*="edit-copy"]');
    const submit = form && form.querySelector('button[type=submit]');
    if (!submit) { notify(T('run.edit.missing')); return; }
    let run = form.querySelector('input[name=runId]');
    if (!run) {
      run = document.createElement('input');
      run.type = 'hidden';
      run.name = 'runId';
      form.append(run);
    }
    run.value = runId || '';
    revealScenario(scenarioId);
    submit.click();
  }
  // the scenario's own Edit, clicked by a person, copies the public scenario as it is now
  document.addEventListener('click', (event) => {
    const button = event.isTrusted && event.target.closest('form[action*="edit-copy"] button[type=submit]');
    const run = button && button.form.querySelector('input[name=runId]');
    if (run && !button.form.querySelector('input[name=novo]')) run.value = '';
  }, true);

  // the text of a scenario, with its line in view in the list: its group opened, and what hid it (the
  // search, the filter) cleared. One's own are in "Meus cenários", the first group; for a public one, see cardOf
  function revealScenario(id) {
    const li = cardOf(id);
    if (!li) return false;
    showTab('cenarios');
    if (li.hidden) clearScenarioFilters(li);
    for (let d = li.closest('details'); d; d = d.parentElement.closest('details')) d.open = true;
    choose(id);
    recordAddress();
    if (stacked()) atTheTop(true);
    else {
      li.scrollIntoView({ block: 'nearest' });
      fichaOf(id).querySelector('.titulo-ficha').focus({ preventScroll: true });
    }
    return true;
  }

  // ---- erase the whole area of this browser, after saying what goes (AreaController) ----
  document.addEventListener('click', async (event) => {
    const button = event.target.closest('[data-apagar-area]');
    if (!button || !confirm(button.dataset.confirmar)) return;
    const r = await send(`${API}/me`, { method: 'DELETE', headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') || '' } });
    if (r.ok) location.assign(location.pathname);
    else notify(T('area.eraseFailed', r.status));
  });

  // ---- "Meus dados": delete only the finished runs, or only one's own scenarios (issue #245). The ids
  // are the ones counted in the question, so what was made or ended since then stays ----
  const DELETABLE = {
    execucoes: () => [...document.querySelectorAll('#execucoes .linha-execucao')]
      .filter((tr) => ['DONE', 'FAILED', 'CANCELED'].includes(tr.dataset.status)).map((tr) => tr.dataset.runId),
    cenarios: () => [...document.querySelectorAll('#cenarios .grupo-meus .cenario')].map((li) => li.dataset.scenarioId),
  };
  function enableDeletes() {
    document.querySelectorAll('[data-apagar-lista]').forEach((b) => {
      b.disabled = !DELETABLE[b.dataset.apagarLista]().length;
    });
  }
  document.addEventListener('click', async (event) => {
    const button = event.target.closest('[data-apagar-lista]');
    if (!button) return;
    const which = button.dataset.apagarLista;
    const ids = DELETABLE[which]();
    if (!ids.length) { enableDeletes(); return; }
    const question = which === 'execucoes' ? 'area.runs.confirm' : 'area.scenarios.confirm';
    if (!confirm(ids.length === 1 ? T(`${question}.one`) : T(`${question}.many`, ids.length))) return;
    button.disabled = true;
    try {
      const r = await send(`${window.ReMotoBase || '/'}ui/${which === 'execucoes' ? 'runs' : 'scenarios'}/delete`, {
        method: 'POST',
        headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') || '', 'HX-Request': 'true' },
        body: new URLSearchParams({ ids: ids.join(',') }), // one parameter: the server limits how many
      });
      if (!r.ok) { notify(T('area.eraseFailed', r.status)); return; }
      const list = document.getElementById(which);
      list.innerHTML = await r.text();
      if (window.htmx) window.htmx.process(list);
      if (which === 'execucoes') afterRuns(list); else setupScenarios(list);
    } catch (e) {
      notify(T('requestFailed', '—'));
    } finally {
      enableDeletes();
    }
  });

  // ---- cenários: one list, "Meus cenários" first and then the themes; the search, the filter
  // (calibrated or legacy), the groups open and the place in the list are kept when it is loaded again ----
  const keep = (key, value) => { try { sessionStorage.setItem(key, value); } catch (e) { /* a private window: not kept */ } };
  const kept = (key) => { try { return sessionStorage.getItem(key) || ''; } catch (e) { return ''; } };
  // the main scenarios are open until the person closes them: "-" says that a choice was kept (issue #189)
  const openGroups = new Set((kept('remoto.grupos') || 'principais').split(' ').filter((g) => g && g !== '-'));
  let listTop = 0;
  let filterScenarios = () => {};
  // what hides the line of a scenario: the search first, and the filter only if it still hides it
  function clearScenarioFilters(li) {
    const box = document.querySelector('#cenarios .cenarios');
    if (!box) return;
    box.querySelector('.busca').value = '';
    filterScenarios();
    if (!li || !li.hidden) return;
    keep('remoto.tipo', 'todos');
    filterScenarios();
  }
  function setupScenarios(root) {
    const box = root.querySelector('.cenarios');
    if (!box) return;
    enableDeletes();
    const search = box.querySelector('.busca');
    search.value = kept('remoto.busca');
    box.querySelectorAll('.grupo').forEach((g) => {
      if (openGroups.has(g.dataset.grupo)) g.open = true;
      g.addEventListener('toggle', () => {
        if ('abertoPelaBusca' in g.dataset) return;
        if (g.open) openGroups.add(g.dataset.grupo); else openGroups.delete(g.dataset.grupo);
        keep('remoto.grupos', ['-', ...openGroups].join(' '));
      });
    });
    filterScenarios = () => {
      const q = search.value.trim().toLowerCase();
      const type = kept('remoto.tipo') || 'calibrado'; // the calibrated ones, until another is chosen
      keep('remoto.busca', search.value);
      box.querySelectorAll('.opcao-filtro').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.tipo === type)));
      let visible = 0;
      box.querySelectorAll('.cenario').forEach((li) => {
        // a search looks in all of them, whatever the filter; one's own have no type and always show
        const match = q ? li.dataset.busca.includes(q)
          : type === 'todos' || !li.dataset.tipo || li.dataset.tipo === type;
        li.hidden = !match;
        if (match) visible++;
      });
      // grupo sem nenhum cenário à mostra some durante a busca; havendo resultado, abre para ele
      // aparecer. O que a busca abriu ela mesma fecha quando o texto sai — sem mexer no que a
      // pessoa abriu com a mão. Sem busca, "Meus cenários" aparece sempre, até vazio, que diz como
      // se faz um. The parts of a group (calibrated, legacy, a task) hide the same way
      box.querySelectorAll('.grupo, .parte').forEach((g) => {
        const achou = [...g.querySelectorAll('.cenario')].some((li) => !li.hidden);
        g.hidden = !achou && (!!q || !g.matches('.grupo-meus'));
        if (!g.matches('.grupo')) return;
        if (q && achou && !g.open) {
          g.dataset.abertoPelaBusca = '';
          g.open = true;
        } else if (!q && 'abertoPelaBusca' in g.dataset) {
          g.open = false;
          delete g.dataset.abertoPelaBusca;
        }
      });
      box.querySelector('.sem-resultado').hidden = !q || visible > 0;
      const onlyLegacy = box.querySelector('.so-legados');
      if (onlyLegacy) onlyLegacy.hidden = !!q || type !== 'calibrado';
    };
    search.addEventListener('input', filterScenarios);
    box.querySelectorAll('.opcao-filtro').forEach((b) => b.addEventListener('click', () => {
      keep('remoto.tipo', b.dataset.tipo);
      filterScenarios();
    }));
    const showAll = box.querySelector('[data-mostrar-todos]');
    if (showAll) showAll.addEventListener('click', () => {
      const all = box.querySelector('.opcao-filtro[data-tipo="todos"]');
      all.click();
      all.focus();
    });
    filterScenarios();
    const list = box.querySelector('.lista');
    list.scrollTop = listTop;
    list.addEventListener('scroll', () => { listTop = list.scrollTop; }, { passive: true });
    // after a copy, or an Edit that asks about the copies there are: that scenario chosen. After an
    // import or a delete: "Meus cenários" in view
    if (box.dataset.revelar) revealScenario(box.dataset.revelar);
    else {
      // a scenario deleted, or that is not in this version: the address no longer names it
      if (chosen && !choose(chosen)) {
        const missing = chosen;
        choose(null);
        if (tab === 'cenarios') recordAddress();
        if (missing === asked) sayFormer(missing);
      } else if (chosen && chosen === asked && tab === 'cenarios') {
        revealScenario(chosen);
      }
      if (box.dataset.abrirMeus) {
        // what an import says is in the group, which a search would hide
        clearScenarioFilters();
        box.querySelector('.grupo-meus').scrollIntoView({ block: 'nearest' });
      }
    }
    asked = null;
  }

  // ---- por que a simulação falhou: o texto do manifesto, com o caso da memória explicado ----
  // the manifest says, in English, how much memory the run needed and was allowed, and, since
  // 01/12/2026, at which fraction of the simulation the guard stopped it and after how long
  // (MemoryGuard.Verdict). Older runs have only the two numbers. The units of the time (h, min, s)
  // are the same in both languages; only "less than 1 s" is translated
  function showFailure(runId) {
    send(`${API}/runs/${runId}`).then((r) => r.ok ? r.json() : null).then((view) => {
      const error = view && view.run && view.run.error;
      if (!error || current !== runId) return;
      const box = field('erro');
      if (error.startsWith('memory:')) {
        const n = /about (\d+) MB.*allows (\d+) MB/.exec(error);
        const at = /stopped at (\d+)% of the simulation, after (.+)$/.exec(error);
        if (n && at) {
          const after = at[2] === 'less than 1 s' ? T('failed.underASecond') : at[2];
          box.textContent = T('failed.memoryAt', n[1], n[2], at[1], after);
        } else {
          box.textContent = n ? T('failed.memory', n[1], n[2]) : T('failed.memoryShort');
        }
      } else if (error.startsWith('model:')) {
        // the model has no value from that instant on (ModelStoppedException): no fault of the server
        const angle = /^model: the Hill muscle (\S+) has no pennation angle at (\S+) ms: its fibers are at (\S+) of the optimal length, and under (\S+) there is none/.exec(error);
        const finite = /^model: no finite value at (\S+) ms: (.+)$/.exec(error);
        const number = (text) => Number(text).toLocaleString(window.ReMotoLang || undefined,
          { maximumFractionDigits: 6, useGrouping: false });
        if (angle) {
          box.textContent = T('failed.pennation', angle[1], number(angle[2]), number(angle[3]), number(angle[4]));
        } else {
          box.textContent = finite ? T('failed.notFinite', number(finite[1]), finite[2]) : T('failed.reason', error);
        }
      } else if (error === 'interrupted: the server was restarted'
          || error === 'interrompida: o servidor foi reiniciado') {   // the text before 04/12/2026
        box.textContent = T('failed.restarted');
      } else {
        box.textContent = T('failed.reason', error);
      }
      box.hidden = false;
    }).catch(() => {});
  }

  // ---- a hora de criação: o servidor a escreve no fuso dele; aqui vira a hora de quem olha ----
  // the date, with the year, on one line and the hour below, as the server writes them, each in
  // the way of the language: 30/11/2026 and 22:52:07 in Portuguese, 11/30/2026 and 10:52:07 PM in
  // English. The hour has two digits only on a clock of 24 hours (09:05:03, but 9:05:03 AM)
  function localTimes(root) {
    const lang = window.ReMotoLang || undefined;
    const clock12 = /^h1[12]$/.test(new Intl.DateTimeFormat(lang, { hour: 'numeric' }).resolvedOptions().hourCycle || '');
    const day = { day: 'numeric', month: 'numeric', year: 'numeric' };
    const hour = { hour: clock12 ? 'numeric' : '2-digit', minute: '2-digit', second: '2-digit' };
    const part = (className, text) => Object.assign(document.createElement('span'), { className, textContent: text });
    root.querySelectorAll('time.hora-local[datetime]').forEach((el) => {
      const date = new Date(el.getAttribute('datetime'));
      if (Number.isNaN(date.getTime())) return;
      el.replaceChildren(part('data', date.toLocaleDateString(lang, day)), ' ',
        part('hora', date.toLocaleTimeString(lang, hour)));
    });
  }

  document.body.addEventListener('htmx:afterSwap', (event) => {
    if (event.detail.target.id === 'cenarios') setupScenarios(event.detail.target);
    if (event.detail.target.id === 'execucoes') {
      afterRuns(event.detail.target);
      // a refused run (quota, full queue, a scenario deleted in another tab) comes back as an error
      // inside the list, which sits in the hidden tab "My simulations" and is replaced by the next poll:
      // say it where the click was, as "Run again" does (issue #53). Only after a POST, so the
      // poll of the list does not repeat it.
      const config = event.detail.requestConfig;
      const error = config && String(config.verb).toLowerCase() === 'post'
        && event.detail.target.querySelector('.erro');
      if (error) notify(error.textContent.trim());
    }
  });

  // the recent runs of the home page come with the page: their hours too are of who looks
  if (welcome) localTimes(welcome);

  // without htmx the lists never load (a damaged copy, a failed request): say why (Phase 5, "robustness")
  if (!window.htmx) notify(T('noHtmx'));

  // ---- another run on the same axes, and the choice of the open one ----
  let compared = null;
  // "B12 Curva H e M, semente 2", with the hour when two runs would read the same
  function runWords(tr, rows) {
    const words = T('run.words', scenarioWords(tr), tr.dataset.semente);
    const same = rows.filter((x) => x.dataset.semente === tr.dataset.semente && scenarioWords(x) === scenarioWords(tr));
    return same.length > 1 ? `${words} (${tr.querySelector('time').textContent.replace(/\s+/g, ' ').trim()})` : words;
  }
  // both menus follow the list of runs, which is read again every few seconds: they are written again
  // only when they changed, or a menu open under the mouse would close
  function fillSelectors() {
    const rows = [...document.querySelectorAll('#execucoes .linha-execucao')];
    const open = current && runRow(current);
    const fill = (select, options, value) => {
      const signature = JSON.stringify(options);
      if (select.dataset.assinatura !== signature) {
        select.dataset.assinatura = signature;
        select.replaceChildren(...options.map(([v, text]) => new Option(text, v)));
      }
      select.value = value || '';
    };
    fill(field('aberta'), (open || !current ? [] : [[current, T('simulation')]])
      .concat(rows.map((tr) => [tr.dataset.runId, runWords(tr, rows)])), current);
    // of the same duration, or one of the curves would end in the middle of the chart
    const others = !open || open.dataset.status !== 'DONE' ? [] : rows.filter((tr) => tr !== open
      && tr.dataset.status === 'DONE' && tr.dataset.duracao && tr.dataset.duracao === open.dataset.duracao);
    if (compared && open && !others.some((tr) => tr.dataset.runId === compared)) {
      compared = null;
      showCompared();
    }
    fill(field('comparar'), [['', T(others.length ? 'compare.none' : 'compare.empty')]]
      .concat(others.map((tr) => [tr.dataset.runId, runWords(tr, rows)])), compared);
    field('comparar').disabled = !others.length;
  }
  field('aberta').addEventListener('change', () => openRun(field('aberta').value));
  field('comparar').addEventListener('change', () => {
    compared = field('comparar').value || null;
    showCompared();
  });
  // the second run on the charts (results.js) and, under them, where it came from
  function showCompared() {
    const other = compared;
    const box = field('proveniencia-comparada');
    field('nota-comparar').hidden = !other;
    box.hidden = true;
    if (window.ReMotoResults) {
      const rows = [...document.querySelectorAll('#execucoes .linha-execucao')];
      // short in the legend, by the code of the scenario, while that tells one run from the other
      const short = (tr) => T('run.words', tr.dataset.codigo || scenarioWords(tr), tr.dataset.semente);
      const alike = other && short(runRow(other)) === short(runRow(current));
      const words = (tr) => (alike ? runWords(tr, rows) : short(tr));
      window.ReMotoResults.compare(other && {
        runId: other, name: words(runRow(other)), openName: words(runRow(current)) });
    }
    if (!other) return;
    send(`${API}/runs/${other}`).then((r) => (r.ok ? r.json() : null)).then((view) => {
      if (view && compared === other) fillProvenance(box, view.run);
    }).catch(() => {});
  }

  // ---- the results on paper (asked by the user, 23/12/2026) ----
  // "Imprimir" shows the sheet first: the charts at the width of the paper, with the options they were
  // drawn with, and where the result came from. Ctrl+P on the results gives the same sheet.
  const paper = document.documentElement;
  let filesWereOpen = false;
  function preview() {
    if (paper.classList.contains('imprimindo')) return;
    filesWereOpen = field('arquivos').open;
    field('arquivos').open = true;
    paper.classList.add('imprimindo');
    field('barra-impressao').hidden = false;
    if (window.ReMotoResults) window.ReMotoResults.redraw();
  }
  function closePreview() {
    if (!paper.classList.contains('imprimindo')) return;
    paper.classList.remove('imprimindo');
    field('barra-impressao').hidden = true;
    field('arquivos').open = filesWereOpen;
    if (window.ReMotoResults) window.ReMotoResults.redraw();
  }
  panel.addEventListener('click', (event) => {
    if (event.target.closest('[data-imprimir]')) {
      preview();
      document.getElementById('painel-resultados').scrollTop = 0;
      if (stacked()) window.scrollTo({ top: 0 });
      panel.querySelector('[data-imprimir-agora]').focus({ preventScroll: true });
    } else if (event.target.closest('[data-imprimir-agora]')) {
      window.print();
    } else if (event.target.closest('[data-sair-impressao]')) {
      closePreview();
      panel.querySelector('[data-imprimir]').focus({ preventScroll: true });
    }
  });
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && paper.classList.contains('imprimindo')) closePreview();
  });
  let printedDirectly = false;
  window.addEventListener('beforeprint', () => {
    printedDirectly = tab === 'resultados' && !field('arquivos').hidden && !paper.classList.contains('imprimindo');
    if (printedDirectly) preview();
  });
  window.addEventListener('afterprint', () => { if (printedDirectly) closePreview(); });

  // what the address asks for: ?run=<id> (the editor sends here after "Run this scenario", and a
  // reload or a link reopens it), ?scenario=<id>, ?view=runs, or the top of the page
  followAddress();

  // Every await below may end after another run was opened: without the checks, the results of
  // this one were drawn under the name and provenance of the other (interface risk 14).
  async function loadResults(runId) {
    const response = await send(`${API}/runs/${runId}`);
    if (current !== runId) return;
    if (response.status === 404) { gone(runId); return; }
    if (!response.ok) throw new Error(`erro ${response.status}`);
    const run = await response.json();
    if (current !== runId) return;
    const links = field('links');
    const graphs = field('graficos');
    const zip = link(`${API}/runs/${runId}/export.zip`, T('export.zip'));
    zip.download = '';
    zip.className = 'botao secundario pequeno';
    zip.title = T('export.zip.title');
    const config = link(`${API}/runs/${runId}/config`, T('config.json'));
    config.className = 'botao secundario pequeno';
    config.target = '_blank';
    field('levar').replaceChildren(zip);
    links.replaceChildren(config);
    // NWB: the file itself, when this server makes it (NwbExport), or how to make it in Python
    if (run.run.status === 'DONE') {
      if (document.body.dataset.nwb === 'true') {
        const nwb = link(`${API}/runs/${runId}/export.nwb`, T('export.nwb'));
        nwb.download = '';
        nwb.className = 'botao secundario pequeno';
        nwb.title = T('export.nwb.title');
        field('levar').append(nwb);
      } else {
        links.append(pythonHelp(runId));
      }
    }

    // motor original: a tela de resultados no modelo do site antigo; os arquivos ficam num bloco recolhível
    showProvenance(run.run);
    field('arquivos').hidden = false;
    const shown = window.ReMotoResults && await window.ReMotoResults.show(runId, field('resultados'), run.run);
    // null: the same run was opened again meanwhile, and that opening draws it
    if (current !== runId || shown === null) return;
    panel.querySelector('[data-imprimir]').hidden = false;
    if (shown) {
      if (compared) showCompared();
      const files = document.createElement('details');
      const summary = document.createElement('summary');
      summary.textContent = T('files', run.results.length);
      files.append(summary);
      for (const name of run.results) files.append(link(`${API}/runs/${runId}/results/${name}.csv`, `${name}.csv`));
      links.append(files);
      return;
    }

    for (const name of run.results) {
      links.append(link(`${API}/runs/${runId}/results/${name}.csv`, `${name}.csv`),
                   link(`${API}/runs/${runId}/results/${name}.png`, `${name}.png`));
      // prévia reduzida no servidor; o CSV completo fica no link acima
      const preview = await (await send(`${API}/runs/${runId}/results/${name}/preview?max=8000`)).json();
      if (current !== runId) return;
      const box = document.createElement('div');
      box.className = 'grafico';
      graphs.append(box);
      const title = preview.totalPoints > preview.x.length
        ? T('preview', name, preview.x.length, preview.totalPoints)
        : name;
      charts.push(new uPlot(chartOptions(name, title, yLabel(name, preview.header), box.clientWidth),
        [preview.x, preview.y], box));
    }
  }

  function yLabel(name, header) {
    if (name.startsWith('disparos-')) return T('y.motorUnit');
    const unit = /\[(.*)\]/.exec(header || '');
    const what = name.startsWith('forca-') ? T('y.force')
      : /^emg-(eletrodo-)?bruto-/.test(name) ? T('y.rawEmg')
      : name.startsWith('emg-') ? T('y.emg')
      : name;
    return unit ? `${what} (${unit[1]})` : what;
  }

  function chartOptions(name, title, label, width) {
    const spikes = name.startsWith('disparos-');
    const color = getComputedStyle(document.documentElement).getPropertyValue('--serie').trim() || '#1f5f99';
    return {
      title,
      width: Math.max(320, width),
      height: 260,
      scales: { x: { time: false } },
      axes: [{ label: T('x.time') }, { label }],
      series: [
        { label: 't (ms)' },
        spikes
          ? { label: T('series.unit'), stroke: color, paths: () => null, points: { show: true, size: 3, fill: color } }
          : { label, stroke: color, width: 1.5 },
      ],
    };
  }

  // What reproduces this run, on the panel itself (interface risk 5): seed, engine version and
  // the SHA-256 of the scenario were in the manifest and the CSV, but the screen showed only the
  // run id, so a figure copied from the screen could not be traced back to what produced it.
  function showProvenance(m) {
    fillProvenance(field('proveniencia'), m);
  }
  function fillProvenance(box, m) {
    box.replaceChildren();
    if (!m) { box.hidden = true; return; }
    const item = (label, value, title) => {
      const dt = document.createElement('dt');
      dt.textContent = label;
      const dd = document.createElement('dd');
      const code = document.createElement('code');
      code.textContent = value;
      if (title) code.title = title;
      dd.append(code);
      box.append(dt, dd);
    };
    // the ids of the run and of its scenario, which the header no longer shows: what the API and
    // pyremoto take, and what names the files of an export
    item(T('provenance.run'), m.runId);
    item(T('provenance.scenario'), m.scenarioId ? `${m.scenarioName} (${m.scenarioId})` : m.scenarioName);
    if (m.scenarioSha256) item(T('provenance.sha'), m.scenarioSha256.slice(0, 12), m.scenarioSha256);
    item(T('provenance.seed'), String(m.seed));
    item(T('provenance.engine'), m.engineVersion);
    if (m.finishedAt) item(T('provenance.finished'), new Date(m.finishedAt).toISOString().replace('.000Z', 'Z'));
    box.hidden = false;
  }

  function clearCharts() {
    if (window.ReMotoResults) window.ReMotoResults.clear();
    charts.forEach((c) => c.destroy());
    charts = [];
    field('graficos').replaceChildren();
  }

  // "Use in Python": the commands of pyremoto for this run, installing the package of the version
  // on line: from PyPI for a release, and from master for a SNAPSHOT, which is not there
  function pythonHelp(runId) {
    const box = document.createElement('details');
    box.className = 'em-python';
    const summary = document.createElement('summary');
    summary.className = 'botao secundario pequeno';
    summary.textContent = T('python');
    summary.title = T('python.title');
    const version = document.body.dataset.version || '';
    const tag = /^\d+\.\d+\.\d+$/.test(version) ? `v${version}` : '';
    const repo = (document.body.dataset.repository || '').replace(/\/$/, '');
    const zip = `remoto-${runId}.zip`;
    const source = tag ? `==${version}` : ` @ git+${repo}.git#subdirectory=python`;
    const paragraph = (text) => { const p = document.createElement('p'); p.textContent = text; return p; };
    const code = (text) => { const pre = document.createElement('pre'); pre.textContent = text; return pre; };
    box.append(summary, paragraph(T('python.intro')),
      code(`pip install "pyremoto[neo,nwb]${source}"\n`
        + `python -m pyremoto nwb ${zip} remoto-${runId}.nwb`),
      paragraph(T('python.neo')),
      code(`from pyremoto import Run, to_neo\nblock = to_neo(Run("${zip}"))`));
    const guide = link(`${repo}/tree/${tag || 'master'}/python#readme`, T('python.readme'));
    guide.target = '_blank';
    guide.rel = 'noopener';
    box.append(guide);
    return box;
  }

  function link(href, text) {
    const a = document.createElement('a');
    a.href = href;
    a.textContent = text;
    return a;
  }
})();
