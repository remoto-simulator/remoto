// ReMoto — the editor screens (templates/editor.html): typed work is not lost in silence.
//
// Changing a selector, going to another screen or running the scenario reloads the page, and
// what was typed and not saved is lost; this asks first. Closing the tab, reloading and the back
// button of the browser do not pass through the click handler, which only sees links inside the
// page, so beforeunload warns for those three. Without JavaScript none of this protects: the
// <noscript> button changes the selector directly. Also here: the mark "current on" of the
// injected current, the range of a number field checked as it is typed, and the row that will
// change group when saved.
//
// It was an inline script at the end of editor.html; it lives here so that the
// Content-Security-Policy can say script-src 'self' (SecurityConfig). Loaded with defer, so the
// page is parsed when it runs, as it was at the end of the body.

(function () {
  var seletores = document.getElementById('seletores-tela');
  var form = document.getElementById('form-tela');
  if (!form) return;
  // a form the server refused comes back with what was typed, and it is still not saved
  var sujo = form.dataset.naoSalvo === 'sim';
  form.addEventListener('input', function () { sujo = true; });
  form.addEventListener('change', function () { sujo = true; });
  form.addEventListener('submit', function () { sujo = false; });

  var main = document.querySelector('main[data-aviso-sair]');
  var avisoSair = main ? main.dataset.avisoSair : '';
  var avisoRodar = main ? main.dataset.avisoRodar : '';
  // quem confirmou que aceita descartar nao e perguntado de novo: sem limpar a marca, o
  // beforeunload abaixo abriria um segundo dialogo logo depois do primeiro
  function podeSair(aviso) {
    if (!sujo) return true;
    if (window.confirm(aviso || avisoSair)) { sujo = false; return true; }
    return false;
  }

  // Fechar a aba, recarregar ou usar o voltar do navegador nao passa pelo tratador de cliques,
  // que so ve links dentro da pagina: sem isto, esses tres caminhos perdiam o que foi digitado
  // sem aviso nenhum. O dialogo e o do navegador, com o texto dele.
  window.addEventListener('beforeunload', function (e) {
    if (sujo) {
      e.preventDefault();
      e.returnValue = '';
    }
  });

  if (seletores) {
    // o seletor trocava de seleção no onchange; agora pergunta antes, e volta ao que estava
    // quando o usuário prefere ficar e salvar
    var anteriores = new Map();
    seletores.querySelectorAll('select').forEach(function (s) { anteriores.set(s, s.value); });
    // a radio that was checked: the one to check again when the person stays to save
    var marcados = Array.prototype.slice.call(seletores.querySelectorAll('input[type=radio]:checked'));
    seletores.addEventListener('change', function (e) {
      if (!podeSair()) {
        if (e.target.type === 'radio') {
          marcados.forEach(function (r) { if (r.name === e.target.name) r.checked = true; });
        } else {
          e.target.value = anteriores.get(e.target);
        }
        return;
      }
      seletores.submit();
    });
  }

  // The mark "current on" of the pool shown follows the form as it is typed, by the rule of the
  // server (ModelPresence): a row ACTIVE, with an amplitude or a signal with a peak, on a type
  // whose cells exist. A row on without effect says why, instead of the mark only staying off.
  var corrente = seletores && seletores.querySelector('fieldset[data-corrente]');
  if (corrente) {
    var presentes = (corrente.dataset.tiposPresentes || '').split(' ');
    var aviso = corrente.querySelector('.aviso-corrente');
    var nenhuma = corrente.querySelector('[data-nenhuma]');
    var numero = function (v) { var n = parseFloat(String(v || '').replace(',', '.')); return isNaN(n) ? 0 : n; };
    var atualizarCorrente = function () {
      var label = corrente.querySelector('input[type=radio]:checked');
      label = label && label.closest('.opcao-seletor');
      if (!label) return;
      var liga = false, semCelulas = false, zero = false;
      form.querySelectorAll('tbody tr').forEach(function (tr) {
        var ativo = tr.querySelector('input[type=checkbox][name$=".active"]');
        if (!ativo || !ativo.checked) return;
        var imax = tr.querySelector('[name$=".imax"]'), sinal = tr.querySelector('[name$=".cdSignal"]');
        var pico = tr.querySelector('[name$=".amp"]');
        var forte = numero(imax && imax.value) !== 0
          || (sinal && sinal.value && sinal.value !== 'none' && numero(pico && pico.value) !== 0);
        var tipo = tr.querySelector('th[scope=row]');
        var existe = tipo && presentes.indexOf(tipo.textContent.trim()) >= 0;
        if (forte && existe) liga = true; else if (forte) semCelulas = true; else zero = true;
      });
      var marca = label.querySelector('.marca-opcao');
      if (liga && !marca) {
        marca = document.createElement('small');
        marca.className = 'marca-opcao';
        marca.textContent = corrente.dataset.textoMarca;
        marca.title = corrente.dataset.textoMarca;
        label.appendChild(marca);
      } else if (!liga && marca) {
        marca.remove();
      }
      label.classList.toggle('marcada', liga);
      var outras = corrente.querySelectorAll('.opcao-seletor.marcada').length > 0;
      var texto = liga ? '' : semCelulas ? corrente.dataset.avisoSemCelulas : zero ? corrente.dataset.avisoZero : '';
      // One line under the pools, always: the warning; or else that no pool has a current; or else
      // what the dot of a pool means. Ticking Active added and removed lines here, and the table
      // moved under the pointer (issue #72, details).
      if (nenhuma) nenhuma.hidden = outras || !!texto;
      aviso.textContent = texto || (outras ? corrente.dataset.textoLegenda : '');
      aviso.classList.toggle('legenda-marca', !texto);
      aviso.hidden = !texto && !outras;
    };
    form.addEventListener('input', atualizarCorrente);
    form.addEventListener('change', atualizarCorrente);
    atualizarCorrente();
  }

  // A value the save refused comes back marked by the server (data-recusado), and the first one
  // is brought into view: the message above named it, but nothing showed where it was, often
  // out of view in a wide table (issue #72, S28). The mark goes once the value is changed;
  // registered before the check of the range below, which then marks it again if still outside.
  var recusados = form.querySelectorAll('[data-recusado]');
  recusados.forEach(function (campo) {
    campo.addEventListener('input', function () {
      campo.removeAttribute('data-recusado');
      campo.classList.remove('fora-da-faixa');
      campo.removeAttribute('aria-invalid');
    });
  });
  if (recusados.length) {
    recusados[0].scrollIntoView({ block: 'center', inline: 'nearest' });
    recusados[0].focus({ preventScroll: true });
  }

  // The declared range of a number field, checked as the person types: the field is marked and
  // says the range, so a value outside it is seen before the save refuses it (interface risk 11).
  form.querySelectorAll('input[data-min], input[data-max]').forEach(function (input) {
    function check() {
      var text = input.value.trim().replace(',', '.');
      var v = Number(text);
      var min = input.dataset.min !== undefined ? Number(input.dataset.min) : null;
      var max = input.dataset.max !== undefined ? Number(input.dataset.max) : null;
      var exclusive = input.dataset.minExclusiva === 'sim';
      var out = text !== '' && !isNaN(v) && ((min !== null && (exclusive ? v <= min : v < min)) || (max !== null && v > max));
      // a value the server refused stays marked until it is changed
      out = out || input.hasAttribute('data-recusado');
      input.classList.toggle('fora-da-faixa', out);
      if (out) input.setAttribute('aria-invalid', 'true'); else input.removeAttribute('aria-invalid');
    }
    input.addEventListener('input', check);
    check();
  });

  // A lista é agrupada por um campo da própria linha (o compartimento, nas sinapses): enquanto
  // o combo estiver diferente do que está gravado, a linha ainda aparece no grupo antigo, e a
  // marca diz que ela vai mudar de grupo quando for salva.
  var avisoGrupo = form.dataset.avisoGrupo || '';
  form.querySelectorAll('select[data-agrupa]').forEach(function (s) {
    s.addEventListener('change', function () {
      var tr = s.closest('tr');
      var mudou = s.value !== s.dataset.salvo;
      tr.classList.toggle('muda-de-grupo', mudou);
      if (mudou) {
        tr.firstElementChild.dataset.aviso = avisoGrupo;
      } else {
        delete tr.firstElementChild.dataset.aviso;
      }
    });
  });

  // A model choice that fields of this screen depend on: the fields without effect are dimmed by
  // the saved scenario, so while the choice differs from the saved one the page says that the
  // marks still follow the saved choice.
  var avisoEscolha = form.dataset.avisoEscolha || '';
  form.querySelectorAll('select[data-decide]').forEach(function (s) {
    var aviso = null;
    s.addEventListener('change', function () {
      var mudou = s.value !== s.dataset.salvo;
      if (mudou && !aviso) {
        aviso = document.createElement('small');
        aviso.className = 'aviso-escolha';
        aviso.setAttribute('role', 'status');
        aviso.textContent = avisoEscolha;
        s.insertAdjacentElement('afterend', aviso);
      } else if (!mudou && aviso) {
        aviso.remove();
        aviso = null;
      }
    });
  });

  // sair da tela por um link (outra tela, a página inicial, o outro idioma) ou rodar o cenário
  document.addEventListener('click', function (e) {
    var a = e.target.closest ? e.target.closest('a[href]') : null;
    if (a && !podeSair()) {
      e.preventDefault();
    }
  });
  // Run uses the saved scenario: the warning says the changes on screen are not in the run,
  // instead of the one about leaving a selection
  document.querySelectorAll('form').forEach(function (f) {
    if (f !== form && f !== seletores) {
      var texto = f.id === 'rodar-cenario' ? avisoRodar : avisoSair;
      f.addEventListener('submit', function (e) { if (!podeSair(texto)) e.preventDefault(); });
    }
  });
})();
