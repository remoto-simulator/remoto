"""Generates Fig. 1 of Models (the electrical model of the neurons) in pt and en.

Run from the root of the repository: python scripts/site-fig3-circuit.py. It replaces the figure
when it is already there. The values are those of the engine (remoto-core, model/neuron and
model/synapse) and of the complete scenario.
"""
import math, sys

T = {
 'pt': dict(
  title='Circuito elétrico equivalente dos neurônios do ReMoto',
  desc=('O motoneurônio tem dois compartimentos, dendrito e soma, ligados por uma condutância de acoplamento. '
        'Cada compartimento tem sua capacitância, sua fuga, sinapses excitatórias e inibitórias e uma corrente injetada. '
        'O dendrito tem a corrente persistente de cálcio, escalada pela neuromodulação; o soma tem os canais de sódio e '
        'de potássio rápido e lento. O interneurônio tem um compartimento só, com os mesmos canais do soma. '
        'Cada sinapse é uma condutância que sobe durante um pulso de transmissor e depois decai. '
        'No ponto do estímulo do nervo, o axônio pode ser um nó de Ranvier ligado ao internó vizinho pela via de '
        'Barrett-Barrett.'),
  capA='MOTONEURÔNIO · DOIS COMPARTIMENTOS', dend='dendrito', soma='soma',
  capB='INTERNEURÔNIO · UM COMPARTIMENTO', inKinds='células de Renshaw, Ia, Ib e do grupo II',
  capS='SINAPSE · CONDUTÂNCIA NO TEMPO', capC='AXÔNIO NO PONTO DO ESTÍMULO · NÓ DE RANVIER (OPCIONAL)',
  node='nó', internode='internó',
  pulse='Vₛ acima do limiar: um pulso em cada canal',
  pulseIn='V acima do limiar: um pulso em cada canal',
  pic='Vₛ acima do limiar do Ca: PIC',
  coupling='acoplamento', bb='Barrett-Barrett',
  geometry='da geometria', inj='injetada', stim='estímulo', pump='bomba',
  legExc='excitatória', legInh='inibitória', legCont='só no modelo contínuo',
  out='meio externo, 0 mV = repouso',
  synAxis='ms depois do atraso', synTx='transmissor',
  synEq='I = gmax · r(t) · (E − V)',
  synNote1='durante o pulso, r sobe para r∞ com τon;',
  synNote2='depois, cai com τoff = 1/β',
  synNote3='excitatória (E = 70 mV) e inibitória (E = −16 mV)',
  synNote4='dos motoneurônios no cenário completo',
  ghk='GHK', trans='transit. + persist.',
  caption=('<b>Fig. 1</b>O circuito elétrico equivalente de cada neurônio. No motoneurônio e no interneurônio, os '
           'potenciais são medidos a partir do repouso, então a fuga reverte em 0 mV. A capacitância, a fuga e o acoplamento de cada motoneurônio vêm '
           'do tamanho do soma e do dendrito, da resistência da membrana e da resistividade do citoplasma, que '
           'variam ao longo do núcleo. No modelo original, cada canal é um pulso de condutância (Destexhe, 1997) '
           'que o soma abre ao passar do limiar. No modelo contínuo, os canais são comportas de Hodgkin-Huxley, e o '
           'soma ganha o sódio persistente (tracejado); o interneurônio fica sempre com os pulsos. A escolha muda só como '
           'variam as condutâncias com seta, não o circuito, e o mesmo vale para a depressão e a facilitação das '
           'sinapses, que mudam a condutância máxima a cada disparo. A PIC do dendrito depende da neuromodulação γ, que é '
           'zero no cenário completo. Aferentes e tratos descendentes não têm membrana: disparam como processos '
           'pontuais. O nó de Ranvier é o modelo de axônio humano de Bostock, com os parâmetros de Howells et al. '
           '(2012), e é usado quando o nervo é estimulado por ele.'),
 ),
 'en': dict(
  title='Equivalent electrical circuit of the neurons of ReMoto',
  desc=('The motoneuron has two compartments, dendrite and soma, joined by a coupling conductance. Each compartment '
        'has its capacitance, its leak, excitatory and inhibitory synapses and an injected current. The dendrite has '
        'the persistent calcium current, scaled by neuromodulation; the soma has the sodium and the fast and slow '
        'potassium channels. The interneuron has a single compartment, with the channels of the soma. Each synapse '
        'is a conductance that rises during a pulse of transmitter and then decays. At the site of the nerve '
        'stimulus, the axon can be a node of Ranvier joined to the next internode by the Barrett-Barrett pathway.'),
  capA='MOTONEURON · TWO COMPARTMENTS', dend='dendrite', soma='soma',
  capB='INTERNEURON · ONE COMPARTMENT', inKinds='Renshaw cells, Ia, Ib and group II',
  capS='SYNAPSE · CONDUCTANCE OVER TIME', capC='AXON AT THE STIMULUS SITE · NODE OF RANVIER (OPTIONAL)',
  node='node', internode='internode',
  pulse='Vₛ above threshold: a pulse in each channel',
  pulseIn='V above threshold: a pulse in each channel',
  pic='Vₛ above the Ca threshold: PIC',
  coupling='coupling', bb='Barrett-Barrett',
  geometry='from geometry', inj='injected', stim='stimulus', pump='pump',
  legExc='excitatory', legInh='inhibitory', legCont='continuous model only',
  out='outside, 0 mV = rest',
  synAxis='ms after the delay', synTx='transmitter',
  synEq='I = gmax · r(t) · (E − V)',
  synNote1='during the pulse, r rises to r∞ with τon;',
  synNote2='then it falls with τoff = 1/β',
  synNote3='excitatory (E = 70 mV) and inhibitory (E = −16 mV)',
  synNote4='of the motoneurons in the complete scenario',
  ghk='GHK', trans='trans. + pers.',
  caption=('<b>Fig. 1</b>The equivalent electrical circuit of each neuron. In the motoneuron and the interneuron, '
           'potentials are measured from rest, so the leak reverses at 0 mV. The capacitance, leak and coupling of each motoneuron come from the size of its '
           'soma and dendrite, the membrane resistance and the cytoplasm resistivity, which vary along the nucleus. '
           'In the original model each channel is a pulse of conductance (Destexhe, 1997) that the soma opens when it '
           'crosses threshold. In the continuous model the channels are Hodgkin-Huxley gates, and the soma gains the '
           'persistent sodium (dashed); the interneuron always keeps the pulses. The choice changes only how the '
           'conductances with an arrow vary, not the circuit, and so do the depression and facilitation of the '
           'synapses, which change the maximal conductance at each spike. The PIC of the dendrite depends on the neuromodulation γ, which is zero '
           'in the complete scenario. Afferents and descending tracts have no membrane: they fire as point processes. '
           'The node of Ranvier is the human axon model of Bostock, with the parameters of Howells et al. (2012), '
           'and is used when the nerve is stimulated through it.'),
 ),
}

SP = 52  # spacing of branches


def sym(base, sub):
    """A symbol with a subscript, as svg tspans."""
    if not sub:
        return base
    return f'{base}<tspan class="dg-sub" dy="4">{sub}</tspan>'


class Svg:
    def __init__(self):
        self.out = []

    def add(self, s):
        self.out.append(s)

    def line(self, x1, y1, x2, y2, cls='ck', extra=''):
        self.add(f'<path class="{cls}" d="M{x1:g} {y1:g}L{x2:g} {y2:g}"{extra}/>')

    def text(self, x, y, s, cls='dg-s', anchor='middle'):
        self.add(f'<text class="{cls}" x="{x:g}" y="{y:g}" text-anchor="{anchor}">{s}</text>')

    # ----- circuit elements, on a vertical branch from y1 (inside) to y2 (outside)
    def branch(self, x, y1, y2, kind, color='ck', variable=False, dashed=False, battery=True, label='', value=''):
        cls = color + (' ck-dash' if dashed else '')
        ym = (y1 + y2) / 2
        dot = f'<circle class="ck-dot" cx="{x:g}" cy="{y1:g}" r="2.6"/>'
        if kind == 'C':
            self.line(x, y1, x, ym - 5, cls)
            self.line(x - 13, ym - 5, x + 13, ym - 5, cls + ' ck-plate')
            self.line(x - 13, ym + 5, x + 13, ym + 5, cls + ' ck-plate')
            self.line(x, ym + 5, x, y2, cls)
        elif kind == 'G':
            r0, r1 = ym - 36, ym + 4
            self.line(x, y1, x, r0, cls)
            pts = [(x, r0)]
            n = 6
            for i in range(n):
                pts.append((x + (7 if i % 2 == 0 else -7), r0 + (i + .5) * (r1 - r0) / n))
            pts.append((x, r1))
            self.add(f'<path class="{cls}" d="M' + 'L'.join(f'{a:g} {b:g}' for a, b in pts) + '"/>')
            if variable:
                self.add(f'<path class="{cls} ck-thin" d="M{x-13:g} {r1+4:g}L{x+12:g} {r0-4:g}" marker-end="url(#ck-arrow)"/>')
            if battery:
                b = ym + 22
                self.line(x, r1, x, b - 4, cls)
                self.line(x - 12, b - 4, x + 12, b - 4, cls + ' ck-plate')      # long plate: +
                self.line(x - 6, b + 3, x + 6, b + 3, cls + ' ck-plate ck-thick')
                self.line(x, b + 3, x, y2, cls)
            else:
                self.line(x, r1, x, y2, cls)
        elif kind == 'I':
            self.line(x, y1, x, ym - 13, cls)
            self.add(f'<circle class="{cls} ck-src" cx="{x:g}" cy="{ym:g}" r="13"/>')
            self.add(f'<path class="{cls} ck-thin" d="M{x:g} {ym+8:g}V{ym-8:g}" marker-end="url(#ck-arrow)"/>')
            self.line(x, ym + 13, x, y2, cls)
        self.add(dot)
        self.add(f'<circle class="ck-dot" cx="{x:g}" cy="{y2:g}" r="2.6"/>')
        if label:
            self.text(x, y2 + 20, label, 'dg-s ck-lab')
        if value:
            self.text(x, y2 + 36, value, 'dg-i ck-val')

    def resistor_h(self, x0, x1, y, cls='ck', label='', below=''):
        """Horizontal resistor between x0 and x1 on the inner rail."""
        xm = (x0 + x1) / 2
        r0, r1 = xm - 20, xm + 20
        self.line(x0, y, r0, y, cls)
        pts = [(r0, y)]
        for i in range(6):
            pts.append((r0 + (i + .5) * (r1 - r0) / 6, y + (7 if i % 2 == 0 else -7)))
        pts.append((r1, y))
        self.add(f'<path class="{cls}" d="M' + 'L'.join(f'{a:g} {b:g}' for a, b in pts) + '"/>')
        self.line(r1, y, x1, y, cls)
        if label:
            self.text(xm, y - 14, label, 'dg-s ck-lab')
        if below:
            self.text(xm, y + 26, below, 'dg-i ck-val')

    def ground(self, x, y):
        self.line(x, y, x, y + 10)
        for i, w in enumerate((12, 8, 4)):
            self.line(x - w, y + 10 + i * 4, x + w, y + 10 + i * 4)

    def bracket(self, x0, x1, y, s):
        self.add(f'<path class="ck-brace" d="M{x0:g} {y+6:g}V{y:g}H{x1:g}V{y+6:g}"/>')
        self.text((x0 + x1) / 2, y - 7, s, 'dg-i')


def compartment(g, xs, y1, y2, branches):
    """Branches at xs between the rails; returns the x span of the rails."""
    for x, b in zip(xs, branches):
        g.branch(x, y1, y2, **b)
    return xs[0], xs[-1]


def build(lang):
    t = T[lang]
    g = Svg()
    W = 1000
    E = lambda v: f'{v} mV'.replace('-', '−')

    # ---------------- A: motoneuron
    g.add('<rect class="dg-region" x="20" y="16" width="960" height="330" rx="16"/>')
    g.text(42, 40, t['capA'], 'dg-cap', 'start')
    y1, y2 = 136, 270
    dx = [78 + i * SP for i in range(6)]
    sx = [470 + i * SP for i in range(9)]
    g.text((dx[0] + dx[-1]) / 2, 72, t['dend'], 'dg-t')
    g.text((sx[0] + sx[-1]) / 2, 72, t['soma'], 'dg-t')
    dend = [
        dict(kind='I', label=sym('I', 'inj'), value=''),
        dict(kind='C', label=sym('C', 'd')),
        dict(kind='G', label=sym('g', 'L,d'), value=E(0)),
        dict(kind='G', variable=True, label='γ·' + sym('g', 'Ca'), value=E(140)),
        dict(kind='G', variable=True, color='ck-exc', label=sym('g', 'exc'), value=E(70)),
        dict(kind='G', variable=True, color='ck-inh', label=sym('g', 'inib' if lang == 'pt' else 'inh'), value=E(-16)),
    ]
    soma = [
        dict(kind='G', variable=True, color='ck-exc', label=sym('g', 'exc'), value=E(70)),
        dict(kind='G', variable=True, color='ck-inh', label=sym('g', 'inib' if lang == 'pt' else 'inh'), value=E(-16)),
        dict(kind='G', variable=True, label=sym('g', 'Na'), value=E(120)),
        dict(kind='G', variable=True, dashed=True, label=sym('g', 'NaP'), value=E(120)),
        dict(kind='G', variable=True, label=sym('g', 'Kf'), value=E(-10)),
        dict(kind='G', variable=True, label=sym('g', 'Ks'), value=E(-10)),
        dict(kind='G', label=sym('g', 'L,s'), value=E(0)),
        dict(kind='C', label=sym('C', 's')),
        dict(kind='I', label=sym('I', 'inj'), value=''),
    ]
    compartment(g, dx, y1, y2, dend)
    compartment(g, sx, y1, y2, soma)
    # rails
    g.line(dx[0], y1, dx[-1] + 20, y1)
    g.resistor_h(dx[-1] + 20, sx[0] - 20, y1, label=sym('g', 'c'), below=t['coupling'])
    g.line(sx[0] - 20, y1, sx[-1], y1)
    g.line(dx[0], y2, sx[-1], y2)
    g.text(dx[0] - 12, y1 + 5, sym('V', 'd'), 'dg-t ck-v', 'end')
    g.text(sx[-1] + 12, y1 + 5, sym('V', 's'), 'dg-t ck-v', 'start')
    g.ground(sx[-1] + 40, y2)
    g.line(sx[-1], y2, sx[-1] + 40, y2)
    g.text(sx[-1] + 40, y2 + 52, t['out'], 'dg-i', 'end')
    g.bracket(sx[2] - 14, sx[5] + 14, 108, t['pulse'])
    g.bracket(dx[3] - 14, dx[3] + 14, 108, t['pic'])

    # ---------------- B left: interneuron
    top = 366
    g.add(f'<rect class="dg-region" x="20" y="{top}" width="470" height="330" rx="16"/>')
    g.text(42, top + 24, t['capB'], 'dg-cap', 'start')
    g.text(42, top + 44, t['inKinds'], 'dg-i', 'start')
    y1, y2 = top + 120, top + 254
    ix = [66 + i * SP for i in range(8)]
    inn = [
        dict(kind='I', label=sym('I', 'inj')),
        dict(kind='C', label='C'),
        dict(kind='G', label=sym('g', 'L'), value=E(0)),
        dict(kind='G', variable=True, label=sym('g', 'Na'), value=E(120)),
        dict(kind='G', variable=True, label=sym('g', 'Kf'), value=E(-10)),
        dict(kind='G', variable=True, label=sym('g', 'Ks'), value=E(-10)),
        dict(kind='G', variable=True, color='ck-exc', label=sym('g', 'exc'), value=E(70)),
        dict(kind='G', variable=True, color='ck-inh', label=sym('g', 'inib' if lang == 'pt' else 'inh'), value=E(-16)),
    ]
    compartment(g, ix, y1, y2, inn)
    g.line(ix[0], y1, ix[-1], y1)
    g.line(ix[0], y2, ix[-1] + 40, y2)
    g.ground(ix[-1] + 40, y2)
    g.text(ix[-1] + 2, y1 - 12, 'V', 'dg-t ck-v', 'start')
    g.bracket(ix[3] - 14, ix[5] + 14, y1 - 26, t['pulseIn'])

    # ---------------- B right: synapse
    g.add(f'<rect class="dg-region" x="510" y="{top}" width="470" height="330" rx="16"/>')
    g.text(532, top + 24, t['capS'], 'dg-cap', 'start')
    ax0, ax1, ay0, ay1 = 560, 950, top + 58, top + 180  # plot box (y down)
    tmax = 4.0
    X = lambda tt: ax0 + (ax1 - ax0) * tt / tmax
    Y = lambda r: ay1 - (ay1 - ay0) * r
    g.add(f'<rect class="ck-tx" x="{X(0):g}" y="{Y(1):g}" width="{X(.4)-X(0):g}" height="{Y(0)-Y(1):g}"/>')
    g.text(X(.4) + 6, Y(1) + 14, t['synTx'], 'dg-i', 'start')

    def curve(pulse, alpha, beta, cls):
        rinf = alpha / (alpha + beta)
        ton, toff = 1 / (alpha + beta), 1 / beta
        pts = []
        peak = rinf * (1 - math.exp(-pulse / ton))
        for i in range(0, 401):
            tt = tmax * i / 400
            r = rinf * (1 - math.exp(-tt / ton)) if tt <= pulse else peak * math.exp(-(tt - pulse) / toff)
            pts.append((X(tt), Y(r / peak * .82)))
        g.add(f'<path class="{cls}" d="M' + 'L'.join(f'{a:.1f} {b:.1f}' for a, b in pts) + '"/>')

    curve(0.2, 0.5, 2.5, 'ck-exc ck-curve')
    curve(0.4, 0.5, 1.2, 'ck-inh ck-curve')
    g.line(ax0, ay1, ax1, ay1, 'ck ck-thin')
    g.line(ax0, ay0 - 6, ax0, ay1, 'ck ck-thin')
    for tt in range(0, 5):
        g.line(X(tt), ay1, X(tt), ay1 + 5, 'ck ck-thin')
        g.text(X(tt), ay1 + 19, str(tt), 'dg-s')
    g.text(ax1, ay1 + 36, t['synAxis'], 'dg-i', 'end')
    g.text(ax0 - 8, ay0 + 4, 'r', 'dg-s', 'end')
    yb = ay1 + 64
    g.text(532, yb, t['synEq'], 'dg-s ck-eq', 'start')
    g.text(532, yb + 20, t['synNote1'], 'dg-i', 'start')
    g.text(532, yb + 37, t['synNote2'], 'dg-i', 'start')
    g.text(532, yb + 54, t['synNote3'], 'dg-i', 'start')
    g.text(532, yb + 71, t['synNote4'], 'dg-i', 'start')

    # ---------------- C: node of Ranvier
    top = 716
    g.add(f'<rect class="dg-region" x="20" y="{top}" width="960" height="300" rx="16"/>')
    g.text(42, top + 24, t['capC'], 'dg-cap', 'start')
    y1, y2 = top + 96, top + 230
    nx = [78 + i * SP for i in range(7)]
    tx = [nx[-1] + 210 + i * SP for i in range(6)]
    g.text((nx[0] + nx[-1]) / 2, top + 58, t['node'], 'dg-t')
    g.text((tx[0] + tx[-1]) / 2, top + 58, t['internode'], 'dg-t')
    nodeb = [
        dict(kind='I', label=sym('I', 'est' if lang == 'pt' else 'stim'), value=''),
        dict(kind='C', label=sym('C', 'n'), value='1,4 pF' if lang == 'pt' else '1.4 pF'),
        dict(kind='G', variable=True, battery=False, label=sym('g', 'Na'), value=t['ghk']),
        dict(kind='G', variable=True, label=sym('g', 'Kf'), value=sym('E', 'K')),
        dict(kind='G', variable=True, label=sym('g', 'Ks'), value=sym('E', 'K')),
        dict(kind='G', label=sym('g', 'L'), value=sym('E', 'L')),
        dict(kind='I', label=sym('I', t['pump']), value=''),
    ]
    interb = [
        dict(kind='C', label=sym('C', 'ax'), value='327 pF'),
        dict(kind='G', variable=True, label=sym('g', 'Kf'), value=sym('E', 'K')),
        dict(kind='G', variable=True, label=sym('g', 'Ks'), value=sym('E', 'K')),
        dict(kind='G', variable=True, label=sym('g', 'h'), value=sym('E', 'h')),
        dict(kind='G', label=sym('g', 'L'), value=sym('E', 'L')),
        dict(kind='I', label=sym('I', t['pump']), value=''),
    ]
    compartment(g, nx, y1, y2, nodeb)
    compartment(g, tx, y1, y2, interb)
    g.text(nx[2], y2 + 52, t['trans'], 'dg-i ck-val')
    g.line(nx[0], y1, nx[-1] + 30, y1)
    # Barrett-Barrett: g_BB in parallel with C_my between the two inner rails
    xa, xb = nx[-1] + 30, tx[0] - 30
    xm = (xa + xb) / 2
    g.line(nx[-1], y1, xa, y1)
    g.add(f'<path class="ck" d="M{xa:g} {y1:g}V{y1-26:g}H{xm-20:g}"/>')
    g.add(f'<path class="ck" d="M{xb:g} {y1:g}V{y1-26:g}H{xm+20:g}"/>')
    pts = [(xm - 20, y1 - 26)]
    for i in range(6):
        pts.append((xm - 20 + (i + .5) * 40 / 6, y1 - 26 + (7 if i % 2 == 0 else -7)))
    pts.append((xm + 20, y1 - 26))
    g.add('<path class="ck" d="M' + 'L'.join(f'{a:g} {b:g}' for a, b in pts) + '"/>')
    g.text(xm, y1 - 40, sym('g', 'BB'), 'dg-s ck-lab')
    g.add(f'<path class="ck" d="M{xa:g} {y1:g}V{y1+26:g}H{xm-5:g}M{xm+5:g} {y1+26:g}H{xb:g}V{y1:g}"/>')
    g.line(xm - 5, y1 + 13, xm - 5, y1 + 39, 'ck ck-plate')
    g.line(xm + 5, y1 + 13, xm + 5, y1 + 39, 'ck ck-plate')
    g.text(xm, y1 + 58, sym('C', 'my'), 'dg-s ck-lab')
    g.text(xm, y1 + 76, '1,55 pF' if lang == 'pt' else '1.55 pF', 'dg-i ck-val')
    g.text(xm, y1 - 58, t['bb'], 'dg-i ck-val')
    g.line(xb, y1, tx[-1], y1)
    g.line(nx[0], y2, tx[-1] + 44, y2)
    g.ground(tx[-1] + 44, y2)
    g.text(nx[0] - 12, y1 + 5, 'E', 'dg-t ck-v', 'end')
    g.text(tx[-1] + 12, y1 + 5, 'E*', 'dg-t ck-v', 'start')

    # ---------------- legend (top right, inside A)
    lx, ly = 700, 36
    g.add(f'<path class="ck-exc" d="M{lx} {ly}h26"/>')
    g.text(lx + 34, ly + 4, t['legExc'], 'dg-s', 'start')
    g.add(f'<path class="ck-inh" d="M{lx+120} {ly}h26"/>')
    g.text(lx + 154, ly + 4, t['legInh'], 'dg-s', 'start')
    g.add(f'<path class="ck ck-dash" d="M{lx} {ly+20}h26"/>')
    g.text(lx + 34, ly + 24, t['legCont'], 'dg-s', 'start')

    defs = ('<defs><marker id="ck-arrow" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="7" markerHeight="7" '
            'orient="auto-start-reverse"><path d="M0 1 9 5 0 9z" fill="context-stroke"/></marker></defs>')
    svg = (f'<svg viewBox="0 0 {W} 1032" role="img" aria-labelledby="ck-title ck-desc">\n'
           f'              <title id="ck-title">{t["title"]}</title>\n'
           f'              <desc id="ck-desc">{t["desc"]}</desc>\n              {defs}\n              '
           + '\n              '.join(g.out) + '\n            </svg>')
    return (f'        <figure class="diagram circuit" id="circuit">\n          <div class="scroll-x">\n            {svg}\n'
            f'          </div>\n          <figcaption>{t["caption"]}</figcaption>\n        </figure>\n')


def insert(path, lang):
    raw = open(path, encoding='utf-8', newline='').read()
    crlf = '\r\n' in raw
    s = raw.replace('\r\n', '\n')
    fig = build(lang)
    start = s.find('        <figure class="diagram circuit"')
    if start >= 0:
        end = s.find('</figure>\n', start) + len('</figure>\n')
        s = s[:start] + fig + s[end:]
    else:
        anchor = s.find('        </div>\n      </div>\n    </section>\n\n    <section class="sec" id="synapse">')
        s = s[:anchor] + '        </div>\n' + fig + '      </div>\n    </section>\n\n    <section class="sec" id="synapse">' + s[anchor + len('        </div>\n      </div>\n    </section>\n\n    <section class="sec" id="synapse">'):]
    if crlf:
        s = s.replace('\n', '\r\n')
    open(path, 'w', encoding='utf-8', newline='').write(s)


if __name__ == '__main__':
    insert('docs/guide/pt/models/index.html', 'pt')
    insert('docs/guide/models/index.html', 'en')
