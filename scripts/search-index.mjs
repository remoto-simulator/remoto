// Builds the index of the unified search: docs/assets/search/en.json and pt.json.
//
//   node scripts/search-index.mjs [--sources DIR] [--version X.Y.Z]
//
// One index per language, with four sources, each entry a title, where it is, a link and its text:
//
//   site       the pages of docs/, one entry per section, per term of the glossary and per row of
//              the validity matrix, each linked to its place in the page;
//   manual     the user manual, one entry per entry of its contents, linked to the page of the PDF
//              (scripts/docs-pdf/sections-<lang>.json, written by scripts/docs-pdf.py);
//   simulator  the screens of the editor, the parts of each one, their fields and the public
//              scenarios; a part is linked to its place in the screen;
//   api        the operations of the REST API, linked to them in the Swagger UI.
//
// The last two come from the application: SearchSourcesExportTest writes them in DIR
// (simulator-en.json, simulator-pt.json, api.json) when run with -Dremoto.search.out=DIR. The release
// does both (scripts/deploy.sh), so the index describes the version that goes online.
//
// Links are relative to the root of the site. A link to the editor has {scenario} where the page
// puts the scenario being edited, or a public one (docs/assets/search.js).

import { existsSync, mkdirSync, readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { dirname, join, relative, sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import { matrixRows, rowsWritten } from './validity-rows.mjs';

const ROOT = dirname(dirname(fileURLToPath(import.meta.url)));
const DOCS = join(ROOT, 'docs');
const args = process.argv.slice(2);
const option = (name, fallback) => {
  const i = args.indexOf(name);
  return i < 0 ? fallback : args[i + 1];
};
const sources = option('--sources', join(ROOT, 'target', 'search-sources'));
const version = option('--version', '');
const LANGS = ['en', 'pt'];

// ---------------------------------------------------------------- text out of HTML

const ENTITIES = {
  amp: '&', lt: '<', gt: '>', quot: '"', apos: "'", nbsp: ' ', thinsp: ' ', middot: '·', mdash: '—',
  ndash: '–', rarr: '→', deg: '°', minus: '−', gamma: 'γ', copy: '©', times: '×', rdquo: '”', ldquo: '“',
  rsquo: '’', lsquo: '‘', plusmn: '±', micro: 'µ', le: '≤', ge: '≥', hellip: '…', alpha: 'α', tau: 'τ',
  radic: '√', aacute: 'á', eacute: 'é', iacute: 'í', oacute: 'ó', uacute: 'ú', atilde: 'ã', otilde: 'õ',
  ccedil: 'ç', acirc: 'â', ecirc: 'ê', ocirc: 'ô', icirc: 'î', uuml: 'ü', agrave: 'à',
};

function decode(s) {
  return s.replace(/&(#x[0-9a-f]+|#\d+|[a-z]+);/gi, (all, name) => {
    if (name[0] === '#') {
      const code = name[1] === 'x' || name[1] === 'X' ? parseInt(name.slice(2), 16) : parseInt(name.slice(1), 10);
      return String.fromCodePoint(code);
    }
    return ENTITIES[name] ?? ENTITIES[name.toLowerCase()] ?? all;
  });
}

const text = (html) => decode(html.replace(/<[^>]+>/g, ' ')).replace(/\s+/g, ' ').trim();

/** The page without what is not its content: code, styles, figures, formulas, menus, header and footer. */
function content(html) {
  return html
    .replace(/<!--[\s\S]*?-->/g, ' ')
    .replace(/<(script|style|svg|nav|header|footer|template|noscript|math)\b[\s\S]*?<\/\1>/gi, ' ');
}

// ---------------------------------------------------------------- the site

function pages(dir) {
  const found = [];
  for (const name of readdirSync(dir)) {
    const path = join(dir, name);
    if (statSync(path).isDirectory()) {
      if (name !== 'uml-original' && name !== 'assets' && name !== 'downloads') found.push(...pages(path));
    } else if (name === 'index.html') {
      found.push(path);
    }
  }
  return found;
}

function sitePages(lang) {
  const out = [];
  for (const file of pages(DOCS)) {
    const html = readFileSync(file, 'utf8');
    if (/<meta[^>]+http-equiv=["']?refresh/i.test(html)) continue; // an old address that moves on
    const pageLang = (html.match(/<html[^>]*\blang="([a-z]+)/i) || [])[1] || 'en';
    if (pageLang !== lang) continue;
    const url = relative(DOCS, dirname(file)).split(sep).join('/');
    out.push({ url: url ? url + '/' : '', html });
  }
  return out.sort((a, b) => a.url.localeCompare(b.url));
}

/**
 * One entry per section of a page (split again at each heading in it), one per term of a glossary and
 * one per row of the validity matrix.
 */
function siteEntries(lang) {
  const entries = [];
  for (const { url, html } of sitePages(lang)) {
    // the title of the page, not its h1, which on some pages is a line of the opening
    const pageTitle = text((html.match(/<title>([\s\S]*?)<\/title>/i) || [, ''])[1]);
    const main = content((html.match(/<main[^>]*>([\s\S]*?)<\/main>/i) || [, html])[1]);
    // what comes before the first section: the opening of the page
    const parts = main.split(/(?=<section\b[^>]*\bid=")/i);
    const lede = text(parts[0].replace(/<h1[^>]*>[\s\S]*?<\/h1>/i, ' '));
    if (pageTitle) entries.push({ s: 'site', t: pageTitle, c: '', u: url, x: lede });
    for (const part of parts.slice(1)) {
      const id = part.match(/^<section\b[^>]*\bid="([^"]+)"/i)[1];
      // the part of the page of each heading of the section
      const chunks = part.split(/(?=<h[23]\b)/i);
      let sectionTitle = '';
      for (const chunk of chunks) {
        const heading = chunk.match(/^<h([23])\b[^>]*>([\s\S]*?)<\/h\1>/i);
        if (!heading) continue;
        const title = text(heading[2]);
        if (heading[1] === '2') sectionTitle = title;
        const body = chunk.slice(heading[0].length);
        // the terms of a glossary, each its own entry
        const terms = [...body.matchAll(/<dt\b[^>]*>([\s\S]*?)<\/dt>\s*<dd\b[^>]*>([\s\S]*?)<\/dd>/gi)];
        const isGlossary = /\bglossar/i.test(url);
        if (isGlossary && terms.length) {
          for (const [, dt, dd] of terms) {
            entries.push({ s: 'site', t: text(dt), c: pageTitle + ' › ' + title, u: url + '#' + id, x: text(dd) });
          }
          continue;
        }
        // The rows of the validity matrix, each its own entry, linked to the row in the page
        // (scripts/validity-rows.mjs). As the text of their section they would be cut at LIMIT,
        // which is the first seven rows of more than a hundred.
        const rows = matrixRows(body);
        if (rows.length !== rowsWritten(body)) {
          throw new Error(`${url} has ${rowsWritten(body)} rows of the matrix and ${rows.length} are read from it (scripts/validity-rows.mjs)`);
        }
        for (const row of rows) {
          if (!row.id || !text(row.measure)) {
            throw new Error(`${url}: a row of the matrix has no address or no measure; build the page again (node scripts/validity-page.mjs)`);
          }
          // its statuses, what the matrix says of them, its origins, then each field under its name
          const status = row.marks.map(text).join(', ') + (text(row.said) ? ': ' + text(row.said) : '');
          const origins = row.origins.map(([mark, note]) => text(mark) + (text(note) ? ` (${text(note)})` : '')).join('; ');
          const origin = origins && `${text((row.origin.match(/^<b>([\s\S]*?)<\/b>/) || [, ''])[1])}: ${origins}`;
          const fields = row.fields.map(([name, value]) => `${text(name)}: ${text(value)}`);
          entries.push({ s: 'site', t: text(row.measure), c: pageTitle + ' › ' + title, u: url + '#' + row.id,
            x: [status, origin, ...fields].filter(Boolean).join(' · ') });
        }
        // what the section says besides its rows
        const around = rows.length ? body.replace(/<ul class="vm-rows"[^>]*>[\s\S]*?<\/ul>/g, ' ') : body;
        const ctx = heading[1] === '2' || !sectionTitle ? pageTitle : pageTitle + ' › ' + sectionTitle;
        entries.push({ s: 'site', t: title, c: ctx, u: url + '#' + id, x: text(around) });
      }
    }
  }
  return entries;
}

// ---------------------------------------------------------------- the manual

function manualEntries(lang) {
  const file = join(ROOT, 'scripts', 'docs-pdf', `sections-${lang}.json`);
  const pdf = `downloads/ReMoto-manual-${lang}.pdf`;
  if (!existsSync(file)) throw new Error(`${relative(ROOT, file)} is missing: run python scripts/docs-pdf.py --sections-only`);
  if (!existsSync(join(DOCS, pdf))) throw new Error(`docs/${pdf} is missing`);
  return JSON.parse(readFileSync(file, 'utf8'))
    .filter((s) => s.level > 1 && s.page)
    .map((s) => ({ s: 'manual', t: s.title, c: s.chapter, u: `${pdf}#page=${s.page}`, x: s.text, p: s.page }));
}

// ---------------------------------------------------------------- the simulator and the API

function read(name) {
  const file = join(sources, name);
  if (!existsSync(file)) {
    throw new Error(`${file} is missing: run SearchSourcesExportTest with -Dremoto.search.out=${sources}`);
  }
  return JSON.parse(readFileSync(file, 'utf8'));
}

function simulatorEntries(lang) {
  const entries = [];
  const seen = new Set();
  for (const e of read(`simulator-${lang}.json`)) {
    if (e.kind === 'scenario') {
      entries.push({ s: 'simulator', t: e.title, c: lang === 'pt' ? 'Cenário público' : 'Public scenario',
        u: `simulator/${lang}/?scenario=${encodeURIComponent(e.scenario)}`, x: e.text });
      continue;
    }
    const key = e.kind + '\u0000' + e.screen + '\u0000' + e.section + '\u0000' + e.title;
    if (seen.has(key)) continue;
    seen.add(key);
    const screenWord = lang === 'pt' ? 'Tela do editor' : 'Editor screen';
    entries.push({ s: 'simulator', t: e.title, c: e.kind === 'screen' ? `${screenWord} · ${e.section}` : e.section,
      u: `simulator/editor/{scenario}?screen=${encodeURIComponent(e.screen)}&lang=${lang}${e.anchor ? '#' + e.anchor : ''}`,
      x: e.text });
  }
  return entries;
}

function apiEntries() {
  return read('api.json').map((e) => ({
    s: 'api', t: e.summary || `${e.method} ${e.path}`, c: `${e.method} ${e.path}`,
    u: `simulator/swagger-ui/index.html#/${e.anchor.split('/').map(encodeURIComponent).join('/')}`,
    x: [e.text, e.tag, e.tagDescription].filter(Boolean).join(' '),
  }));
}

// ---------------------------------------------------------------- out

const LIMIT = 6000; // characters of text kept per entry: the manual has sections of whole pages
mkdirSync(join(DOCS, 'assets', 'search'), { recursive: true });
for (const lang of LANGS) {
  const entries = [...siteEntries(lang), ...manualEntries(lang), ...simulatorEntries(lang), ...apiEntries()]
    .filter((e) => e.t)
    .map((e) => ({ ...e, x: e.x.length > LIMIT ? e.x.slice(0, LIMIT) : e.x }));
  const count = {};
  for (const e of entries) count[e.s] = (count[e.s] || 0) + 1;
  for (const s of ['site', 'manual', 'simulator', 'api']) {
    if (!count[s]) throw new Error(`no entry from ${s} in ${lang}`);
  }
  const index = { version, lang, entries };
  const target = join(DOCS, 'assets', 'search', `${lang}.json`);
  writeFileSync(target, JSON.stringify(index) + '\n');
  const size = Math.round(statSync(target).size / 1024);
  console.log(`${relative(ROOT, target)}: ${entries.length} entries (${Object.entries(count).map(([k, v]) => `${k} ${v}`).join(', ')}), ${size} KB`);
}
