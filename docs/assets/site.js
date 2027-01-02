// ReMoto — o e-mail de contato das páginas do site, e a versão no ar no cabeçalho.
//
// O site é um só, o da versão que o servidor roda; o simulador também. O número vem do próprio
// servidor (api/site), e não do HTML, para nunca dizer outra coisa que não a versão no ar, nem
// depois de voltar a uma versão anterior. Sem resposta, o cabeçalho fica sem número.
//
// O endereço não está escrito no repositório: sai do domínio onde a página está servida, como
// remoto@<domínio>, de modo que o mesmo arquivo serve a qualquer domínio em que o site seja
// publicado (remoto.exemplo.com e www.exemplo.com dão remoto@exemplo.com).
//
// Sem domínio utilizável — localhost, endereço IP, ou uma cópia em github.io, que não tem caixa
// postal — nada é preenchido e o bloco de contato fica só com as issues do GitHub, que é também o
// que aparece com o JavaScript desligado. No HTML: <span class="mail" hidden> traz o e-mail e o
// conectivo da frase, e <span class="no-mail"> a abertura alternativa, quando a frase precisa de
// uma para ler bem sem o e-mail.
(function () {
  'use strict';

  var BOX = 'remoto';
  // this file, to load the search beside it (search.js)
  var SELF = typeof document !== 'undefined' && document.currentScript;
  // Domínios de segundo nível (com.br, co.uk, gov.br...): nesses, o domínio do site tem 3 rótulos.
  var SECOND_LEVEL = /^(com|org|net|gov|edu|ac|co|mil|int)$/;

  /** O domínio do site a partir do host, ou null quando não há um em que faça sentido ter e-mail. */
  function siteDomain(host) {
    host = String(host || '').toLowerCase().replace(/\.$/, '');
    if (!host || host.indexOf(':') >= 0) {
      return null; // endereço IPv6
    }
    if (/^\d+(\.\d+)*$/.test(host)) {
      return null; // endereço IPv4
    }
    if (/(^|\.)localhost$/.test(host) || /(^|\.)github\.io$/.test(host)) {
      return null; // desenvolvimento e uma cópia no GitHub Pages
    }
    var parts = host.split('.');
    if (parts.length < 2) {
      return null; // nome sem domínio (uma máquina da rede local)
    }
    var take = parts.length > 2 && SECOND_LEVEL.test(parts[parts.length - 2]) ? 3 : 2;
    return parts.slice(-take).join('.');
  }

  // Exportado para o teste da tabela de hosts (scripts/site-domain-test.mjs).
  window.ReMotoSiteDomain = siteDomain;

  function fill(address) {
    if (!address) {
      var domain = siteDomain(window.location.hostname);
      if (!domain) {
        return;
      }
      address = BOX + '@' + domain;
    }
    var links = document.querySelectorAll('a[data-mail]');
    for (var i = 0; i < links.length; i++) {
      links[i].href = 'mailto:' + address;
      links[i].textContent = address;
    }
    var mail = document.querySelectorAll('.mail');
    for (var j = 0; j < mail.length; j++) {
      mail[j].hidden = false;
    }
    var alternative = document.querySelectorAll('.no-mail');
    for (var k = 0; k < alternative.length; k++) {
      alternative[k].hidden = true;
    }
  }

  /** A versão no ar, ao lado do nome, no cabeçalho de cima. */
  function showVersion(version) {
    var brand = document.querySelector && document.querySelector('header.top .brand');
    if (!brand || !version || brand.querySelector('.versao')) {
      return;
    }
    var pt = /^pt/i.test(document.documentElement.lang || '');
    var tag = document.createElement('span');
    tag.className = 'versao';
    tag.textContent = version;
    tag.title = (pt ? 'Versão no ar: ' : 'Version online: ') + version;
    brand.appendChild(tag);
  }

  /**
   * O que a instalação informa: a versão no ar e o endereço que ela configurou
   * (REMOTO_CONTACT_EMAIL), se houver.
   *
   * O simulador o entrega em api/site; o endereço dele sai do link "Simulador" da própria página,
   * porque o caminho do simulador dentro do domínio é configurável. Sem resposta — uma cópia no
   * GitHub Pages, que não tem aplicação atrás, ou uma instalação só do site — fica o que o site
   * deduz do domínio, que é como sempre foi.
   */
  function configured(then) {
    // o link da API, e não o do simulador: este aponta para a porta do idioma (/simulator/pt/),
    // e o endereço do endpoint é a raiz do simulador, que é onde a Swagger UI também está
    // document.querySelector e fetch podem não existir: o arquivo também é lido fora do
    // navegador, pelo scripts/site-domain-test.mjs, que monta só o mínimo de que precisa
    var api = document.querySelector && document.querySelector('nav a.api');
    if (!api || !window.fetch || typeof URL !== 'function') {
      then(null);
      return;
    }
    var url = new URL('api/site', api.href).toString();
    window.fetch(url, { headers: { Accept: 'application/json' }, cache: 'no-store' })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (info) { then(info); })
      .catch(function () { then(null); });
  }

  /**
   * What the menu at the left adds to what the page has: the name of the home in the menu, and the
   * pages of the guide for the menu of the home, which does not have the bar of them (GuideMenuTest
   * keeps this list equal to the bar of the guide).
   */
  var DOCS = {
    pt: { project: 'Projeto', guide: '../guide/pt/', pages: [['', 'Guia rápido'], ['scenarios/', 'Os cenários'],
      ['simulation/', 'Por dentro da simulação'], ['models/', 'Os modelos'], ['ankle-model/', 'Perfil do tornozelo'],
      ['equations/', 'Equações e parâmetros'], ['validity/', 'Matriz de validade'],
      ['scripting/', 'Fora do navegador'], ['neuron/', 'Para quem usa o NEURON'], ['glossary/', 'Glossário'], ['teaching/', 'Roteiro didático']] },
    en: { project: 'Project', guide: 'guide/', pages: [['', 'Quick guide'], ['scenarios/', 'The scenarios'],
      ['simulation/', 'Inside a simulation'], ['models/', 'The models'], ['ankle-model/', 'Ankle profile'],
      ['equations/', 'Equations and parameters'], ['validity/', 'Validity matrix'],
      ['scripting/', 'Outside the browser'], ['neuron/', 'For NEURON users'], ['glossary/', 'Glossary'], ['teaching/', 'Teaching guide']] }
  };

  /**
   * The menu at the left of the site (04/12/2026). The top bar leads to the four places of ReMoto:
   * Documentation (this site), Simulator, API and GitHub. The menu repeats them, with Documentation
   * opened into its pages, Project (the home) and the pages of the guide, and under the open
   * page its sections, the one being read marked. On a wide screen it stays at the left; on a narrow
   * one it is a drawer behind a button in the top bar. The simulator, which has its own panel at the
   * left, does not load this file.
   *
   * It is built from the menus the pages already have, so the page reads the same without
   * JavaScript, with those menus: the top bar; on the home, its sections (nav.secoes); on a page of
   * the guide, the pages of the guide (nav.secoes) and the sections of this page (nav.indice).
   */
  function guideMenu() {
    if (!document.querySelector || !document.createElement) {
      return; // read outside a browser (scripts/site-domain-test.mjs)
    }
    var bar = document.querySelector('nav.secoes');
    var index = document.querySelector('nav.indice');
    var top = document.querySelector('header.top');
    var places = top && top.querySelector('nav');
    var docs = places && places.querySelector('a.lugar');
    if (!bar || !docs || document.getElementById('guia-lateral')) {
      return;
    }
    var onHome = !index && docs.getAttribute('aria-current') === 'page';
    if (!index && !onHome) {
      return;
    }
    var pt = /^pt/i.test(document.documentElement.lang || '');
    var words = DOCS[pt ? 'pt' : 'en'];

    var menu = document.createElement('nav');
    menu.id = 'guia-lateral';
    menu.className = 'guia-lateral';
    menu.setAttribute('aria-label', pt ? 'Páginas do site' : 'Pages of the site');
    var title = document.createElement('p');
    title.className = 'grupo';
    title.id = 'guia-lateral-docs';
    title.textContent = docs.textContent;
    var list = document.createElement('ul');
    list.setAttribute('aria-labelledby', title.id);
    var sectionLinks = [];

    /** One page of the menu; the open one gets the links of its sections under it. */
    function addPage(href, text, open, sections) {
      var item = document.createElement('li');
      var page = document.createElement('a');
      page.href = href;
      page.textContent = text;
      item.appendChild(page);
      if (open) {
        page.setAttribute('aria-current', 'page');
        item.className = 'aberta';
        var sub = document.createElement('ul');
        sub.id = 'guia-lateral-secoes';
        sub.setAttribute('aria-label', sections.getAttribute('aria-label') || '');
        var anchors = sections.querySelectorAll('a');
        for (var j = 0; j < anchors.length; j++) {
          var li = document.createElement('li');
          var a = anchors[j].cloneNode(true);
          li.appendChild(a);
          sub.appendChild(li);
          sectionLinks.push(a);
        }
        item.appendChild(sub);
        page.setAttribute('aria-controls', sub.id);
        page.setAttribute('aria-expanded', 'true');
        page.addEventListener('click', function (e) {
          e.preventDefault();
          var expanded = item.classList.toggle('aberta');
          sub.hidden = !expanded;
          page.setAttribute('aria-expanded', expanded ? 'true' : 'false');
        });
      }
      list.appendChild(item);
    }

    addPage(docs.getAttribute('href'), words.project, onHome, bar);
    if (onHome) {
      for (var g = 0; g < words.pages.length; g++) {
        addPage(words.guide + words.pages[g][0], words.pages[g][1], false, null);
      }
    } else {
      var pageLinks = bar.querySelectorAll('a');
      for (var i = 0; i < pageLinks.length; i++) {
        var current = pageLinks[i].getAttribute('aria-current') === 'page';
        addPage(pageLinks[i].getAttribute('href'), pageLinks[i].textContent, current, index);
      }
    }
    menu.appendChild(title);
    menu.appendChild(list);

    // the other places of the top bar, after the documentation, as in the bar
    var others = document.createElement('ul');
    others.className = 'lugares';
    var placeLinks = places.querySelectorAll('a:not(.lugar)');
    for (var p = 0; p < placeLinks.length; p++) {
      var link = document.createElement('a');
      link.href = placeLinks[p].getAttribute('href');
      link.textContent = placeLinks[p].textContent;
      if (placeLinks[p].title) {
        link.title = placeLinks[p].title;
      }
      if (placeLinks[p].target) {
        link.target = placeLinks[p].target;
        link.rel = placeLinks[p].rel;
      }
      var item = document.createElement('li');
      item.appendChild(link);
      others.appendChild(item);
    }
    // the user manual and the Gemini Notebook of ReMoto, at the end of the documentation, above the
    // places of the top bar (asked by the user, 11/12/2026), each in a new tab; their address comes
    // from the footer of the page, which has the manual of its language at the right path
    var extras = ['footer a[href*="ReMoto-manual-"]', 'footer a[href*="notebook.google.com"]'];
    for (var x = 0; x < extras.length; x++) {
      var source = document.querySelector(extras[x]);
      if (!source) {
        continue;
      }
      var extra = document.createElement('a');
      extra.href = source.getAttribute('href');
      // one name in both languages, short enough for one line of the menu (asked by the user)
      extra.textContent = /notebook\.google\.com/.test(extra.href) ? 'ReMoto Gemini Notebook' : source.textContent;
      if (source.title) {
        extra.title = source.title;
      }
      extra.target = '_blank';
      extra.rel = 'noopener';
      var extraItem = document.createElement('li');
      extraItem.className = 'externa';
      extraItem.appendChild(extra);
      list.appendChild(extraItem);
    }
    menu.appendChild(others);

    // the button of the drawer, at the start of the top bar; shown only where the menu is a drawer
    var button = document.createElement('button');
    button.type = 'button';
    button.className = 'guia-botao';
    button.setAttribute('aria-controls', menu.id);
    button.setAttribute('aria-expanded', 'false');
    button.setAttribute('aria-label', pt ? 'Páginas e seções do site' : 'Pages and sections of the site');
    button.innerHTML = '<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">'
        + '<path d="M3 6h18M3 12h18M3 18h18"/></svg>';
    var shade = document.createElement('div');
    shade.className = 'guia-sombra';
    shade.hidden = true;

    top.insertBefore(button, top.firstChild);
    bar.parentNode.insertBefore(menu, bar);
    document.body.appendChild(shade);
    // the menus it came from leave the page, and the accessibility tree, with it
    bar.hidden = true;
    if (index) {
      index.hidden = true;
    }
    document.documentElement.classList.add('com-lateral');

    var drawer = window.matchMedia ? window.matchMedia('(max-width: 1099px)') : null;
    function setOpen(open, focus) {
      document.documentElement.classList.toggle('lateral-aberta', open);
      button.setAttribute('aria-expanded', open ? 'true' : 'false');
      shade.hidden = !open;
      if (open && focus) {
        var first = menu.querySelector('[aria-current="page"]') || menu.querySelector('a');
        if (first) {
          first.focus();
        }
      } else if (!open && focus) {
        button.focus();
      }
    }
    button.addEventListener('click', function () {
      setOpen(button.getAttribute('aria-expanded') !== 'true', true);
    });
    shade.addEventListener('click', function () { setOpen(false, true); });
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape' && button.getAttribute('aria-expanded') === 'true') {
        setOpen(false, true);
      }
    });
    // a link chosen in the drawer closes it, and the page goes where the link points. A section of
    // this page is reached after the drawer has closed: while it is open the page does not scroll
    // (overflow hidden), and the jump made in the same moment was lost
    menu.addEventListener('click', function (e) {
      var link = e.target.closest && e.target.closest('a');
      if (!link || link.getAttribute('aria-current') === 'page' || !drawer || !drawer.matches) {
        return;
      }
      setOpen(false, false);
      var href = link.getAttribute('href') || '';
      var section = href.charAt(0) === '#' && document.getElementById(decodeURIComponent(href.slice(1)));
      if (section) {
        e.preventDefault();
        window.requestAnimationFrame(function () {
          if (window.history && window.history.pushState) {
            window.history.pushState(null, '', href);
          }
          section.scrollIntoView();
          link.blur();
        });
      }
    });
    if (drawer && drawer.addEventListener) {
      drawer.addEventListener('change', function () { setOpen(false, false); });
    }

    // the section being read: the last one whose top has gone above a fifth of the window
    if (!sectionLinks.length) {
      return;
    }
    var targets = [];
    for (var k = 0; k < sectionLinks.length; k++) {
      var id = decodeURIComponent((sectionLinks[k].getAttribute('href') || '').replace(/^#/, ''));
      var target = id && document.getElementById(id);
      if (target) {
        targets.push({ link: sectionLinks[k], el: target });
      }
    }
    var ticking = false;
    function mark() {
      ticking = false;
      var line = window.innerHeight / 5;
      var current = null;
      for (var m = 0; m < targets.length; m++) {
        if (targets[m].el.getBoundingClientRect().top <= line) {
          current = targets[m];
        }
      }
      for (var n = 0; n < targets.length; n++) {
        if (targets[n] === current) {
          targets[n].link.setAttribute('aria-current', 'location');
        } else {
          targets[n].link.removeAttribute('aria-current');
        }
      }
    }
    window.addEventListener('scroll', function () {
      if (!ticking) {
        ticking = true;
        window.requestAnimationFrame(mark);
      }
    }, { passive: true });
    mark();
  }

  /** The unified search of the site, the manual, the simulator and the API (search.js). */
  function search() {
    if (!SELF || !SELF.src || !document.createElement || document.querySelector('script[src$="assets/search.js"]')) {
      return;
    }
    var s = document.createElement('script');
    s.src = new URL('search.js', SELF.src).href;
    s.defer = true;
    document.head.appendChild(s);
  }

  function start() {
    guideMenu();
    search();
    // o deduzido primeiro, para a página não ficar esperando a rede; o configurado corrige depois
    fill(null);
    configured(function (info) {
      if (info && info.contactEmail) {
        fill(info.contactEmail);
      }
      if (info && info.version) {
        showVersion(info.version);
      }
    });
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', start);
  } else {
    start();
  }
})();
