"""The licences of the libraries inside the programs of a release (issues #192 and #182).

    python scripts/third-party.py -o THIRD-PARTY-X.Y.Z.zip [--add FILE:PATH]... remoto-web-X.Y.Z.jar remoto-cli-X.Y.Z.jar
    python scripts/third-party.py -o <folder> remoto-cli.jar

Reads the libraries from the files to be distributed, and not from the poms of the repository, so the list is of
what goes inside. For each one: name, version, licence and address of the source code (from its pom, or the pom of
its parent, in the local Maven repository), and the licence and notice files that it carries. The run fails if a
library has no licence or no source address in its poms, unless KNOWN gives them. A library with no licence file of
its own gets the text of its licence from the folder scripts/third-party: <licence>.txt, or <library>.txt and
<library>.NOTICE.txt for a library whose text is its own.

Needs only Python 3 and the local Maven repository of the machine that built the programs.
"""
import argparse
import io
import os
import re
import sys
import xml.etree.ElementTree as ET
import zipfile

M2 = os.path.join(os.path.expanduser('~'), '.m2', 'repository')
TEXTS = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'third-party')
OURS = 'br.remoto'
# Added by the Spring Boot plugin when it packs the program, and so in no pom of the local repository: its group, and the
# artifact of the same project that has the licence and the source address, which any build of ReMoto downloads.
KNOWN = {'spring-boot-jarmode-tools': ('org.springframework.boot', 'spring-boot-starter-parent')}
LEGAL = re.compile(r'(^|/)(licen[cs]e|notice|copying|epl|edl|lgpl|about)[^/]*$', re.I)
COMMON = (('Apache-2.0', 'apache'), ('EPL-2.0', r'epl|eclipse public'), ('LGPL-2.1', r'lgpl|lesser'))


def gav_of(name, data):
    """Group, artifact and version: from the pom.properties inside, or by the file name in ~/.m2."""
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        for n in z.namelist():
            if re.fullmatch(r'META-INF/maven/[^/]+/[^/]+/pom\.properties', n):
                lines = z.read(n).decode('utf-8').splitlines()
                p = dict(line.split('=', 1) for line in lines if '=' in line and line[0] != '#')
                g = tuple(p.get(k, '').strip() for k in ('groupId', 'artifactId', 'version'))
                if name == '%s-%s.jar' % g[1:]:
                    return g
    artifact, version = name[:-4].rsplit('-', 1)
    if artifact in KNOWN:
        return KNOWN[artifact][0], artifact, version
    for folder, _, files in os.walk(M2):
        if name in files:
            above = os.path.dirname(folder)
            group = os.path.relpath(os.path.dirname(above), M2).replace(os.sep, '.')
            return group, os.path.basename(above), os.path.basename(folder)
    sys.exit('no pom found for ' + name + ' in ' + M2)


def pom(g, a, v):
    path = os.path.join(M2, *g.split('.'), a, v, '%s-%s.pom' % (a, v))
    if not os.path.exists(path):
        return None
    root = ET.parse(path).getroot()
    for e in root.iter():
        e.tag = e.tag.split('}')[-1]
    return root


def facts(g, a, v):
    """The licences [name] and the address of the source code, going up the parents."""
    licences, source, project, props = [], None, None, {}
    while g:
        p = pom(g, a, v)
        if p is None:
            break
        for e in p.findall('properties/*'):
            props.setdefault(e.tag, (e.text or '').strip())
        licences = licences or [(e.findtext('name') or '').strip() for e in p.findall('licenses/license')]
        source = source or p.findtext('scm/url')
        project = project or p.findtext('url')
        parent = p.find('parent')
        if parent is None:
            break
        g, a, v = (parent.findtext(k).strip() for k in ('groupId', 'artifactId', 'version'))
    address = re.sub(r'\$\{([^}]+)\}', lambda m: props.get(m[1], m[0]), (source or project or '').strip())
    address = re.sub(r'^scm:git:', '', address)
    address = re.sub(r'^(git@github\.com:|git://github\.com/)', 'https://github.com/', address)
    return licences, address


def libraries(programs):
    """{file name: (content, [program])} of each library, and {path: content} of the scripts of the pages."""
    found, pages = {}, {}
    for program in programs:
        with zipfile.ZipFile(program) as z:
            for n in z.namelist():
                if n.endswith('.jar'):
                    found.setdefault(os.path.basename(n), (z.read(n), []))[1].append(os.path.basename(program))
                elif LEGAL.search(n) and '/vendor/' in n:
                    pages['web pages/' + n.split('/vendor/')[1]] = z.read(n)
    return found, pages


def text(name):
    with open(os.path.join(TEXTS, name + '.txt'), 'rb') as f:
        return f.read()


def third_party(programs):
    """The files of the list, {path: content}: THIRD-PARTY.md, the texts and what each library carries."""
    found, out = libraries(programs)
    texts = {f[:-4] for f in os.listdir(TEXTS)}
    used, table, missing = set(), [], []
    for name in sorted(found):
        data, where = found[name]
        g, a, v = gav_of(name, data)
        if g == OURS or g.startswith(OURS + '.'):
            continue
        licences, source = facts(g, KNOWN[a][1] if a in KNOWN else a, v)
        folder, own = 'libraries/%s-%s/' % (a, v), {}
        with zipfile.ZipFile(io.BytesIO(data)) as z:
            for n in z.namelist():
                if LEGAL.search(n) and not n.endswith(('.class', '/', '.html', '.js', '.css')):
                    own[folder + n.replace('META-INF/', '')] = z.read(n)
        for t, file in ((a, 'LICENSE.txt'), (a + '.NOTICE', 'NOTICE.txt')):
            if t in texts:
                own[folder + file] = text(t)
        common = [t for t, rule in COMMON if re.search(rule, ' '.join(licences), re.I)]
        used.update(common)
        if not licences or not source:
            missing.append(name + ': no licence or no source address in its poms')
        elif not common and not any(re.search('licen[cs]e', n, re.I) for n in own):
            missing.append(name + ': no text of the licence')
        out.update(own)
        shown = ['`texts/%s.txt`' % t for t in common] + ['`%s`' % n for n in own]
        table.append('| %s | %s | %s | %s | %s | %s |' % (
            a, v, ' and '.join('`%s`' % p for p in where), ' or '.join(licences), source, ', '.join(shown)))
    if missing:
        sys.exit('incomplete: ' + '; '.join(missing))
    names = '` and `'.join(os.path.basename(p) for p in programs)
    page = ['# Libraries inside `%s`' % names, '',
            'The licence of ReMoto is the MIT, in the file `LICENSE` of its source code. The programs have inside them the',
            'libraries below, each under its own licence. The list was read from the programs themselves.', '',
            '| Library | Version | Program | Licence | Source code | Texts in this folder |', '|---|---|---|---|---|---|', *table, '']
    if any(n.startswith('web pages/') for n in out):
        page += ['The web program also has scripts in its pages, with their licences in `web pages/`.', '']
    if any(n.startswith('jfreechart-') for n in found):
        page += ['**JFreeChart** is under the LGPL 2.1. The source code of the version used is in this file, in `source/`. The',
                 'program loads it as a separate library, `BOOT-INF/lib/jfreechart-*.jar`, which can be replaced by another',
                 'build of the same version.', '']
    if any(n.startswith('logback-') for n in found):
        page += ['**Logback** is under the EPL 2.0 or the LGPL 2.1, at the choice of who receives it. Its source code is at',
                 'https://github.com/qos-ch/logback, in the tag of the version above.', '']
    out['THIRD-PARTY.md'] = '\n'.join(page).encode('utf-8')
    out.update(('texts/%s.txt' % t, text(t)) for t in used)
    print(len(table), 'libraries, texts:', ', '.join(sorted(used)))
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('-o', '--output', required=True, help='a .zip, or a folder')
    ap.add_argument('--add', action='append', default=[], metavar='FILE:PATH', help='one more file, at PATH')
    ap.add_argument('programs', nargs='+')
    o = ap.parse_args()
    files = third_party(o.programs)
    if b'**JFreeChart**' in files['THIRD-PARTY.md'] and not any(':source/' in a for a in o.add):
        sys.exit('JFreeChart asks for its source code: --add FILE:source/NAME')
    for a in o.add:
        path, name = a.rsplit(':', 1)
        with open(path, 'rb') as f:
            files[name] = f.read()
    if o.output.endswith('.zip'):
        with zipfile.ZipFile(o.output, 'w', zipfile.ZIP_DEFLATED) as z:
            for name in sorted(files):
                z.writestr(zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0)), files[name], zipfile.ZIP_DEFLATED)
    else:
        for name, content in files.items():
            path = os.path.join(o.output, name)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, 'wb') as f:
                f.write(content)


if __name__ == '__main__':
    main()
