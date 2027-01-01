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
  var numero = function (v) { var n = parseFloat(String(v || '').replace(',', '.')); return isNaN(n) ? 0 : n; };
  var corrente = seletores && seletores.querySelector('fieldset[data-corrente]');
  if (corrente) {
    var presentes = (corrente.dataset.tiposPresentes || '').split(' ');
    var aviso = corrente.querySelector('.aviso-corrente');
    var nenhuma = corrente.querySelector('[data-nenhuma]');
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

  // The notice of the original rule of the persistent calcium current (issue #222) follows its three
  // fields as they change, by the rule of the server (CalciumNotice): the pulse membrane, that rule,
  // and a neuromodulation level above 0. It only shows and hides: no field changes by itself.
  var calcio = document.getElementById('aviso-calcio');
  if (calcio) {
    var campoCalcio = function (nome) { return form.querySelector('[name="' + nome + '"]'); };
    var atualizarCalcio = function () {
      var vale = campoCalcio(calcio.dataset.modelo).value === calcio.dataset.modeloAviso
        && campoCalcio(calcio.dataset.regra).value === calcio.dataset.regraAviso
        && numero(campoCalcio(calcio.dataset.nivel).value) > 0;
      document.querySelectorAll('.aviso-calcio').forEach(function (e) { e.hidden = !vale; });
    };
    form.addEventListener('input', atualizarCalcio);
    form.addEventListener('change', atualizarCalcio);
    atualizarCalcio();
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

  // A model choice that fields of this screen depend on. The server dims the fields without effect
  // under the saved scenario; when the combo changes, the fields are dimmed again under the choice
  // on the screen, and the notes of each section written again, as the server writes them
  // (LegacyScreen.idle, from the conditions each field carries in data-precisa). While the choice
  // differs from the saved one, a line under the combo says that the scenario changes on saving.
  var mensagens = {};
  try {
    mensagens = JSON.parse(form.dataset.idleMsgs || '{}');
  } catch (e) {
    mensagens = {};
  }
  var MANTER = '__keep__';

  function preencher(modelo) {
    var args = arguments;
    return String(modelo).replace(/\{(\d)\}/g, function (m, d) {
      return args[+d + 1];
    });
  }

  function aspas(t) {
    return '“' + t + '”';
  }

  /** The combo of a choice on this screen: in the row, for a choice each item makes, or anywhere. */
  function combo(a) {
    if (a.row) {
      return form.querySelector('select[name="' + a.row + a.k + '"]');
    }
    return form.querySelector('select[data-decide][name$=".' + a.k + '"]');
  }

  /** Why the field has no effect under the choices on the screen, or null: LegacyScreen.idle. */
  function semEfeito(campo) {
    var condicoes;
    try {
      condicoes = JSON.parse(campo.dataset.precisa);
    } catch (e) {
      return null;
    }
    var notas = [];
    condicoes.forEach(function (n) {
      if (n.n) {
        notas.push(n.n);
        return;
      }
      var escolhidos = [];
      var queridos = [];
      var vale = false;
      n.a.forEach(function (a) {
        var s = combo(a);
        var atual = a.s;
        var nome = a.sl;
        if (s && s.value !== MANTER) {
          atual = s.value;
          nome = s.options[s.selectedIndex].text;
        }
        vale = vale || a.any || atual === null || a.v.indexOf(atual) >= 0;
        var de = ' (' + a.l + ')';
        escolhidos.push(aspas(nome) + de);
        queridos.push(a.w.map(aspas).join(' ' + mensagens.or + ' ') + (n.a.length > 1 ? de : ''));
      });
      if (!vale) {
        var nota = preencher(mensagens.idle, escolhidos.join(' ' + mensagens.and + ' '),
          queridos.join(' ' + mensagens.or + ' '));
        notas.push(n.r ? preencher(mensagens.because, nota, n.r) : nota);
      }
    });
    return notas.length ? notas.join('; ') : null;
  }

  /** The dimmed fields and the notes of every section, under the choices on the screen. */
  function redesenhar() {
    form.querySelectorAll('section.secao-editor').forEach(function (secao) {
      var tabela = secao.querySelector('.tabela-rolavel');
      if (!tabela || !secao.querySelector('[data-precisa]')) {
        return;
      }
      var campos = [];
      tabela.querySelectorAll('select[name], input[name]:not([type="hidden"])').forEach(function (c) {
        var porque = c.dataset.precisa ? semEfeito(c) : null;
        if (c.dataset.precisa) {
          c.classList.toggle('sem-efeito', porque !== null);
          c.setAttribute('aria-label', porque ? c.dataset.rotulo + ' (' + porque + ')' : c.dataset.rotulo);
        }
        campos.push([c, porque]);
      });
      var distintas = [];
      campos.forEach(function (x) {
        if (x[1] !== null && distintas.indexOf(x[1]) < 0) {
          distintas.push(x[1]);
        }
      });
      var comum = campos.length && campos.every(function (x) {
        return x[1] !== null && x[1] === campos[0][1];
      }) ? campos[0][1] : null;
      secao.querySelectorAll('p.nota-sem-efeito, sup.marca-sem-efeito').forEach(function (e) {
        e.remove();
      });
      function nota(texto) {
        var p = document.createElement('p');
        p.className = 'nota-sem-efeito';
        p.textContent = texto;
        tabela.parentNode.insertBefore(p, tabela);
      }
      if (comum !== null) {
        nota(preencher(mensagens.block, comum));
        return;
      }
      distintas.forEach(function (d, k) {
        nota(distintas.length === 1 ? preencher(mensagens.fields, d) : preencher(mensagens.marked, k + 1, d));
      });
      if (distintas.length > 1) {
        campos.forEach(function (x) {
          if (x[1] !== null) {
            var marca = document.createElement('sup');
            marca.className = 'marca-sem-efeito';
            marca.textContent = String(distintas.indexOf(x[1]) + 1);
            x[0].insertAdjacentElement('afterend', marca);
          }
        });
      }
    });
  }

  var avisoEscolha = form.dataset.avisoEscolha || '';
  var decidem = form.querySelectorAll('select[data-decide]');
  decidem.forEach(function (s) {
    var aviso = null;
    s.addEventListener('change', function () {
      redesenhar();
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
  // a save refused shows the values typed, and a choice among them may differ from the saved one
  if (Array.prototype.some.call(decidem, function (s) {
    return s.value !== s.dataset.salvo;
  })) {
    redesenhar();
  }

  // sair da tela por um link (outra tela, a página inicial, o outro idioma) ou rodar o cenário
  document.addEventListener('click', function (e) {
    var a = e.target.closest ? e.target.closest('a[href]') : null;
    // a link to a place of this page (the notice of the calcium, the notes, a part of this screen found
    // by the search, which has the whole address) leaves nothing behind, and neither does a download
    if (a && !a.hasAttribute('download') && !(a.hash && a.href.split('#')[0] === location.href.split('#')[0]) && !podeSair()) {
      e.preventDefault();
    }
  });
  // Descending Commands, one card for each tract (TractCards, issue #246): of the fields of a tract, those that
  // its present choices use are in sight, by the rule each field carries (data-regra), the same the server
  // applied to the saved values. A field out of sight stays in the form with its value. The rate of each axon
  // is asked to the server with the form as typed: the rule of a command is one, and it is there.
  var tratos = form.querySelector('.cartoes-tratos');
  if (tratos) {
    var doTrato = function (cartao, campo) {
      var e = cartao.querySelector('[name$=".' + campo + '"]');
      return e ? e.value : null;
    };
    // a field the save refused stays in sight until the next save: its mark goes at the first key of the correction
    var comRecusa = Array.prototype.filter.call(tratos.querySelectorAll('.campo-trato'), function (campo) {
      return campo.querySelector('[data-recusado]');
    });
    var mostrarCampos = function () {
      tratos.querySelectorAll('.cartao-trato').forEach(function (cartao) {
        var sinal = doTrato(cartao, 'cdSignal');
        var distribuicao = doTrato(cartao, 'distribution');
        var semMedia = numero(doTrato(cartao, 'mean')) <= 0.001;
        cartao.querySelectorAll('.campo-trato').forEach(function (campo) {
          var r = JSON.parse(campo.dataset.regra);
          var vale = (!r.d || r.d.indexOf(distribuicao) >= 0 || distribuicao === MANTER)
            && (!r.s || r.s.indexOf(sinal) >= 0 || sinal === MANTER || (r.z && semMedia && sinal === 'none'));
          campo.hidden = !vale && comRecusa.indexOf(campo) < 0;
          if (campo.dataset.nomes) {
            var nomes = JSON.parse(campo.dataset.nomes);
            var nome = nomes.v[doTrato(cartao, nomes.k)];
            if (nome) {
              campo.querySelector('.nome-campo').textContent = nome;
              campo.querySelector('input').setAttribute('aria-label', nomes.tract + ' — ' + nome + (nomes.idle ? ' (' + nomes.idle + ')' : ''));
            }
          }
        });
      });
    };
    var pedido = 0;
    var espera = null;
    var pedirTaxas = function () {
      var este = ++pedido;
      fetch(tratos.dataset.taxas, { method: 'POST', body: new URLSearchParams(new FormData(form)) })
        .then(function (r) { return r.ok ? r.json() : []; })
        .catch(function () { return []; })
        .then(function (comandos) {
          if (este !== pedido) return; // something was typed after it
          tratos.querySelectorAll('.cartao-trato').forEach(function (cartao) {
            var c = comandos[+cartao.dataset.trato];
            var taxa = cartao.querySelector('.taxa-trato');
            taxa.textContent = c ? c.rate : tratos.dataset.semTaxa;
            taxa.classList.toggle('acima', !!c && c.above);
            cartao.querySelector('.taxa-isi').textContent = c ? c.interval : '';
          });
        });
    };
    var mudouTrato = function () {
      mostrarCampos();
      clearTimeout(espera);
      espera = setTimeout(pedirTaxas, 250);
    };
    form.addEventListener('input', mudouTrato);
    form.addEventListener('change', mudouTrato);
    mostrarCampos();
    // after a save refused, or a reload that kept what was typed, the values of the page are not the saved ones
    var outroValor = function (e) {
      if (e.type === 'checkbox') return e.checked !== e.defaultChecked;
      return e.tagName === 'SELECT' ? e.value !== e.dataset.salvo : e.value !== e.defaultValue;
    };
    if (form.dataset.naoSalvo || Array.prototype.some.call(tratos.querySelectorAll('input, select'), outroValor)) pedirTaxas();
    // the link of a card to the import of trains chooses its tract there
    tratos.querySelectorAll('a[data-importar]').forEach(function (a) {
      a.addEventListener('click', function () {
        var escolha = document.querySelector('#trens select[name="tract"]');
        if (escolha) escolha.value = a.dataset.importar;
      });
    });
  }

  // Run uses the saved scenario: the warning says the changes on screen are not in the run,
  // instead of the one about leaving a selection
  document.querySelectorAll('form').forEach(function (f) {
    if (f !== form && f !== seletores) {
      var texto = f.id === 'rodar-cenario' ? avisoRodar : avisoSair;
      f.addEventListener('submit', function (e) { if (!podeSair(texto)) e.preventDefault(); });
    }
  });
})();
