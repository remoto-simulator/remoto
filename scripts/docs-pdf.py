# -*- coding: utf-8 -*-
"""The user manual of ReMoto in one PDF, with a table of contents, in each language that has its chapters.

The manual stands on its own: everything a student or a researcher needs to run any simulation ReMoto
offers and to analyze its results, in the browser, on the command line and in Python. It is not the
documentation of the project or of the repository (README.md and docs/current-version.md are that).

Its chapters come from two places, in the order of PARTS:

- Markdown files written for the manual, in scripts/docs-pdf/<lang>/ (screens, recipes, file formats,
  analysis), with the pictures of scripts/docs-pdf/img/ and of the quick guide (docs/assets/guia/);
- the pages of the guide of the site that already say it well (the public scenarios, outside the
  browser, inside a simulation, the models, the teaching guide, the glossary), under the title the
  other chapters call them by.

Chrome or Edge prints the HTML to PDF, with the bookmarks of the headings; a second print writes the
page of each entry of the table of contents, read from those bookmarks.

    python scripts/docs-pdf.py            # every language that has its chapters
    python scripts/docs-pdf.py pt         # one of them
    python scripts/docs-pdf.py --sections-only   # only scripts/docs-pdf/sections-<lang>.json, from the PDFs
                                                 # already built, for the search index

Writes docs/downloads/ReMoto-manual-pt.pdf and ReMoto-manual-en.pdf, linked from the site. Run it again
when a screen, an option of the command line, the API, pyremoto or the guide changes, and before a
release, so that the manual served is the one of the version online.

Needs Python 3 with beautifulsoup4, markdown and pypdf, and Chrome or Edge.
"""
import datetime
import json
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
SRC = os.path.join(ROOT, 'scripts', 'docs-pdf')
SITE = 'https://remoto.psigama.com/'  # only to resolve the links between the pages: no link of the PDF has it
# the address on the cover and in the links: it redirects to where the simulator is, so the PDF outlives a move
ADDRESS = 'https://remoto-simulator.github.io/remoto/'
# the concept DOI on Zenodo (CITATION.cff), which resolves to the latest archived version
DOI = 'https://doi.org/10.5281/zenodo.24488862'
GITHUB = 'https://github.com/remoto-simulator/remoto/blob/master/'
ENGINE = 'remoto-core/src/main/java/br/remoto/core/engine/legacy/LegacyEngine.java'

OUT = {'pt': 'ReMoto-manual-pt.pdf', 'en': 'ReMoto-manual-en.pdf'}

# The quick guide of the site is not a chapter: Part II says the same at length, and the pages of the
# guide that point to it point there in the manual.
QUICK_GUIDE = {'pt': 'guide/pt/index.html', 'en': 'guide/index.html'}
QUICK_GUIDE_IN_MANUAL = 'part2'

# The manual, in order: (title of the part, its chapters). A chapter is the name of a Markdown file
# of scripts/docs-pdf/<lang>/ (its first heading is the title), or (page of the site, title in the
# manual). The titles are the names the chapters use to point to each other, in italics.
PARTS = {
    'pt': [
        ('Parte I — Primeiros passos', [
            '01-apresentacao', '02-primeira-simulacao']),
        ('Parte II — O simulador no navegador', [
            '03-tela-inicial', '04-resultados', '05-analise-na-tela', '06-repeticoes', '07-editor',
            '08-receitas', '09-guardar-e-rodar-local']),
        ('Parte III — Os cenários públicos', [
            ('guide/pt/scenarios/index.html', 'Os cenários públicos')]),
        ('Parte IV — Fora do navegador', [
            'cli-python', ('guide/pt/scripting/index.html', 'Fora do navegador'), '10-api']),
        ('Parte V — Analisar os resultados', [
            '11-arquivos-de-resultado', '12-analise-python', '13-reprodutibilidade']),
        ('Parte VI — Entender o modelo', [
            ('guide/pt/simulation/index.html', 'Por dentro de uma simulação'),
            ('guide/pt/models/index.html', 'Os modelos')]),
        ('Parte VII — Ensino e referência', [
            ('guide/pt/teaching/index.html', 'Roteiro didático'), '14-formato-cenario', '15-problemas',
            ('guide/pt/glossary/index.html', 'Glossário')]),
    ],
    'en': [
        ('Part I — First steps', [
            '01-introduction', '02-first-simulation']),
        ('Part II — The simulator in the browser', [
            '03-home-screen', '04-results', '05-analysis-on-screen', '06-repetitions', '07-editor',
            '08-recipes', '09-keep-and-run-locally']),
        ('Part III — The public scenarios', [
            ('guide/scenarios/index.html', 'The public scenarios')]),
        ('Part IV — Outside the browser', [
            'cli-python', ('guide/scripting/index.html', 'Outside the browser'), '10-api']),
        ('Part V — Analyzing the results', [
            '11-result-files', '12-analysis-in-python', '13-reproducibility']),
        ('Part VI — Understanding the model', [
            ('guide/simulation/index.html', 'Inside a simulation'),
            ('guide/models/index.html', 'The models')]),
        ('Part VII — Teaching and reference', [
            ('guide/teaching/index.html', 'Teaching guide'), '14-scenario-format', '15-troubleshooting',
            ('guide/glossary/index.html', 'Glossary')]),
    ],
}

T = {
    'pt': {
        'title': 'ReMoto: manual de uso',
        'sub': 'Como rodar qualquer simulação e analisar os resultados: no navegador, na linha de comando e em '
               'Python',
        'made': 'Este manual descreve o <b>ReMoto {version}</b>. Gerado em {date}.',
        'doi': 'DOI do ReMoto, que leva sempre à versão mais recente: {doi}',
        'online': 'O simulador está em {site} e o código em https://github.com/remoto-simulator/remoto.',
        'toc': 'Índice',
        'chapter': r'cap[ií]tulos?',
        'date': '%d/%m/%Y',
    },
    'en': {
        'title': 'ReMoto: user manual',
        'sub': 'How to run any simulation and analyze its results: in the browser, on the command line and in '
               'Python',
        'made': 'This manual describes <b>ReMoto {version}</b>. Generated on {date}.',
        'doi': 'DOI of ReMoto, which always resolves to the latest version: {doi}',
        'online': 'The simulator is at {site} and the code at https://github.com/remoto-simulator/remoto.',
        'toc': 'Contents',
        'chapter': r'chapters?',
        'date': '%Y-%m-%d',
    },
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
.chapter + .chapter { break-before: page; }
.chapter > h2 { font-size: 19pt; margin-top: 0; padding-bottom: 2mm; border-bottom: 1px solid #1f5f99; }
.chapter > .tagline { font: 12pt 'Segoe UI', Arial, sans-serif; color: #1f5f99; margin: 0 0 2mm; }
.chapter > .lede { font-size: 11.5pt; color: #333; }
a { color: #1f5f99; text-decoration: none; }
code, pre { font-family: Consolas, 'Courier New', monospace; font-size: 9pt; }
code { background: #f1f4f8; padding: 0 2px; }
pre { background: #f6f8fa; border: 1px solid #dde3ea; padding: 3mm; white-space: pre-wrap;
  overflow-wrap: anywhere; break-inside: avoid; }
pre code { background: none; padding: 0; }
table { border-collapse: collapse; width: 100%; margin: 3mm 0; font-size: 9pt; break-inside: auto; }
th, td { border: 1px solid #d4dbe3; padding: 1.5mm 2mm; text-align: left; vertical-align: top;
  overflow-wrap: break-word; }
td code, th code { font-size: 8.5pt; overflow-wrap: anywhere; }
thead th { background: #eef3f8; }
tr { break-inside: avoid; }
img, svg { max-width: 100%; height: auto; }
figure { margin: 5mm 0; break-inside: avoid; text-align: center; }
figure img { max-height: 205mm; border: 1px solid #d4dbe3; }
figcaption { font-size: 9pt; color: #555; text-align: left; margin-top: 1.5mm; }
blockquote { margin: 3mm 0; padding: 1mm 4mm; border-left: 3px solid #1f5f99; color: #333; }
.cover { height: 250mm; display: flex; flex-direction: column; justify-content: center; }
.cover h1 { font-size: 32pt; border: 0; margin-bottom: 5mm; }
.cover .sub { font-size: 14pt; color: #333; max-width: 140mm; }
.cover .made { margin-top: 24mm; font-size: 12pt; color: #222; }
.cover .online { font-size: 9.5pt; color: #555; }
.toc { break-before: page; }
.toc ol { list-style: none; margin: 0; padding: 0; }
.toc li { margin: 0; }
.toc a { display: flex; color: #1b1b1b; }
.toc a .t { flex: 0 1 auto; }
.toc a .dots { flex: 1 1 auto; border-bottom: 1px dotted #999; margin: 0 2mm 1.2mm; }
.toc a .p { flex: 0 0 auto; }
.toc .l1 { font: bold 11pt 'Segoe UI', Arial, sans-serif; margin-top: 5mm; }
.toc .l1 a { color: #163f66; }
.toc .l2 { padding-left: 4mm; font-weight: bold; font-size: 10pt; margin-top: 2mm; }
.toc .l3 { padding-left: 10mm; font-size: 9.5pt; }
.toc .l4 { padding-left: 16mm; font-size: 8.5pt; }
.toc .l4 a { color: #555; }
figcaption > b:first-child, figcaption > strong:first-child, caption > b:first-child,
caption > strong:first-child { margin-right: .35em; }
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


def git(*args):
    return subprocess.run(['git', '-C', ROOT] + list(args), capture_output=True, text=True)


# set by --version X.Y.Z: the release about to be cut, when it is not the one the SNAPSHOT heads for
# (a patch release from master at 4.4.0-SNAPSHOT is 4.3.2)
VERSION = None


def engine():
    """The version of the engine of this code: the example of the chapter on reproducibility."""
    code = open(os.path.join(ROOT, *ENGINE.split('/')), encoding='utf-8').read()
    found = re.search(r'String VERSION = "(remoto-legacy-[^"]+)"', code)
    if not found:
        sys.exit('%s: the version of the engine was not found' % ENGINE)
    return found.group(1)


def mark(name):
    """What the generator writes in the place of {{name}} in a chapter, so that no chapter goes out of date."""
    marks = {'site': lambda: ADDRESS, 'engine': engine, 'version': version}
    if name not in marks:
        sys.exit('a chapter has {{%s}}, and the marks are %s' % (name, ', '.join(marks)))
    return marks[name]()


def version():
    """The version the manual describes: the one given with --version; else the one in the pom or,
    when nothing a user runs changed since the last release, that release (the pom is already at the
    next one, which does not exist yet)."""
    if VERSION:
        return VERSION
    pom = open(os.path.join(ROOT, 'pom.xml'), encoding='utf-8').read()
    current = re.search(r'<artifactId>remoto-parent</artifactId>\s*<version>([^<]+)</version>', pom)
    if not current:
        sys.exit('pom.xml: the version of remoto-parent was not found')
    current = current.group(1)
    tag = git('describe', '--tags', '--abbrev=0').stdout.strip()
    if current.endswith('-SNAPSHOT') and tag:
        code = ['remoto-core/src/main', 'remoto-storage/src/main', 'remoto-web/src/main', 'remoto-cli/src/main',
                'python/src']
        if git('diff', '--quiet', tag, 'HEAD', '--', *code).returncode == 0:
            return tag.lstrip('v')
    return current.replace('-SNAPSHOT', '')


class Book:
    def __init__(self, lang):
        self.lang = lang
        self.t = T[lang]
        self.toc = []  # (level, id, text)
        # the pages of the site that are chapters: file under docs/ -> id in the PDF
        self.pages = {}
        self.chapters = []  # (part number, kind, source, id)
        n = 0
        for i, (_, chapters) in enumerate(PARTS[lang]):
            for c in chapters:
                n += 1
                pid = 'c%02d' % n
                if isinstance(c, tuple):
                    self.pages[c[0]] = pid
                    self.chapters.append((i, 'page', c, pid))
                else:
                    self.chapters.append((i, 'md', c, pid))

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
            if candidate == QUICK_GUIDE[self.lang]:
                return '#' + QUICK_GUIDE_IN_MANUAL
        return ADDRESS + url.split(u.netloc + '/', 1)[1]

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

    def shift(self, root, pid, by, deepest=3):
        """Headings one level down, each with an id, and the sections (h3 after the shift) into the contents."""
        for h in sorted(root.find_all(['h1', 'h2', 'h3', 'h4', 'h5']), key=lambda h: -int(h.name[1])):
            h.name = 'h%d' % min(6, int(h.name[1]) + by)
        n = 0
        for h in root.find_all(['h%d' % k for k in range(3, deepest + 1)]):
            n += 1
            if not h.get('id'):
                h['id'] = '%s--h%d' % (pid, n)
            self.toc.append((int(h.name[1]), h['id'], re.sub(r'\s+', ' ', h.get_text()).strip()))

    # ---- the chapters
    def site_page(self, page_file, title, pid):
        """A page of the guide as a chapter, without what belongs to the site: menus, buttons, footer."""
        path = os.path.join(DOCS, page_file)
        soup = BeautifulSoup(open(path, encoding='utf-8').read(), 'html.parser')
        for bad in soup.select('script, noscript, header.top, nav, footer, .cta, form, button, .sec-no'):
            bad.decompose()
        for ul in soup.select('ul.links'):
            # the list that closes a page with the ways on to the other pages of the site: every link goes
            # to the top of a page or to a section of this one (a list about one scenario is kept)
            hrefs = [a['href'] for a in ul.find_all('a', href=True)]
            if hrefs and all(h.startswith('#') or not re.search(r'^[a-z]+:|[?#]', h) for h in hrefs):
                ul.decompose()
        hero = soup.select_one('.hero')
        tagline = hero.h1.get_text(' ', strip=True) if hero and hero.h1 else ''
        tagline = re.sub(r'\s+([.,;:])', r'\1', tagline)  # "Rodar ." from the highlighted span
        lede = hero.select_one('.lede') if hero else None
        main = soup.find('main') or soup.body
        self.toc.append((2, pid, title))
        self.localize(main, page_file, pid, os.path.dirname(path))
        if lede:
            self.localize(lede, page_file, pid, os.path.dirname(path))
        self.shift(main, pid, 1)
        return ('<section class="chapter"><h2 id="%s">%s</h2>%s%s%s</section>'
                % (pid, html.escape(title), '<p class="tagline">%s</p>' % html.escape(tagline) if tagline else '',
                   str(lede) if lede else '', main.decode_contents()))

    def markdown_chapter(self, name, pid):
        """A chapter written for the manual: scripts/docs-pdf/<lang>/<name>.md."""
        path = os.path.join(SRC, self.lang, name + '.md')
        text = re.sub(r'{{(\w+)}}', lambda m: mark(m.group(1)), open(path, encoding='utf-8').read())
        body = markdown.markdown(text, extensions=['tables', 'fenced_code', 'toc', 'sane_lists'])
        soup = BeautifulSoup(body, 'html.parser')
        for tag in soup.find_all(id=True):
            tag['id'] = pid + '--' + tag['id']
        for a in soup.find_all('a', href=True):
            h = a['href']
            if h.startswith('#'):
                a['href'] = '#' + pid + '--' + h[1:]
            elif not re.match(r'^[a-z]+:', h):
                rel = os.path.relpath(os.path.normpath(os.path.join(os.path.dirname(path), h.split('#')[0])), ROOT)
                a['href'] = GITHUB + rel.replace('\\', '/')
        for img in soup.find_all('img'):
            src = img.get('src', '')
            if not re.match(r'^(https?:|data:)', src):
                found = os.path.normpath(os.path.join(os.path.dirname(path), src))
                if not os.path.exists(found):
                    sys.exit('%s: the picture %s does not exist' % (os.path.relpath(path, ROOT), src))
                img['src'] = file_uri(found)
        first = soup.find('h1')
        if not first:
            sys.exit('%s: no title (a first-level heading)' % os.path.relpath(path, ROOT))
        title = first.get_text(' ', strip=True)
        first.decompose()
        self.toc.append((2, pid, title))
        self.shift(soup, pid, 1, deepest=4)
        return '<section class="chapter"><h2 id="%s">%s</h2>%s</section>' % (pid, html.escape(title), str(soup))

    def cross_references(self, body):
        """The title of a chapter in italics becomes a link to it; "chapter <title>" must name one that exists."""
        titles = {text: hid for level, hid, text in self.toc if level == 2}
        soup = BeautifulSoup(body, 'html.parser')
        unknown = []
        for em in soup.find_all('em'):
            text = re.sub(r'\s+', ' ', em.get_text(' ', strip=True))
            if em.find_parent(['a', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6']):
                continue
            if text in titles:
                em.wrap(soup.new_tag('a', href='#' + titles[text]))
            else:
                before = em.previous_sibling
                if isinstance(before, str) and re.search(r'\b%s\s+$' % self.t['chapter'], before, re.I):
                    unknown.append(text)
        if unknown:
            sys.exit('chapters pointed to that are not in the manual (%s): %s'
                     % (self.lang, '; '.join(sorted(set(unknown)))))
        return str(soup)

    def build(self, pages=None):
        self.toc = []
        t = self.t
        parts = []
        for i, (title, _) in enumerate(PARTS[self.lang]):
            part_id = 'part%d' % (i + 1)
            self.toc.append((1, part_id, title))
            content = []
            for _, kind, source, pid in (c for c in self.chapters if c[0] == i):
                content.append(self.site_page(source[0], source[1], pid) if kind == 'page'
                               else self.markdown_chapter(source, pid))
            parts.append('<section class="part"><h1 id="%s">%s</h1>%s</section>'
                         % (part_id, html.escape(title), ''.join(content)))
        body = self.cross_references(''.join(parts))

        items = []
        for level, hid, text in self.toc:
            p = str(pages.get(hid, '')) if pages else '00'
            items.append('<li class="l%d"><a href="#%s"><span class="t">%s</span><span class="dots"></span>'
                         '<span class="p">%s</span></a></li>' % (level, hid, html.escape(text), p))
        date = datetime.date.today().strftime(t['date'])
        cover = ('<section class="cover"><h1>%s</h1><p class="sub">%s</p><p class="made">%s</p>'
                 '<p class="online">%s</p><p class="online">%s</p></section>'
                 % (t['title'], t['sub'], t['made'].format(version=version(), date=date),
                    t['doi'].format(doi='<a href="%s">%s</a>' % (DOI, DOI)),
                    t['online'].format(site=ADDRESS)))
        toc = '<nav class="toc"><h1>%s</h1><ol>%s</ol></nav>' % (t['toc'], ''.join(items))
        return ('<!DOCTYPE html><html lang="%s"><head><meta charset="utf-8"><title>%s</title><style>%s</style>'
                '</head><body>%s%s%s</body></html>'
                % ('pt-BR' if self.lang == 'pt' else 'en', t['title'], CSS, cover, toc, body))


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
    # The bookmarks come in the order of the headings, but Chrome writes the text of a heading at the
    # top of a page twice ("ÍndiceÍndice"), or its start twice when it has code in it ("Disparos
    # (Disparos (disparos))"): an entry is matched in order, by the start of its letters and digits,
    # which the bookmark must begin with or, begun the same way, hold further on.
    key = lambda s: re.sub(r'[\W_]+', '', s)
    pages, i = {}, 0
    for level, hid, text in toc:
        want = key(text)[:14]
        for j in range(i, len(found)):
            title = key(found[j][0])
            if title.startswith(want) or (want in title and title.startswith(want[:5])):
                pages[hid] = found[j][1]
                i = j + 1
                break
    return pages, len(reader.pages)


def write_sections(lang, book, pages):
    """The text and page of each entry of the contents, for the unified search of the site.

    scripts/search-index.mjs reads scripts/docs-pdf/sections-<lang>.json and links each section to
    its page of the PDF (#page=N). The text of a section is what comes after its heading up to the
    next entry of the contents.
    """
    soup = BeautifulSoup(book.build(pages), 'html.parser')
    for gone in soup.select('style, .cover, nav.toc'):
        gone.decompose()
    ids = {hid: (level, text) for level, hid, text in book.toc}
    order, texts, current = [], {}, None
    for node in soup.body.descendants:
        if getattr(node, 'name', None) in ('h1', 'h2', 'h3', 'h4') and node.get('id') in ids:
            current = node['id']
            order.append(current)
            texts[current] = []
        elif isinstance(node, str) and current and not node.find_parent(['h1', 'h2', 'h3', 'h4']):
            texts[current].append(node)
    chapter, out = '', []
    for hid in order:
        level, title = ids[hid]
        if level <= 2:
            chapter = title
        out.append({'title': title, 'chapter': chapter if level > 2 else '', 'level': level,
                    'page': pages.get(hid), 'text': re.sub(r'\s+', ' ', ''.join(texts[hid])).strip()})
    target = os.path.join(SRC, 'sections-%s.json' % lang)
    with open(target, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(out, f, ensure_ascii=False, indent=0)
        f.write('\n')
    print('%s: %d sections' % (os.path.relpath(target, ROOT), len(out)))


def sections_only(lang):
    """The sections of the PDF that is already there, without printing it again."""
    book = Book(lang)
    book.build()  # fills the contents, which the pages are matched against
    pages, _ = outline_pages(os.path.join(DOCS, 'downloads', OUT[lang]), book.toc)
    missing = [text for level, hid, text in book.toc if hid not in pages]
    if missing:
        sys.exit('entries of the contents without a page in the PDF of %s: %s' % (lang, '; '.join(missing[:8])))
    write_sections(lang, book, pages)


def has_chapters(lang):
    return all(os.path.exists(os.path.join(SRC, lang, c + '.md'))
               for _, chapters in PARTS[lang] for c in chapters if not isinstance(c, tuple))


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
    if missing:
        sys.exit('entries of the contents without a page in %s: %s' % (out, '; '.join(missing[:8])))
    print('%s: %d pages, %d entries in the contents' % (os.path.relpath(out, ROOT), total, len(book.toc)))
    write_sections(lang, book, pages)


if __name__ == '__main__':
    asked = sys.argv[1:]
    if '--version' in asked:
        at = asked.index('--version')
        if at + 1 >= len(asked) or not re.fullmatch(r'\d+\.\d+\.\d+', asked[at + 1]):
            sys.exit('--version takes the release, as X.Y.Z')
        VERSION = asked[at + 1]
        del asked[at:at + 2]
    only = '--sections-only' in asked
    if only:
        asked.remove('--sections-only')
    for lang in (asked or list(PARTS)):
        if not has_chapters(lang):
            if asked:
                sys.exit('scripts/docs-pdf/%s/ does not have every chapter of PARTS' % lang)
            print('%s: skipped, scripts/docs-pdf/%s/ does not have every chapter yet' % (lang, lang))
            continue
        sections_only(lang) if only else make(lang)
