// ReMoto — an option that fills the number beside it (Field.Fill): the references of the probability of
// the F wave (issue #256), on the screen of the motoneurons and on the page with every parameter.
//
// Choosing a reference writes its value in the field at once, and a number typed moves the mark to the
// reference it is the value of, or to the option with no value, another value. The values are those the
// server wrote in the options (data-valor), and data-campo is the field of the same item they go to.
// Without JavaScript the number stays as it was, and the server gives way to the reference chosen
// (ConfAdapters.FWave).
//
// It listens to the document: the page with every parameter puts new fields in the place of the old
// ones after a save. What it changes is announced as if typed, for the scripts of the two pages.

(function () {
  'use strict';

  function numero(texto) {
    var t = texto.trim().replace(',', '.');
    return t === '' ? NaN : Number(t);
  }

  /** The name of the field that a radio button fills: another property of the same item. */
  function destino(radio) {
    return radio.name.slice(0, radio.name.lastIndexOf('.') + 1) + radio.dataset.campo;
  }

  function vale(radio, numeroDigitado) {
    return radio.dataset.valor !== undefined && Number(radio.dataset.valor) === numeroDigitado;
  }

  document.addEventListener('change', function (e) {
    var radio = e.target;
    if (radio.type !== 'radio' || !radio.checked || radio.dataset.valor === undefined) return;
    var campo = document.getElementsByName(destino(radio))[0];
    if (!campo || vale(radio, numero(campo.value))) return;
    campo.value = radio.dataset.valor;
    campo.dispatchEvent(new Event('input', { bubbles: true }));
  });

  document.addEventListener('input', function (e) {
    var campo = e.target;
    if (!campo.name || campo.type === 'radio') return;
    var dele = Array.prototype.filter.call(document.querySelectorAll('input[type=radio][data-campo]'), function (r) {
      return destino(r) === campo.name;
    })[0];
    if (!dele) return;
    var opcoes = Array.prototype.filter.call(document.getElementsByName(dele.name), function (r) { return !r.disabled; });
    var digitado = numero(campo.value);
    var marcada = opcoes.filter(function (r) { return r.checked; })[0];
    if (marcada && vale(marcada, digitado)) return;
    var certa = opcoes.filter(function (r) { return vale(r, digitado); })[0]
      || opcoes.filter(function (r) { return r.dataset.valor === undefined; })[0];
    if (!certa || certa === marcada) return;
    certa.checked = true;
    certa.dispatchEvent(new Event('change', { bubbles: true }));
  });
})();
