// ReMoto — which language a page of the site opens in. The choice of the person (localStorage)
// wins; without one, the language of the browser. Without JavaScript none of this runs and the
// EN / PT switch still works as an ordinary link.
//
// Each page loads this file in its <head>, without defer, so that a page in the other language is
// replaced before it is drawn. The language of the page and the address of the other one come in
// the attributes of the tag: <script src=".../assets/lang.js" data-here="en" data-other="pt/">.
// It was an inline script in every page; it is a file so that the Content-Security-Policy of the
// server can say script-src 'self' (SiteConfig).
(function () {
  var tag = document.currentScript;
  var HERE = tag.getAttribute('data-here'), OTHER = tag.getAttribute('data-other');
  try {
    document.addEventListener('click', function (e) {
      var a = e.target.closest && e.target.closest('a[data-lang]');
      if (a) { try { localStorage.setItem('remoto.lang', a.getAttribute('data-lang')); } catch (x) { } }
    }, true);
    var saved = localStorage.getItem('remoto.lang');
    var want = saved || (navigator.languages && navigator.languages[0]) || navigator.language || HERE;
    want = /^pt\b/i.test(want) || want === 'pt' ? 'pt' : 'en';
    // with the query and the anchor: a link to a section, or to what was chosen in a page (the filter of
    // the validity map, the scenarios compared), opens the same thing in the other language
    if (want !== HERE) location.replace(OTHER + location.search + location.hash);
  } catch (e) { }
})();
