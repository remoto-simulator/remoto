#!/usr/bin/env node
// The screenshots that exist only in the user manual (scripts/docs-pdf.py), written to
// scripts/docs-pdf/img/: the page of a batch of repetitions, lote-{pt,en}.jpg, and the screen of the
// descending commands with a tract that fires imported trains, tratos-{pt,en}.jpg. The other
// screens of the manual are the ones of the quick guide (scripts/guide-screenshots.mjs).
//
//   node scripts/manual-screenshots.mjs [http://localhost:8081] [--browser=path] [--only=tratos]
//
// The server must be up. Needs only Node (>= 22) and Chrome, Chromium or Edge. Each language runs
// in a temporary browser profile, so the batch is made in an area of its own: five repetitions of
// the public scenario B1, which take a few seconds, and a copy of C9.

import { existsSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { spawn } from 'node:child_process';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const args = process.argv.slice(2);
const baseUrl = (args.find(a => !a.startsWith('--')) || 'http://localhost:8081').replace(/\/+$/, '');
const browserFlag = args.find(a => a.startsWith('--browser='))?.slice('--browser='.length);
const outDir = resolve(dirname(fileURLToPath(import.meta.url)), 'docs-pdf', 'img');

const SCENARIO = 'legacy-h-reflex-m-wave';
const REPETITIONS = 5;
const WITH_TRAINS = 'legacy-imported-spike-trains';
const VIEW_W = 1100;
const VIEW_H = 900;
const OUT_W = 800;

const sleep = ms => new Promise(r => setTimeout(r, ms));

function findBrowser() {
  const candidates = browserFlag ? [browserFlag] : [
    'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
    '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
    '/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge',
    '/usr/bin/google-chrome', '/usr/bin/chromium', '/usr/bin/chromium-browser', '/usr/bin/microsoft-edge',
  ];
  const found = candidates.find(p => existsSync(p));
  if (!found) {
    throw new Error('Chrome, Chromium or Edge not found. Pass --browser=<path>.');
  }
  return found;
}

/** The little of the Chrome DevTools Protocol the captures need. */
class Cdp {
  constructor(wsUrl) {
    this.ws = new WebSocket(wsUrl);
    this.nextId = 1;
    this.pending = new Map();
    this.ready = new Promise((ok, fail) => {
      this.ws.addEventListener('open', ok, { once: true });
      this.ws.addEventListener('error', fail, { once: true });
    });
    this.ws.addEventListener('message', event => {
      const msg = JSON.parse(event.data);
      const waiting = this.pending.get(msg.id);
      if (waiting) {
        this.pending.delete(msg.id);
        msg.error ? waiting.fail(new Error(msg.error.message)) : waiting.ok(msg.result);
      }
    });
  }

  async call(method, params = {}) {
    await this.ready;
    const id = this.nextId++;
    return new Promise((ok, fail) => {
      this.pending.set(id, { ok, fail });
      this.ws.send(JSON.stringify({ id, method, params }));
    });
  }

  async eval(expression) {
    const res = await this.call('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
    if (res.exceptionDetails) {
      throw new Error(res.exceptionDetails.exception?.description || res.exceptionDetails.text);
    }
    return res.result?.value;
  }

  async waitFor(expression, timeoutMs = 60000) {
    const deadline = Date.now() + timeoutMs;
    while (Date.now() < deadline) {
      if (await this.eval(expression)) {
        return;
      }
      await sleep(200);
    }
    throw new Error('Timed out waiting for: ' + expression);
  }
}

async function launch(profileDir) {
  const port = 9222 + Math.floor(Math.random() * 500);
  const proc = spawn(findBrowser(), ['--headless=new', '--disable-gpu', '--no-first-run',
    '--no-default-browser-check', `--remote-debugging-port=${port}`, `--user-data-dir=${profileDir}`,
    `--window-size=${VIEW_W},${VIEW_H}`, 'about:blank'], { stdio: 'ignore' });
  const deadline = Date.now() + 15000;
  let target;
  while (Date.now() < deadline && !target) {
    try {
      const res = await fetch(`http://127.0.0.1:${port}/json/list`);
      target = res.ok ? (await res.json()).find(t => t.webSocketDebuggerUrl) : null;
    } catch {
      // the browser is still starting
    }
    if (!target) {
      await sleep(150);
    }
  }
  if (!target) {
    proc.kill();
    throw new Error('The headless browser did not open its debugging port in time');
  }
  const cdp = new Cdp(target.webSocketDebuggerUrl);
  await cdp.call('Page.enable');
  await cdp.call('Runtime.enable');
  await cdp.call('Emulation.setDeviceMetricsOverride',
    { width: VIEW_W, height: VIEW_H, deviceScaleFactor: 1, mobile: false });
  return { proc, cdp };
}

/** The page from its top down to the end of the element, in a JPEG OUT_W wide. */
async function capture(cdp, untilSelector, file) {
  // the version beside the logo is hidden, as in the guide: no image goes stale with a release
  await cdp.eval(`document.querySelectorAll("header .marca .versao")
      .forEach(v => v.style.setProperty("display", "none", "important"))`);
  const height = await cdp.eval(`Math.ceil(document.querySelector(${JSON.stringify(untilSelector)})
      .getBoundingClientRect().bottom + window.scrollY + 16)`);
  await sleep(150);
  const { data } = await cdp.call('Page.captureScreenshot', {
    format: 'jpeg', quality: 90, captureBeyondViewport: true,
    clip: { x: 0, y: 0, width: VIEW_W, height, scale: OUT_W / VIEW_W },
  });
  writeFileSync(file, Buffer.from(data, 'base64'));
  console.log('written ' + file);
}

/** A request of the page itself: same origin, with the token of the cookie. */
function post(path, body) {
  return `(async () => {
      const token = (document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/) || [])[1] || "";
      const res = await fetch("${baseUrl}/simulator/api/${path}", {
        method: "POST",
        headers: { "Content-Type": "application/json", "X-XSRF-TOKEN": decodeURIComponent(token) },
        body: ${body === undefined ? 'undefined' : `JSON.stringify(${JSON.stringify(body)})`},
      });
      if (!res.ok) throw new Error("${path} refused: HTTP " + res.status + " " + await res.text());
      return res;
    })()`;
}

async function captureLanguage(lang) {
  const profileDir = mkdtempSync(join(tmpdir(), `remoto-manual-${lang}-`));
  const { proc, cdp } = await launch(profileDir);
  try {
    await cdp.call('Page.navigate', { url: `${baseUrl}/simulator/${lang}/` });
    await cdp.waitFor('document.readyState === "complete" && document.cookie.includes("XSRF-TOKEN=")');
    const copyId = await cdp.eval(`${post(`scenarios/public/${WITH_TRAINS}/copy`)}.then(r => r.json()).then(s => s.id)`);
    await cdp.call('Page.navigate', { url: `${baseUrl}/simulator/editor/${copyId}?screen=input&lang=${lang}` });
    await cdp.waitFor('document.readyState === "complete" && Boolean(document.querySelector("#trato-0 .trens-trato"))');
    await capture(cdp, '#trato-0', join(outDir, `tratos-${lang}.jpg`));
    if (args.includes('--only=tratos')) {
      return;
    }
    const batchId = await cdp.eval(`${post('batches', { publicScenarioId: SCENARIO, repetitions: REPETITIONS })}
        .then(r => (r.headers.get("Location") || "").split("/").pop())`);
    if (!batchId) {
      throw new Error('the server did not say where the batch is');
    }
    await cdp.waitFor(`fetch("${baseUrl}/simulator/api/batches/${batchId}").then(r => r.json())
        .then(batch => batch.runs.length === ${REPETITIONS} && batch.runs.every(r => r.status === "DONE"))`, 300000);
    await cdp.call('Page.navigate', { url: `${baseUrl}/simulator/batches/${batchId}?lang=${lang}` });
    await cdp.waitFor('Boolean(document.querySelector("#resumo-lote")) && !document.querySelector(".lote-andamento")');
    await capture(cdp, '#resumo-lote', join(outDir, `lote-${lang}.jpg`));
  } finally {
    cdp.ws.close();
    // the browser holds the profile until it exits, and Windows refuses to delete it before
    const exited = new Promise(r => (proc.exitCode !== null ? r() : proc.once('exit', r)));
    proc.kill();
    await exited;
    rmSync(profileDir, { recursive: true, force: true, maxRetries: 20, retryDelay: 250 });
  }
}

for (const lang of ['pt', 'en']) {
  await captureLanguage(lang);
}
