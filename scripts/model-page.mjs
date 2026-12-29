// Builds the page of the model of the ankle (issue #189): docs/guide/ankle-model/ and
// docs/guide/pt/ankle-model/.
//
//   node scripts/model-page.mjs [--version X.Y.Z] [--check]
//
// Nothing of the model is typed here. Its name, version, status and values, each with its source, are
// those of scenarios/calibrated/profiles/ankle-1.profile.json, version 1, which the public scenarios use
// until issue #194 makes those of the version the gate tests; the scenarios that use it are the
// lists of changes that name the profile; and the rows about it are read from the page of the validity
// matrix, so scripts/validity-page.mjs runs first at a release. The names of the values in the two
// languages are in scripts/model-page-words.json, with the short history of the versions: a value
// without a name, or a file of a version without its line in the history, stops this script. The
// sources and the rows are in English in both pages.
//
//   --version  the release the page is built for: its links go to the tag vX.Y.Z, and to master
//              without it, as in the page of the matrix.
//   --check    builds the two pages and writes nothing. The CI runs it on every push.
//
// The release does this by itself (scripts/deploy.sh). The top bar, the bar of the guide and the
// footer are those of the glossary.

import { mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { sections } from './model-notes.mjs';
import { matrixRows, rowsWritten } from './validity-rows.mjs';

const ROOT = dirname(dirname(fileURLToPath(import.meta.url)));
const DOCS = join(ROOT, 'docs');
const PROFILE_NAME = 'ankle-1';
const PROFILE = `scenarios/calibrated/profiles/${PROFILE_NAME}.profile.json`;
const CALIBRATED = 'scenarios/calibrated';
const args = process.argv.slice(2);
const version = args.includes('--version') ? args[args.indexOf('--version') + 1] : '';
const check = args.includes('--check');
const REPO = 'https://github.com/remoto-simulator/remoto';
const REF = version ? 'v' + version : 'master';
const BLOB = `${REPO}/blob/${REF}/`;

function fail(message) {
  console.error('model-page: ' + message);
  process.exit(1);
}

const read = (path) => readFileSync(join(ROOT, path), 'utf8').replace(/\r\n/g, '\n');
const esc = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const out = (href, html) => `<a href="${esc(href)}" target="_blank" rel="noopener">${html}</a>`;
const WORDS = JSON.parse(read('scripts/model-page-words.json'));
const model = JSON.parse(read(PROFILE));

// The page says, in fixed words, that no group has passed the gate. With the first verdict those words
// are to be written again, in the two languages, and not published beside a table that denies them.
if (Object.values(model.gate).some((verdict) => verdict !== null)) {
  fail('the gate has a verdict: write the state of the model in this script, in the two languages, before the page');
}

/** The address of a section of the model notes, by its number. */
function sectionUrl(number) {
  const found = sections().find((s) => s.number === number) ?? fail(`the model notes have no section ${number}`);
  return `${BLOB}${found.file}#${found.anchor}`;
}

/** A source as the profile writes it, with the sections and the issues it names linked. */
function source(text) {
  return esc(text)
    .replace(/\b(sections? )(\d+(?:\.\d+)*(?:(?:, | and )\d+(?:\.\d+)*)*)/g,
      (all, word, list) => word + list.replace(/\d+(?:\.\d+)*/g, (n) => out(sectionUrl(n), n)))
    .replace(/\b(issues? )#(\d+)/g, (all, word, n) => word + out(`${REPO}/issues/${n}`, '#' + n));
}

// ---------------------------------------------------------------- the values, by what they are

const values = new Map(); // the key of a name in the words, to its lines {where, value, why}
const line = (key, where, value, why) => values.set(key, [...(values.get(key) ?? []), { where, value, why }]);
const shown = (value) => value !== null && typeof value === 'object'
  ? Object.entries(value).map(([k, v]) => `${k} ${v}`).join(', ') : String(value);

for (const [key, byPlace] of Object.entries(model.settings)) {
  const places = new Map(); // the places with the same value share a line
  for (const [place, value] of Object.entries(byPlace)) {
    const why = model.chosen?.[key]?.[place] ?? model.why[key];
    const same = JSON.stringify([value, why]);
    places.set(same, { value, why, names: [...(places.get(same)?.names ?? []), place] });
  }
  for (const { value, why, names } of places.values()) line(key, names.join(', '), shown(value), why);
}
for (const { table, where, set, why } of model.tables) {
  line([table, ...Object.keys(set)].join(' '), Object.values(where).flat().join(', '), shown(set), why);
}
const named = WORDS.parts.flatMap((part) => Object.keys(part.values));
for (const key of values.keys()) if (!named.includes(key)) fail(`scripts/model-page-words.json has no name for "${key}"`);
for (const key of named) if (!values.has(key)) fail(`${PROFILE} no longer has "${key}", which scripts/model-page-words.json names`);

// ---------------------------------------------------------------- the versions, each in a file with its number

const PROFILES = `${CALIBRATED}/profiles`;
const versions = readdirSync(join(ROOT, PROFILES)).map((name) => name.match(/^(ankle-(\d+))\.profile\.json$/)).filter(Boolean)
  .map(([file, name, number]) => ({ file, name, number, status: JSON.parse(read(`${PROFILES}/${file}`)).status }))
  .sort((a, b) => a.number - b.number);
if (versions.map((v) => v.number).join() !== Object.keys(WORDS.versions).join()) fail('the history in scripts/model-page-words.json and the files of the versions are not the same');
const current = JSON.parse(read(`${PROFILES}/ankle.profile.json`)).version;

// ---------------------------------------------------------------- the scenarios and the rows

const scenarios = readdirSync(join(ROOT, CALIBRATED)).filter((name) => name.endsWith('.diff.json')).sort()
  .map((name) => ({ id: name.slice(0, -'.diff.json'.length), ...JSON.parse(read(`${CALIBRATED}/${name}`)) }))
  .filter((diff) => diff.profile === PROFILE_NAME);
if (!scenarios.length) fail('no scenario uses the profile');

/** The title of a scenario in the guide, in the language of the page: "A41 · Maximal contraction...". */
function title(id, guide) {
  const found = guide.match(new RegExp(`<li id="${id}">\\s*<b>([\\s\\S]*?)</b>`));
  return found ? found[1].replace(/\s+/g, ' ') : fail(`the page of the scenarios has no ${id}`);
}

/** The rows of the matrix whose scenario is one of the model, or a copy with its profile. */
function rowsOf(lang) {
  // a row links to its references in its own page, which is another one from here
  const html = read(`docs/guide/${lang === 'pt' ? 'pt/' : ''}validity/index.html`).replaceAll('href="#', 'href="../validity/#');
  const all = matrixRows(html);
  if (!all.length || all.length !== rowsWritten(html)) fail('the rows of the page of the matrix are not read back');
  const mine = all.filter((row) => {
    const scenario = row.fields[0][1]; // the first field is the scenario
    return scenario.includes(`&quot;profile&quot;: &quot;${PROFILE_NAME}&quot;`)
      || scenarios.some(({ id }) => scenario.includes(`<code>${id}</code>`));
  });
  return mine.length ? mine : fail('the matrix has no row about the model');
}

// ---------------------------------------------------------------- the words of the page

const count = (n, one, many) => `${n} ${n === 1 ? one : many}`;
const TEXT = {
  en: {
    lang: 'en', locale: 'en', other: 'pt_BR', status: (s) => s, group: (g) => g,
    called: `${model.name}, version ${model.version}`,
    description: 'The set of parameters of ReMoto 4 for the four muscles of the ankle, with its version: every value '
      + 'with its source, the scenarios that use it, what it reproduces and what it does not.',
    skip: 'Skip to content', eyebrow: ['Guide', 'Ankle model'],
    lede: 'One set of parameters for the soleus, the two gastrocnemii and the tibialis anterior, found or checked against '
      + 'data from people. This page has every value with its source, the scenarios that use it, and what it reproduces and does not.',
    onThisPage: 'On this page',
    h: { state: 'Under test, and what that means', versions: 'The versions of the model', values: 'The values, each with its source', results: 'What it reproduces, and what it does not', scenarios: 'The scenarios that use it', use: 'Use it and cite it' },
    rail: { state: 'State', versions: 'Versions', values: 'Values', results: 'Results', scenarios: 'Scenarios', use: 'Use' },
    state: `<p class="lead">Version ${model.version} is <b>${esc(model.status)}</b>: no group of its measures has passed the gate yet.</p>
          <p>Its values were each found or checked against data from people, one or a few at a time. Whether the whole set also gives `
      + `what people give in data it has never seen is what the ${out(sectionUrl('42'), 'gate')} asks, a test with its measures `
      + 'and rules written before it runs. Each group of measures gets a verdict of its own:</p>',
    groupHead: ['Group of measures', 'Verdict of the gate'],
    versionsLead: `This page is about version ${model.version}. A name with a number never changes its values, so it is the one to use in work that `
      + `others will repeat. The name <code>ankle</code> alone is a shortcut to the current version, now ${current}. The original scenarios use no version of the model.`,
    versionsHead: ['Version', 'What changed', 'Where it stands', 'Notes'], section: 'section',
    valuesLead: `The model is a list of changes to a scenario: what is not here stays as the scenario has it. `
      + `The names in <code>code</code> are those of the file. What was left out, and why, is in ${out(sectionUrl('37.1'), 'section 37.1')} of the model notes.`,
    head: ['Where', 'Value'], source: 'Where it comes from',
    resultsLead: (n) => `The ${count(n, 'row', 'rows')} of the <a href="../validity/">validity matrix</a> measured with this model. A row about one of `
      + 'the calibrated scenarios with other parameters is not here.',
    row: 'the whole row',
    scenariosLead: (n) => `${count(n, 'public scenario uses', 'public scenarios use')} version ${model.version}, and each changes what its task asks for. `
      + 'The other calibrated scenarios have sets of parameters of their own.',
    compared: 'has a row in the matrix', notCompared: 'not yet compared with people', from: 'Written from', changes: 'its changes',
    use: `<p>To put the model in another scenario of the ankle, name it in a list of changes, <code>"profile": "${PROFILE_NAME}"</code>, and run `
      + `<code>scripts/calibrated-scenarios.py</code> (${out(sectionUrl('37'), 'section 37')} of the model notes). The command then has to be adjusted: `
      + 'the same command gives another torque.</p>\n          <p>Any change of a value makes a new version. In a publication, give the version of the model and '
      + `that of ReMoto: <q>${esc(model.name)}, version ${model.version} (${esc(model.status)}), ReMoto ${version || 'X.Y.Z'}</q>.</p>`,
    file: 'The file of the model', scenariosButton: 'The scenarios', matrix: 'Validity matrix',
    english: '',
  },
  pt: {
    lang: 'pt-BR', locale: 'pt_BR', other: 'en',
    status: (s) => WORDS.status[s] ?? fail(`scripts/model-page-words.json has no Portuguese for the status "${s}"`),
    group: (g) => WORDS.groups[g] ?? fail(`scripts/model-page-words.json has no Portuguese for the group "${g}"`),
    called: `Modelo do tornozelo do ReMoto, versão ${model.version}`,
    description: 'O conjunto de parâmetros do ReMoto 4 para os quatro músculos do tornozelo, com a versão: cada valor '
      + 'com a sua fonte, os cenários que o usam, o que ele reproduz e o que não reproduz.',
    skip: 'Ir para o conteúdo', eyebrow: ['Guia', 'Modelo do tornozelo'],
    lede: 'Um conjunto de parâmetros para o sóleo, os dois gastrocnêmios e o tibial anterior, encontrado ou conferido com '
      + 'dados de pessoas. Esta página traz cada valor com a sua fonte, os cenários que o usam, o que ele reproduz e o que não reproduz.',
    onThisPage: 'Nesta página',
    h: { state: 'Em teste, e o que isso quer dizer', versions: 'As versões do modelo', values: 'Os valores, cada um com a sua fonte', results: 'O que ele reproduz, e o que não reproduz', scenarios: 'Os cenários que o usam', use: 'Como usar e citar' },
    rail: { state: 'Estado', versions: 'Versões', values: 'Valores', results: 'Resultados', scenarios: 'Cenários', use: 'Uso' },
    get state() {
      return `<p class="lead">A versão ${model.version} está <b>${esc(this.status(model.status))}</b>: nenhum grupo das suas medidas passou ainda pelo marco.</p>
          <p>Cada valor foi encontrado ou conferido com dados de pessoas, um ou poucos de cada vez. Se o conjunto inteiro também dá o que as `
        + `pessoas dão em dados que ele nunca viu é a pergunta do ${out(sectionUrl('42'), 'marco')}, um teste com as medidas e as regras `
        + 'escritas antes de rodar. Cada grupo de medidas recebe o seu próprio veredito:</p>';
    },
    groupHead: ['Grupo de medidas', 'Veredito do marco'],
    versionsLead: `Esta página é sobre a versão ${model.version}. Um nome com número nunca muda os seus valores, então é o que se deve usar em trabalho que `
      + `outros vão repetir. O nome <code>ankle</code>, sozinho, é um atalho para a versão atual, hoje a ${current}. Os cenários originais não usam nenhuma versão do modelo.`,
    versionsHead: ['Versão', 'O que mudou', 'Situação', 'Notas'], section: 'seção',
    valuesLead: 'O modelo é uma lista de mudanças sobre um cenário: o que não está aqui fica como o cenário tem. '
      + `Os nomes em <code>código</code> são os do arquivo. O que ficou de fora, e por quê, está na ${out(sectionUrl('37.1'), 'seção 37.1')} das notas do modelo.`,
    head: ['Onde', 'Valor'], source: 'De onde vem',
    resultsLead: (n) => `${n === 1 ? 'A linha' : `As ${n} linhas`} da <a href="../validity/">matriz de validade</a> medidas com este modelo. Uma linha sobre um `
      + 'dos cenários calibrados com outros parâmetros não está aqui.',
    row: 'a linha inteira',
    scenariosLead: (n) => `${count(n, 'cenário público usa', 'cenários públicos usam')} a versão ${model.version}, e cada um muda o que a sua tarefa pede. `
      + 'Os outros cenários calibrados têm conjuntos próprios de parâmetros.',
    compared: 'tem linha na matriz', notCompared: 'ainda não comparado com pessoas', from: 'Escrito a partir de', changes: 'as mudanças dele',
    use: `<p>Para pôr o modelo em outro cenário do tornozelo, dê o nome dele numa lista de mudanças, <code>"profile": "${PROFILE_NAME}"</code>, e rode `
      + `<code>scripts/calibrated-scenarios.py</code> (${out(sectionUrl('37'), 'seção 37')} das notas do modelo). Depois é preciso ajustar o comando: `
      + 'o mesmo comando dá outro torque.</p>\n          <p>Qualquer mudança de um valor faz uma versão nova. Numa publicação, dê a versão do modelo e '
      + `a do ReMoto: <q lang="en">${esc(model.name)}, version ${model.version} (${esc(model.status)}), ReMoto ${version || 'X.Y.Z'}</q>.</p>`,
    file: 'O arquivo do modelo', scenariosButton: 'Os cenários', matrix: 'Matriz de validade',
    english: '<p>As fontes dos valores e as linhas da matriz estão em inglês, como nos arquivos de onde vêm.</p>',
  },
};

// ---------------------------------------------------------------- the page

function chrome(lang) {
  const name = `docs/guide/${lang === 'pt' ? 'pt/' : ''}glossary/index.html`;
  const html = read(name);
  const block = (pattern, what) => (html.match(pattern) ?? fail(`${name} has no ${what} to take`))[0];
  return {
    top: block(/<header class="top">[\s\S]*?<\/header>/, 'top bar').replaceAll('glossary/', 'ankle-model/'),
    // the page is not in the bar of the guide while the model is under test: none of the bar is marked
    bar: block(/<nav class="secoes"[^>]*>[\s\S]*?<\/nav>/, 'bar of the guide').replace(' aria-current="page"', ''),
    footer: block(/<footer>[\s\S]*?<\/footer>/, 'footer'),
  };
}

function page(lang) {
  const t = TEXT[lang];
  const up = lang === 'pt' ? '../../../' : '../../';
  const other = lang === 'pt' ? '../../ankle-model/' : '../pt/ankle-model/';
  const [en, pt] = lang === 'pt' ? [other, './'] : ['./', other];
  const inEnglish = lang === 'pt' ? ' lang="en"' : '';
  const { top, bar, footer } = chrome(lang);
  const guide = read(`docs/guide/${lang === 'pt' ? 'pt/' : ''}scenarios/index.html`);
  const rows = rowsOf(lang);
  const ids = Object.keys(t.h);
  const none = WORDS.verdict.none[lang];

  const gate = Object.keys(model.gate).map((group) =>
    `              <tr><td>${esc(t.group(group))}</td><td>${esc(none)}</td></tr>`).join('\n');

  const parts = WORDS.parts.map((part) => `        <h3>${esc(part[lang])}</h3>
${Object.entries(part.values).map(([key, name]) => {
    const lines = values.get(key);
    const sources = [...new Set(lines.map((l) => l.why))];
    return `        <div class="am-value">
          <p class="am-name"><b>${esc(name[lang])}</b> <code>${esc(key)}</code></p>
          <div class="tbl-wrap"><table>
            <thead><tr><th>${esc(t.head[0])}</th><th>${esc(t.head[1])}</th></tr></thead>
            <tbody>
${lines.map((l) => `              <tr><td>${esc(l.where)}</td><td>${esc(l.value)}</td></tr>`).join('\n')}
            </tbody>
          </table></div>
          <details><summary>${esc(t.source)}</summary>
${sources.map((why) => `            <p${inEnglish}>${source(why)}</p>`).join('\n')}
          </details>
        </div>`;
  }).join('\n')}`).join('\n');

  const results = rows.map((row) => `          <li class="am-row">
            <p class="vm-measure"${inEnglish}>${row.measure}</p>
            <p class="vm-status">${statusOf(row)}${row.said ? ` <span class="vm-st-text"${inEnglish}>${row.said}</span>` : ''}</p>
            <p${inEnglish}>${row.fields[2][1]}</p>
            <p><a href="../validity/#${row.id}">${esc(t.row)}</a></p>
          </li>`).join('\n');

  const used = scenarios.map((s) => `          <li>
            <b><a href="../scenarios/#${s.id}">${title(s.id, guide)}</a></b>
            <i>${esc(s.id)} &middot; ${esc(s.compared === false ? t.notCompared : t.compared)}</i>
            <p>${esc(t.from)} <a href="../scenarios/#${s.from}"><code>${esc(s.from)}</code></a>; ${out(`${BLOB}${CALIBRATED}/${s.id}.diff.json`, esc(t.changes))}.</p>
          </li>`).join('\n');

  const body = {
    state: `        <div class="prose">
          ${t.state}
        </div>
        <div class="tbl-wrap"><table class="am-gate">
            <thead><tr><th>${esc(t.groupHead[0])}</th><th>${esc(t.groupHead[1])}</th></tr></thead>
            <tbody>
${gate}
            </tbody>
        </table></div>`,
    versions: `        <div class="prose">
          <p>${t.versionsLead}</p>
        </div>
        <div class="tbl-wrap"><table class="am-versions">
            <thead><tr>${t.versionsHead.map((h) => `<th>${esc(h)}</th>`).join('')}</tr></thead>
            <tbody>
${versions.map(({ file, name, number }) => {
    const { section, [lang]: [what, stands] } = WORDS.versions[number];
    return `              <tr><td>${out(`${BLOB}${PROFILES}/${file}`, `<code>${name}</code>`)}</td><td>${esc(what)}</td><td>${esc(stands)}</td><td>${out(sectionUrl(section), `${t.section} ${section}`)}</td></tr>`;
  }).join('\n')}
            </tbody>
        </table></div>`,
    values: `        <div class="prose">
          <p>${t.valuesLead}</p>${t.english ? `\n          ${t.english}` : ''}
        </div>
${parts}`,
    results: `        <div class="prose">
          <p>${t.resultsLead(rows.length)}</p>
        </div>
        <ul class="vm-rows am-rows">
${results}
        </ul>`,
    scenarios: `        <div class="prose">
          <p>${t.scenariosLead(scenarios.length)}</p>
        </div>
        <ul class="cat">
${used}
        </ul>`,
    use: `        <div class="prose">
          ${t.use}
        </div>
        <ul class="links mt-16">
          <li><a class="btn primary" href="../scenarios/">${esc(t.scenariosButton)}</a></li>
          <li><a class="btn" href="../validity/">${esc(t.matrix)}</a></li>
          <li>${out(BLOB + PROFILE, esc(t.file)).replace('<a ', '<a class="btn" ')}</li>
        </ul>`,
  };
  const name = `${t.called}, ${t.status(model.status)}`;
  return `<!DOCTYPE html>
<html lang="${t.lang}">

<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>${esc(name)}</title>
  <meta name="description"
    content="${esc(t.description)}">
  <meta name="theme-color" content="#1f5f99">
  <meta property="og:title" content="${esc(name)}">
  <meta property="og:description"
    content="${esc(t.description)}">
  <meta property="og:type" content="article">
  <meta property="og:locale" content="${t.locale}">
  <meta property="og:locale:alternate" content="${t.other}">
  <link rel="canonical" href="./">
  <link rel="alternate" hreflang="en" href="${en}">
  <link rel="alternate" hreflang="pt-BR" href="${pt}">
  <link rel="alternate" hreflang="x-default" href="${en}">
  <link rel="icon" href="${up}favicon.ico" sizes="any">
  <link rel="icon" href="${up}assets/remoto-icon.svg" type="image/svg+xml">
  <link rel="apple-touch-icon" href="${up}assets/apple-touch-icon.png">
  <link rel="stylesheet" href="${up}assets/site.css">
  <link rel="stylesheet" href="${up}assets/validity.css">
  <link rel="stylesheet" href="${up}assets/ankle-model.css">
  <!-- This page is built by scripts/model-page.mjs from ${PROFILE}
       (${REF}). Do not edit it by hand: the next release writes it again. -->
  <script src="${up}assets/site.js" defer></script>
  <!-- the language the page opens in (assets/lang.js) -->
  <script src="${up}assets/lang.js" data-here="${lang}" data-other="${other}"></script>
</head>

<body id="top">
  <a class="skip" href="#${ids[0]}">${esc(t.skip)}</a>

  ${top}
  ${bar}

  <div class="hero">
    <div class="hero-in">
      <p class="eyebrow">
        <svg width="92" height="22" viewBox="0 0 92 22" aria-hidden="true">
          <path class="trace" d="M1 14H34L39 2 45 20 49 14H91" fill="none" stroke="#1f5f99" stroke-width="2"
            stroke-linecap="round" stroke-linejoin="round" />
        </svg>
        <span>${esc(t.eyebrow[0])} &middot; </span><span>${esc(t.eyebrow[1])}</span>
      </p>
      <h1>${esc(t.called)}, <span class="hl">${esc(t.status(model.status))}</span>.</h1>
      <p class="lede">${esc(t.lede)}</p>
    </div>
  </div>

  <nav class="indice" aria-label="${esc(t.onThisPage)}">
    <b>${esc(t.onThisPage)}</b>
    <span>
${ids.map((id) => `      <a href="#${id}">${esc(t.rail[id])}</a>`).join('\n')}
    </span>
  </nav>
  <main>

${ids.map((id, i) => `    <section class="sec" id="${id}">
      <div class="sec-no"><b>${i + 1}</b>${esc(t.rail[id])}</div>
      <div class="sec-body">
        <h2>${esc(t.h[id])}</h2>
${body[id]}
      </div>
    </section>`).join('\n\n')}

  </main>

  ${footer}
</body>

</html>
`;
}

/** The marks of the statuses of a row, as the page of the matrix writes them; the keys come from its English page. */
function statusOf(row) {
  const english = matrixRows(read('docs/guide/validity/index.html')).find((r) => r.id === row.id)
    ?? fail(`the page of the matrix in English has no ${row.id}`);
  return row.marks.map((mark, i) => `<span class="vm-st vm-st-${english.marks[i].replace(/ /g, '-')}">${mark}</span>`).join('');
}

for (const lang of ['en', 'pt']) {
  const file = `docs/guide/${lang === 'pt' ? 'pt/' : ''}ankle-model/index.html`;
  const html = page(lang);
  if (!check) {
    mkdirSync(dirname(join(ROOT, file)), { recursive: true });
    writeFileSync(join(ROOT, file), html);
  }
  console.log(`${file}: ${values.size} values, ${scenarios.length} scenarios, ${rowsOf(lang).length} rows, links to ${REF}${check ? ', not written' : ''}`);
}
