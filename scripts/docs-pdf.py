# -*- coding: utf-8 -*-
"""The whole documentation of ReMoto in one PDF, with a table of contents, in each language of the site.

It gathers, in this order: what each item of docs/ is (written here, in the language of the PDF),
the home page of the project site, the seven pages of the guide, a chapter written for the PDF that
takes the reader through the command line and pyremoto step by step (scripts/docs-pdf/cli-python.*.md,
one per language), README.md and docs/current-version.md (these two exist only in English). Chrome or Edge prints the HTML to PDF,
with the bookmarks of the headings; a second print writes the page of each entry in the table of
contents, read from those bookmarks.

    python scripts/docs-pdf.py            # both languages
    python scripts/docs-pdf.py pt         # one of them

Writes docs/downloads/ReMoto-documentacao.pdf (pt) and docs/downloads/ReMoto-documentation.pdf (en),
linked from the guide. Run it again when the site, the README, current-version.md or the command line
change (the options of the command line are written out in the chapter), and
before a release, so that the PDF served is the one of the version online.

Needs Python 3 with beautifulsoup4, markdown and pypdf, and Chrome or Edge.
"""
import datetime
import html
import os
import re
import subprocess
import sys
import tempfile
from urllib.parse import urljoin, urlparse

import markdown
from bs4 import BeautifulSoup
from pypdf import PdfReader

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DOCS = os.path.join(ROOT, 'docs')
SITE = 'https://remoto.psigama.com/'
GITHUB = 'https://github.com/remoto-simulator/remoto/blob/master/'

OUT = {'pt': 'ReMoto-documentacao.pdf', 'en': 'ReMoto-documentation.pdf'}

# the pages of the site, in the order of the menu of the guide: (file under docs/, id in the PDF)
PAGES = {
    'pt': [('pt/index.html', 'site'), ('guide/pt/index.html', 'guia'), ('guide/pt/scenarios/index.html', 'cenarios'),
           ('guide/pt/simulation/index.html', 'simulacao'), ('guide/pt/models/index.html', 'modelos'),
           ('guide/pt/scripting/index.html', 'scripts'), ('guide/pt/glossary/index.html', 'glossario'),
           ('guide/pt/teaching/index.html', 'roteiro')],
    'en': [('index.html', 'site'), ('guide/index.html', 'guide'), ('guide/scenarios/index.html', 'scenarios'),
           ('guide/simulation/index.html', 'simulation'), ('guide/models/index.html', 'models'),
           ('guide/scripting/index.html', 'scripting'), ('guide/glossary/index.html', 'glossary'),
           ('guide/teaching/index.html', 'teaching')],
}
MARKDOWN = [('README.md', 'readme'), ('docs/current-version.md', 'current-version')]
# written for the PDF, one per language: the way into the command line and pyremoto, step by step
TUTORIAL = 'scripts/docs-pdf/cli-python.{lang}.md'

T = {
    'pt': {
        'title': 'ReMoto — documentação completa',
        'sub': 'O site do projeto, o guia, o README e a descrição técnica da versão atual, num só arquivo',
        'made': 'Gerado em {date} a partir do commit {commit} do repositório remoto-simulator/remoto.',
        'online': 'A versão do ReMoto no ar está em https://remoto.psigama.com/; o código, em '
                  'https://github.com/remoto-simulator/remoto.',
        'toc': 'Índice',
        'p1': 'Parte I — Como a documentação está organizada',
        'p2': 'Parte II — O site do projeto',
        'p3': 'Parte III — O guia',
        'p4': 'Parte IV — Linha de comando e Python, passo a passo',
        'p5': 'Parte V — README do repositório',
        'p6': 'Parte VI — A versão atual, em detalhe (current-version.md)',
        'english': 'Este documento existe só em inglês e segue como está no repositório.',
        'map': 'O que há na pasta docs/',
        'roles': 'Os dois documentos do repositório',
        'item': 'Item', 'what': 'O que é',
    },
    'en': {
        'title': 'ReMoto — the complete documentation',
        'sub': 'The project site, the guide, the README and the technical description of the current version, '
               'in one file',
        'made': 'Generated on {date} from commit {commit} of the repository remoto-simulator/remoto.',
        'online': 'The version of ReMoto online is at https://remoto.psigama.com/; the code, at '
                  'https://github.com/remoto-simulator/remoto.',
        'toc': 'Contents',
        'p1': 'Part I — How the documentation is organized',
        'p2': 'Part II — The project site',
        'p3': 'Part III — The guide',
        'p4': 'Part IV — The command line and Python, step by step',
        'p5': 'Part V — The README of the repository',
        'p6': 'Part VI — The current version in detail (current-version.md)',
        'english': '',
        'map': 'What is in the docs/ folder',
        'roles': 'The two documents of the repository',
        'item': 'Item', 'what': 'What it is',
    },
}

# What each item of docs/ is. Every file of the folder must be described by one of these
# patterns, or the script stops and names it (a new file gets its explanation here).
ITEMS = [
    ('index.html', {
        'pt': 'A página inicial do site em inglês (https://remoto.psigama.com/): o que o ReMoto simula, do comando '
              'descendente ao torque no tornozelo, as formas de rodar (navegador, linha de comando, Python), todas as '
              'versões do ReMoto desde 2008, com os downloads das antigas, os artigos por trás dos modelos e os '
              'créditos. Está na Parte II deste PDF, na versão em português.',
        'en': 'The home page of the site in English (https://remoto.psigama.com/): what ReMoto simulates, from the '
              'descending command to the ankle torque, the ways to run it (browser, command line, Python), every '
              'version of ReMoto since 2008, with the downloads of the old ones, the papers behind the models and the '
              'credits. It is Part II of this PDF.'}),
    ('pt/index.html', {
        'pt': 'A mesma página inicial em português (/pt/). É a Parte II deste PDF.',
        'en': 'The same home page in Portuguese (/pt/). The Portuguese PDF has it as its Part II.'}),
    ('pt/guia/index.html', {
        'pt': 'Um redirecionamento: o guia rápido em português morava em /pt/guia/ e mudou para /guide/pt/. A página '
              'só leva ao endereço novo, para que links antigos continuem funcionando.',
        'en': 'A redirect: the quick guide in Portuguese lived at /pt/guia/ and moved to /guide/pt/. The page only '
              'sends to the new address, so that old links keep working.'}),
    ('guide/index.html', {
        'pt': 'O guia rápido em inglês (/guide/): do cenário escolhido ao gráfico baixado — abrir o simulador, rodar, '
              'ler os resultados, editar um cenário, montar uma simulação própria, guardar o trabalho, e rodar fora '
              'do navegador (na sua máquina, na linha de comando e em Python). Em português, é o primeiro capítulo da '
              'Parte III.',
        'en': 'The quick guide (/guide/): from the scenario chosen to the chart downloaded — open the simulator, run, '
              'read the results, edit a scenario, build a simulation of your own, keep your work, and run outside the '
              'browser (on your machine, on the command line and in Python). First chapter of Part III.'}),
    ('guide/scenarios/index.html', {
        'pt': 'Os cenários públicos, um por um (/guide/scenarios/): o que cada um reproduz, agrupados por tema — '
              'contração e recrutamento, reflexos e estimulação do nervo, comando descendente, inibição recorrente, '
              'proprioceptores, postura, doenças desmielinizantes, o modelo completo e os cenários de ensino.',
        'en': 'The public scenarios, one by one (/guide/scenarios/): what each one reproduces, grouped by theme — '
              'contraction and recruitment, reflexes and nerve stimulation, descending command, recurrent '
              'inhibition, proprioceptors, posture, demyelinating diseases, the full model and the teaching '
              'scenarios.'}),
    ('guide/simulation/index.html', {
        'pt': 'Por dentro de uma simulação (/guide/simulation/): o que acontece depois do clique em Rodar — o que é '
              'construído, o relógio e cada passo da integração, de onde vem e como se propaga um disparo, a '
              'membrana, os proprioceptores e o caminho de volta, por que duas execuções dão os mesmos números e o '
              'que sai no fim.',
        'en': 'Inside a simulation (/guide/simulation/): what happens after the click on Run — what is built, the '
              'clock and each step of the integration, where a spike comes from and how it travels, the membrane, '
              'the proprioceptors and the way back, why two runs give the same numbers and what comes out.'}),
    ('guide/models/index.html', {
        'pt': 'Os modelos (/guide/models/): o que cada elemento é de fato — o motoneurônio e o interneurônio, as '
              'sinapses por condutância, os tratos descendentes e o ruído, a condução no nervo e a estimulação, o '
              'fuso e o órgão tendinoso, o abalo e o potencial de cada unidade motora, a força e o EMG, o torque na '
              'articulação, o que é fixo e o que dá para trocar, e as obras citadas.',
        'en': 'The models (/guide/models/): what each element really is — the motoneuron and the interneuron, '
              'conductance-based synapses, the descending tracts and the noise, conduction in the nerve and '
              'stimulation, the spindle and the tendon organ, the twitch and the potential of each motor unit, force '
              'and EMG, the ankle torque, what is fixed and what can be changed, and the works cited.'}),
    ('guide/scripting/index.html', {
        'pt': 'Fora do navegador (/guide/scripting/): a linha de comando (remoto run, sweep, converge, validate...), '
              'a API REST e o pacote Python pyremoto, com exemplos. Quem começa do zero encontra na Parte IV deste '
              'PDF o caminho passo a passo, da instalação do Java ao primeiro script, e a referência de todas as '
              'opções.',
        'en': 'Outside the browser (/guide/scripting/): the command line (remoto run, sweep, converge, validate...), '
              'the REST API and the Python package pyremoto, with examples. Anyone starting from nothing finds in '
              'Part IV of this PDF the way in, step by step, from installing Java to the first script, and the '
              'reference of every option.'}),
    ('guide/glossary/index.html', {
        'pt': 'O glossário (/guide/glossary/): os termos e as siglas do simulador e da neurofisiologia que ele usa.',
        'en': 'The glossary (/guide/glossary/): the terms and abbreviations of the simulator and of the '
              'neurophysiology it uses.'}),
    ('guide/teaching/index.html', {
        'pt': 'O roteiro didático (/guide/teaching/): quatro experimentos em sequência, do neurônio ao reflexo — '
              'recrutamento sem sinapses, comando descendente e variabilidade da força, arco reflexo e curva M/H, '
              'condicionamento medular por inibição recíproca —, com orientações práticas para a aula.',
        'en': 'The teaching guide (/guide/teaching/): four experiments in sequence, from the neuron to the reflex — '
              'recruitment without synapses, descending command and force variability, the reflex arc and the M/H '
              'recruitment curve, spinal conditioning by reciprocal inhibition — with practical advice for the '
              'class.'}),
    ('guide/pt/', {
        'pt': 'As mesmas sete páginas do guia em português, em /guide/pt/ (índice, cenários, simulação, modelos, '
              'scripts, glossário e roteiro). São a Parte III deste PDF.',
        'en': 'The same seven pages of the guide in Portuguese, under /guide/pt/. The Portuguese PDF has them as '
              'its Part III.'}),
    ('404.html', {
        'pt': 'A página "não encontrada", servida no lugar de qualquer endereço do site que não existe.',
        'en': 'The "not found" page, served in place of any address of the site that does not exist.'}),
    ('.nojekyll', {
        'pt': 'Arquivo vazio que diz ao GitHub Pages para servir a pasta como está, sem processá-la com o Jekyll. '
              'O site hoje é servido pela própria aplicação; o arquivo ficou do tempo do Pages.',
        'en': 'An empty file that tells GitHub Pages to serve the folder as it is, without Jekyll. The site is '
              'served by the application itself today; the file is left from the time of Pages.'}),
    ('favicon.ico', {
        'pt': 'O ícone do site na aba do navegador.',
        'en': 'The icon of the site in the browser tab.'}),
    ('assets/site.css', {
        'pt': 'A folha de estilo de todas as páginas do site: cores, tipografia, o cabeçalho, as seções numeradas, as '
              'figuras e a versão para celular.',
        'en': 'The style sheet of every page of the site: colours, type, the header, the numbered sections, the '
              'figures and the layout for phones.'}),
    ('assets/site.js', {
        'pt': 'O script comum das páginas: preenche o e-mail de contato a partir do domínio em que o site está e '
              'mostra no cabeçalho a versão no ar, lida do servidor (api/site).',
        'en': 'The common script of the pages: it fills in the contact e-mail from the domain the site is served '
              'at, and shows in the header the version online, read from the server (api/site).'}),
    ('assets/lang.js', {
        'pt': 'Escolhe o idioma em que uma página abre: a escolha guardada da pessoa ou, sem ela, o idioma do '
              'navegador. Sem JavaScript, o seletor EN · PT continua funcionando como link.',
        'en': 'Chooses the language a page opens in: the choice the person made or, without one, the language of '
              'the browser. Without JavaScript the EN · PT switch still works as a link.'}),
    ('assets/recording.js', {
        'pt': 'A mira da Figura 1 da página inicial: o ponteiro ou as setas a movem sobre o registro simulado, e a '
              'leitura abaixo mostra os valores.',
        'en': 'The crosshair of Fig. 1 of the home page: the pointer or the arrow keys move it over the simulated '
              'recording, and the readout shows the values.'}),
    ('assets/raster-soleus.png', {
        'pt': 'Os disparos das unidades motoras do sóleo, desenhados na Figura 1 da página inicial.',
        'en': 'The spikes of the motor units of the soleus, drawn in Fig. 1 of the home page.'}),
    ('assets/og-image.png', {
        'pt': 'A imagem que aparece quando um link do site é compartilhado (redes sociais, mensageiros).',
        'en': 'The picture shown when a link to the site is shared (social networks, messaging apps).'}),
    ('assets/remoto-icon.svg', {
        'pt': 'O ícone do ReMoto, no cabeçalho e no rodapé das páginas.',
        'en': 'The icon of ReMoto, in the header and the footer of the pages.'}),
    ('assets/apple-touch-icon.png', {
        'pt': 'O ícone usado quando o site é adicionado à tela inicial de um celular.',
        'en': 'The icon used when the site is added to the home screen of a phone.'}),
    ('assets/guia/', {
        'pt': 'As capturas de tela do guia rápido (início, resultados e editor), uma por idioma. São geradas pelo '
              'script scripts/guide-screenshots.mjs, que abre o simulador e fotografa cada tela.',
        'en': 'The screenshots of the quick guide (start, results and editor), one per language. They are made by '
              'scripts/guide-screenshots.mjs, which opens the simulator and photographs each screen.'}),
    ('downloads/ReMoto-documenta', {
        'pt': 'Este PDF, nos dois idiomas: ReMoto-documentacao.pdf (português) e ReMoto-documentation.pdf (inglês), '
              'gerados por scripts/docs-pdf.py e ligados no guia.',
        'en': 'This PDF, in both languages: ReMoto-documentation.pdf (English) and ReMoto-documentacao.pdf '
              '(Portuguese), made by scripts/docs-pdf.py and linked from the guide.'}),
    ('downloads/', {
        'pt': 'As versões antigas do ReMoto, para quem precisa reproduzir um trabalho feito com elas: o ReMoto 1.1.5 '
              '(2008), o 2.0 (código e instalador para Windows), o 2.1 e o 2.2 beta. A página inicial tem a tabela '
              'com a data e o que cada uma trouxe.',
        'en': 'The old versions of ReMoto, for anyone who needs to reproduce work done with them: ReMoto 1.1.5 '
              '(2008), 2.0 (source and Windows installer), 2.1 and 2.2 beta. The home page has the table with the '
              'date and what each one brought.'}),
    ('uml-original/', {
        'pt': 'Os diagramas UML do código original (Java 8, Struts), no formato .ucls do plugin ObjectAid do Eclipse: '
              'o modelo (articulação, músculo, fábricas), o servlet e o simulador de fusos. Servem de mapa para quem '
              'compara o código novo com o antigo; abrem no Eclipse com o ObjectAid.',
        'en': 'The UML diagrams of the original code (Java 8, Struts), in the .ucls format of the ObjectAid plug-in '
              'for Eclipse: the model (joint, muscle, factories), the servlet and the spindle simulator. They are a '
              'map for anyone comparing the new code with the old one; they open in Eclipse with ObjectAid.'}),
    ('current-version.md', {
        'pt': 'A descrição técnica da versão atual, em inglês: tecnologias, módulos, como rodar e implantar, a API '
              'REST, o formato dos cenários e dos resultados, o motor original e as diferenças deliberadas em relação '
              'ao código antigo. É a Parte VI deste PDF.',
        'en': 'The technical description of the current version: stack, modules, how to run and deploy, the REST '
              'API, the format of scenarios and results, the original engine and the deliberate differences from the '
              'old code. It is Part VI of this PDF.'}),
]

ROLES = {
    'pt': '<p><b>README.md</b>, na raiz do repositório, é a porta de entrada para quem chega pelo GitHub: o que é o '
          'ReMoto, o que o repositório contém, a comparação entre a versão antiga e a nova, o que a versão atual '
          'oferece, como começar e como citar. É a Parte V.</p>'
          '<p><b>docs/current-version.md</b> é o manual técnico de quem mantém, implanta ou integra o ReMoto: a '
          'arquitetura, cada rota da API, os formatos de arquivo, os limites do servidor e as decisões de projeto, '
          'com as razões. É a Parte VI.</p>'
          '<p>Os dois existem só em inglês, a língua do código; as páginas do site e do guia existem nos dois '
          'idiomas.</p>',
    'en': '<p><b>README.md</b>, at the root of the repository, is the way in for anyone arriving from GitHub: what '
          'ReMoto is, what the repository holds, the comparison between the old and the new version, what the '
          'current version offers, how to start and how to cite. It is Part V.</p>'
          '<p><b>docs/current-version.md</b> is the technical manual for whoever maintains, deploys or integrates '
          'ReMoto: the architecture, every route of the API, the file formats, the limits of the server and the '
          'design decisions, with their reasons. It is Part VI.</p>'
          '<p>Both exist only in English, the language of the code; the pages of the site and of the guide exist in '
          'both languages.</p>',
}

CSS = """
@page { size: A4; margin: 20mm 18mm 20mm 18mm;
  @bottom-center { content: counter(page); font: 9pt Georgia, serif; color: #666; } }
@page :first { @bottom-center { content: none; } }
html { font: 10.5pt/1.5 Georgia, 'Times New Roman', serif; color: #1b1b1b; }
body { margin: 0; }
h1, h2, h3, h4, h5 { font-family: 'Segoe UI', Arial, sans-serif; color: #163f66; line-height: 1.25;
  break-after: avoid; }
h1 { font-size: 22pt; margin: 0 0 8mm; padding-bottom: 3mm; border-bottom: 2px solid #1f5f99; }
h2 { font-size: 16pt; margin: 9mm 0 3mm; }
h3 { font-size: 12.5pt; margin: 6mm 0 2mm; }
h4 { font-size: 11pt; margin: 4mm 0 1.5mm; }
h5 { font-size: 10.5pt; margin: 3mm 0 1mm; }
.part { break-before: page; }
.chapter { break-before: page; }
.chapter > .lede { font-size: 12pt; color: #333; }
a { color: #1f5f99; text-decoration: none; }
code, pre { font-family: Consolas, 'Courier New', monospace; font-size: 9pt; }
code { background: #f1f4f8; padding: 0 2px; }
pre { background: #f6f8fa; border: 1px solid #dde3ea; padding: 3mm; white-space: pre-wrap;
  overflow-wrap: anywhere; break-inside: avoid; }
pre code { background: none; padding: 0; }
table { border-collapse: collapse; width: 100%; margin: 3mm 0; font-size: 9pt; break-inside: auto; }
th, td { border: 1px solid #d4dbe3; padding: 1.5mm 2mm; text-align: left; vertical-align: top; }
thead th { background: #eef3f8; }
tr { break-inside: avoid; }
img, svg { max-width: 100%; height: auto; }
figure { margin: 4mm 0; break-inside: avoid; }
figcaption { font-size: 9pt; color: #555; }
blockquote { margin: 3mm 0; padding: 1mm 4mm; border-left: 3px solid #1f5f99; color: #333; }
.cover { height: 250mm; display: flex; flex-direction: column; justify-content: center; }
.cover h1 { font-size: 30pt; border: 0; }
.cover .sub { font-size: 14pt; color: #333; }
.cover .made { margin-top: 20mm; font-size: 10pt; color: #555; }
.toc { break-before: page; }
.toc ol { list-style: none; margin: 0; padding: 0; }
.toc li { margin: 0; }
.toc a { display: flex; color: #1b1b1b; }
.toc a .t { flex: 0 1 auto; }
.toc a .dots { flex: 1 1 auto; border-bottom: 1px dotted #999; margin: 0 2mm 1.2mm; }
.toc a .p { flex: 0 0 auto; }
.toc .l1 { font: bold 11pt 'Segoe UI', Arial, sans-serif; margin-top: 4mm; color: #163f66; }
.toc .l2 { padding-left: 6mm; font-size: 10pt; margin-top: 1mm; }
.toc .l3 { padding-left: 12mm; font-size: 9pt; color: #333; }
.toc .l4 { padding-left: 18mm; font-size: 8.5pt; color: #555; }
.note { font-style: italic; color: #555; }
figcaption > b:first-child, figcaption > strong:first-child, caption > b:first-child,
caption > strong:first-child { margin-right: .35em; }
.map td:first-child { white-space: nowrap; font-family: Consolas, monospace; font-size: 8.5pt; }
"""


def chrome():
    for p in (r'C:\Program Files\Google\Chrome\Application\chrome.exe',
              r'C:\Program Files (x86)\Google\Chrome\Application\chrome.exe',
              r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe',
              '/usr/bin/google-chrome', '/usr/bin/chromium'):
        if os.path.exists(p):
            return p
    sys.exit('Chrome or Edge not found')


def file_uri(path):
    return 'file:///' + os.path.abspath(path).replace('\\', '/')


class Book:
    def __init__(self, lang):
        self.lang = lang
        self.t = T[lang]
        self.pages = {f: pid for f, pid in PAGES[lang]}
        self.pages.update({'README.md': 'readme', 'docs/current-version.md': 'current-version'})
        self.toc = []  # (level, id, text)

    # ---- links of a page of the site, rewritten for one file
    def target(self, href, page_file):
        """Where a link of the page goes in the PDF: an anchor when the page is in it, an address otherwise."""
        if href.startswith(('mailto:', 'javascript:')):
            return href
        if href.startswith('#'):
            return '#' + self.pages[page_file] + '--' + href[1:]
        url = urljoin(SITE + page_file, href)
        u = urlparse(url)
        if u.netloc != urlparse(SITE).netloc:
            return url
        path = u.path.lstrip('/')
        for candidate in (path, path + 'index.html', path.rstrip('/') + '/index.html'):
            if candidate in self.pages:
                pid = self.pages[candidate]
                return '#' + pid + ('--' + u.fragment if u.fragment else '')
        return url

    def localize(self, root, page_file, pid, base_dir):
        for tag in root.find_all(id=True):
            tag['id'] = pid + '--' + tag['id']
        for a in root.find_all('a', href=True):
            a['href'] = self.target(a['href'], page_file)
        for img in root.find_all(['img', 'image', 'source']):
            for attr in ('src', 'href', 'xlink:href'):
                v = img.get(attr)
                if v and not re.match(r'^(https?:|data:|file:)', v):
                    img[attr] = file_uri(os.path.join(base_dir, v))
            img.attrs.pop('srcset', None)
            img.attrs.pop('loading', None)

    def heading(self, tag, level, text, hid):
        self.toc.append((level, hid, text))
        return '<h%d id="%s">%s</h%d>' % (level, hid, tag, level)

    def shift(self, root, pid, by, deepest=3):
        """Headings one level down, each with an id, and the sections (h3 after the shift) into the contents."""
        for h in sorted(root.find_all(['h1', 'h2', 'h3', 'h4', 'h5']), key=lambda h: -int(h.name[1])):
            h.name = 'h%d' % min(6, int(h.name[1]) + by)
        n = 0
        for h in root.find_all(['h%d' % k for k in range(3, deepest + 1)]):
            n += 1
            if not h.get('id'):
                h['id'] = '%s--h%d' % (pid, n)
            self.toc.append((int(h.name[1]), h['id'], h.get_text(' ', strip=True)))

    # ---- the parts
    def site_page(self, page_file, pid):
        path = os.path.join(DOCS, page_file)
        soup = BeautifulSoup(open(path, encoding='utf-8').read(), 'html.parser')
        for bad in soup.select('script, noscript, header.top, nav, footer, .cta, form, button, .sec-no'):
            bad.decompose()
        hero = soup.select_one('.hero')
        title = (hero.h1.get_text(' ', strip=True) if hero and hero.h1
                 else soup.title.get_text(strip=True))
        eyebrow = hero.select_one('.eyebrow') if hero else None
        name = eyebrow.get_text(' ', strip=True).split('·')[0].strip() if eyebrow else ''
        lede = hero.select_one('.lede') if hero else None
        main = soup.find('main') or soup.body
        at = len(self.toc)  # the chapter comes before its sections in the contents
        self.localize(main, page_file, pid, os.path.dirname(path))
        if lede:
            self.localize(lede, page_file, pid, os.path.dirname(path))
        self.shift(main, pid, 1)
        title = re.sub(r'\s+([.,;:])', r'\1', title)  # "baixado ." from the highlighted span
        head = (name + ': ' if name and name.lower() not in title.lower() else '') + title
        self.toc.insert(at, (2, pid, head))
        return ('<section class="chapter"><h2 id="%s">%s</h2>%s%s</section>'
                % (pid, html.escape(head), str(lede) if lede else '', main.decode_contents()))

    def markdown_part(self, rel, pid, own=False):
        """A Markdown file as a chapter; own: written for this PDF, in its language, with subsections in the contents."""
        text = open(os.path.join(ROOT, rel), encoding='utf-8').read()
        body = markdown.markdown(text, extensions=['tables', 'fenced_code', 'toc', 'sane_lists'])
        soup = BeautifulSoup(body, 'html.parser')
        base = os.path.dirname(os.path.join(ROOT, rel))
        for tag in soup.find_all(id=True):
            tag['id'] = pid + '--' + tag['id']
        for a in soup.find_all('a', href=True):
            h = a['href']
            if h.startswith('#'):
                a['href'] = '#' + pid + '--' + h[1:]
            elif not re.match(r'^[a-z]+:', h):
                target = os.path.normpath(os.path.join(os.path.dirname(rel), h.split('#')[0])).replace('\\', '/')
                if target in self.pages:
                    a['href'] = '#' + self.pages[target]
                else:
                    a['href'] = GITHUB + target
        for img in soup.find_all('img'):
            if not re.match(r'^(https?:|data:)', img.get('src', '')):
                img['src'] = file_uri(os.path.join(base, img['src']))
        first = soup.find('h1')
        title = first.get_text(' ', strip=True) if first else rel
        if first:
            first.decompose()
        for img in soup.find_all('img', attrs={'align': 'left'}):
            img.decompose()  # the icon beside the title of the README
        if own:
            self.toc.append((2, pid, title))
            self.shift(soup, pid, 1, deepest=4)
            return '<section class="chapter"><h2 id="%s">%s</h2>%s</section>' % (pid, html.escape(title), str(soup))
        self.toc.append((2, pid, title + ' (' + rel + ')'))
        self.shift(soup, pid, 1)
        note = '<p class="note">%s</p>' % self.t['english'] if self.t['english'] else ''
        return ('<section class="chapter" lang="en"><h2 id="%s">%s</h2>%s%s</section>'
                % (pid, html.escape(title + ' (' + rel + ')'), note, str(soup)))

    def map_part(self):
        files = []
        for dirpath, _, names in os.walk(DOCS):
            for n in names:
                files.append(os.path.relpath(os.path.join(dirpath, n), DOCS).replace('\\', '/'))
        rows, missing = [], []
        described = {}
        for f in sorted(files):
            for key, text in ITEMS:
                if f == key or f.startswith(key):
                    described.setdefault(key, []).append(f)
                    break
            else:
                missing.append(f)
        if missing:
            sys.exit('docs/ has files without an explanation in ITEMS: ' + ', '.join(missing))
        for key, text in ITEMS:
            got = described.get(key, [])
            if not got:
                continue
            shown = key if len(got) == 1 else key + ' (' + str(len(got)) + ')'
            listed = '' if len(got) == 1 else '<br><small>' + '<br>'.join(
                html.escape(g[len(key):] if key.endswith('/') else g) for g in got) + '</small>'
            rows.append('<tr><td>docs/%s%s</td><td>%s</td></tr>' % (html.escape(shown), listed, html.escape(text[self.lang])))
        self.toc.append((2, 'map', self.t['map']))
        self.toc.append((2, 'roles', self.t['roles']))
        return ('<section class="chapter"><h2 id="map">%s</h2><table class="map"><thead><tr><th>%s</th><th>%s</th>'
                '</tr></thead><tbody>%s</tbody></table></section>'
                '<section><h2 id="roles">%s</h2>%s</section>'
                % (self.t['map'], self.t['item'], self.t['what'], ''.join(rows), self.t['roles'], ROLES[self.lang]))

    def build(self, pages=None):
        self.toc = []
        t = self.t
        parts = []

        def part(key, pid, content):
            self.toc.append((1, pid, t[key]))
            parts.append('<section class="part"><h1 id="%s">%s</h1>%s</section>' % (pid, t[key], content()))

        site, guide = PAGES[self.lang][0], PAGES[self.lang][1:]
        part('p1', 'part1', self.map_part)
        part('p2', 'part2', lambda: self.site_page(*site))
        part('p3', 'part3', lambda: ''.join(self.site_page(f, pid) for f, pid in guide))
        part('p4', 'part4', lambda: self.markdown_part(TUTORIAL.format(lang=self.lang), 'cli', own=True))
        part('p5', 'part5', lambda: self.markdown_part(*MARKDOWN[0]))
        part('p6', 'part6', lambda: self.markdown_part(*MARKDOWN[1]))

        items = []
        for level, hid, text in self.toc:
            p = str(pages.get(hid, '')) if pages else '00'
            items.append('<li class="l%d"><a href="#%s"><span class="t">%s</span><span class="dots"></span>'
                         '<span class="p">%s</span></a></li>' % (level, hid, html.escape(text), p))
        commit = subprocess.run(['git', '-C', ROOT, 'rev-parse', '--short', 'HEAD'], capture_output=True,
                                text=True).stdout.strip()
        date = datetime.date.today().strftime('%d/%m/%Y' if self.lang == 'pt' else '%Y-%m-%d')
        cover = ('<section class="cover"><h1>%s</h1><p class="sub">%s</p><p class="made">%s<br>%s</p></section>'
                 % (t['title'], t['sub'], t['made'].format(date=date, commit=commit), t['online']))
        toc = '<nav class="toc"><h1>%s</h1><ol>%s</ol></nav>' % (t['toc'], ''.join(items))
        return ('<!DOCTYPE html><html lang="%s"><head><meta charset="utf-8"><title>%s</title><style>%s</style>'
                '</head><body>%s%s%s</body></html>'
                % ('pt-BR' if self.lang == 'pt' else 'en', t['title'], CSS, cover, toc, ''.join(parts)))


def print_pdf(html_text, out):
    with tempfile.TemporaryDirectory() as tmp:
        src = os.path.join(tmp, 'doc.html')
        open(src, 'w', encoding='utf-8').write(html_text)
        subprocess.run([chrome(), '--headless=new', '--disable-gpu', '--no-pdf-header-footer',
                        '--generate-pdf-document-outline', '--allow-file-access-from-files',
                        '--user-data-dir=' + os.path.join(tmp, 'profile'),
                        '--print-to-pdf=' + out, file_uri(src)], check=True, capture_output=True)


def outline_pages(pdf, toc):
    """The page of each entry of the contents, from the bookmarks Chrome writes for the headings."""
    reader = PdfReader(pdf)
    found = []

    def walk(items):
        for it in items:
            if isinstance(it, list):
                walk(it)
            else:
                found.append((re.sub(r'\s+', ' ', it.title).strip(), reader.get_destination_page_number(it) + 1))
    walk(reader.outline)
    # The bookmarks come in the order of the headings, but Chrome writes the text of a heading that
    # breaks across lines with a line doubled or a space lost ("estáParte I — ... está organizada"):
    # an entry is matched in order, by the start of its text without spaces.
    squeeze = lambda s: re.sub(r'\s+', '', s)
    pages, i = {}, 0
    for level, hid, text in toc:
        want = squeeze(text)[:14]
        for j in range(i, len(found)):
            if squeeze(found[j][0]).startswith(want):
                pages[hid] = found[j][1]
                i = j + 1
                break
    return pages, len(reader.pages)


def make(lang):
    out = os.path.join(DOCS, 'downloads', OUT[lang])
    book = Book(lang)
    print_pdf(book.build(), out)
    pages, _ = outline_pages(out, book.toc)
    print_pdf(book.build(pages), out)
    again, total = outline_pages(out, book.toc)
    missing = [text for level, hid, text in book.toc if hid not in again]
    if again != pages:
        sys.exit('the pages moved between the two prints: %s' % out)
    print('%s: %d pages, %d entries in the contents%s' % (
        os.path.relpath(out, ROOT), total, len(book.toc),
        '' if not missing else '; without a page: ' + '; '.join(missing[:5])))


if __name__ == '__main__':
    for lang in (sys.argv[1:] or ['pt', 'en']):
        make(lang)
