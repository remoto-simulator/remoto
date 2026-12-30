// Builds the page of the validity matrix of the site: docs/guide/validity/ and
// docs/guide/pt/validity/.
//
//   node scripts/validity-page.mjs [--version X.Y.Z] [--check]
//
// The matrix is written in one place, the section "The validity matrix" of MODEL-NOTES.md, and this
// page is that section made readable: one block per row instead of a table of eight columns, a
// filter by status, by origin and by text, and the record of each row linked to where it is (a section of the
// model notes, in the file of its theme in docs/model-notes/; an issue; a file). Each row has an address of its own in the page (#row- and its
// measure), which is where the unified search sends who looks for it. After the rows come the works
// they cite, in full, from the list "References of the matrix" of the same section, and each citation
// of a row is a link to its reference. Nothing of the matrix is typed here; a page edited by hand is
// overwritten at the next release.
//
//   --version  the release the page is built for: its links go to the tag vX.Y.Z, so the text they
//              open is that of the version online. Without it they go to master.
//   --check    builds the two pages and writes nothing: it fails where the release would (a row
//              out of shape, a section or a test named that does not exist, a paragraph of the
//              opening without its Portuguese, a row the search index would not read back, a work
//              cited without its reference or a reference that no row cites). The CI
//              runs it on every push; ValidityMatrixTest says the rules of the matrix in the Maven
//              build.
//
// The release does this by itself (scripts/deploy.sh), before the search index, which reads the
// page and gives each row its entry (scripts/validity-rows.mjs says how a row is written, for both).
// The rows stay in English in both pages; the Portuguese of the opening and of the names of
// the columns is in scripts/validity-page-pt.json. The top bar, the bar of the guide and the
// footer are taken from the glossary of each language, so they follow the site.

import { existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join, relative, sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import { FOLDER, NOTES, plain, sections, slug } from './model-notes.mjs';
import { matrixRows, rowIds, rowsWritten } from './validity-rows.mjs';

const ROOT = dirname(dirname(fileURLToPath(import.meta.url)));
const DOCS = join(ROOT, 'docs');
const args = process.argv.slice(2);
const option = (name, fallback) => {
  const i = args.indexOf(name);
  return i < 0 ? fallback : args[i + 1];
};
const version = option('--version', '');
const check = args.includes('--check');

const REPO = 'https://github.com/remoto-simulator/remoto';
const REF = version ? 'v' + version : 'master';
const BLOB = `${REPO}/blob/${REF}/`;
const TITLE = 'The validity matrix';
const COLUMNS = ['Measure', 'Scenario', 'Reference (licence)', 'Result: ReMoto against the reference',
  'Condition', 'Status', 'Origin', 'Record'];
const [MEASURE, , REFERENCE, RESULT, , STATUS, ORIGIN, RECORD] = COLUMNS.keys();
const STATUSES = ['reproduces', 'does not reproduce', 'open', 'absent', 'not checked'];
const ORIGINS = ['chosen', 'source already used', 'only compared'];
const NO_ORIGIN = '—'; // a row with no comparison

function fail(message) {
  console.error('validity-page: ' + message);
  process.exit(1);
}

const read = (file) => readFileSync(file, 'utf8').replace(/\r\n/g, '\n');

// ---------------------------------------------------------------- the section of MODEL-NOTES.md

const notes = read(join(ROOT, NOTES)).split('\n');
const first = notes.indexOf('## ' + TITLE);
if (first < 0) fail(`${NOTES} has no section "## ${TITLE}"`);
let last = first + 1;
while (last < notes.length && !/^## /.test(notes[last])) last++;
const section = notes.slice(first + 1, last);

const tableAt = section.findIndex((line) => line.startsWith('|'));
if (tableAt < 0) fail('the section of the matrix has no table');
let tableEnd = tableAt;
while (tableEnd < section.length && section[tableEnd].startsWith('|')) tableEnd++;

/** The paragraphs and the lists of a stretch of Markdown, each with its line breaks made into spaces. */
function blocks(lines) {
  const out = [];
  let paragraph = null;
  let list = null;
  const close = () => {
    if (paragraph) out.push({ type: 'p', text: paragraph.join(' ') });
    paragraph = null;
  };
  for (const raw of lines) {
    const line = raw.trimEnd();
    if (!line.trim()) {
      close();
      list = null;
      continue;
    }
    const item = line.match(/^- (.*)$/);
    if (item) {
      close();
      if (!list) {
        list = { type: 'ul', items: [] };
        out.push(list);
      }
      list.items.push(item[1].trim());
    } else if (list && /^\s+\S/.test(line)) {
      list.items[list.items.length - 1] += ' ' + line.trim();
    } else {
      list = null;
      (paragraph ||= []).push(line.trim());
    }
  }
  close();
  return out;
}

const REFERENCES = '### References of the matrix';
const referencesAt = section.indexOf(REFERENCES);
if (referencesAt < tableEnd) fail(`the section of the matrix has no "${REFERENCES}" after its table`);
const opening = blocks(section.slice(0, tableAt));
const closing = blocks(section.slice(tableEnd, referencesAt));

function cellsOf(line, where) {
  const text = line.trim();
  if (!text.startsWith('|') || !text.endsWith('|')) fail(`${where} does not start and end with |`);
  return text.slice(1, -1).split('|').map((cell) => cell.trim());
}

const table = section.slice(tableAt, tableEnd);
const header = cellsOf(table[0], 'the header of the matrix');
if (header.join('|') !== COLUMNS.join('|')) {
  fail(`the columns of the matrix are no longer ${COLUMNS.join(' | ')}: they are ${header.join(' | ')}`);
}
if (!/^\|(\s*:?-+:?\s*\|)+$/.test((table[1] || '').trim())) fail('the second line of the table is not its rule');

/**
 * The statuses a cell names: one of the five at the start of the cell or of a clause of it, a
 * clause starting after a semicolon or a colon outside parentheses. "reproduces (10 and 30%); does
 * not reproduce (50%)" names two; "open data" in the middle of a sentence names none.
 */
function statusesOf(cell) {
  const text = cell.replace(/`[^`]*`/g, 'x');
  const found = [];
  let depth = 0;
  let start = true;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (start) {
      if (c === ' ') continue;
      const rest = text.slice(i);
      const status = STATUSES.find((s) => rest.startsWith(s) && named(s, rest.slice(s.length)));
      if (status && !found.includes(status)) found.push(status);
      start = false;
    }
    if (c === '(') depth++;
    else if (c === ')') depth = Math.max(0, depth - 1);
    else if (depth === 0 && (c === ';' || c === ':')) start = true;
  }
  return found;
}

/**
 * Whether what comes after the word makes it a status. "open" and "absent" are words of a sentence
 * too ("open data"), so they count only when they end the clause or are followed by a parenthesis;
 * the other three count before anything that is not a letter.
 */
function named(status, after) {
  if (status === 'open' || status === 'absent') return /^($|[:;,]| \()/.test(after);
  return !/^[a-z]/i.test(after);
}

/**
 * The origins of a cell, each with what it says of it in parentheses: "chosen (A22, by its `gKQ`); source
 * already used (A12)". Unlike the status, the cell holds nothing else, so null is a cell out of shape;
 * a row with no comparison has none.
 */
function originsOf(cell) {
  if (cell === NO_ORIGIN) return [];
  const clauses = [''];
  let depth = 0;
  for (const c of cell) {
    if (c === '(') depth++;
    if (c === ')') depth--;
    if (c === ';' && depth === 0) clauses.push('');
    else clauses[clauses.length - 1] += c;
  }
  const found = clauses.map((clause) => clause.trim().match(/^([a-z ]+?)(?: \((.+)\))?$/)).map((m) => m && { origin: m[1], note: m[2] ?? '' });
  const names = found.map((one) => one?.origin);
  return names.every((name, i) => ORIGINS.includes(name) && names.indexOf(name) === i) ? found : null;
}

let testClasses = null;

/** The test classes of the repository, by name: what a record such as `FWaveTest` has to be one of. */
function tests() {
  if (testClasses) return testClasses;
  testClasses = new Set();
  for (const module of readdirSync(ROOT, { withFileTypes: true })) {
    const dir = join(ROOT, module.name, 'src', 'test', 'java');
    if (!module.isDirectory() || !existsSync(dir)) continue;
    for (const file of readdirSync(dir, { recursive: true })) {
      const name = String(file).split(/[\\/]/).pop();
      if (name.endsWith('.java')) testClasses.add(name.slice(0, -5));
    }
  }
  return testClasses;
}

const rows = table.slice(2).map((line, i) => {
  const where = `row ${i + 1} of the matrix`;
  const cells = cellsOf(line, where);
  if (cells.length !== COLUMNS.length) {
    fail(`${where} has ${cells.length} columns, not ${COLUMNS.length}: ${cells[0].slice(0, 70)}`);
  }
  for (const [c, cell] of cells.entries()) {
    if ((cell.match(/`/g) || []).length % 2) fail(`${where}, column ${COLUMNS[c]}: a code mark is not closed`);
  }
  if (!cells[MEASURE]) fail(`${where} has no measure`);
  const statuses = statusesOf(cells[STATUS]);
  if (!statuses.length) {
    fail(`${where}: its status names none of ${STATUSES.join(', ')} at the start of a clause: ${cells[STATUS].slice(0, 90)}`);
  }
  const origins = originsOf(cells[ORIGIN]);
  if (!origins) {
    fail(`${where}: its origin is ${ORIGINS.join(', ')}, each once, after ; and with what it is of in parentheses, or "${NO_ORIGIN}": ${cells[ORIGIN].slice(0, 90)}`);
  }
  const compared = cells[REFERENCE] !== '—' && statuses.join() !== 'not checked';
  if (compared !== origins.length > 0) {
    fail(`${where}: a row has an origin when it compares the model with a reference, and "${NO_ORIGIN}" when it does not: ${cells[ORIGIN].slice(0, 90)}`);
  }
  // the record says where the numbers are: a section of the model notes, an issue, a test or a file
  const record = cells[RECORD];
  if (!/\bsections? \d/.test(record) && !/\bissues? #\d/.test(record) && !/`[^`]+`/.test(record)) {
    fail(`${where}: its record names no section of the model notes, no issue, no test and no file: ${record.slice(0, 90) || '(empty)'}`);
  }
  for (const [, name] of record.matchAll(/`([A-Z][A-Za-z0-9]*Test)`/g)) {
    if (!tests().has(name)) fail(`${where}: its record names the test ${name}, which is not a test class of the repository`);
  }
  return { cells, statuses, origins, where };
});
if (!rows.length) fail('the matrix has no row');
// the address of each row in the page, which the search links to
for (const [i, id] of rowIds(rows.map((row) => plain(row.cells[MEASURE]))).entries()) {
  if (!id) fail(`${rows[i].where}: its measure has no letter and no digit to make its address of`);
  rows[i].id = id;
}

// ---------------------------------------------------------------- the works the rows cite

const escaped = (text) => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

/**
 * How the rows cite a work: "Blum et al. (2017)" is also "Blum et al., 2017" and "Blum et al. (2017;".
 * A name with no year in parentheses at its end is cited as it is written.
 */
function citation(name) {
  const m = name.match(/^(.+) \((\d{4}[a-z]?)((?:, [A-Z]+)?)\)$/);
  return m ? `${escaped(m[1])}(?: \\(${m[2]}${m[3]}(?![a-z0-9])\\)?|, ${m[2]}${m[3]}(?![a-z0-9]))` : escaped(name);
}

// An item of the list: **the work** (what the rows call it, where it is not that): the reference in full
const works = blocks(section.slice(referencesAt + 1)).filter((block) => block.type === 'ul').flatMap((block) => block.items)
  .map((text) => {
    const m = text.match(/^\*\*([^*]+)\*\*(?: \((.+?)\))?: (.+)$/) ?? fail(`a reference of the matrix is not "- **Author (year)**: ...": ${text.slice(0, 90)}`);
    const [, name, called, full] = m;
    if (!/\]\([a-z]+:/.test(full)) fail(`the reference ${name} of the matrix has no link to the work`);
    const id = 'ref-' + rowIds([name])[0].slice('row-'.length);
    return { id, name, called, full, cited: 0 };
  });
if (!works.length) fail(`"${REFERENCES}" has no reference`);

// a work is cited by its name and, where it has them, by the words the list gives in parentheses
const bySize = [...new Set(works.flatMap((work) => [work.name, work.called ?? work.name]))].sort((a, b) => b.length - a.length);
const CITED = new RegExp(`(${bySize.map(citation).join('|')})`);
const calledBy = bySize.map((name) => ({
  pattern: new RegExp(`^${citation(name)}$`), found: works.filter((work) => work.name === name || work.called === name),
}));

/** The works a piece of a row cites, when all of it is a citation: more than one where the words stand for several. */
const worksOf = (piece) => calledBy.find(({ pattern }) => pattern.test(piece))?.found ?? [];

for (const { cells, where } of rows) {
  const left = cells.join(' | ').replace(/`[^`]*`/g, 'x').split(CITED).map((piece) => {
    const found = worksOf(piece);
    for (const work of found) work.cited++;
    return found.length ? 'x' : piece;
  }).join('');
  // what is left that reads as a citation: a name and a year, or an "et al." of no work of the list
  const missing = left.match(/\p{Lu}[\p{L}'’-]+(?: et al\.)?(?:, | \()(?:19|20)\d\d(?![\d-])/u)?.[0]
    ?? [...left.matchAll(/\p{Lu}[\p{L}'’-]+ et al\b/gu)].map(([name]) => name).find((name) => !works.some((work) => work.name.includes(name)));
  if (missing) fail(`${where} cites "${missing}", which is not in "${REFERENCES}" of ${NOTES}`);
}
for (const { name, called, cited } of works) {
  if (!cited) fail(`no row of the matrix cites the reference ${name}${called ? ` as "${called}"` : ''}: take it out of "${REFERENCES}"`);
}

// ---------------------------------------------------------------- the sections the records name

const anchors = new Map(); // the number of a section ("15", "15.2") to its file and its anchor there
for (const { number, file, anchor } of sections()) {
  if (!anchors.has(number)) anchors.set(number, `${file}#${anchor}`);
}
const anchorOfTheMatrix = slug(TITLE);

// ---------------------------------------------------------------- Markdown of a cell into HTML

const esc = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

/** A link that leaves the site opens in a new tab (ExternalLinksTest). */
const out = (href, html) => `<a href="${esc(href)}" target="_blank" rel="noopener">${html}</a>`;

const TOKEN = new RegExp([
  '\\[([^\\]]+)\\]\\(([^)\\s]+)\\)', // 1, 2: a Markdown link
  '\\*\\*([^*]+)\\*\\*', // 3: bold
  '\\b(sections?) (\\d+(?:\\.\\d+)*(?:(?:, | and )\\d+(?:\\.\\d+)*)*)', // 4, 5: sections of the model notes
  '\\b(issues?) (#\\d+(?:(?:, | and )#\\d+)*)', // 6, 7: issues
].join('|'), 'g');

function sectionUrl(number, where) {
  const place = anchors.get(number);
  if (!place) fail(`${where} names section ${number}, which is not a heading of the files of ${FOLDER}/`);
  return BLOB + place;
}

/** The text outside the code marks: escaped, with its links, and with the sections and the issues it names linked. */
function prose(markdown, where) {
  let html = '';
  let at = 0;
  for (const m of markdown.matchAll(TOKEN)) {
    html += esc(markdown.slice(at, m.index));
    at = m.index + m[0].length;
    if (m[1] !== undefined) {
      html += out(/^[a-z]+:/i.test(m[2]) ? m[2] : BLOB + m[2], esc(m[1]));
    } else if (m[3] !== undefined) {
      html += `<strong>${esc(m[3])}</strong>`;
    } else if (m[4] !== undefined) {
      html += m[4] + ' ' + m[5].replace(/\d+(?:\.\d+)*/g, (n) => out(sectionUrl(n, where), n));
    } else {
      html += m[6] + ' ' + m[7].replace(/#(\d+)/g, (all, n) => out(`${REPO}/issues/${n}`, all));
    }
  }
  return html + esc(markdown.slice(at));
}

/** A cell or a paragraph: code between its marks, a file of the root of the repository linked to it. */
function inline(markdown, where) {
  return markdown.split(/(`[^`]*`)/).map((part) => {
    if (part.length >= 2 && part.startsWith('`') && part.endsWith('`')) {
      const code = part.slice(1, -1);
      const html = `<code>${esc(code)}</code>`;
      return /^[A-Z][A-Za-z-]*\.md$/.test(code) && existsSync(join(ROOT, code)) ? out(BLOB + code, html) : html;
    }
    return prose(part, where);
  }).join('');
}

/** A cell of a row: as inline(), and each citation of one work linked to its reference in the page. */
function cited(markdown, where) {
  return markdown.split(/(`[^`]*`)/).map((part) => (part.startsWith('`') ? inline(part, where)
    : part.split(CITED).map((piece) => {
      const found = worksOf(piece);
      return found.length === 1 ? `<a class="vm-cite" href="#${found[0].id}">${esc(piece)}</a>` : prose(piece, where);
    }).join(''))).join('');
}

// ---------------------------------------------------------------- the words of each language

const pt = JSON.parse(read(join(ROOT, 'scripts', 'validity-page-pt.json')));

const WORDS = {
  en: {
    lang: 'en', locale: 'en', other: 'pt_BR',
    title: 'ReMoto 4 validity matrix',
    description: (n) => `What ReMoto 4 reproduces and what it does not: ${n} comparisons with data from people and `
      + 'animals and with published values, each with its reference, its result, the condition of the measure and its status.',
    ogDescription: 'One row per measure: the data the model was checked against, the result, the condition of the '
      + 'measure and its status, the measures that do not reproduce among them.',
    skip: 'Skip to content',
    eyebrow: ['Guide', 'Validity matrix'],
    h1: 'What ReMoto reproduces, <span class="hl">and what it does not</span>.',
    lede: 'One row per measure: the data the model was checked against, the result, the condition of the measure and '
      + 'where the comparison is recorded. The measures that do not reproduce are here with the others.',
    toMatrix: 'Go to the matrix', scenarios: 'The scenarios', models: 'The models inside',
    simulator: 'Open the simulator', simulatorHref: 'simulator/en/',
    onThisPage: 'On this page',
    index: { reading: 'How to read it', matrix: 'The matrix', references: 'References', source: 'Where it is written' },
    rail: { reading: 'Reading', matrix: 'Matrix', references: 'References', source: 'Source' },
    h2: {
      reading: 'How to read a row', matrix: 'The matrix, row by row', references: 'The works the rows cite, in full',
      source: 'Written in one place',
    },
    rowsInEnglish: '',
    references: (n) => `The ${n} works the rows cite, in the order of their authors. A citation in a row is a link to its `
      + 'reference here, and <i>Data</i> is the open data set the comparison used.',
    called: 'In the rows:',
    reference: (text) => text,
    filter: 'Filter the matrix',
    statusLegend: 'Status',
    statusHint: 'A row with more than one status is under each of them.',
    originLegend: 'Origin',
    originHint: 'What the data had already served for. With a status marked too, a row has to have both.',
    textLabel: 'Text in the row',
    textHint: 'A muscle, a scenario, a reference: every word has to be in the row.',
    count: '{n} of {total} rows',
    clear: 'Clear the filter',
    none: 'No row has all of that. Clear the filter to see the whole matrix again.',
    column: (name) => name,
    status: (name) => name,
    origin: (name) => name,
    source: (section, branch, contributing) => [
      version
        ? `This page is built from the section ${section} of <code>${NOTES}</code> as it is in version ${esc(version)}, `
          + 'the one of this site, and is built again at each release. Nothing in it is typed by hand.'
        : `This page is built from the section ${section} of <code>${NOTES}</code> on the development branch, and is `
          + 'built again at each release. Nothing in it is typed by hand.',
      `A comparison made after the release is already in ${branch}, where each one adds or updates a row `
        + `(${contributing}).`,
      `The record of a row is where its numbers and its engine are: a section of the model notes, an issue or a test.`,
    ],
    theSection: 'The validity matrix',
    theBranch: 'the matrix of the development branch',
  },
  pt: {
    lang: 'pt-BR', locale: 'pt_BR', other: 'en',
    title: 'Matriz de validade do ReMoto 4',
    description: (n) => `O que o ReMoto 4 reproduz e o que não reproduz: ${n} comparações com dados de pessoas e de `
      + 'animais e com valores publicados, cada uma com a referência, o resultado, a condição da medida e o status.',
    ogDescription: 'Uma linha por medida: os dados com que o modelo foi conferido, o resultado, a condição da medida '
      + 'e o status, inclusive as medidas que não reproduzem.',
    skip: 'Ir para o conteúdo',
    eyebrow: ['Guia', 'Matriz de validade'],
    h1: 'O que o ReMoto reproduz, <span class="hl">e o que não reproduz</span>.',
    lede: 'Uma linha por medida: os dados com que o modelo foi conferido, o resultado, a condição da medida e onde a '
      + 'comparação está registrada. As medidas que não reproduzem estão aqui com as outras.',
    toMatrix: 'Ir para a matriz', scenarios: 'Os cenários', models: 'Os modelos por dentro',
    simulator: 'Abrir o simulador', simulatorHref: 'simulator/pt/',
    onThisPage: 'Nesta página',
    index: { reading: 'Como ler', matrix: 'A matriz', references: 'Referências', source: 'Onde ela é escrita' },
    rail: { reading: 'Leitura', matrix: 'Matriz', references: 'Referências', source: 'Fonte' },
    h2: {
      reading: 'Como ler uma linha', matrix: 'A matriz, linha por linha', references: 'Os trabalhos que as linhas citam, por extenso',
      source: 'Escrita num lugar só',
    },
    references: (n) => `Os ${n} trabalhos que as linhas citam, na ordem dos autores. Cada citação de uma linha é um link para a `
      + 'referência dela aqui, e <i>Dados</i> é o conjunto de dados abertos que a comparação usou.',
    called: 'Nas linhas:',
    reference: (text) => Object.entries(pt.references).reduce((all, [english, mine]) => all.replace(english, mine), text),
    rowsInEnglish: `As linhas da matriz estão em inglês, como no <code>${NOTES}</code>, onde ela é escrita. Os nomes `
      + 'dos campos, dos status e das origens estão em português; o texto do status e o da origem, em inglês, vêm ao lado.',
    filter: 'Filtrar a matriz',
    statusLegend: 'Status',
    statusHint: 'Uma linha com mais de um status aparece em cada um deles.',
    originLegend: 'Origem',
    originHint: 'Para que os dados já tinham servido. Com um status marcado também, a linha tem de ter os dois.',
    textLabel: 'Texto na linha',
    textHint: 'Um músculo, um cenário, uma referência, em inglês: toda palavra tem de estar na linha.',
    count: '{n} de {total} linhas',
    clear: 'Limpar o filtro',
    none: 'Nenhuma linha tem tudo isso. Limpe o filtro para ver a matriz inteira.',
    column: (name) => pt.columns[name] ?? fail(`scripts/validity-page-pt.json has no name for the column "${name}"`),
    status: (name) => pt.statuses[name] ?? fail(`scripts/validity-page-pt.json has no name for the status "${name}"`),
    origin: (name) => pt.origins[name] ?? fail(`scripts/validity-page-pt.json has no name for the origin "${name}"`),
    source: (section, branch, contributing) => [
      version
        ? `Esta página é montada a partir da seção ${section} do <code>${NOTES}</code> como ela está na versão `
          + `${esc(version)}, a deste site, e é montada de novo a cada lançamento. Nada nela é digitado à mão.`
        : `Esta página é montada a partir da seção ${section} do <code>${NOTES}</code> no ramo de desenvolvimento, e é `
          + 'montada de novo a cada lançamento. Nada nela é digitado à mão.',
      `Uma comparação feita depois do lançamento já está na ${branch}, onde cada uma acrescenta ou atualiza uma `
        + `linha (${contributing}).`,
      `O registro de uma linha é onde estão os números e o motor dela: uma seção das notas do modelo, uma issue `
        + 'ou um teste.',
    ],
    theSection: 'The validity matrix',
    theBranch: 'matriz do ramo de desenvolvimento',
  },
};

// ---------------------------------------------------------------- the page

const key = (status) => status.replace(/ /g, '-');

const badge = (status, words) => `<span class="vm-st vm-st-${key(status)}">${esc(words.status(status))}</span>`;

const originMark = (origin, words) => `<span class="vm-or vm-or-${key(origin)}">${esc(words.origin(origin))}</span>`;

/** A paragraph or an item of the opening in the language of the page. */
function said(text, lang) {
  if (lang === 'en') return text;
  return pt.opening[text]
    ?? fail(`scripts/validity-page-pt.json has no Portuguese for this paragraph of the matrix: ${text.slice(0, 90)}`);
}

/** An item of a list that defines a status or an origin (**open**: ...) starts with its mark. */
function item(text, lang, words) {
  const definition = text.match(/^\*\*([^*]+)\*\*: ([\s\S]*)$/);
  const mine = said(text, lang).match(/^\*\*([^*]+)\*\*: ([\s\S]*)$/);
  const mark = STATUSES.includes(definition?.[1]) ? badge : ORIGINS.includes(definition?.[1]) ? originMark : null;
  if (mark && mine) {
    const english = lang === 'en' ? '' : ` <span class="vm-en" lang="en">(${esc(definition[1])})</span>`;
    return `${mark(definition[1], words)}${english} ${inline(mine[2], 'the opening of the matrix')}`;
  }
  return inline(said(text, lang), 'the opening of the matrix');
}

function prosed(list, lang, words, pad) {
  return list.map((block) => {
    if (block.type === 'p') return `${pad}<p>${inline(said(block.text, lang), 'the opening of the matrix')}</p>`;
    const items = block.items.map((text) => `${pad}  <li>${item(text, lang, words)}</li>`).join('\n');
    return `${pad}<ul class="vm-legend">\n${items}\n${pad}</ul>`;
  }).join('\n');
}

function rowHtml(row, lang, words) {
  const english = lang === 'en' ? '' : ' lang="en"';
  const cell = (c) => cited(row.cells[c], row.where);
  const bare = row.statuses.length === 1 && row.cells[STATUS] === row.statuses[0];
  const status = row.statuses.map((s) => badge(s, words)).join('')
    + (bare && lang === 'en' ? '' : ` <span class="vm-st-text"${english}>${cell(STATUS)}</span>`);
  const fields = COLUMNS.map((name, c) => {
    if (c === MEASURE || c === STATUS || c === ORIGIN || !row.cells[c]) return '';
    const result = c === RESULT ? ' class="vm-result"' : '';
    return `              <div${result}><dt>${esc(words.column(name))}</dt><dd${english}>${cell(c)}</dd></div>`;
  }).filter(Boolean).join('\n');
  const origin = row.origins.map(({ origin: name, note }) => originMark(name, words)
    + (note ? ` <span class="vm-or-text"${english}>${cited(note, row.where)}</span>` : '')).join(' ');
  return [
    `          <li class="vm-row" id="${row.id}" data-status="${row.statuses.map(key).join(' ')}" data-origin="${row.origins.map((one) => key(one.origin)).join(' ')}">`,
    `            <p class="vm-measure"${english}>${cell(MEASURE)}</p>`,
    `            <p class="vm-status">${status}</p>`,
    ...(origin ? [`            <p class="vm-origin"><b>${esc(words.column(COLUMNS[ORIGIN]))}</b> ${origin}</p>`] : []),
    '            <dl class="vm-fields">',
    fields,
    '            </dl>',
    '          </li>',
  ].join('\n');
}

/** A reference: the name the rows cite, then the work in full, with the title of the journal in italics. */
function workHtml({ id, name, called, full }, words) {
  const text = words.reference(full).split(/\*([^*]+)\*/).map((part, i) => (i % 2 ? `<i>${esc(part)}</i>` : prose(part, name))).join('');
  const as = called ? ` <span class="vm-ref-as">${esc(words.called)} <span lang="en">${esc(called)}</span></span>` : '';
  return `          <li id="${id}"><b>${esc(name)}</b>${as} <span class="vm-ref">${text}</span></li>`;
}

/** The top bar, the bar of the guide and the footer of the glossary of the language, made this page's. */
function chrome(lang) {
  const file = lang === 'pt' ? join(DOCS, 'guide', 'pt', 'glossary', 'index.html') : join(DOCS, 'guide', 'glossary', 'index.html');
  const name = relative(ROOT, file).replace(/\\/g, '/');
  const html = read(file);
  const block = (pattern, what) => (html.match(pattern) || [fail(`${name} has no ${what} to take`)])[0];
  const top = block(/<header class="top">[\s\S]*?<\/header>/, 'top bar').replaceAll('glossary/', 'validity/');
  if (!top.includes('validity/')) fail(`the top bar of ${name} has no link to the other language`);
  const link = '<a href="../validity/">';
  const bar = block(/<nav class="secoes"[^>]*>[\s\S]*?<\/nav>/, 'bar of the guide').replace(' aria-current="page"', '');
  if (!bar.includes(link)) fail(`the bar of the guide in ${name} has no link to ../validity/`);
  return {
    top,
    bar: bar.replace(link, '<a href="../validity/" aria-current="page">'),
    footer: block(/<footer>[\s\S]*?<\/footer>/, 'footer'),
  };
}

function page(lang) {
  const words = WORDS[lang];
  const up = lang === 'pt' ? '../../../' : '../../'; // to the root of the site
  const otherPage = lang === 'pt' ? '../../validity/' : '../pt/validity/';
  const alternates = lang === 'pt'
    ? ['<link rel="alternate" hreflang="pt-BR" href="./">', `<link rel="alternate" hreflang="en" href="${otherPage}">`,
      `<link rel="alternate" hreflang="x-default" href="${otherPage}">`]
    : ['<link rel="alternate" hreflang="en" href="./">', `<link rel="alternate" hreflang="pt-BR" href="${otherPage}">`,
      '<link rel="alternate" hreflang="x-default" href="./">'];
  const { top, bar, footer } = chrome(lang);
  const counts = STATUSES.map((s) => [s, rows.filter((row) => row.statuses.includes(s)).length]);
  const boxes = counts.map(([s, n]) => '              <label><input type="checkbox" name="status" value="'
    + `${key(s)}">${badge(s, words)}<span class="vm-n">${n}</span></label>`).join('\n');
  const originBoxes = ORIGINS.map((o) => '              <label><input type="checkbox" name="origin" value="'
    + `${key(o)}">${originMark(o, words)}<span class="vm-n">${rows.filter((row) => row.origins.some((one) => one.origin === o)).length}</span></label>`).join('\n');
  const inNotes = `${BLOB}${NOTES}#${anchorOfTheMatrix}`;
  const source = words.source(
    out(inNotes, `<i lang="en">${esc(words.theSection)}</i>`),
    out(`${REPO}/blob/master/${NOTES}#${anchorOfTheMatrix}`, esc(words.theBranch)),
    out(`${BLOB}CONTRIBUTING.md`, '<code>CONTRIBUTING.md</code>'),
  ).map((p) => `          <p>${p}</p>`).join('\n');
  const part = (id, n, body) => `    <section class="sec" id="${id}">
      <div class="sec-no"><b>${n}</b>${esc(words.rail[id])}</div>
      <div class="sec-body">
        <h2>${esc(words.h2[id])}</h2>
${body}
      </div>
    </section>`;

  return `<!DOCTYPE html>
<html lang="${words.lang}">

<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>${esc(words.title)}</title>
  <meta name="description"
    content="${esc(words.description(rows.length))}">
  <meta name="theme-color" content="#1f5f99">
  <meta property="og:title" content="${esc(words.title)}">
  <meta property="og:description"
    content="${esc(words.ogDescription)}">
  <meta property="og:type" content="article">
  <meta property="og:locale" content="${words.locale}">
  <meta property="og:locale:alternate" content="${words.other}">
  <link rel="canonical" href="./">
  ${alternates.join('\n  ')}
  <link rel="icon" href="${up}favicon.ico" sizes="any">
  <link rel="icon" href="${up}assets/remoto-icon.svg" type="image/svg+xml">
  <link rel="apple-touch-icon" href="${up}assets/apple-touch-icon.png">
  <link rel="stylesheet" href="${up}assets/site.css">
  <link rel="stylesheet" href="${up}assets/validity.css">
  <!-- This page is built by scripts/validity-page.mjs from the section "${TITLE}" of ${NOTES}
       (${REF}). Do not edit it by hand: the next release writes it again. -->
  <script src="${up}assets/site.js" defer></script>
  <!-- the filter of the matrix; without it every row is shown -->
  <script src="${up}assets/validity.js" defer></script>
  <!-- the language the page opens in (assets/lang.js) -->
  <script src="${up}assets/lang.js" data-here="${lang}" data-other="${otherPage}"></script>
</head>

<body id="top">
  <a class="skip" href="#reading">${esc(words.skip)}</a>

  ${top}
  ${bar}

  <div class="hero">
    <div class="hero-in">
      <p class="eyebrow">
        <svg width="92" height="22" viewBox="0 0 92 22" aria-hidden="true">
          <path class="trace" d="M1 14H34L39 2 45 20 49 14H91" fill="none" stroke="#1f5f99" stroke-width="2"
            stroke-linecap="round" stroke-linejoin="round" />
        </svg>
        <span>${esc(words.eyebrow[0])} &middot; </span><span>${esc(words.eyebrow[1])}</span>
      </p>
      <h1>${words.h1}</h1>
      <p class="lede">${esc(words.lede)}</p>
      <p class="cta">
        <a class="btn primary" href="#matrix">${esc(words.toMatrix)}</a>
        <a class="btn" href="../scenarios/">${esc(words.scenarios)}</a>
      </p>
    </div>
  </div>

  <nav class="indice" aria-label="${esc(words.onThisPage)}">
    <b>${esc(words.onThisPage)}</b>
    <span>
      <a href="#reading">${esc(words.index.reading)}</a>
      <a href="#matrix">${esc(words.index.matrix)}</a>
      <a href="#references">${esc(words.index.references)}</a>
      <a href="#source">${esc(words.index.source)}</a>
    </span>
  </nav>
  <main>

${part('reading', 1, `        <div class="prose">
${prosed(opening, lang, words, '          ')}${words.rowsInEnglish ? `\n          <p>${words.rowsInEnglish}</p>` : ''}
        </div>`)}

${part('matrix', 2, `        <form class="vm-filter" id="vm-filter" aria-label="${esc(words.filter)}" data-count="${esc(words.count)}" hidden>
          <fieldset>
            <legend>${esc(words.statusLegend)}</legend>
            <div class="vm-statuses">
${boxes}
            </div>
            <p class="vm-hint">${esc(words.statusHint)}</p>
          </fieldset>
          <fieldset>
            <legend>${esc(words.originLegend)}</legend>
            <div class="vm-statuses">
${originBoxes}
            </div>
            <p class="vm-hint">${esc(words.originHint)}</p>
          </fieldset>
          <div class="vm-text">
            <label for="vm-q">${esc(words.textLabel)}</label>
            <input type="search" id="vm-q" name="q" autocomplete="off" spellcheck="false" aria-describedby="vm-q-hint">
            <p class="vm-hint" id="vm-q-hint">${esc(words.textHint)}</p>
          </div>
          <div class="vm-foot">
            <p class="vm-count" id="vm-count" role="status"></p>
            <button type="reset" class="vm-clear">${esc(words.clear)}</button>
          </div>
        </form>
        <p class="vm-none" id="vm-none" hidden>${esc(words.none)}</p>
        <ul class="vm-rows" id="vm-rows">
${rows.map((row) => rowHtml(row, lang, words)).join('\n')}
        </ul>${closing.length ? `\n        <div class="prose mt-16">\n${prosed(closing, lang, words, '          ')}\n        </div>` : ''}`)}

${part('references', 3, `        <div class="prose">
          <p>${words.references(works.length)}</p>
        </div>
        <ul class="vm-refs">
${works.map((work) => workHtml(work, words)).join('\n')}
        </ul>`)}

${part('source', 4, `        <div class="prose">
${source}
        </div>
        <ul class="links mt-16">
          <li><a class="btn primary" href="../scenarios/">${esc(words.scenarios)}</a></li>
          <li><a class="btn" href="../models/">${esc(words.models)}</a></li>
          <li><a class="btn" href="${up}${words.simulatorHref}">${esc(words.simulator)}</a></li>
        </ul>`)}

  </main>

  ${footer}
</body>

</html>
`;
}

// ---------------------------------------------------------------- out

const pages = { en: join(DOCS, 'guide', 'validity', 'index.html'), pt: join(DOCS, 'guide', 'pt', 'validity', 'index.html') };
const built = Object.fromEntries(Object.keys(pages).map((lang) => [lang, page(lang)]));
// The search index reads the rows back from the page, each to its own entry: what it will find is
// read here first, so a row it would lose stops this script and not the search of the release.
for (const [lang, html] of Object.entries(built)) {
  const name = relative(ROOT, pages[lang]).split(sep).join('/');
  const read = matrixRows(html);
  if (read.length !== rows.length || rowsWritten(html) !== rows.length) {
    fail(`${name} was written with ${rows.length} rows and ${read.length} are read back from it (scripts/validity-rows.mjs)`);
  }
  for (const [i, row] of read.entries()) {
    if (row.id !== rows[i].id || !row.measure.trim() || row.marks.length !== rows[i].statuses.length
      || row.origins.length !== rows[i].origins.length || !row.fields.length) {
      fail(`${name}: ${rows[i].where} is not read back with its address, measure, statuses, origins and fields (scripts/validity-rows.mjs)`);
    }
  }
  const ids = [...html.matchAll(/ id="([^"]*)"/g)].map(([, id]) => id);
  const twice = ids.find((id, i) => ids.indexOf(id) !== i);
  if (twice !== undefined) fail(`${name} has two places called "${twice}"`);
  const nowhere = [...html.matchAll(/ href="#([^"]*)"/g)].map(([, id]) => id).find((id) => !ids.includes(id));
  if (nowhere !== undefined) fail(`${name} links to "#${nowhere}", which is not in it`);
}
const summary = [...STATUSES.map((s) => `${s} ${rows.filter((row) => row.statuses.includes(s)).length}`),
  ...ORIGINS.map((o) => `${o} ${rows.filter((row) => row.origins.some((one) => one.origin === o)).length}`)].join(', ');
for (const [lang, file] of Object.entries(pages)) {
  if (!check) {
    mkdirSync(dirname(file), { recursive: true });
    writeFileSync(file, built[lang]);
  }
  const size = Math.round(Buffer.byteLength(built[lang]) / 1024);
  console.log(`${relative(ROOT, file)}: ${rows.length} rows (${summary}), ${works.length} references, ${size} KB, links to ${REF}${check ? ', not written' : ''}`);
}
