#!/usr/bin/env node
// Gera os seis prints do Guia rápido (docs/assets/guia/{inicio,resultados,editor}-{pt,en}.jpg)
// a partir de um servidor local do ReMoto. Só usa Node (>= 22, com fetch e WebSocket nativos) e
// Chrome, Chromium ou Microsoft Edge instalado, sem dependências externas.
//
// Uso:
//   node scripts/guide-screenshots.mjs [http://localhost:8081]
//
// O servidor deve estar no ar (ex.: scripts/start.sh ou scripts/start.ps1). Cada idioma usa um
// diretório de perfil temporário isolado, então o exemplo aparece como primeira execução recente
// sem interferir com a sessão normal do navegador.

import { existsSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { spawn } from 'node:child_process';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const args = process.argv.slice(2);
if (args.includes('--help') || args.includes('-h')) {
  console.log('uso: node scripts/guide-screenshots.mjs [url-base] [--browser=caminho]');
  console.log('padrão: http://localhost:8081');
  process.exit(0);
}

const baseArg = args.find(a => !a.startsWith('--')) || 'http://localhost:8081';
const baseUrl = baseArg.replace(/\/+$/, '');
const browserFlag = args.find(a => a.startsWith('--browser='))?.slice('--browser='.length);

const outDir = resolve(dirname(fileURLToPath(import.meta.url)), '..', 'docs', 'assets', 'guia');

const VIEW_W = 1280;
const VIEW_H = 926;
const OUT_W = 800;

function findBrowser() {
  if (browserFlag) {
    if (!existsSync(browserFlag)) {
      throw new Error(`Navegador não encontrado: ${browserFlag}`);
    }
    return browserFlag;
  }
  const candidates = process.platform === 'win32'
    ? [
        'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
        'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
        'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
        'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
      ]
    : process.platform === 'darwin'
      ? [
          '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
          '/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge',
        ]
      : [
          '/usr/bin/google-chrome',
          '/usr/bin/chromium',
          '/usr/bin/chromium-browser',
          '/usr/bin/microsoft-edge',
        ];
  const found = candidates.find(p => existsSync(p));
  if (!found) {
    throw new Error('Chrome/Chromium/Edge não encontrado. Passe --browser=<caminho>.');
  }
  return found;
}

const sleep = ms => new Promise(r => setTimeout(r, ms));

async function waitForServer(url) {
  try {
    const res = await fetch(url, { redirect: 'manual' });
    if (res.status >= 500) {
      throw new Error(`HTTP ${res.status}`);
    }
  } catch (err) {
    throw new Error(`Servidor não respondeu em ${url}: ${err.message}`);
  }
}

class CdpClient {
  constructor(wsUrl) {
    this.ws = new WebSocket(wsUrl);
    this.nextId = 1;
    this.pending = new Map();
    this.ready = new Promise((resolveReady, rejectReady) => {
      this.ws.addEventListener('open', resolveReady, { once: true });
      this.ws.addEventListener('error', rejectReady, { once: true });
    });
    this.ws.addEventListener('message', event => {
      const msg = JSON.parse(event.data);
      if (msg.id && this.pending.has(msg.id)) {
        const { resolve: res, reject: rej } = this.pending.get(msg.id);
        this.pending.delete(msg.id);
        if (msg.error) {
          rej(new Error(`${msg.error.message} (${msg.error.code})`));
        } else {
          res(msg.result);
        }
      }
    });
  }

  async call(method, params = {}) {
    await this.ready;
    const id = this.nextId++;
    return new Promise((res, rej) => {
      this.pending.set(id, { resolve: res, reject: rej });
      this.ws.send(JSON.stringify({ id, method, params }));
    });
  }

  async eval(expression) {
    const res = await this.call('Runtime.evaluate', {
      expression,
      awaitPromise: true,
      returnByValue: true,
    });
    if (res.exceptionDetails) {
      throw new Error(res.exceptionDetails.text || 'Erro ao avaliar expressão no navegador');
    }
    return res.result?.value;
  }

  async waitFor(fnExpr, timeoutMs = 15000) {
    const deadline = Date.now() + timeoutMs;
    while (Date.now() < deadline) {
      if (await this.eval(fnExpr)) {
        return;
      }
      await sleep(150);
    }
    throw new Error(`Tempo esgotado esperando: ${fnExpr}`);
  }

  close() {
    this.ws.close();
  }
}

async function launchBrowser(userDataDir) {
  const browserPath = findBrowser();
  const port = 9222 + Math.floor(Math.random() * 500);
  const proc = spawn(browserPath, [
    '--headless=new',
    '--disable-gpu',
    '--no-first-run',
    '--no-default-browser-check',
    `--remote-debugging-port=${port}`,
    `--user-data-dir=${userDataDir}`,
    `--window-size=${VIEW_W},${VIEW_H}`,
    'about:blank',
  ], { stdio: 'ignore' });

  const deadline = Date.now() + 15000;
  let targets;
  while (Date.now() < deadline) {
    try {
      const res = await fetch(`http://127.0.0.1:${port}/json/list`);
      if (res.ok) {
        targets = await res.json();
        if (targets.length > 0 && targets[0].webSocketDebuggerUrl) {
          break;
        }
      }
    } catch {
      // aguardando CDP subir
    }
    await sleep(150);
  }
  if (!targets?.[0]?.webSocketDebuggerUrl) {
    proc.kill();
    throw new Error('Navegador headless não expôs CDP a tempo');
  }

  const cdp = new CdpClient(targets[0].webSocketDebuggerUrl);
  await cdp.call('Page.enable');
  await cdp.call('Runtime.enable');
  await cdp.call('Emulation.setDeviceMetricsOverride', {
    width: VIEW_W,
    height: VIEW_H,
    deviceScaleFactor: 1,
    mobile: false,
  });

  return { proc, cdp };
}

async function captureJpeg(cdp, filePath) {
  const { data } = await cdp.call('Page.captureScreenshot', {
    format: 'jpeg',
    quality: 90,
    clip: { x: 0, y: 0, width: VIEW_W, height: VIEW_H, scale: OUT_W / VIEW_W },
  });
  writeFileSync(filePath, Buffer.from(data, 'base64'));
  console.log(`gravado ${filePath}`);
}

async function captureLanguage(lang) {
  const profileDir = mkdtempSync(join(tmpdir(), `remoto-shot-${lang}-`));
  const { proc, cdp } = await launchBrowser(profileDir);
  try {
    const simUrl = `${baseUrl}/simulator/${lang}/`;
    await cdp.call('Page.navigate', { url: simUrl });
    await cdp.waitFor('Boolean(document.querySelector("form.exemplo button[type=submit]"))');
    await cdp.waitFor('Boolean(document.querySelector("#cenarios details"))');

    // 1. Resultados: abre o exemplo pronto da página inicial
    await cdp.eval('document.querySelector("form.exemplo button[type=submit]").click()');
    await cdp.waitFor('Boolean(document.querySelector("#detalhe .uplot, #detalhe canvas"))');
    await sleep(400);
    await captureJpeg(cdp, join(outDir, `resultados-${lang}.jpg`));

    // 2. Editor: copia/edita a partir da tela de resultados e abre Estimulação do nervo
    await cdp.eval(`(() => {
      const btn = document.querySelector("#detalhe [data-editar-publico], #detalhe a[href*='/editor/']");
      if (!btn) throw new Error("Botão Editar não encontrado em #detalhe");
      btn.click();
    })()`);
    await cdp.waitFor('location.pathname.includes("/editor/")');
    await cdp.waitFor('Boolean(document.querySelector("nav a[href*=\\"screen=stimulation\\"]"))');
    await cdp.eval('document.querySelector("nav a[href*=\\"screen=stimulation\\"]").click()');
    await cdp.waitFor('location.search.includes("screen=stimulation") && Boolean(document.querySelector("svg"))');
    await sleep(300);
    await captureJpeg(cdp, join(outDir, `editor-${lang}.jpg`));

    // 3. Início: volta ao simulador com 1 simulação recente e abre o primeiro grupo de cenários
    await cdp.call('Page.navigate', { url: simUrl });
    await cdp.waitFor('Boolean(document.querySelector(".recentes"))');
    await cdp.waitFor('Boolean(document.querySelector("#cenarios details"))');
    await cdp.eval('document.querySelector("#cenarios details").open = true');
    await sleep(250);
    await captureJpeg(cdp, join(outDir, `inicio-${lang}.jpg`));
  } finally {
    cdp.close();
    proc.kill();
    rmSync(profileDir, { recursive: true, force: true });
  }
}

await waitForServer(`${baseUrl}/simulator/pt/`);
await captureLanguage('pt');
await captureLanguage('en');
