// ReMoto — the page of an error (templates/error.html). The "Back" button goes back in the history
// of the browser. It was an onclick attribute; under the Content-Security-Policy (SecurityConfig,
// script-src 'self') the handler has to come from a file.
document.addEventListener('DOMContentLoaded', function () {
  document.querySelectorAll('[data-voltar]').forEach(function (button) {
    button.addEventListener('click', function () { history.back(); });
  });
});
