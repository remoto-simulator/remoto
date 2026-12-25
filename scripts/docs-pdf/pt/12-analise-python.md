# Receitas de análise em Python

Este capítulo reúne as análises mais pedidas, prontas para copiar: força e variabilidade, recrutamento,
estatística dos disparos, EMG, reflexo H e onda M, curvas de varredura, sinais intracelulares e comparação
entre sementes. Todas partem de uma simulação já feita, no navegador (o `.zip` do *Exportar (ZIP)*) ou na
linha de comando (a pasta do `remoto run`), e usam o pacote `pyremoto` com NumPy; algumas usam também
Matplotlib, SciPy ou pandas.

A instalação do `pyremoto` e o primeiro script estão no capítulo *Linha de comando e Python, passo a
passo*. Para as receitas daqui, instale também:

```
pip install "pyremoto[analysis]" matplotlib pandas
```

Os números mostrados são os de simulações reais: a contração do sóleo (cenário A1) com 2 s simulados e a
semente do cenário, o reflexo H (cenário B1) e a tarefa de força do `legacy-force-task`, com a versão do
motor
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1` (versão 4.11.0). Com outra versão do motor ou outra semente,
os seus serão outros.

## Abrir uma simulação e ver o que ela tem

```python
from pyremoto import Run

run = Run("resultados/soleus")           # a pasta do remoto run, ou o .zip do navegador
print(run.provenance())                  # semente, versão do motor, passo, duração, hash do cenário

for saida in run.outputs():              # todas as saídas; run.outputs("series") filtra pelo tipo
    print(saida.english_name, saida.english_kind, saida.unit, saida.label)
```

Há quatro leitores, um para cada tipo de arquivo:

| Método | Lê | Devolve |
|---|---|---|
| `run.series("force-SOL")` | uma série | `.times_ms`, `.values` (vetores do NumPy) e `.unit` |
| `run.spikes("spikes-SOL")` | disparos | `.neurons` (quem são) e `.trains` (um vetor de instantes, em ms, por neurônio; vazio para quem não disparou); `.count`, o total de disparos |
| `run.signals("signals-SOL-S-1")` | os sinais de um neurônio guardado | `.times_ms`, `.columns["Vs"]`, `.units["Vs"]` |
| `run.table("table-summary")` | uma tabela | uma lista de dicionários, uma linha cada, com os valores como texto |

No Python, cada saída tem um nome em inglês, usado neste capítulo, e `run["force-SOL"]` a abre na forma do
tipo dela. Os nomes dos arquivos, em português (`forca-SOL`), estão no capítulo *Os arquivos de resultado* e
valem nos mesmos lugares; o `python -m pyremoto info` mostra os dois lado a lado.

## Força: média, desvio-padrão e coeficiente de variação

```python
f = run.series("force-SOL")
t, v = f.times_ms, f.values

plato = (t >= 1000) & (t <= 2000)                  # a janela, em ms
media, dp = v[plato].mean(), v[plato].std(ddof=1)
print(f"força de 1 a 2 s: {media:.1f} ± {dp:.2f} {f.unit}  (CV {100 * dp / media:.2f} %)")
```

```
força de 1 a 2 s: 345.0 ± 5.27 N  (CV 1.53 %)
```

A janela importa mais do que parece: o início da contração, em que a força ainda sobe, não entra numa
medida de variabilidade.

**Como num experimento.** Nos estudos de variabilidade da força, o sinal é filtrado e a tendência lenta é
removida antes de calcular o desvio-padrão. `steady` faz isso (o padrão é o de Watanabe et al., 2013:
passa-baixas de 25 Hz, de 4ª ordem, com a reta de regressão subtraída):

```python
from pyremoto import steady

s = steady(run.series("force-SOL"), 1000, 2000)
print(f"média {s.mean:.1f}, DP {s.sd:.3f}, CV {100 * s.cv:.3f} %, inclinação {s.slope:.2f} N/s")
```

```
média 345.0, DP 4.901, CV 1.421 %, inclinação -6.74 N/s
```

A mesma função mede o torque (`run.series("torque")`), o ângulo e, com `rectify=True, cutoff_hz=5`, a
envoltória do EMG.

## Disparos, EMG e força numa figura

```python
import numpy as np
import matplotlib.pyplot as plt

mn = run.spikes("spikes-SOL")
emg = run.series("emg-SOL")
f = run.series("force-SOL")

fig, ax = plt.subplots(3, 1, sharex=True, figsize=(7, 6))
for n, trem in zip(mn.neurons, mn.trains):
    ax[0].plot(trem, np.full(len(trem), n.index), ".", markersize=1, color="k")
ax[0].set_ylabel("motoneurônio")
ax[1].plot(emg.times_ms, emg.values, linewidth=0.4)
ax[1].set_ylabel(f"EMG [{emg.unit}]")
ax[2].plot(f.times_ms, f.values)
ax[2].set_ylabel(f"força [{f.unit}]")
ax[2].set_xlabel("tempo [ms]")
fig.tight_layout()
fig.savefig("soleo.png", dpi=150)
```

<figure>
<img src="../img/python-soleo-pt.png" alt="Disparos, EMG e força do sóleo">
<figcaption><b>Figura 5.</b> O que o programa acima desenha para a contração do sóleo: cada ponto do
gráfico de cima é o disparo de um motoneurônio, com os de menor limiar embaixo.</figcaption>
</figure>

`n.index` é o número do motoneurônio (1 é o de menor limiar). A lista `mn.trains` vem na ordem da tabela
de resumo, que não é a do índice; por isso o gráfico usa `n.index`, e não a posição na lista.

## Recrutamento: quem disparou, e quando

```python
ativos = [n for n, trem in zip(mn.neurons, mn.trains) if len(trem) > 0]
print(len(ativos), "de", len(mn.neurons), "motoneurônios dispararam;", mn.count, "disparos")

por_tipo = {}
for n in ativos:
    por_tipo[n.type] = por_tipo.get(n.type, 0) + 1
print(por_tipo)

# o instante do primeiro disparo de cada unidade, na ordem do índice
ordem = sorted(zip(mn.neurons, mn.trains), key=lambda par: par[0].index)
primeiro = [(n.index, trem[0]) for n, trem in ordem if len(trem)]
```

```
340 de 900 motoneurônios dispararam; 7198 disparos
{'S': 340}
```

Num cenário com comando em rampa (A3, A4), `primeiro` contra o valor do comando naquele instante é a curva
de recrutamento do núcleo. O limiar e a reobase de cada motoneurônio estão em
`run.table("table-motoneurons-SOL")`.

Para o trem de um neurônio pelo nome:

```python
soma = run.spikes("spikes-soma-SOL")
trens = {n.name: trem for n, trem in zip(soma.neurons, soma.trains)}
trem = trens["MN S 1"]
taxa = 1000 / np.diff(trem)                        # a taxa instantânea, em Hz
print(f"MN S 1: {len(trem)} disparos; taxa instantânea média {taxa.mean():.1f} Hz")
```

```
MN S 1: 31 disparos; taxa instantânea média 15.7 Hz
```

## Estatística dos disparos: taxa, CV e CV₂ por unidade

`discharge_statistics` faz, unidade por unidade, as mesmas contas da tela de resultados e do `remoto
sweep`: a taxa média, o CV dos intervalos e o CV₂, só para as unidades com três intervalos ou mais na
janela.

```python
from pyremoto import discharge_statistics

est = discharge_statistics(mn, 1000, 2000)          # a janela, em ms
r = est.summary()
print(f"{r['measured']:.0f} unidades medidas; taxa mediana {r['rate_hz_median']:.1f} Hz; "
      f"CV do ISI {r['isi_cv_median']:.3f}; CV2 {r['cv2_median']:.3f}")
```

```
285 unidades medidas; taxa mediana 12.6 Hz; CV do ISI 0.126; CV2 0.143
```

`est.rate_hz`, `est.isi_cv` e `est.cv2` são vetores com um valor por unidade (`nan` para as não medidas),
prontos para um histograma ou para comparar com unidades registradas. Um quarto argumento,
`max_isi_ms`, deixa de fora as pausas: `discharge_statistics(mn, 1000, 2000, 300)`.

## EMG: RMS, envoltória e espectro

```python
emg = run.series("emg-SOL")
t, v = emg.times_ms, emg.values
passo_s = (t[1] - t[0]) / 1000
janela = (t >= 1000) & (t <= 2000)

rms = np.sqrt(np.mean(v[janela] ** 2))
print(f"RMS do EMG de 1 a 2 s: {1000 * rms:.1f} µV")

from pyremoto.analysis import envelope
env = envelope(v, 5.0, step_ms=t[1] - t[0])         # retifica e filtra a 5 Hz
print(f"envoltória média: {1000 * env[janela].mean():.1f} µV")

from scipy.signal import welch
freq, pot = welch(v[janela], fs=1 / passo_s, nperseg=8192)
acumulada = np.cumsum(pot)
mediana = freq[np.searchsorted(acumulada, acumulada[-1] / 2)]
print(f"frequência mediana do EMG: {mediana:.0f} Hz")
```

```
RMS do EMG de 1 a 2 s: 22.4 µV
envoltória média: 15.5 µV
frequência mediana do EMG: 203 Hz
```

`emg-SOL` é o EMG como um amplificador o daria (ruído, atenuação e filtro de 50 a 1000 Hz). Para aplicar o
seu próprio processamento, parta de `emg-raw-SOL`, que não tem ruído nem filtro. O EMG é amostrado a
cada passo da simulação (20 kHz com o passo padrão); para comparar com um registro a 2 kHz, filtre e
reamostre.

## Espectro da força, do torque ou do ângulo

```python
f = run.series("force-SOL")
x = f.values[janela] - f.values[janela].mean()      # sem a média
freq, pot = welch(x, fs=1 / passo_s, nperseg=len(x))
faixa = (freq > 0) & (freq <= 30)
plt.figure()
plt.semilogy(freq[faixa], pot[faixa])
plt.xlabel("frequência [Hz]")
plt.ylabel("densidade espectral [N²/Hz]")
plt.savefig("espectro-forca.png", dpi=150)
```

A resolução em frequência é o inverso da duração da janela: 1 s dá 1 Hz. Para ver um tremor de 8 a 12 Hz
ou a modulação de um comando oscilatório (cenários C1, C4), use janelas de vários segundos.

## A tarefa de força: frequências média e mediana do EMG, e sincronia

Cardoso de Oliveira, Watanabe e Kohn (2022), o estudo dos cenários do ReMoto_AIDP, mediram o sóleo na tarefa de
força de 4 a 10 s: as frequências média (MNF) e mediana (MDF) do espectro do EMG e o índice de sincronia
da população (PSI) de Yao, Fuglevand e Enoka (2000). `emg_spectrum` e `population_synchrony` fazem essas
contas com as definições desses artigos. A simulação é a do cenário `legacy-force-task`, com os 12 s e a
semente dele (`remoto run scenarios/legacy-force-task.json -o resultados/tarefa-forca`).

```python
from pyremoto import Run, emg_spectrum, population_synchrony

tarefa = Run("resultados/tarefa-forca")

esp = emg_spectrum(tarefa.series("emg-raw-SOL"), 4000, 10000)
print(f"MNF {esp.mean_frequency():.1f} Hz, MDF {esp.median_frequency():.1f} Hz "
      f"({esp.segments} segmentos de 1 s)")

sinc = population_synchrony(tarefa.spikes("spikes-SOL"), 4000, 10000)
print(f"PSI {sinc.psi:.3f}: {sinc.units} unidades ativas, {sinc.spikes} disparos em {sinc.bins} intervalos de 1 ms")
```

```
MNF 131.8 Hz, MDF 119.5 Hz (11 segmentos de 1 s)
PSI 0.095: 830 unidades ativas, 152092 disparos em 6000 intervalos de 1 ms
```

Os padrões do `emg_spectrum` são o processamento do estudo: a série inteira passa por um filtro
passa-faixa Butterworth de 1ª ordem em fase zero, de 10 a 500 Hz, e depois pelo método de Welch, com
janela de Hamming e segmentos de 1 s (resolução de 1 Hz) que se sobrepõem pela metade. Parta de
`emg-raw-SOL`, o EMG sem o ruído e o filtro do amplificador. `esp.frequency_hz` e `esp.power` são o
próprio espectro, para uma figura, e uma faixa limita as duas frequências a ela:
`esp.median_frequency((20, 500))`.

De Freitas e Kohn (2024) mediram o sóleo, os gastrocnêmios e o tibial anterior a 5, 10 e 20% da CVM
com outro processamento: o EMG passa por um passa-faixa de 20 a 1000 Hz em fase zero e por entalhes em
60 Hz e nos seus harmônicos ímpares até 900 Hz, depois por um periodograma da janela inteira com janela
de Hamming, e a MDF é tomada entre 20 e 1000 Hz. `emg_periodogram` faz esse processamento:

```python
from pyremoto import DE_FREITAS_NOTCHES_HZ, emg_periodogram

um = emg_periodogram(tarefa.series("emg-raw-SOL"), 4000, 10000, notch_hz=DE_FREITAS_NOTCHES_HZ)
print(f"MDF {um.median_frequency((20, 1000), centred=True):.1f} Hz "
      f"({um.segments} periodograma, resolução de {um.resolution_hz:.3f} Hz)")
```

```
MDF 122.5 Hz (1 periodograma, resolução de 0.167 Hz)
```

`centred=True` é a regra do `medfreq` do MATLAB, a do estudo: a potência de cada frequência se espalha
por meia resolução para cada lado, e a mediana é lida entre as frequências. O estudo não dá a ordem do
passa-faixa nem o fator de qualidade dos entalhes; `order` (4 por padrão) e `notch_quality` (30) os
definem.

O PSI conta os disparos de todas as unidades ativas em intervalos de 1 ms e compara os pares de disparos
que caem no mesmo intervalo com os esperados de unidades que disparam de forma independente: perto de
zero para unidades independentes, um pouco abaixo, e maior quanto mais as unidades disparam juntas.
`spikes-SOL` são os disparos nos terminais, onde o estudo os tomou; `spikes-soma-SOL` dá o índice no
soma, antes da dispersão da condução (0,159 nesta simulação). Os valores do estudo estão na Tabela 3 e na
Figura 10 dele.

## Entrada comum: a coerência entre trens cumulativos

O trem cumulativo (CST) de um grupo de unidades motoras é a contagem dos disparos delas em intervalos de
1 ms. A coerência entre os trens cumulativos de dois grupos mede a entrada que eles compartilham,
frequência por frequência: de 0 a 5 Hz, o drive comum que a força segue; de 15 a 30 Hz, o que se atribui
ao córtex. `cumulative_coherence` divide as unidades ativas de um músculo ao acaso em duas metades, ou
toma o mesmo número de cada um de dois músculos com `other=`, e tira a média de 100 sorteios; os padrões
são o processamento de Negro, Yavuz e Farina (2016), janelas de 1 s sem sobreposição. A simulação é a do
cenário `legacy-force-variability`, o tríceps sural acionado por 400 axônios descendentes, com os 16 s
e a semente dele (`remoto run scenarios/legacy-force-variability.json -o resultados/variabilidade`).

```python
from pyremoto import Run, cumulative_coherence

run = Run("resultados/variabilidade")

sol = cumulative_coherence(run.spikes("spikes-SOL"), 6000, 16000)
print(f"SOL: {sol.units} unidades por grupo, {sol.segments} janelas de 1 s, acaso {sol.confidence_level:.2f}")
for de, ate in ((1, 5), (15, 30), (100, 250)):
    print(f"  {de} a {ate} Hz: {sol.mean(de, ate):.2f}")
poucas = cumulative_coherence(run.spikes("spikes-SOL"), 6000, 16000, units=10)
print(f"SOL, 10 unidades por grupo, 1 a 5 Hz: {poucas.mean(1, 5):.2f}")

entre = cumulative_coherence(run.spikes("spikes-SOL"), 6000, 16000, other=run.spikes("spikes-MG"))
print(f"SOL-MG: {entre.units} unidades de cada, 1 a 5 Hz: {entre.mean(1, 5):.2f}")
```

```
SOL: 328 unidades por grupo, 10 janelas de 1 s, acaso 0.28
  1 a 5 Hz: 0.88
  15 a 30 Hz: 0.49
  100 a 250 Hz: 0.48
SOL, 10 unidades por grupo, 1 a 5 Hz: 0.20
SOL-MG: 249 unidades de cada, 1 a 5 Hz: 0.85
```

A coerência cresce com o número de unidades em cada grupo; por isso um valor simulado se compara a um
medido com o mesmo número: um experimento decompõe dezenas de unidades, e `units=` fixa esse número. O
nível do acaso é o de uma estimativa de L janelas, `1 − 0,05^(1/(L − 1))`; a média dos sorteios varia
menos e, para grupos independentes, fica perto de 1/L. `sol.frequencies_hz` e `sol.coherence` são o
espectro, para uma figura, e `sol.z` a transformada de Fisher dele, cuja área numa faixa
(`sol.area(0, 5)`) é como vários estudos a relatam.

## Reflexo H e onda M numa simulação

```python
run = Run("resultados/reflexo-h")                   # o cenário B1
emg = run.series("emg-SOL")
t, v = emg.times_ms, emg.values

def pico_a_pico(de, ate):
    trecho = v[(t >= de) & (t <= ate)]
    return trecho.max() - trecho.min()

pulso = 5.0                                         # o Início do PTN no cenário, em ms
print(f"onda M: {pico_a_pico(pulso + 2, pulso + 20):.2f} {emg.unit}")
print(f"reflexo H: {pico_a_pico(pulso + 20, pulso + 50):.2f} {emg.unit}")

mn = run.spikes("spikes-SOL")
na_m = sum(1 for trem in mn.trains if np.any((trem > pulso + 2) & (trem <= pulso + 20)))
no_h = sum(1 for trem in mn.trains if np.any((trem > pulso + 20) & (trem <= pulso + 50)))
print(na_m, "motoneurônios na onda M;", no_h, "no reflexo H")
```

```
onda M: 1.62 mV
reflexo H: 0.60 mV
54 motoneurônios na onda M; 218 no reflexo H
```

As janelas (2 a 20 ms e 20 a 50 ms depois do pulso) são as do protocolo `hm` do `remoto sweep`. Confira no
gráfico do EMG se elas separam as duas respostas no seu cenário: com outras distâncias ou outras
velocidades de condução, as latências mudam.

## A curva de recrutamento, de uma varredura

A varredura grava dois arquivos: `sweep.csv`, com uma linha por simulação, e, com `--seeds`,
`sweep-summary.csv`, com a média e o intervalo de confiança de cada medida para cada valor.

```
remoto sweep scenarios/legacy-h-reflex-m-wave.json --protocol hm --values 10,12,14,16,20 --seeds 3 -o resultados/hm
```

```python
import pandas as pd

resumo = pd.read_csv("resultados/hm/sweep-summary.csv")
intensidade = resumo.columns[0]                     # a coluna do parâmetro varrido

fig, ax = plt.subplots(figsize=(6, 4))
for medida, nome in (("M_p2p[mV]", "onda M"), ("H_p2p[mV]", "reflexo H")):
    d = resumo[resumo["measure"] == medida]
    ax.errorbar(d[intensidade], d["mean"], yerr=d["sd"], marker="o", capsize=3, label=nome)
ax.set_xlabel("intensidade do estímulo [mA]")
ax.set_ylabel("pico a pico [mV]")
ax.legend()
fig.tight_layout()
fig.savefig("curva-hm.png", dpi=150)

m = resumo[resumo["measure"] == "M_p2p[mV]"]["mean"].max()
h = resumo[resumo["measure"] == "H_p2p[mV]"]["mean"].max()
print(f"Hmáx/Mmáx = {h / m:.2f}")
```

```
Hmáx/Mmáx = 0.41
```

<figure>
<img src="../img/python-curva-hm-pt.png" alt="A curva de recrutamento da onda M e do reflexo H">
<figcaption><b>Figura 6.</b> A curva de recrutamento que o programa acima desenha: cinco intensidades, três
sementes cada, com o desvio-padrão entre as sementes.</figcaption>
</figure>

Com cinco intensidades a curva é grosseira, e o Hmáx/Mmáx também: o máximo do reflexo H pode estar entre
dois pontos. Para uma curva de verdade, use `--range 9:25:0.5`.

As colunas de `sweep-summary.csv` são o parâmetro, `measure`, `n`, `mean`, `sd`, `se`, `ci95_low` e
`ci95_high`. As de `sweep.csv`, no protocolo `hm`, são o parâmetro, `seed`, `M_p2p[mV]`, `H_p2p[mV]`,
`M_motoneuronios` e `H_motoneuronios`.

## Sinais de um neurônio: potencial e condutâncias

```python
run = Run("resultados/soleus")
print([name for name in run if name.startswith("signals-")])

s = run.signals("signals-SOL-S-1")
print(list(s.columns))
vs = s.columns["Vs"]
print(f"potencial do soma do MN S 1: de {vs.min():.1f} a {vs.max():.1f} {s.units['Vs']}")

plt.figure()
plt.plot(s.times_ms, vs)
plt.xlim(1000, 1200)
plt.xlabel("tempo [ms]")
plt.ylabel("Vs [mV]")
plt.savefig("vs.png", dpi=150)
```

```
['signals-SOL-FF-851', 'signals-SOL-FF-875', 'signals-SOL-S-1', 'signals-SOL-S-400', 'signals-SOL-FR-801', 'signals-SOL-FR-825']
['Vd', 'Vs', 'gNa', 'gKf', 'gKs', 'gExc-dend', 'gInib-dend', 'gExc-soma', 'gInib-soma', 'gCa']
potencial do soma do MN S 1: de -1.0 a 84.4 mV
```

Os potenciais são medidos em relação ao repouso: 0 mV é o repouso. As condutâncias sinápticas
(`gExc-dend`, `gInib-soma`...) mostram o que chegou àquela célula, e `gKs` mostra a
pós-hiperpolarização depois de cada disparo.

## Várias sementes: média e intervalo de confiança

Rodar o mesmo cenário com várias sementes e resumir uma medida:

```python
from pyremoto import Scenario, run_local
from scipy import stats

cenario = Scenario.load("legacy-soleus-contraction")
valores = []
for semente in range(1, 6):
    run = run_local(cenario, duration_ms=2000, seed=semente)
    f = run.series("force-SOL")
    valores.append(f.values[f.times_ms >= 1000].mean())

n = len(valores)
media, dp = np.mean(valores), np.std(valores, ddof=1)
meia = stats.t.ppf(0.975, n - 1) * dp / np.sqrt(n)
print(f"força média: {media:.1f} N; IC 95 %: {media - meia:.1f} a {media + meia:.1f} N (n = {n})")
```

Para duas condições, repita com o cenário alterado (`cenario.table("...").set(...)`, descrito no capítulo
*Fora do navegador*) e compare os dois conjuntos de valores com `stats.ttest_ind(a, b, equal_var=False)`.
Usar as mesmas sementes nas duas condições não emparelha as amostras: trate-as como independentes.

Quando o que se quer é a mesma medida para muitos valores de um parâmetro, `sweep_local`, ou `remoto sweep
--seeds` na linha de comando, faz o laço, roda em paralelo e entrega o resumo pronto.

## Levar para outras ferramentas

- **Neo** (para o Elephant e o SpikeInterface): `to_neo(run)` devolve um `neo.Block`, com um `SpikeTrain`
  por neurônio e um `AnalogSignal` por série.
- **NWB** (para guardar e depositar): `write_nwb(run, "soleus.nwb")`, ou, sem escrever código, `python -m
  pyremoto nwb resultados/soleus soleus.nwb`.
- **pandas:** `pd.DataFrame({"t_ms": f.times_ms, "forca": f.values})`, ou `pd.read_csv` direto no arquivo.
- **MATLAB:** `scipy.io.savemat("soleus.mat", {"t": f.times_ms, "forca": f.values})`.

Os detalhes do Neo e do NWB estão no capítulo *Fora do navegador*, na seção *Levar o resultado para as
ferramentas de análise*.
