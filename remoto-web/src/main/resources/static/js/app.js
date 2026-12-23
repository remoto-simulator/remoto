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
  });

  // ---- the sidebar: one list at a time (approved from a mock-up, 01/12/2026) ----
  // "Cenários", where the work starts, or "Minhas simulações". The choice is kept while the tab of
  // the browser lives; a page opened on a run (?run=) starts on the simulations.
  const SIDE = 'remoto.lado';
  function showSide(name, remember) {
    document.querySelectorAll('.aba-lado').forEach((tab) => tab.setAttribute('aria-selected', String(tab.dataset.lado === name)));
    document.querySelectorAll('[data-painel-lado]').forEach((p) => { p.hidden = p.dataset.painelLado !== name; });
    if (remember) { try { sessionStorage.setItem(SIDE, name); } catch (e) { /* a private window: not kept */ } }
  }
  // the panel the page pointed to comes into view (one column: it may be far below) and is marked
  function pointToSide(name) {
    showSide(name, true);
    const side = document.querySelector('.painel-lateral');
    if (!side) return;
    side.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    side.classList.add('em-foco');
    setTimeout(() => side.classList.remove('em-foco'), 1600);
  }
  document.addEventListener('click', (event) => {
    const tab = event.target.closest('.aba-lado');
    if (tab) { showSide(tab.dataset.lado, true); return; }
    // "Escolher um cenário", at the top of the home page: the list, with the search ready to type in
    if (event.target.closest('[data-escolher-cenario]')) {
      pointToSide('cenarios');
      const search = document.querySelector('#cenarios .busca');
      if (search) search.focus({ preventScroll: true });
      return;
    }
    if (event.target.closest('[data-ver-simulacoes]')) {
      event.preventDefault();
      pointToSide('simulacoes');
      return;
    }
    // a recent run, on the home page: its results, without loading the page again
    const recent = event.target.closest('a[data-abrir-run]');
    if (recent && !event.ctrlKey && !event.metaKey && !event.shiftKey) {
      event.preventDefault();
      showRun(recent.dataset.abrirRun);
      return;
    }
    // "⋯" on a card: one menu open at a time, and a click anywhere else closes it
    document.querySelectorAll('details.mais[open]').forEach((menu) => {
      if (!menu.contains(event.target)) menu.open = false;
    });
  });
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') {
      document.querySelectorAll('details.mais[open]').forEach((menu) => {
        menu.open = false;
        menu.querySelector('summary').focus();
      });
    }
    // the arrows move between the two tabs, as on any tab list
    const tab = event.target.closest && event.target.closest('.aba-lado');
    if (tab && (event.key === 'ArrowLeft' || event.key === 'ArrowRight')) {
      const other = [...document.querySelectorAll('.aba-lado')].find((t) => t !== tab);
      if (other) { other.focus(); showSide(other.dataset.lado, true); }
    }
  });
  showSide((() => {
    if (new URLSearchParams(location.search).has('run')) return 'simulacoes';
    try { return sessionStorage.getItem(SIDE) || 'cenarios'; } catch (e) { return 'cenarios'; }
  })(), false);
  // whether a run is running or waiting, on the tab of the simulations, so it is in view with the
  // scenarios open; the tab no longer counts the runs (06/12/2026, asked by the user)
  function showBusy(list) {
    const dot = document.querySelector('.aba-lado [data-rodando]');
    if (dot) dot.hidden = !list.querySelector('.status.RUNNING, .status.QUEUED');
  }

  const panel = document.getElementById('detalhe');
  const welcome = document.getElementById('boas-vindas');
  const field = (name) => panel.querySelector(`[data-campo="${name}"]`);
  const FINISHED = ['DONE', 'FAILED', 'CANCELED'];
  const stacked = () => window.matchMedia('(max-width: 1000px)').matches;
  let source = null;
  let charts = [];
  let current = null;
  let lastStatus = null;
  let queuePoll = null;

  // ---- simulações: a linha inteira abre os resultados (os botões da linha fazem só o que dizem) ----
  document.addEventListener('click', (event) => {
    const row = event.target.closest('[data-run-id]');
    if (!row) return;
    // the button of the card says what the row does (04/12/2026); the other buttons do only theirs
    if (event.target.closest('[data-abrir-execucao]')) showRun(row.dataset.runId);
    else if (!event.target.closest('a, button, form, input, label')) showRun(row.dataset.runId);
  });
  document.addEventListener('keydown', (event) => {
    const row = event.target.closest && event.target.closest('[data-run-id]');
    if (row && event.target === row && (event.key === 'Enter' || event.key === ' ')) {
      event.preventDefault();
      showRun(row.dataset.runId);
    }
  });
  // o servidor pede para abrir a simulação que acabou de criar (botão Rodar)
  document.body.addEventListener('abrir-execucao', (event) => followNewRun(event.detail.value));

  // A run just started ("Rodar", "Rodar de novo", "Abrir um exemplo") opens on the right, and the
  // sidebar turns to "Minhas simulações" with it selected and in view (asked by the user,
  // 06/12/2026). Its row arrives with the list the same answer brings, after this event: it is
  // brought into view when the list is drawn (afterRuns). On one column the page goes to the
  // results, and the list is not scrolled
  let revealRun = null;
  function followNewRun(runId) {
    showSide('simulacoes', true);
    revealRun = runId;
    showRun(runId);
    scrollToRun();
  }
  function scrollToRun() {
    if (!revealRun) return;
    const tr = runRow(revealRun);
    if (!tr) return;
    revealRun = null;
    // the list filtered to another scenario would hide the new run: all of them again
    if (tr.hidden) filterRuns(null);
    if (!stacked()) tr.scrollIntoView({ block: 'nearest' });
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
  const cardOf = (scenarioId) => [...document.querySelectorAll('#cenarios .cenario[data-scenario-id]')]
    .find((li) => li.dataset.scenarioId === scenarioId);

  // ---- each card of a scenario shows its last runs (06/12/2026, from a mock-up approved by the user) ----
  // "Rodar" left no trace on the card that was clicked: the run went to the other tab, among runs
  // told apart by their time and an id. Now the card has its last three runs, each a click from its
  // results, and is marked while one of them is open. Drawn from the rows of the list of runs, which
  // the page reads again every few seconds, so the status of each run follows.
  const RUNS_ON_A_CARD = 3;
  function decorateCards() {
    const today = new Date().toDateString();
    const lang = window.ReMotoLang || undefined;
    document.querySelectorAll('#cenarios .cenario[data-scenario-id]').forEach((li) => {
      const rows = runsOf(li.dataset.scenarioId);
      let box = li.querySelector(':scope > .ultimas');
      li.classList.toggle('aberto', rows.some((tr) => tr.dataset.runId === current));
      if (!rows.length) { if (box) box.remove(); return; }
      if (!box) {
        box = document.createElement('div');
        box.className = 'ultimas';
        li.querySelector(':scope > .acoes').after(box);
      }
      const label = Object.assign(document.createElement('span'), { className: 'rotulo-ultimas', textContent: T('card.runs') });
      // the hour of a run of today, the day of an older one; with the seconds (or the hour) when two
      // runs of the card would read the same
      const shown = rows.slice(0, RUNS_ON_A_CARD);
      const dates = shown.map((tr) => {
        const time = tr.querySelector('time[datetime]');
        const when = time ? new Date(time.getAttribute('datetime')) : null;
        return when && !Number.isNaN(when.getTime()) ? when : null;
      });
      const shortOf = (when, fine) => !when ? '—' : when.toDateString() === today
        ? when.toLocaleTimeString(lang, fine ? { hour: '2-digit', minute: '2-digit', second: '2-digit' } : { hour: '2-digit', minute: '2-digit' })
        : when.toLocaleDateString(lang, { day: '2-digit', month: '2-digit' })
          + (fine ? ` ${when.toLocaleTimeString(lang, { hour: '2-digit', minute: '2-digit' })}` : '');
      const coarse = dates.map((when) => shortOf(when, false));
      const fine = new Set(coarse).size < coarse.length;
      const chips = shown.map((tr, i) => {
        const when = dates[i];
        const short = shortOf(when, fine);
        const full = when ? `${when.toLocaleDateString(lang)} ${when.toLocaleTimeString(lang)}` : '';
        const status = tr.dataset.status || '';
        const chip = document.createElement('button');
        chip.type = 'button';
        chip.className = `chip-execucao ${status}`;
        chip.dataset.abrirFicha = tr.dataset.runId;
        if (tr.dataset.runId === current) chip.setAttribute('aria-current', 'true');
        const mark = Object.assign(document.createElement('span'), { className: 'marca-status', textContent: T(`chip.${status}`) });
        mark.setAttribute('aria-hidden', 'true');
        chip.append(short, mark);
        const words = T('card.run', full, T(`status.${status}`));
        chip.title = words;
        chip.setAttribute('aria-label', words);
        return chip;
      });
      box.replaceChildren(label, ...chips);
      if (rows.length > RUNS_ON_A_CARD) {
        const more = document.createElement('button');
        more.type = 'button';
        more.className = 'botao-texto mais-execucoes';
        more.dataset.filtrarCenario = li.dataset.scenarioId;
        more.textContent = T('card.more', rows.length - RUNS_ON_A_CARD);
        more.title = T('card.more.title', rows.length);
        box.append(more);
      }
    });
  }
  document.addEventListener('click', (event) => {
    const chip = event.target.closest('[data-abrir-ficha]');
    if (chip) { showRun(chip.dataset.abrirFicha); return; }
    const filter = event.target.closest('[data-filtrar-cenario]');
    if (filter) { filterRuns(filter.dataset.filtrarCenario); return; }
    if (event.target.closest('[data-limpar-filtro]')) { filterRuns(null); return; }
    const show = event.target.closest('[data-mostrar-cenario]');
    if (show) revealScenario(show.dataset.mostrarCenario, false);
  });

  // ---- "Simulações deste cenário": the list shows the runs of one scenario only ----
  let runFilter = null;
  function filterRuns(scenarioId) {
    runFilter = scenarioId;
    applyRunFilter();
    if (scenarioId) pointToSide('simulacoes');
  }
  function applyRunFilter() {
    const rows = [...document.querySelectorAll('#execucoes .linha-execucao')];
    // the runs of the scenario were all deleted: the whole list again
    if (runFilter && !rows.some((tr) => tr.dataset.scenario === runFilter)) runFilter = null;
    rows.forEach((tr) => { tr.hidden = !!runFilter && tr.dataset.scenario !== runFilter; });
    document.querySelectorAll('#execucoes .linha-lote').forEach((li) => {
      li.hidden = !!runFilter && li.dataset.scenario !== runFilter;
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
    markSelected();
    showContext();
    checkOpenRun();
    scrollToRun();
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
    markSelected();
    // the address names the open run, so it can be reloaded, kept or sent (Phase 5: the ?run=
    // the editor sends was erased on arrival, and a reload lost the run on screen)
    history.replaceState(null, '', `${location.pathname}?run=${encodeURIComponent(runId)}`);
    languageLinksFollowAddress();
    if (welcome) welcome.hidden = true;
    panel.hidden = false;
    field('nome').textContent = T('simulation');
    field('codigo').hidden = true;
    field('contexto').textContent = '';
    field('meta').textContent = '';
    showContext();
    field('origem').replaceChildren();
    field('links').replaceChildren();
    field('proveniencia').replaceChildren();
    field('proveniencia').hidden = true;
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
    clearCharts();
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
    if (stacked()) panel.scrollIntoView({ behavior: 'smooth', block: 'start' });
    else panel.parentElement.scrollTo({ top: 0, behavior: 'smooth' });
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
    clearCharts();
    field('links').replaceChildren();
    field('origem').replaceChildren();
    field('proveniencia').replaceChildren();
    field('proveniencia').hidden = true;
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
        go.addEventListener('click', () => batch(m.runId, input.value, go));
        input.addEventListener('keydown', (e) => { if (e.key === 'Enter') go.click(); });
        span.append(input, go);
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

  // What the open run is, from its row in the list: where its scenario is, its code and name, when
  // it was made and how much it simulates. Called again when the list is drawn again, which may
  // arrive after the run was opened (a page opened on ?run=)
  function showContext() {
    if (!current) return;
    const tr = runRow(current);
    if (!tr) return;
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
  async function batch(runId, repetitions, button) {
    button.disabled = true;
    try {
      const r = await send(`${window.ReMotoBase || '/'}ui/runs/${encodeURIComponent(runId)}/batch`, {
        method: 'POST',
        headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') || '', 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ repetitions: String(repetitions) }),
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
  async function rerun(runId, button, nextSeed) {
    button.disabled = true;
    try {
      const path = nextSeed ? 'rerun-next-seed' : 'rerun';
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
      if (next) followNewRun(next);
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
  let pendingScenario = new URLSearchParams(location.search).get('scenario');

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

  // Edit of a public scenario from a run: the "Edit" of its card, which makes the copy (or asks,
  // when there are copies already), with the run, so the copy is the scenario as that run ran it
  function editPublic(scenarioId, runId) {
    const li = [...document.querySelectorAll('#cenarios .cenario[data-scenario-id]')]
      .find((x) => x.dataset.scenarioId === scenarioId);
    const form = li && li.querySelector('form[action*="edit-copy"]');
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
    revealScenario(scenarioId, false);
    submit.click();
  }
  // the card's own Edit, clicked by a person, copies the public scenario as it is now
  document.addEventListener('click', (event) => {
    const button = event.isTrusted && event.target.closest('form[action*="edit-copy"] button[type=submit]');
    const run = button && button.form.querySelector('input[name=runId]');
    if (run && !button.form.querySelector('input[name=novo]')) run.value = '';
  }, true);

  // the card of a scenario, in its group (opened), marked and in view: one's own are in "Meus
  // cenários", the first group, and a public one in its theme, the first group it is in
  function revealScenario(id, updateAddress) {
    const li = cardOf(id);
    if (!li) return false;
    showSide('cenarios', true);
    const search = document.querySelector('#cenarios .busca');
    if (search && search.value && li.hidden) { search.value = ''; search.dispatchEvent(new Event('input')); }
    // its theme and, for a legacy one, "Legados" inside it (issue #169)
    for (let d = li.closest('details'); d; d = d.parentElement.closest('details')) d.open = true;
    document.querySelectorAll('#cenarios .cenario.destacado').forEach((x) => x.classList.remove('destacado'));
    li.classList.add('destacado');
    li.scrollIntoView({ behavior: 'smooth', block: 'center' });
    // the first action of the card ("Rodar"), and not the code of the original in its mark (issue #169)
    const first = li.querySelector(':scope > .acoes button, :scope > .acoes a') || li.querySelector('button, a');
    if (first) first.focus({ preventScroll: true });
    if (updateAddress) {
      history.replaceState(null, '', `${location.pathname}?scenario=${encodeURIComponent(id)}`);
      languageLinksFollowAddress();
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

  // ---- cenários: one list, "Meus cenários" first and then the themes, and the search, kept when
  // the list is loaded again. "Públicos" and "Meus cenários" were two tabs inside the tab
  // "Cenários" until 06/12/2026 ----
  function setupScenarios(root) {
    const box = root.querySelector('.cenarios');
    if (!box) return;
    const search = box.querySelector('.busca');
    search.value = sessionStorage.getItem('remoto.busca') || '';
    const filter = () => {
      const q = search.value.trim().toLowerCase();
      sessionStorage.setItem('remoto.busca', search.value);
      let visible = 0;
      box.querySelectorAll('.cenario').forEach((li) => {
        const match = !q || li.dataset.busca.includes(q);
        li.hidden = !match;
        if (match) visible++;
      });
      // grupo sem nenhum cenário à mostra some durante a busca; havendo resultado, abre para ele
      // aparecer. O que a busca abriu ela mesma fecha quando o texto sai — sem mexer no que a
      // pessoa abriu com a mão. Sem busca, todo grupo aparece, até "Meus cenários" vazio, que diz
      // como se faz um. "Legados", inside a theme, does the same (issue #169)
      box.querySelectorAll('.grupo, .legados').forEach((g) => {
        const achou = [...g.querySelectorAll('.cenario')].some((li) => !li.hidden);
        g.hidden = !!q && !achou;
        if (q && achou && !g.open) {
          g.open = true;
          g.dataset.abertoPelaBusca = '';
        } else if (!q && 'abertoPelaBusca' in g.dataset) {
          g.open = false;
          delete g.dataset.abertoPelaBusca;
        }
      });
      const none = box.querySelector('.sem-resultado');
      if (none) none.hidden = !q || visible > 0;
    };
    search.addEventListener('input', filter);
    box.addEventListener('click', (event) => {
      const d = event.target.closest('.descricao');
      if (d) d.classList.toggle('aberta');
    });
    filter();
    decorateCards();
    // after a copy, an import or a delete: "Meus cenários" in view, and the copy just made marked
    if (box.dataset.revelar) revealScenario(box.dataset.revelar, false);
    else if (box.dataset.abrirMeus) {
      const mine = box.querySelector('.grupo-meus');
      if (mine) { mine.open = true; mine.scrollIntoView({ behavior: 'smooth', block: 'nearest' }); }
    }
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
    if (event.detail.target.id === 'cenarios') {
      setupScenarios(event.detail.target);
      if (pendingScenario) {
        // once: a scenario that is not in the first list does not come in a later one
        if (!revealScenario(pendingScenario, false)) sayFormer(pendingScenario);
        pendingScenario = null;
      }
    }
    if (event.detail.target.id === 'execucoes') {
      afterRuns(event.detail.target);
      // a refused run (quota, full queue, a scenario deleted in another tab) comes back as an error
      // inside the list, which sits in the hidden side "My runs" and is replaced by the next poll:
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

  // ?run=<id>: the run in the address (the editor sends here after "Run this scenario", and a
  // reload or a link reopens it); it stays in the address while the run is open
  const requested = new URLSearchParams(location.search).get('run');
  if (requested) showRun(requested);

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
    links.replaceChildren(zip, config);
    // NWB: the file itself, when this server makes it (NwbExport), or how to make it in Python
    if (run.run.status === 'DONE') {
      if (document.body.dataset.nwb === 'true') {
        const nwb = link(`${API}/runs/${runId}/export.nwb`, T('export.nwb'));
        nwb.download = '';
        nwb.className = 'botao secundario pequeno';
        nwb.title = T('export.nwb.title');
        links.append(nwb);
      } else {
        links.append(pythonHelp(runId));
      }
    }

    // motor original: a tela de resultados no modelo do site antigo; os arquivos ficam num bloco recolhível
    showProvenance(run.run);
    const shown = window.ReMotoResults && await window.ReMotoResults.show(runId, field('resultados'), run.run);
    // null: the same run was opened again meanwhile, and that opening draws it
    if (current !== runId || shown === null) return;
    if (shown) {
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
    const box = field('proveniencia');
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
