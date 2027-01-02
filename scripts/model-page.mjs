// Builds the page of the ankle profile (issue #189): docs/guide/ankle-model/ and
// docs/guide/pt/ankle-model/.
//
//   node scripts/model-page.mjs [--version X.Y.Z] [--check]
//
// Nothing of the model is typed here. Its name, version, status and values, each with its source, are
// those of the profile with a number that is the current version (scenarios/calibrated/profiles/ankle-5);
// its results against people are read from the tables of section 37.15 of the model notes, by the lines
// that scripts/model-page-words.json chooses; the public scenarios are the lists of changes that name
// this version; the verdict of the gate is that of the version it tested; and the rows that name this version are read
// from the page of the validity matrix, so scripts/validity-page.mjs runs first at a release. The names of the values in the two
// languages are in scripts/model-page-words.json, with the short history of the versions: a value
// without a name, or a file of a version without its line in the history, stops this script. So do the
// words of what each of those rows says, in the language of the page: a row without them, or a number in
// them that the row does not have, stops it too. The sources are in English in both pages.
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
const PROFILE_NAME = 'ankle-5';
const TESTED_NAME = 'ankle-3'; // the version that the gate tested (section 42.5)
const TO_COMPARE = ['h-reflex-m-wave-published-ia']; // kept with published values to compare, and never on the profile (issue #194)
const RESULTS = '37.15'; // the section with the current version against people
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
const tested = JSON.parse(read(`scenarios/calibrated/profiles/${TESTED_NAME}.profile.json`));

// The page says, in fixed words, that this version has not been through the gate, and that the version that has passes in no
// group (section 42.5, the note of 2026-12-30). With another verdict those words are to be written again, in the two
// languages, and not published beside a table that denies them.
if (Object.values(model.gate).some((verdict) => verdict !== null) || model.status !== 'under test'
  || Object.values(tested.gate).some((verdict) => verdict !== 'does not pass')) {
  fail('the verdict of the gate is another one: write the state of the model in this script, in the two languages, before the page');
}
const DEPOSIT = 'https://doi.org/10.5281/zenodo.25788777'; // the predictions, deposited before the comparison

/** The address of a section of the model notes, by its number. */
function sectionUrl(number) {
  const found = sections().find((s) => s.number === number) ?? fail(`the model notes have no section ${number}`);
  return `${BLOB}${found.file}#${found.anchor}`;
}

/** The result of the gate, always on master: the notes of release 4.14.0 are from before it. */
const gateUrl = () => sectionUrl('42.5').replace(`/blob/${REF}/`, '/blob/master/');

/** A source as the profile writes it, or a note of the words in either language, with the sections and the issues it names linked. */
function source(text) {
  return esc(text)
    .replace(/\b(sections? |seção |seções )(\d+(?:\.\d+)*(?:(?:, | and | e )\d+(?:\.\d+)*)*)/g,
      (all, word, list) => word + list.replace(/\d+(?:\.\d+)*/g, (n) => out(sectionUrl(n), n)))
    .replace(/\b(issues? )#(\d+)/g, (all, word, n) => word + out(`${REPO}/issues/${n}`, '#' + n));
}

// ---------------------------------------------------------------- the values, by what they are

const values = new Map(); // the key of a name in the words, to its lines {where, value, why}
const line = (key, where, value, why, kind) => values.set(key, [...(values.get(key) ?? []), { where, value, why, kind }]);
const ALL = '*'; // a setting without a place, which holds for the whole scenario
const shown = (value) => value !== null && typeof value === 'object'
  ? Object.entries(value).map(([k, v]) => `${k} ${v}`).join(', ') : String(value);

for (const [key, byPlace] of Object.entries(model.settings)) {
  if (typeof byPlace !== 'object') {
    line(key, ALL, shown(byPlace), model.why[key], model.class[key]);
    continue;
  }
  const places = new Map(); // the places with the same value share a line
  for (const [place, value] of Object.entries(byPlace)) {
    const why = model.chosen?.[key]?.[place] ?? model.why[key];
    const same = JSON.stringify([value, why]);
    places.set(same, { value, why, names: [...(places.get(same)?.names ?? []), place] });
  }
  for (const { value, why, names } of places.values()) line(key, names.join(', '), shown(value), why, model.class[key]);
}
// some changes are of one table and one field, and are not one value
const APART = { PROPERTY: ['gammaCa', 'axonThresholdSTD'], CD_CONDUCTANCE_TYPE: ['IaIn', 'TR'] };
const apart = (table, where) => Object.entries(APART).flatMap(([column, marks]) => marks.filter((mark) =>
  column in where && [where[column]].flat().every((name) => column === 'PROPERTY' ? name === mark : name.split(/[ -]/).includes(mark))));
for (const { table, where, set, why, class: kind } of model.tables) {
  line([table, ...Object.keys(set), ...apart(table, where)].join(' '), Object.values(where).flat().join(', '), shown(set), why, kind);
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
if (current !== model.version) fail(`the current version is ${current}: put it in PROFILE_NAME, with its results in RESULTS`);

// ---------------------------------------------------------------- the results, read from the model notes

/** The lines of the tables of the section: the name, to what people give and what this version gives. */
function measured() {
  const text = read(sections().find((s) => s.number === RESULTS).file);
  const from = text.indexOf(`\n### ${RESULTS} `);
  const lines = new Map();
  let head = '';
  let people = -1;
  for (const row of text.slice(from, text.indexOf('\n## ', from + 1)).split('\n')) {
    const cells = row.startsWith('|') ? row.slice(1, row.lastIndexOf('|')).split('|').map((c) => c.trim()) : [];
    if (!cells.length) people = -1;
    else if (cells[1]?.startsWith('people') || cells[2] === 'people') people = cells.findIndex((c) => c.startsWith('people'));
    else if (people > 0 && !/^[-:]+$/.test(cells[0])) {
      // "the same, GM" is of the line before it that has a name of its own; after "TA:", every line is of the TA
      if (!/^the same/.test(cells[0]) && !head.startsWith('**TA:**')) head = cells[0];
      const name = head === cells[0] ? head : `${head} > ${cells[0]}`;
      if (!lines.has(name)) lines.set(name, { people: cells[people], gives: cells.at(-1) });
    }
    if (!cells.length) head = '';
  }
  return lines;
}
const against = measured();
for (const { row } of WORDS.results.flatMap((group) => group.rows)) if (!against.has(row)) fail(`section ${RESULTS} has no line "${row}"`);
/** The numbers of a cell, in the language of the page; the mark of what is outside people is said in words. */
const cell = (text, lang) => {
  const plain = text.replace(/[†*]/g, '');
  return esc(lang === 'en' ? plain : plain.replace(/(\d)\.(\d)/g, '$1,$2').replace(/inside at (\d+) of (\d+)/g, 'dentro em $1 de $2')
    .replace(/of the first/g, 'das primeiras').replace(/near /g, 'perto de ').replace(/ or more/g, ' ou mais').replace(/estimated/g, 'estimado').replace(/\(to /g, '(até ').replace(/ to /g, ' a ').replace(/, /g, '; '));
};

// ---------------------------------------------------------------- the scenarios and the rows

const calibrated = readdirSync(join(ROOT, CALIBRATED)).filter((name) => name.endsWith('.diff.json')).sort()
  .map((name) => ({ id: name.slice(0, -'.diff.json'.length), ...JSON.parse(read(`${CALIBRATED}/${name}`)) }))
  .filter((diff) => !TO_COMPARE.includes(diff.id));
const waiting = calibrated.some((diff) => diff.profile !== PROFILE_NAME); // still to be made again with this version
const scenarios = calibrated.filter((diff) => diff.profile === PROFILE_NAME);
if (!scenarios.length) fail('no scenario uses the profile');

/** The title of a scenario in the guide, in the language of the page: "A41 · Maximal contraction...". */
function title(id, guide) {
  const found = guide.match(new RegExp(`<li id="${id}">\\s*<b>([\\s\\S]*?)</b>`));
  return found ? found[1].replace(/\s+/g, ' ') : fail(`the page of the scenarios has no ${id}`);
}

/** The rows of the matrix whose scenario names this version of the model. */
function rowsOf(lang) {
  // a row links to its references in its own page, which is another one from here
  const html = read(`docs/guide/${lang === 'pt' ? 'pt/' : ''}validity/index.html`).replaceAll('href="#', 'href="../validity/#');
  const all = matrixRows(html);
  if (!all.length || all.length !== rowsWritten(html)) fail('the rows of the page of the matrix are not read back');
  const mine = all.filter((row) => {
    const scenario = row.fields[0][1]; // the first field is the scenario
    return scenario.includes(`version ${model.version} of the profile of the ankle`)
      || scenario.includes(`&quot;profile&quot;: &quot;${PROFILE_NAME}&quot;`);
  });
  // the page of the matrix is built at a release, so the rows of a new version are first only in the matrix; at the release
  // itself that page is already the new one, and has them
  if (!mine.length && (version || !read('MODEL-NOTES.md').includes(`"profile": "${PROFILE_NAME}"`))) fail('the matrix has no row about the model');
  return mine;
}

/** What a row says, in the words of the page, with no number that is not in the row. */
function told(row, lang) {
  const plain = (html) => html.replace(/<[^>]+>/g, '');
  const words = WORDS.rows.find((w) => w.row === plain(row.measure)) ?? fail(`scripts/model-page-words.json has no words for the row "${plain(row.measure)}"`);
  const has = new Set(plain([row.measure, row.said, ...row.fields.map(([, value]) => value)].join(' ')).match(/\d+(?:\.\d+)?/g));
  for (const line of words[lang][1]) {
    const numbers = (lang === 'en' ? line : line.replace(/(\d),(\d)/g, '$1.$2')).match(/\d+(?:\.\d+)?/g) ?? [];
    for (const number of numbers) if (!has.has(number)) fail(`the row "${words.row}" has no ${number}, which its words in scripts/model-page-words.json say`);
  }
  return words[lang];
}

// ---------------------------------------------------------------- the words of the page

const count = (n, one, many) => `${n} ${n === 1 ? one : many}`;
const TEXT = {
  en: {
    lang: 'en', locale: 'en', other: 'pt_BR', status: (s) => s, group: (g) => g,
    called: model.name,
    everywhere: 'the whole scenario', kind: (k) => k,
    description: 'The set of values of ReMoto 4 for simulating the four muscles of the ankle of a healthy adult: every value '
      + 'with its source, the scenarios that use it, what it reproduces and what it does not.',
    skip: 'Skip to content', eyebrow: ['Guide', 'Ankle profile'],
    lede: 'A set of values of ReMoto for simulating the muscles that move the ankle of a healthy adult, in any task. '
      + `This page describes version ${model.version}, the current one: every value with its source, what it reproduces and what it does not, and how to use it.`,
    onThisPage: 'On this page',
    h: { what: 'What the ankle profile is', versions: 'The versions of the profile', values: 'The values, each with its source', results: 'What it reproduces, and what it does not', state: 'The test with new data', scenarios: 'The public scenarios', use: 'Use it and cite it' },
    rail: { what: 'What it is', versions: 'Versions', values: 'Values', results: 'Results', state: 'New data', scenarios: 'Scenarios', use: 'Use' },
    what: `<p class="lead">The ankle profile is a set of values of ReMoto, each with its source, for simulating the muscles that move the ankle of a healthy adult: the soleus, the two gastrocnemii and the tibialis anterior.</p>
          <p>It is not another model. The equations are those of ReMoto, and the profile says which values and options they take. Some values were measured in people, some come from another model, and the others were tuned here so that the simulation comes near people.</p>
          <p>In the simulator you need to do nothing to use it: the scenarios of <q>Start here</q> already have it, and say which version. The original scenarios keep the values that were published, and do not use it.</p>`,
    whatItGives: `<ul>
            <li><b>What it reproduces:</b> among others, the firing rates of the soleus and of the medial gastrocnemius in steady contractions, with the sensory fibres off, the maximal torque of the tibialis anterior, and the threshold and the size of the H reflex.</li>
            <li><b>What it does not:</b> among others, the maximal torque of the triceps surae, which is above that of people, the stiffness of the ankle, the steadiness of the force, and the reciprocal and recurrent inhibitions.</li>
            <li><b>Before you use a measure as a result,</b> look for it in the <a href="#results">results</a> or in the <a href="../validity/">validity matrix</a>. What is in neither was not compared with people.</li>
            <li><b>It is under test.</b> Part of the measures above helped to choose the values, and version ${model.version} <b>has not been tested with new data</b> yet: <a href="#state">what that test is</a>.</li>
          </ul>`,
    state: `<p>To agree with the data that helped to choose the values is not enough. So there is a ${out(sectionUrl('42'), 'test with new data')}: measures of people that took no part in the choice, with the rules written before the simulations and the predictions ${out(DEPOSIT, 'deposited')} before they are compared. The model notes call it <q>the gate</q>.</p>
          <p>It was made on 2026-12-30, with version ${tested.version}, which <b>did not pass</b>: it hits one of the twelve measures, the latency of the H reflex. The values from before the calibration hit the same one, and are closer to people in seven of the twelve. The ${out(gateUrl(), 'result')} has every measure.</p>
          <p>Version ${model.version} came after, and <b>has not been through this test</b>. Nothing says yet that it does better there.</p>`,
    groupHead: ['Group of measures', `Hits of version ${tested.version}`, 'Needed', `Verdict on version ${tested.version}`], hits: (hits, all) => `${hits} of ${all}`,
    versionsLead: `This page is about version ${model.version}. A name with a number never changes its values, so it is the one to use in work that `
      + `others will repeat. The name <code>ankle</code> alone is a shortcut to the current version, now ${current}. `
      + 'Each calibrated scenario says which version it uses, and the original ones use none.',
    versionsHead: ['Version', 'What changed', 'Where it stands', 'Notes'], section: 'section',
    valuesLead: `The profile is a list of changes to a scenario: what is not here stays as the scenario has it. `
      + `The names in <code>code</code> are those of the file. How the values were chosen is in sections ${out(sectionUrl('37.9'), '37.9')}, ${out(sectionUrl('37.10'), '37.10')} and ${out(sectionUrl('37.15'), '37.15')} of the model notes.`,
    head: ['Where', 'Value', 'Kind'], source: 'Where it comes from',
    resultsLead: `<p>The main measures, on the engine of release 4.14.0. In the contractions the Ia, Ib and II afferents are off: with them on, the rates at recruitment at 30% of the soleus and of the medial gastrocnemius are not inside people. Some of these lines were used to choose the values, so they are not predictions: `
      + `${out(sectionUrl(RESULTS), `section ${RESULTS}`)} of the model notes says which, and has every line, the seeds and the condition of each. `
      + 'What people give is a range, a mean ± standard deviation or a median, as in the source.</p>',
    resultsHead: ['Measure', 'People', `Version ${model.version}`, 'Result'],
    rowsTitle: `What changed from version ${tested.version} to version ${model.version}`,
    rowsLead: (n) => n === 0 ? `The <a href="../validity/">validity matrix</a> gets the rows of version ${model.version} with the next release. Until then they are in ${out(`${BLOB}MODEL-NOTES.md`, 'the model notes')}.`
      : `The tables above say how version ${model.version} is. This is what it won and lost against version ${tested.version}, with the exact duration of the nerve pulse in both and, unless it says otherwise, with the afferents off. Each part leads to its row in the <a href="../validity/">validity matrix</a>, which has every number.`,
    row: 'the whole row',
    scenariosLead: (n) => `${count(n, 'public scenario uses', 'public scenarios use')} version ${model.version}, each with the changes that its task asks for.`
      + (waiting ? ` The other calibrated scenarios are still to be made again with it (issue ${out(`${REPO}/issues/194`, '#194')}).` : ''),
    compared: 'has a row in the matrix', notCompared: 'not yet compared with people',
    comparedWith: 'no row of its own in the matrix: the row of its measure was made with', from: 'Written from', changes: 'its changes',
    use: `<p>To put the profile in another scenario of the ankle, name it in a list of changes, <code>"profile": "${PROFILE_NAME}"</code>, and run `
      + `<code>scripts/calibrated-scenarios.py</code> (${out(sectionUrl('37'), 'section 37')} of the model notes). The command then has to be adjusted: `
      + 'the same command gives another torque.</p>\n          <p>Any change of a value makes a new version. In a publication, give the version of the profile and '
      + `that of ReMoto: <q>${esc(model.name)}, version ${model.version} (${esc(model.status)}), ReMoto ${version || 'X.Y.Z'}</q>.</p>`,
    file: 'The file of the profile', scenariosButton: 'The scenarios', matrix: 'Validity matrix',
    english: '',
  },
  pt: {
    lang: 'pt-BR', locale: 'pt_BR', other: 'en',
    status: (s) => WORDS.status[s] ?? fail(`scripts/model-page-words.json has no Portuguese for the status "${s}"`),
    group: (g) => WORDS.groups[g] ?? fail(`scripts/model-page-words.json has no Portuguese for the group "${g}"`),
    called: 'Perfil do tornozelo do ReMoto',
    everywhere: 'o cenário inteiro',
    kind: (k) => WORDS.classes[k] ?? fail(`scripts/model-page-words.json has no Portuguese for the class "${k}"`),
    description: 'O conjunto de valores do ReMoto 4 para simular os quatro músculos do tornozelo de um adulto saudável: cada valor '
      + 'com a sua fonte, os cenários que o usam, o que ele reproduz e o que não reproduz.',
    skip: 'Ir para o conteúdo', eyebrow: ['Guia', 'Perfil do tornozelo'],
    lede: 'Um conjunto de valores do ReMoto para simular os músculos que movem o tornozelo de um adulto saudável, em qualquer tarefa. '
      + `Esta página descreve a versão ${model.version}, a atual: cada valor com a sua fonte, o que ela reproduz e o que não reproduz, e como usar.`,
    onThisPage: 'Nesta página',
    h: { what: 'O que é o perfil do tornozelo', versions: 'As versões do perfil', values: 'Os valores, cada um com a sua fonte', results: 'O que ele reproduz, e o que não reproduz', state: 'O teste com dados novos', scenarios: 'Os cenários públicos', use: 'Como usar e citar' },
    rail: { what: 'O que é', versions: 'Versões', values: 'Valores', results: 'Resultados', state: 'Dados novos', scenarios: 'Cenários', use: 'Uso' },
    what: `<p class="lead">O perfil do tornozelo é um conjunto de valores do ReMoto, cada um com a sua fonte, para simular os músculos que movem o tornozelo de um adulto saudável: o sóleo, os dois gastrocnêmios e o tibial anterior.</p>
          <p>Não é outro modelo. As equações são as do ReMoto, e o perfil diz que valores e opções elas recebem. Uns valores foram medidos em pessoas, outros vêm de outro modelo, e os demais foram ajustados aqui para a simulação chegar perto das pessoas.</p>
          <p>No simulador, não é preciso fazer nada para usá-lo: os cenários de “Comece por aqui” já vêm com ele e dizem qual é a versão. Os cenários originais mantêm os valores publicados e não o usam.</p>`,
    whatItGives: `<ul>
            <li><b>O que ele reproduz:</b> entre outras medidas, as taxas de disparo do sóleo e do gastrocnêmio medial em contrações constantes, com as fibras sensitivas desligadas, o torque máximo do tibial anterior, e o limiar e o tamanho do reflexo H.</li>
            <li><b>O que ele não reproduz:</b> entre outras medidas, o torque máximo do tríceps sural, que fica acima do das pessoas, a rigidez do tornozelo, a oscilação da força e as inibições recíproca e recorrente.</li>
            <li><b>Antes de usar uma medida como resultado,</b> procure-a nos <a href="#results">resultados</a> ou na <a href="../validity/">matriz de validade</a>. O que não está em nenhum dos dois não foi comparado com pessoas.</li>
            <li><b>Ele está em teste.</b> Parte das medidas acima ajudou a escolher os valores, e a versão ${model.version} <b>ainda não foi testada com dados novos</b>: <a href="#state">o que é esse teste</a>.</li>
          </ul>`,
    state: `<p>Concordar com os dados que ajudaram a escolher os valores não basta. Por isso existe um ${out(sectionUrl('42'), 'teste com dados novos')}: medidas de pessoas que não participaram da escolha, com as regras escritas antes das simulações e as previsões ${out(DEPOSIT, 'depositadas')} antes da comparação. As notas do modelo, em inglês, o chamam de <q lang="en">gate</q>.</p>
          <p>Ele foi feito em 30/12/2026, com a versão ${tested.version}, que <b>não passou</b>: acerta uma das doze medidas, a latência do reflexo H. Os valores de antes da calibração acertam a mesma, e ficam mais perto das pessoas em sete das doze. O ${out(gateUrl(), 'resultado')}, em inglês, tem todas as medidas.</p>
          <p>A versão ${model.version} veio depois e <b>ainda não passou por esse teste</b>. Nada diz ainda que ela vá melhor ali.</p>`,
    groupHead: ['Grupo de medidas', `Acertos da versão ${tested.version}`, 'Mínimo', `Veredito sobre a versão ${tested.version}`], hits: (hits, all) => `${hits} de ${all}`,
    versionsLead: `Esta página é sobre a versão ${model.version}. Um nome com número nunca muda os seus valores, então é o que se deve usar em trabalho que `
      + `outros vão repetir. O nome <code>ankle</code>, sozinho, é um atalho para a versão atual, hoje a ${current}. `
      + 'Cada cenário calibrado diz que versão usa, e os originais não usam nenhuma.',
    versionsHead: ['Versão', 'O que mudou', 'Situação', 'Notas'], section: 'seção',
    valuesLead: 'O perfil é uma lista de mudanças sobre um cenário: o que não está aqui fica como o cenário tem. '
      + `Os nomes em <code>código</code> são os do arquivo. Como os valores foram escolhidos está nas seções ${out(sectionUrl('37.9'), '37.9')}, ${out(sectionUrl('37.10'), '37.10')} e ${out(sectionUrl('37.15'), '37.15')} das notas do modelo.`,
    head: ['Onde', 'Valor', 'Origem'], source: 'De onde vem',
    resultsLead: `<p>As principais medidas, no motor da versão 4.14.0 do ReMoto. Nas contrações, os aferentes Ia, Ib e II estão desligados: com eles ligados, as taxas no recrutamento a 30% do sóleo e do gastrocnêmio medial ficam fora da faixa das pessoas. Algumas destas linhas foram usadas para escolher os valores, e por isso não são previsões: `
      + `a ${out(sectionUrl(RESULTS), `seção ${RESULTS}`)} das notas do modelo diz quais, e tem todas as linhas, as sementes e a condição de cada uma. `
      + 'O que as pessoas dão é uma faixa, uma média ± desvio-padrão ou uma mediana, como na fonte.</p>',
    resultsHead: ['Medida', 'Pessoas', `Versão ${model.version}`, 'Resultado'],
    rowsTitle: `O que mudou da versão ${tested.version} para a ${model.version}`,
    rowsLead: (n) => n === 0 ? `A <a href="../validity/">matriz de validade</a> recebe as linhas da versão ${model.version} no próximo lançamento. Até lá, elas estão ${out(`${BLOB}MODEL-NOTES.md`, 'nas notas do modelo')}, em inglês.`
      : `As tabelas acima dizem como a versão ${model.version} está. Aqui está o que ela ganhou e perdeu em relação à versão ${tested.version}, com a duração exata do pulso do nervo nas duas e, salvo onde se diz o contrário, com os aferentes desligados. Cada parte leva à sua linha na <a href="../validity/">matriz de validade</a>, que tem todos os números e está em inglês.`,
    row: 'a linha na matriz de validade, em inglês',
    scenariosLead: (n) => `${count(n, 'cenário público usa', 'cenários públicos usam')} a versão ${model.version}, cada um com as mudanças que a sua tarefa pede.`
      + (waiting ? ` Os outros cenários calibrados ainda serão refeitos com ela (issue ${out(`${REPO}/issues/194`, '#194')}).` : ''),
    compared: 'tem linha na matriz', notCompared: 'ainda não comparado com pessoas',
    comparedWith: 'sem linha própria na matriz: a linha da sua medida foi feita com', from: 'Escrito a partir de', changes: 'as mudanças dele',
    use: `<p>Para pôr o perfil em outro cenário do tornozelo, dê o nome dele numa lista de mudanças, <code>"profile": "${PROFILE_NAME}"</code>, e rode `
      + `<code>scripts/calibrated-scenarios.py</code> (${out(sectionUrl('37'), 'seção 37')} das notas do modelo). Depois é preciso ajustar o comando: `
      + 'o mesmo comando dá outro torque.</p>\n          <p>Qualquer mudança de um valor faz uma versão nova. Numa publicação, dê a versão do perfil e '
      + `a do ReMoto: <q lang="en">${esc(model.name)}, version ${model.version} (${esc(model.status)}), ReMoto ${version || 'X.Y.Z'}</q>.</p>`,
    file: 'O arquivo do perfil', scenariosButton: 'Os cenários', matrix: 'Matriz de validade',
    english: '<p>As fontes dos valores estão em inglês, como nos arquivos de onde vêm.</p>',
  },
};

// ---------------------------------------------------------------- the page

function chrome(lang) {
  const name = `docs/guide/${lang === 'pt' ? 'pt/' : ''}glossary/index.html`;
  const html = read(name);
  const block = (pattern, what) => (html.match(pattern) ?? fail(`${name} has no ${what} to take`))[0];
  return {
    top: block(/<header class="top">[\s\S]*?<\/header>/, 'top bar').replaceAll('glossary/', 'ankle-model/'),
    bar: block(/<nav class="secoes"[^>]*>[\s\S]*?<\/nav>/, 'bar of the guide').replace(' aria-current="page"', '')
      .replace('<a href="../ankle-model/"', '<a href="../ankle-model/" aria-current="page"'),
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
  const gate = Object.entries(tested.gate).map(([group, verdict]) => {
    const [hits, all, needed] = WORDS.hits[group];
    return `              <tr><td>${esc(t.group(group))}</td><td>${t.hits(hits, all)}</td><td>${needed}</td><td>${esc(WORDS.verdict[verdict][lang])}</td></tr>`;
  }).join('\n');

  const parts = WORDS.parts.map((part) => `        <h3>${esc(part[lang])}</h3>
${Object.entries(part.values).map(([key, name]) => {
    const lines = values.get(key);
    const sources = [...new Set(lines.map((l) => l.why))];
    return `        <div class="am-value">
          <p class="am-name"><b>${esc(name[lang])}</b> <code>${esc(key.replace(/ (gammaCa|axonThresholdSTD|IaIn|TR)$/, ''))}</code></p>
          <div class="tbl-wrap"><table>
            <thead><tr><th>${esc(t.head[0])}</th><th>${esc(t.head[1])}</th><th>${esc(t.head[2])}</th></tr></thead>
            <tbody>
${lines.map((l) => `              <tr><td>${esc(l.where === ALL ? t.everywhere : l.where)}</td><td>${esc(l.value)}</td><td>${esc(t.kind(l.kind))}</td></tr>`).join('\n')}
            </tbody>
          </table></div>
          <details><summary>${esc(t.source)}</summary>
${sources.map((why) => `            <p${inEnglish}>${source(why)}</p>`).join('\n')}
          </details>
        </div>`;
  }).join('\n')}`).join('\n');

  const measures = WORDS.results.map((group) => `        <h3>${esc(group[lang])}</h3>
        <div class="tbl-wrap"><table class="am-results">
            <thead><tr>${t.resultsHead.map((h) => `<th>${esc(h)}</th>`).join('')}</tr></thead>
            <tbody>
${group.rows.map(({ row, mark, [lang]: [what, verdict] }) => {
    const { people, gives } = against.get(row);
    return `              <tr><td>${esc(what)}</td><td>${cell(people, lang)}</td><td>${cell(gives, lang)}</td><td><span class="vm-st vm-st-${mark}">${esc(verdict)}</span></td></tr>`;
  }).join('\n')}
            </tbody>
        </table></div>${group.note ? `
        <div class="prose">
          <p>${source(group.note[lang])}</p>
        </div>` : ''}`).join('\n');

  const results = rows.map((row) => {
    const [head, lines] = told(row, lang);
    return `          <li class="am-row">
            <p class="vm-measure">${esc(head)}</p>
            <ul>
${lines.map((line) => `              <li>${esc(line)}</li>`).join('\n')}
            </ul>
            <p><a href="../validity/#${row.id}">${esc(t.row)}</a></p>
          </li>`;
  }).join('\n');

  // false, or the id of the scenario with which the row was made; a test of pyremoto holds the two to the matrix
  const comparison = (s) => typeof s.compared === 'string'
    ? `${esc(t.comparedWith)} <a href="../scenarios/#${s.compared}">${title(s.compared, guide)}</a>`
    : esc(s.compared === false ? t.notCompared : t.compared);
  const used = scenarios.map((s) => `          <li>
            <b><a href="../scenarios/#${s.id}">${title(s.id, guide)}</a></b>
            <i>${esc(s.id)} &middot; ${comparison(s)}</i>
            <p>${esc(t.from)} <a href="../scenarios/#${s.from}"><code>${esc(s.from)}</code></a>; ${out(`${BLOB}${CALIBRATED}/${s.id}.diff.json`, esc(t.changes))}.</p>
          </li>`).join('\n');

  const body = {
    what: `        <div class="prose">
          ${t.what}
          ${t.whatItGives}
        </div>`,
    state: `        <div class="prose">
          ${t.state}
        </div>
        <div class="tbl-wrap"><table class="am-gate">
            <thead><tr>${t.groupHead.map((h) => `<th>${esc(h)}</th>`).join('')}</tr></thead>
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
          ${t.resultsLead}
        </div>
${measures}
        <h3>${esc(t.rowsTitle)}</h3>
        <div class="prose">
          <p>${t.rowsLead(rows.length)}</p>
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
  return `<!DOCTYPE html>
<html lang="${t.lang}">

<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>${esc(t.called)}</title>
  <meta name="description"
    content="${esc(t.description)}">
  <meta name="theme-color" content="#1f5f99">
  <meta property="og:title" content="${esc(t.called)}">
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
      <h1>${esc(t.called)}</h1>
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

for (const lang of ['en', 'pt']) {
  const file = `docs/guide/${lang === 'pt' ? 'pt/' : ''}ankle-model/index.html`;
  const html = page(lang);
  if (!check) {
    mkdirSync(dirname(join(ROOT, file)), { recursive: true });
    writeFileSync(join(ROOT, file), html);
  }
  console.log(`${file}: ${values.size} values, ${scenarios.length} scenarios, ${rowsOf(lang).length} rows, links to ${REF}${check ? ', not written' : ''}`);
}
