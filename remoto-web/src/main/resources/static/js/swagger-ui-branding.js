// ReMoto — on the page of Swagger UI (SwaggerUiBranding), the title "ReMoto" that Swagger draws from
// the info becomes a link back to the simulator. The title comes from the React of Swagger UI, so it
// is linked after that draws it; the observer covers a redraw (changing the document, for example)
// and does not repeat the link. It was an inline script; it is a file so that the
// Content-Security-Policy can say script-src 'self' (SecurityConfig). The address of the simulator
// comes in the data-simulator attribute of the script tag.
(function () {
  var simulator = document.currentScript.getAttribute('data-simulator');
  function linkTitle() {
    var title = document.querySelector('.swagger-ui .info .title');
    if (!title) return;
    var first = title.firstChild;
    if (!first || first.nodeType !== Node.TEXT_NODE || !first.textContent.trim()) return;
    var link = document.createElement('a');
    link.className = 'remoto-link';
    link.href = simulator;
    link.title = 'Back to the simulator';
    link.textContent = first.textContent;
    title.replaceChild(link, first);
  }
  new MutationObserver(linkTitle).observe(document.body, { childList: true, subtree: true });
  linkTitle();
})();
