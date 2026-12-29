#!/usr/bin/env node
// Checks the search box of the site and of the simulator (docs/assets/search.js, issue #259): the phrases
// between quotes, the button with the rest of a group, and that a search without quotes is as it was.
//
//   node scripts/search-test.mjs
//
// The file is written for the browser and runs here on the little of a page that it uses, with an index
// made for the cases. How the list looks, and a click of a person on it, are checked in the browser.

import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const source = readFileSync(join(dirname(fileURLToPath(import.meta.url)), '..', 'docs', 'assets', 'search.js'), 'utf8');

// ---------------------------------------------------------------- the little of a page it uses

class Node {
  constructor(tag, text = '') { Object.assign(this, { tag, text, children: [], parentNode: null, listeners: {}, attributes: {}, hidden: false, scrollTop: 0, value: '' }); }
  get classList() {
    const names = () => new Set((this.className || '').split(' ').filter(Boolean));
    const put = (set) => { this.className = [...set].join(' '); };
    return {
      add: (n) => put(names().add(n)),
      remove: (n) => { const s = names(); s.delete(n); put(s); },
      toggle: (n, on) => { const s = names(); if (on) s.add(n); else s.delete(n); put(s); },
    };
  }
  get textContent() { return this.text + this.children.map((c) => c.textContent).join(''); }
  set textContent(t) { this.children.forEach((c) => { c.parentNode = null; }); this.children = []; this.text = t; }
  appendChild(c) {
    for (const n of c.tag === '#fragment' ? c.children.splice(0) : [c]) { n.parentNode = this; this.children.push(n); }
    return c;
  }
  setAttribute(n, v) { this.attributes[n] = v; }
  removeAttribute(n) { delete this.attributes[n]; }
  addEventListener(type, f) { (this.listeners[type] ??= []).push(f); }
  contains(n) { for (; n; n = n.parentNode) if (n === this) return true; return false; }
  scrollIntoView() {}
  focus() { page.activeElement = this; }
  all(test) { return [...(test(this) ? [this] : []), ...this.children.flatMap((c) => c.all(test))]; }
  with(name) { return this.all((n) => (n.className || '').split(' ').includes(name)); }
  /** An event that goes up to the document by the path it had when it began, as in a browser. */
  fire(type, more = {}) {
    const path = [];
    for (let n = this; n; n = n.parentNode) path.push(n);
    path.push(page);
    const event = { type, target: this, preventDefault() {}, composedPath: () => path, ...more };
    path.forEach((n) => (n.listeners[type] || []).forEach((f) => f(event)));
  }
}

const page = new Node('#document');
const header = new Node('header');
const outside = new Node('main');
const listeners = {};
Object.assign(page, {
  documentElement: { lang: 'pt-BR' }, currentScript: { src: 'https://site.example/assets/search.js' }, readyState: 'complete',
  head: new Node('head'), activeElement: null,
  querySelector: (s) => (s === 'header.top, header' ? header : null),
  createElement: (tag) => new Node(tag),
  createTextNode: (t) => new Node('#text', t),
  createDocumentFragment: () => new Node('#fragment'),
});

const filler = Array.from({ length: 8 }, (_, i) => ({ s: 'site', t: `Força da fibra ${i + 1}`, c: 'Onda de força', u: `guide/${i}/`, x: 'A onda e a força.' }));
const entries = [
  { s: 'simulator', t: 'Onda F', c: 'Motoneurônios', u: 'simulator/editor/{scenario}?screen=motoneuron&lang=pt#parte-7', x: 'Referência da probabilidade' },
  { s: 'simulator', t: 'Probabilidade', c: 'Motoneurônios › ONDA F (novo)', u: 'simulator/editor/{scenario}?screen=motoneuron&lang=pt', x: '' },
  { s: 'simulator', t: 'Fadiga', c: 'Músculo', u: 'simulator/editor/{scenario}?screen=motorunit&lang=pt', x: 'A onda fica menor, e a onda força o fim.' },
  { s: 'manual', t: 'Condução', c: 'Nervo', u: 'downloads/manual.pdf#page=3', p: 3, x: 'O tibial anterior tem ondas F. A ónda f do tibial, medida em pessoas.' },
  ...filler,
];

const window = { fetch: true, addEventListener: (type, f) => { listeners[type] = f; } };
new Function('window', 'document', 'location', 'localStorage', 'fetch', source)(
  window, page, { pathname: '/', href: '' }, { getItem: () => null, setItem() {}, removeItem() {} },
  async () => ({ ok: true, json: async () => ({ entries }) }));

const box = header.children[0];
const [input, panel] = box.children;
const wait = (ms) => new Promise((done) => { setTimeout(done, ms); });

/** The titles of the results of what was typed, in the order of the list. */
async function typed(query) {
  input.value = query;
  input.fire('input');
  await wait(120);
  return titles();
}
const titles = () => panel.with('busca-titulo').map((n) => n.textContent);
const marks = () => panel.all((n) => n.tag === 'mark').map((n) => n.textContent);

// ---------------------------------------------------------------- the cases

const phrase = await typed('"onda f"');
assert.deepEqual([...phrase].sort(), ['Condução', 'Onda F', 'Probabilidade'],
  'a phrase between quotes gives only the entries that have it whole, in the title, in the place or in the text, without accents or case');
assert.equal(phrase.indexOf('Onda F') < phrase.indexOf('Probabilidade'), true, 'of the same source, the title comes before the place');
assert.deepEqual(marks().map((m) => m.toLowerCase()).sort(), ['onda f', 'onda f', 'ónda f'], 'the phrase is marked whole, wherever it was found');

assert.deepEqual(await typed('“onda f” tibial'), ['Condução'], 'the rest of what was typed is searched as words, and the curved quotes count');
assert.deepEqual(await typed('"onda fo"'), [], 'a phrase ends at the end of a word');

const without = await typed('onda f');
assert.equal(without.length > phrase.length, true, 'without quotes the words are searched one by one');
assert.deepEqual(await typed('"onda f'), without, 'a quote not closed yet gives the list of the words');
assert.deepEqual(await typed('"" onda f'), without, 'nothing between the quotes asks for nothing');

await typed('onda');
assert.equal(panel.with('busca-mais').length, 1, 'the site has more results than the list shows');
const before = titles().length;
panel.with('busca-mais')[0].fire('click');
assert.equal(panel.hidden, false, 'the button with the rest of a group keeps the list open');
assert.equal(titles().length, before + filler.length - 5, 'and shows the rest of the group');
assert.equal(panel.with('busca-mais').length, 0);

outside.parentNode = null;
outside.fire('click');
assert.equal(panel.hidden, true, 'a click outside the box closes the list');
await typed('onda');
listeners.hashchange();
assert.equal(panel.hidden, true, 'a result in the page that is open closes the list');

console.log('search.js: the phrases, the rest of a group and the search without quotes are as expected.');
