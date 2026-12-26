// ReMoto — the sheet with every parameter of a scenario (templates/folha-parametros.html, issue #227).
(function () {
  'use strict';
  document.querySelector('[data-imprimir-agora]').addEventListener('click', () => window.print());

  // the time of who prints, and not that of the server
  const lang = document.documentElement.lang || undefined;
  document.querySelectorAll('.folha time[datetime]').forEach((t) => {
    const when = new Date(t.dateTime);
    if (!Number.isNaN(when.getTime())) t.textContent = when.toLocaleDateString(lang) + ' ' + when.toLocaleTimeString(lang);
  });

  // The scenario and the number at the foot of every page, so that a loose one still says what it is.
  // The rule has the name of the scenario, and the page takes no <style> (ContentSecurityPolicy); a
  // browser that does not know the boxes of the margin prints without them.
  const quoted = '"' + document.body.dataset.rodape.replace(/[\\"\n\r]/g, (c) => '\\' + c.charCodeAt(0).toString(16) + ' ') + '"';
  try {
    const sheet = [...document.styleSheets].find((s) => s.href && s.href.includes('/css/app.css'));
    sheet.insertRule('@page folha { @bottom-left { content: ' + quoted + '; font: 7.5pt sans-serif; color: #4f5a65; }'
      + ' @bottom-right { content: counter(page) " / " counter(pages); font: 7.5pt sans-serif; color: #4f5a65; } }',
    sheet.cssRules.length);
  } catch (e) { /* without the foot */ }
})();
