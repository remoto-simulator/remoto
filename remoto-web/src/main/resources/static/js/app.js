// ReMoto — interações da página principal.
// htmx atualiza as listas; aqui ficam o token CSRF, o progresso via SSE e os gráficos uPlot.
(() => {
  'use strict';

  // textos no idioma da página (/js/i18n.js, montado a partir de messages*.properties)
  const T = (key, ...args) => (window.T ? window.T(key, ...args) : key);

  // caminho base da aplicação (o context-path, p. ex. /simulator/), publicado por /js/i18n.js
  const API = (window.ReMotoBase || '/') + 'api';

  const cookie = (name) => {
    const entry = document.cookie.split('; ').find((c) => c.startsWith(name + '='));
    return entry ? decodeURIComponent(entry.substring(name.length + 1)) : null;
  };

  // Spring Security (csrf.spa()) grava o token no cookie XSRF-TOKEN; o htmx o envia no cabeçalho.
  document.body.addEventListener('htmx:configRequest', (event) => {
    const token = cookie('XSRF-TOKEN');
    if (token) event.detail.headers['X-XSRF-TOKEN'] = token;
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
  offline.className = 'sem-conexao';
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
    // the two "Importar…" sit in the headings of the cards, which htmx does not draw again: the
    // form is emptied after each import, or choosing the same file again would change nothing and
    // send nothing
    const form = event.detail.elt;
    if (form instanceof HTMLFormElement && form.querySelector('input[type="file"]')) {
      form.reset();
      // what was imported is in that card: it opens, if it was folded
      const card = form.closest('[data-cartao]');
      if (card) openCard(card.dataset.cartao);
    }
  });

  // ---- the cards of the sidebar fold by their heading (asked by the user, 01/12/2026) ----
  // Folded on the first visit, so the guide beside them is what is seen first; after that each
  // stays as the person left it (localStorage). The links of the guide open them, a run shown opens
  // "Minhas simulações", and a scenario shown or imported opens "Cenários".
  const CARDS = 'remoto.cartoes';
  const savedCards = (() => {
    try { return JSON.parse(localStorage.getItem(CARDS)); } catch (e) { return null; }
  })();
  function setCard(card, open, remember) {
    const button = card.querySelector('.recolher');
    const body = document.getElementById(button.getAttribute('aria-controls'));
    button.setAttribute('aria-expanded', String(open));
    body.hidden = !open;
    card.classList.toggle('recolhido', !open);
    if (!remember) return;
    const state = {};
    document.querySelectorAll('[data-cartao]').forEach((c) => { state[c.dataset.cartao] = !c.classList.contains('recolhido'); });
    try { localStorage.setItem(CARDS, JSON.stringify(state)); } catch (e) { /* a private window: not kept */ }
  }
  function openCard(name, show) {
    const card = document.querySelector(`[data-cartao="${name}"]`);
    if (!card) return;
    if (card.classList.contains('recolhido')) setCard(card, true, true);
    if (!show) return;
    card.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    card.querySelector('.recolher').focus({ preventScroll: true });
    card.classList.add('em-foco');
    setTimeout(() => card.classList.remove('em-foco'), 1600);
  }
  document.querySelectorAll('[data-cartao]').forEach((card) =>
    setCard(card, savedCards ? savedCards[card.dataset.cartao] !== false : false, false));
  document.addEventListener('click', (event) => {
    const toggle = event.target.closest('.recolher');
    if (toggle) {
      const card = toggle.closest('[data-cartao]');
      setCard(card, card.classList.contains('recolhido'), true);
      return;
    }
    const link = event.target.closest('a[data-abrir-cartao]');
    if (link) {
      event.preventDefault();
      openCard(link.dataset.abrirCartao, true);
    }
  });
  // the count beside the heading, so a folded card still says what it holds
  document.body.addEventListener('htmx:afterSwap', (event) => {
    const target = event.detail.target;
    const count = (name, n) => {
      const badge = document.querySelector(`[data-cartao="${name}"] [data-contagem]`);
      if (badge) { badge.textContent = String(n); badge.hidden = false; }
    };
    if (target.id === 'execucoes') count('simulacoes', target.querySelectorAll('.linha-execucao').length);
    if (target.id === 'cenarios') {
      const all = target.querySelector('.aba[data-aba="publicos"] .contagem');
      if (all) count('cenarios', all.textContent.trim());
    }
  });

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
    if (row && !event.target.closest('a, button, form, input, label')) showRun(row.dataset.runId);
  });
  document.addEventListener('keydown', (event) => {
    const row = event.target.closest && event.target.closest('[data-run-id]');
    if (row && event.target === row && (event.key === 'Enter' || event.key === ' ')) {
      event.preventDefault();
      showRun(row.dataset.runId);
    }
  });
  // o servidor pede para abrir a simulação que acabou de criar (botão Rodar)
  document.body.addEventListener('abrir-execucao', (event) => showRun(event.detail.value));

  function markSelected() {
    document.querySelectorAll('.linha-execucao').forEach((tr) =>
      tr.classList.toggle('selecionada', tr.dataset.runId === current));
  }

  function showRun(runId) {
    current = runId;
    openCard('simulacoes');
    markSelected();
    // the address names the open run, so it can be reloaded, kept or sent (Phase 5: the ?run=
    // the editor sends was erased on arrival, and a reload lost the run on screen)
    history.replaceState(null, '', `${location.pathname}?run=${encodeURIComponent(runId)}`);
    if (welcome) welcome.hidden = true;
    panel.hidden = false;
    field('id').textContent = runId;
    field('nome').textContent = T('simulation');
    field('origem').replaceChildren();
    field('links').replaceChildren();
    field('proveniencia').replaceChildren();
    field('proveniencia').hidden = true;
    field('erro').hidden = true;
    field('fila').hidden = true;
    field('restante').textContent = '';
    // the label of the run open before stayed until the first event of this one, and for good when
    // this one no longer existed (interface risk 17)
    field('status').textContent = '';
    field('status').className = 'status';
    clearCharts();
    stopQueuePoll();
    if (source) source.close();
    let startedAt = null;
    const refresh = () => fetch(`${API}/runs/${runId}`).then((r) => {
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
      fetch(`${API}/runs/${runId}`).then((r) => { if (r.status === 404) gone(runId); else lost(); }).catch(lost);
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
    fetch(`${API}/runs/${runId}`).then((r) => { if (r.status === 404) gone(runId); }).catch(() => {});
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

  // the way back from a run: to the scenario it came from, and to the same run again (Phase 5,
  // "research loop": from a run there was no way to the scenario that made it, nor to run it again)
  function showOrigin(view) {
    const box = field('origem');
    box.replaceChildren();
    const m = view.run;
    const label = document.createElement('span');
    label.className = 'rotulo';
    label.textContent = T('run.scenario') + ' ';
    box.append(label);
    if (view.scenarioOrigin === 'public') {
      // the name as the list shows it, in the language of the page; the run keeps the name of the file
      const listed = document.querySelector(`#cenarios .cenario[data-scenario-id="${CSS.escape(m.scenarioId)}"] strong`);
      const a = link(`${location.pathname}?scenario=${encodeURIComponent(m.scenarioId)}`,
        listed ? listed.textContent : view.displayName || m.scenarioName);
      a.dataset.scenarioId = m.scenarioId; // the list may arrive later: it renames the link then
      a.title = T('run.scenario.public.title');
      a.addEventListener('click', (event) => { event.preventDefault(); revealScenario(m.scenarioId, true); });
      box.append(a);
    } else if (view.scenarioOrigin === 'mine') {
      const a = link(`${window.ReMotoBase || '/'}editor/${encodeURIComponent(m.scenarioId)}`, m.scenarioName);
      a.title = T('run.scenario.mine.title');
      box.append(a);
    } else {
      const gone = document.createElement('span');
      gone.textContent = T('run.scenario.gone', m.scenarioName);
      box.append(gone);
    }
    if (!view.queue && FINISHED.includes(m.status)) {
      const again = document.createElement('button');
      again.type = 'button';
      again.className = 'secundario pequeno';
      again.textContent = T('run.again');
      again.title = T('run.again.title');
      again.addEventListener('click', () => rerun(m.runId, again));
      box.append(' ', again);
    }
  }

  async function rerun(runId, button) {
    button.disabled = true;
    try {
      const r = await fetch(`${window.ReMotoBase || '/'}ui/runs/${encodeURIComponent(runId)}/rerun`, {
        method: 'POST', headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') || '', 'HX-Request': 'true' },
      });
      if (!r.ok) { notify(T('requestFailed', r.status)); return; }
      const list = document.getElementById('execucoes');
      list.innerHTML = await r.text();
      if (window.htmx) window.htmx.process(list);
      localTimes(list);
      const trigger = r.headers.get('HX-Trigger');
      const next = trigger && JSON.parse(trigger)['abrir-execucao'];
      if (next) showRun(next);
      else { const err = list.querySelector('.erro'); if (err) notify(err.textContent); }
    } catch (e) {
      notify(T('requestFailed', '—'));
    } finally {
      button.disabled = false;
    }
  }

  // ?scenario=<id>: the scenario in the list, open and in view (a link to a scenario can be sent)
  let pendingScenario = new URLSearchParams(location.search).get('scenario');
  function revealScenario(id, updateAddress) {
    const li = [...document.querySelectorAll('#cenarios .cenario[data-scenario-id]')]
      .find((x) => x.dataset.scenarioId === id);
    if (!li) return false;
    openCard('cenarios');
    const pane = li.closest('.painel-aba');
    const tab = pane && document.querySelector(`#cenarios .aba[data-aba="${pane.dataset.painel}"]`);
    if (tab && pane.hidden) tab.click();
    const search = document.querySelector('#cenarios .busca');
    if (search && search.value && li.hidden) { search.value = ''; search.dispatchEvent(new Event('input')); }
    const group = li.closest('details');
    if (group) group.open = true;
    document.querySelectorAll('#cenarios .cenario.destacado').forEach((x) => x.classList.remove('destacado'));
    li.classList.add('destacado');
    li.scrollIntoView({ behavior: 'smooth', block: 'center' });
    const first = li.querySelector('button, a');
    if (first) first.focus({ preventScroll: true });
    if (updateAddress) history.replaceState(null, '', `${location.pathname}?scenario=${encodeURIComponent(id)}`);
    return true;
  }

  // ---- erase the whole area of this browser, after saying what goes (AreaController) ----
  document.addEventListener('click', async (event) => {
    const button = event.target.closest('[data-apagar-area]');
    if (!button || !confirm(button.dataset.confirmar)) return;
    const r = await fetch(`${API}/me`, { method: 'DELETE', headers: { 'X-XSRF-TOKEN': cookie('XSRF-TOKEN') || '' } });
    if (r.ok) location.assign(location.pathname);
    else notify(T('area.eraseFailed', r.status));
  });

  // ---- cenários: abas "Públicos" / "Meus cenários" e busca, mantidas quando a lista é recarregada ----
  function setupScenarios(root) {
    const box = root.querySelector('.cenarios');
    if (!box) return;
    const tab = box.dataset.abaInicial || sessionStorage.getItem('remoto.aba') || 'publicos';
    const search = box.querySelector('.busca');
    search.value = sessionStorage.getItem('remoto.busca') || '';
    const show = (name) => {
      sessionStorage.setItem('remoto.aba', name);
      box.querySelectorAll('.aba').forEach((b) => {
        const on = b.dataset.aba === name;
        b.classList.toggle('ativa', on);
        b.setAttribute('aria-selected', on);
      });
      box.querySelectorAll('.painel-aba').forEach((p) => { p.hidden = p.dataset.painel !== name; });
    };
    const filter = () => {
      const q = search.value.trim().toLowerCase();
      sessionStorage.setItem('remoto.busca', search.value);
      box.querySelectorAll('.painel-aba').forEach((p) => {
        let visible = 0;
        p.querySelectorAll('.cenario').forEach((li) => {
          const match = !q || li.dataset.busca.includes(q);
          li.hidden = !match;
          if (match) visible++;
        });
        // grupo sem nenhum cenário à mostra some; havendo resultado, abre para ele aparecer.
        // Os grupos nascem fechados, então o que a busca abriu ela mesma fecha quando o texto
        // sai — sem mexer no que a pessoa abriu com a mão.
        p.querySelectorAll('.grupo').forEach((g) => {
          const achou = [...g.querySelectorAll('.cenario')].some((li) => !li.hidden);
          g.hidden = !achou;
          if (q && achou && !g.open) {
            g.open = true;
            g.dataset.abertoPelaBusca = '';
          } else if (!q && 'abertoPelaBusca' in g.dataset) {
            g.open = false;
            delete g.dataset.abertoPelaBusca;
          }
        });
        const none = p.querySelector('.sem-resultado');
        if (none) none.hidden = !q || visible > 0;
      });
    };
    box.querySelectorAll('.aba').forEach((b) => b.addEventListener('click', () => show(b.dataset.aba)));
    search.addEventListener('input', filter);
    box.addEventListener('click', (event) => {
      const d = event.target.closest('.descricao');
      if (d) d.classList.toggle('aberta');
    });
    show(tab);
    filter();
  }

  // ---- a dica de um grupo de cenários: acima do nome, ou abaixo quando acima ela sairia da área
  // visível — a barra lateral rola sozinha, e no celular o topo da página fica preso em cima.
  // Pelo documento, e não pela lista, porque a lista é trocada inteira a cada recarga ----
  function placeGroupTip(event) {
    const summary = event.target.closest && event.target.closest('.grupo > summary');
    const tip = summary && summary.querySelector('.dica');
    if (!tip) return;
    let ceiling = 0;
    const side = summary.closest('.lateral');
    if (side && getComputedStyle(side).overflowY !== 'visible') ceiling = side.getBoundingClientRect().top;
    const bar = document.querySelector('.topo');
    if (bar) ceiling = Math.max(ceiling, bar.getBoundingClientRect().bottom);
    const room = summary.getBoundingClientRect().top - ceiling;
    summary.classList.toggle('dica-abaixo', room < tip.offsetHeight + 12);
  }
  document.addEventListener('mouseover', placeGroupTip);
  document.addEventListener('focusin', placeGroupTip);

  // ---- por que a simulação falhou: o texto do manifesto, com o caso da memória explicado ----
  // the manifest says, in English, how much memory the run needed and was allowed, and, since
  // 01/12/2026, at which fraction of the simulation the guard stopped it and after how long
  // (MemoryGuard.Verdict). Older runs have only the two numbers. The units of the time (h, min, s)
  // are the same in both languages; only "less than 1 s" is translated
  function showFailure(runId) {
    fetch(`${API}/runs/${runId}`).then((r) => r.ok ? r.json() : null).then((view) => {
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
      if (pendingScenario && revealScenario(pendingScenario, false)) pendingScenario = null;
      document.querySelectorAll('[data-campo="origem"] a[data-scenario-id]').forEach((a) => {
        const listed = document.querySelector(`#cenarios .cenario[data-scenario-id="${CSS.escape(a.dataset.scenarioId)}"] strong`);
        if (listed) a.textContent = listed.textContent;
      });
    }
    if (event.detail.target.id === 'execucoes') {
      markSelected();
      localTimes(event.detail.target);
      checkOpenRun();
    }
  });

  // without htmx the lists never load (a damaged copy, a failed request): say why (Phase 5, "robustness")
  if (!window.htmx) notify(T('noHtmx'));

  // ?run=<id>: the run in the address (the editor sends here after "Run this scenario", and a
  // reload or a link reopens it); it stays in the address while the run is open
  const requested = new URLSearchParams(location.search).get('run');
  if (requested) showRun(requested);

  // Every await below may end after another run was opened: without the checks, the results of
  // this one were drawn under the name and provenance of the other (interface risk 14).
  async function loadResults(runId) {
    const response = await fetch(`${API}/runs/${runId}`);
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
      const preview = await (await fetch(`${API}/runs/${runId}/results/${name}/preview?max=8000`)).json();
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
      : name.startsWith('emg-bruto-') ? T('y.rawEmg')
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

  function link(href, text) {
    const a = document.createElement('a');
    a.href = href;
    a.textContent = text;
    return a;
  }
})();
