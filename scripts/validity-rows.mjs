// The rows of the validity matrix as its page writes them (docs/guide/validity/), in one place for
// the two scripts that must agree on it:
//
//   scripts/validity-page.mjs   writes each row, with the address rowIds gives it, and reads its own
//                               page back with matrixRows before it writes anything (also in --check,
//                               which the CI runs on every push);
//   scripts/search-index.mjs    gives each row its own entry of the unified search, linked to the row.
//
// Without that entry the search would know the matrix as one section, cut at the size an entry may
// have, which is the first seven rows of more than a hundred. So a change in how a row is written
// is made here and in rowHtml of validity-page.mjs together, and the check says when they part.

/**
 * The address of each row inside the page, in the order of the matrix: "row-" and its measure in
 * lower case, with a hyphen for what is not a letter or a digit of ASCII. A measure that is in the
 * matrix more than once (in two scenarios) gets -2, -3 after the first. The address is the same in
 * both languages, since the rows stay in English, and it holds while the measure is not reworded.
 * An address is "" where the measure has no letter and no digit to make one of.
 */
export function rowIds(measures) {
  const taken = new Set();
  return measures.map((measure) => {
    const words = measure.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()
      .replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '');
    if (!words) return '';
    let id = 'row-' + words;
    for (let n = 2; taken.has(id); n++) id = `row-${words}-${n}`;
    taken.add(id);
    return id;
  });
}

/**
 * The rows in the HTML of the page, or of a part of it. Of each: its address; its measure; the marks
 * of its statuses, in the words of the page; what the matrix says of the status besides naming it
 * ("" when it only names it); its origins, the mark of each and what the matrix says of it, and the
 * line they are in (none in a row with no comparison, nor in a page of 4.14.0 or before); and its fields,
 * the name and the value of each. All but the address as the HTML they are written in. What is missing in
 * a row comes back empty, for the caller to refuse.
 */
export function matrixRows(html) {
  const rows = [];
  for (const [, list] of html.matchAll(/<ul class="vm-rows"[^>]*>([\s\S]*?)<\/ul>/g)) {
    for (const row of list.split(/(?=<li class="vm-row")/).slice(1)) {
      const one = (pattern, where = row) => (where.match(pattern) || [, ''])[1];
      const status = one(/<p class="vm-status"[^>]*>([\s\S]*?)<\/p>/);
      const origin = one(/<p class="vm-origin"[^>]*>([\s\S]*?)<\/p>/);
      rows.push({
        id: one(/^<li class="vm-row" id="([^"]*)"/),
        measure: one(/<p class="vm-measure"[^>]*>([\s\S]*?)<\/p>/),
        marks: [...status.matchAll(/<span class="vm-st vm-st-[a-z-]+">([\s\S]*?)<\/span>/g)].map(([, mark]) => mark),
        said: one(/<span class="vm-st-text"[^>]*>([\s\S]*)<\/span>\s*$/, status),
        origin,
        origins: [...origin.matchAll(/<span class="vm-or vm-or-[a-z-]+">([\s\S]*?)<\/span>(?: <span class="vm-or-text"[^>]*>([\s\S]*?)<\/span>)?/g)]
          .map(([, mark, note]) => [mark, note ?? '']),
        fields: [...row.matchAll(/<dt\b[^>]*>([\s\S]*?)<\/dt>\s*<dd\b[^>]*>([\s\S]*?)<\/dd>/g)]
          .map(([, name, value]) => [name, value]),
      });
    }
  }
  return rows;
}

/** How many rows the HTML says it has, counted without reading them: what matrixRows must find. */
export function rowsWritten(html) {
  return (html.match(/<li class="vm-row"/g) || []).length;
}
