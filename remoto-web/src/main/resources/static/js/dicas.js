// ReMoto — what each parameter of the editor is (issue #265): a balloon that opens on its name.
//
// The name has data-dica, the key of its text, and the texts are in the page once each, in #textos-dica
// (ParameterHelp). The balloon opens with the mouse over the name, with a click or a touch on it, and
// with the keyboard on the ƒ link beside it, so the names add no stop to the Tab key. It closes with
// Esc, a click elsewhere or a scroll. A screen reader has the text as the description of the field
// (aria-describedby, editor-campo.html).

(function () {
  var textos = document.getElementById('textos-dica');
  if (!textos) return;

  var balao = document.createElement('div');
  balao.className = 'balao-dica';
  balao.setAttribute('role', 'tooltip');
  balao.hidden = true;
  document.body.appendChild(balao);

  var dono = null;
  var preso = false;     // opened by a click: the mouse leaving does not close it
  var espera = 0;

  function nomeDe(alvo) {
    return alvo instanceof Element ? alvo.closest('[data-dica]') : null;
  }

  function abre(nome) {
    var texto = document.getElementById('dica-' + nome.dataset.dica);
    if (!texto) return;
    dono = nome;
    balao.textContent = texto.textContent;
    balao.hidden = false;
    // under the name, or above it when there is no room; never out of the window
    var r = nome.getBoundingClientRect();
    var b = balao.getBoundingClientRect();
    var largura = document.documentElement.clientWidth;
    var cabe = r.bottom + 6 + b.height <= window.innerHeight - 4;
    balao.style.left = Math.max(8, Math.min(r.left, largura - b.width - 8)) + 'px';
    balao.style.top = (cabe ? r.bottom + 6 : Math.max(4, r.top - b.height - 6)) + 'px';
  }

  function fecha() {
    clearTimeout(espera);
    balao.hidden = true;
    dono = null;
    preso = false;
  }

  document.addEventListener('pointerover', function (e) {
    if (e.pointerType !== 'mouse' || preso) return;
    // the mouse may go from the name to the balloon, to select the text or to read it
    if (balao.contains(e.target)) { clearTimeout(espera); return; }
    var nome = nomeDe(e.target);
    if (nome && nome === dono) { clearTimeout(espera); return; }
    clearTimeout(espera);
    if (nome) espera = setTimeout(abre, 200, nome);
    else if (dono) espera = setTimeout(fecha, 200);
  });

  document.addEventListener('click', function (e) {
    if (balao.contains(e.target)) return;
    var nome = nomeDe(e.target);
    var fechar = !nome || (preso && nome === dono);
    fecha();
    if (!fechar) { abre(nome); preso = true; }
  });

  document.addEventListener('focusin', function (e) {
    if (!e.target.matches('.equacao:focus-visible')) return;
    var nome = e.target.parentElement.querySelector('[data-dica]');
    fecha();
    if (nome) abre(nome);
  });
  document.addEventListener('focusout', function (e) {
    if (e.target.matches('.equacao') && !preso) fecha();
  });

  document.addEventListener('keydown', function (e) {
    if (e.key === 'Escape' && dono) fecha();
  });
  // any scroll, of the page or of a wide table: the balloon would stay away from its name
  document.addEventListener('scroll', function (e) {
    if (dono && e.target !== balao) fecha();
  }, true);
})();
