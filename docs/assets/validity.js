// ReMoto — the filter of the validity matrix (guide/validity/): by status and by text.
//
// The page has every row in it and works without this file. The filter starts hidden in the markup
// and is shown here, so nobody is offered boxes that do nothing. A row with two statuses is under
// both; with more than one box checked, a row of any of them is shown. The text is looked for
// without regard to case or accents, every word of it.
//
// The filter is kept in the address (?status=open,absent&q=soleus), so a filtered matrix can be
// linked to, from the guide or from an article. It is a file, like the other scripts of the site,
// so that the Content-Security-Policy of the server can say script-src 'self' (SiteConfig).
(function () {
  'use strict';
  var form = document.getElementById('vm-filter');
  var list = document.getElementById('vm-rows');
  var count = document.getElementById('vm-count');
  var none = document.getElementById('vm-none');
  if (!form || !list || !count || !none) return;

  var rows = Array.prototype.slice.call(list.children);
  var boxes = Array.prototype.slice.call(form.querySelectorAll('input[name="status"]'));
  var text = form.querySelector('input[type="search"]');
  var fold = function (s) {
    return s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  };
  var read = rows.map(function (row) { return fold(row.textContent); });
  var statuses = rows.map(function (row) { return (row.getAttribute('data-status') || '').split(' '); });

  function apply() {
    var wanted = boxes.filter(function (b) { return b.checked; }).map(function (b) { return b.value; });
    var words = fold(text.value).split(/\s+/).filter(Boolean);
    var shown = 0;
    rows.forEach(function (row, i) {
      var inStatus = !wanted.length || wanted.some(function (w) { return statuses[i].indexOf(w) >= 0; });
      var inText = words.every(function (w) { return read[i].indexOf(w) >= 0; });
      row.hidden = !(inStatus && inText);
      if (!row.hidden) shown++;
    });
    count.textContent = form.getAttribute('data-count').replace('{n}', shown).replace('{total}', rows.length);
    none.hidden = shown > 0;
    return { status: wanted, q: text.value.trim() };
  }

  /** The filter into the address, without a new entry in the history and without moving the page. */
  function remember(state) {
    if (!window.history || !history.replaceState || !window.URLSearchParams) return;
    var query = new URLSearchParams(location.search);
    query.delete('status');
    query.delete('q');
    if (state.status.length) query.set('status', state.status.join(','));
    if (state.q) query.set('q', state.q);
    var search = query.toString();
    // a row named in the address (#row-…) is left out: the filter may have just hidden it
    var place = /^#row-/.test(location.hash) ? '' : location.hash;
    history.replaceState(null, '', location.pathname + (search ? '?' + search : '') + place);
  }

  // the filter the address asks for
  if (window.URLSearchParams) {
    var asked = new URLSearchParams(location.search);
    var askedStatuses = (asked.get('status') || '').split(',');
    boxes.forEach(function (b) { b.checked = askedStatuses.indexOf(b.value) >= 0; });
    text.value = asked.get('q') || '';
  }

  form.addEventListener('input', function () { remember(apply()); });
  form.addEventListener('change', function () { remember(apply()); });
  form.addEventListener('submit', function (e) { e.preventDefault(); });
  // the boxes and the field are emptied after this event, so the rows are counted on the next turn
  form.addEventListener('reset', function () {
    setTimeout(function () { remember(apply()); text.focus(); }, 0);
  });

  form.hidden = false;
  apply();
})();
