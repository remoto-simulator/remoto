// The model notes: where each numbered section is, and the index of MODEL-NOTES.md.
//
//   node scripts/model-notes.mjs    writes the index at the end of MODEL-NOTES.md again
//
// The notes are one file per theme in docs/model-notes/. The sections are numbered across all of
// them, in the order they were written, and a number never changes: the code, the tests and the
// scenarios cite a section by it. MODEL-NOTES.md has the validity matrix and the
// index that leads from each number to its file. Each entry of the index also has the address its
// section had when the notes were one file, so a link to MODEL-NOTES.md#22-one-run-is-a-sample...
// from before that still lands on the entry of section 2.2.
//
// Run it after a section is added or a title changes; ModelNotesTest fails until the index is that
// of the files. scripts/validity-page.mjs takes from here the address of the sections it links.

import { readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = dirname(dirname(fileURLToPath(import.meta.url)));
export const NOTES = 'MODEL-NOTES.md';
export const FOLDER = 'docs/model-notes';
const START = '<!-- index: written by scripts/model-notes.mjs -->';
const END = '<!-- end of the index -->';

/** The text of a heading as it is read: without the marks of code, of emphasis and of a link. */
export function plain(markdown) {
  return markdown
    .replace(/`([^`]*)`/g, '$1')
    .replace(/\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(/\*\*([^*]+)\*\*/g, '$1')
    .replace(/\*([^*]+)\*/g, '$1');
}

/** The anchor GitHub gives a heading: lower case, without what is not a letter, a digit, - or _. */
export function slug(title) {
  return plain(title).toLowerCase().replace(/[^\p{L}\p{M}\p{N}\p{Pc}\- ]/gu, '').replace(/ /g, '-');
}

/** The numbered headings of the files of the themes, in the order of the numbers: number, title, file and anchor. */
export function sections() {
  const found = [];
  for (const name of readdirSync(join(ROOT, FOLDER)).filter((file) => file.endsWith('.md')).sort()) {
    const seen = new Map();
    let fence = false;
    for (const line of readFileSync(join(ROOT, FOLDER, name), 'utf8').split(/\r?\n/)) {
      if (/^\s*(```|~~~)/.test(line)) fence = !fence;
      const heading = fence ? null : line.match(/^#{1,6}\s+(.*?)\s*$/);
      if (!heading) continue;
      const times = seen.get(slug(heading[1])) || 0;
      seen.set(slug(heading[1]), times + 1);
      const number = heading[1].match(/^(\d+(?:\.\d+)*)\.?\s/);
      if (!number) continue;
      const anchor = slug(heading[1]) + (times ? '-' + times : '');
      found.push({ number: number[1], title: heading[1], file: `${FOLDER}/${name}`, anchor });
    }
  }
  const parts = (section) => section.number.split('.').map(Number);
  return found.sort((a, b) => {
    const [x, y] = [parts(a), parts(b)];
    const at = x.findIndex((part, i) => part !== y[i]);
    return at < 0 ? x.length - y.length : x[at] - (y[at] ?? 0);
  });
}

/** The lines of the index: one per section, its subsections under it. */
export function index() {
  return sections().map(({ number, title, file, anchor }) => '  '.repeat(number.split('.').length - 1)
    + `- <a name="${anchor}"></a>[${title}](${file}#${anchor})`);
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const file = join(ROOT, NOTES);
  const text = readFileSync(file, 'utf8');
  const eol = text.includes('\r\n') ? '\r\n' : '\n';
  const [start, end] = [text.indexOf(START), text.indexOf(END)];
  if (start < 0 || end < start) {
    console.error(`model-notes: ${NOTES} has no index between "${START}" and "${END}"`);
    process.exit(1);
  }
  const lines = index();
  writeFileSync(file, text.slice(0, start) + [START, '', ...lines, '', ''].join(eol) + text.slice(end));
  console.log(`${NOTES}: ${lines.length} sections in the index`);
}
