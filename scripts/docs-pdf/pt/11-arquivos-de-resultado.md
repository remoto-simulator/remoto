# Os arquivos de resultado

Toda simulação do ReMoto, feita no navegador, na linha de comando ou pelo Python, grava a mesma coisa: um
manifesto, a configuração usada e uma tabela para cada saída. Este capítulo descreve esses arquivos e lista
todas as saídas que existem, com o nome e a unidade de cada uma. É a referência para quem vai analisar os
resultados fora do simulador, e para escrever medidas (`mean(forca-SOL)`) nos lotes e nas varreduras.

## O que uma simulação grava

| Arquivo | O que é |
|---|---|
| `manifest.json` | A identidade da simulação: o código dela, o nome e o SHA-256 do cenário, a **semente**, a **versão do motor**, a situação (`DONE`, `FAILED`, `CANCELLED`) e as datas de início e de fim |
| `config.json` | O cenário exatamente como rodou, já com a duração e a semente usadas. Rodá-lo de novo com a mesma versão do motor dá os mesmos números |
| `results/` | Um arquivo por saída, em CSV |
| `results/catalogo.csv` | O índice das saídas daquela simulação: uma linha por arquivo, com o tipo, a grandeza e a unidade |

A pasta que a linha de comando grava (`remoto run -o pasta`) e o `.zip` que o navegador exporta têm o mesmo
conteúdo. A única diferença é a compressão: na pasta, cada CSV está comprimido (`forca-SOL.csv.gz`); no
`.zip`, não (`forca-SOL.csv`). O pacote Python lê os dois sem que você precise se preocupar com isso; o
Excel, o R e o pandas abrem os dois formatos (o pandas lê `.csv.gz` direto).

Só é gravado o que a simulação tem: um cenário sem aferentes não tem `disparos-SOL-Ia`, e as saídas do
tendão só existem com o músculo de Hill.

## Os três formatos de arquivo

O `catalogo.csv` classifica cada saída num de três tipos.

### Série (`serie`)

Uma grandeza amostrada a cada passo de integração. Duas colunas: o tempo em ms e o valor, com a unidade no
cabeçalho.

```
t_ms,valor[N]
0.0,0.0
0.05,17.483283980380477
0.1,17.5210
```

Com o passo padrão de 0,05 ms, são 20.000 linhas por segundo simulado.

### Disparos (`disparos`)

Uma linha por disparo: o instante, em ms, e o número da unidade que disparou.

```
t_ms,unidade
33.5,795
33.5,796
34.05,12
```

O número da unidade é o índice do neurônio dentro do grupo, o mesmo da coluna `unidade` das tabelas de
propriedades e da tabela-resumo. Nos motoneurônios, a numeração segue a ordem do recrutamento: as unidades
S primeiro, depois as FR e as FF. Um neurônio que não disparou não aparece no arquivo.

### Tabela (`tabela`)

Qualquer outra coisa: uma linha por neurônio, por unidade motora ou por instante, com várias colunas e a
unidade de cada uma no cabeçalho.

## O catálogo: uma linha por saída

O arquivo `results/catalogo.csv` descreve as saídas daquela simulação:

| Coluna | Conteúdo | Exemplos |
|---|---|---|
| `nome` | O nome do arquivo, sem a extensão | `forca-SOL`, `disparos-SOL-Ia` |
| `tipo` | `serie`, `disparos` ou `tabela` | |
| `grupo` | `biomecanico`, `neural` ou `geral` | |
| `elemento` | A parte do modelo | `musculo`, `emg`, `tendao`, `articulacao`, `fuso`, `otg`, `motoneuronios`, `aferentes`, `interneuronios`, `tratos` |
| `nucleo` | O músculo, o núcleo de interneurônios ou `DT` (tratos) | `SOL`, `IN_ext`, `DT` |
| `subtipo` | O tipo dentro do núcleo | `Ia`, `RC`, `CM_ext`, `FF` |
| `grandeza` | O que é medido | `muscleForce`, `EMG`, `spikeTimes`, `jointAngle` |
| `ponto` | Onde, quando há mais de um lugar | `terminal`, `soma`, `estimulo`, `filtrado`, `bruto` |
| `unidade` | A unidade dos valores | `N`, `mV`, `N.m`, `graus`, `Hz` |
| `rotulo` | Uma descrição curta | `Raw EMG`, `MNs at terminal` |
| `indice` | O neurônio ou a unidade motora, nas saídas de uma célula só | `851` |

Os nomes das saídas são fixos e não mudam com o idioma do simulador. O pacote Python aceita também um nome
em inglês para cada uma (`force-SOL` para `forca-SOL`); a tabela dos dois nomes está na página *Fora do
navegador* do guia, na parte sobre o Python. Nas listas abaixo, `<M>` é um músculo
(`SOL`, `MG`, `LG` ou `TA`) e `<n>` é o número de uma unidade.

## Todas as saídas

### Músculo e EMG

| Nome | Tipo | Unidade | O que é |
|---|---|---|---|
| `forca-<M>` | série | N | A força do músculo |
| `forca-um-<M>-<n>` | série | N | A força de uma unidade motora guardada (com os modelos de abalo) |
| `emg-<M>` | série | mV | O EMG de superfície como um amplificador o daria: com ruído, atenuação e filtro de 50 a 1000 Hz |
| `emg-bruto-<M>` | série | mV | O EMG sem ruído e sem filtro, com a atenuação pela profundidade |
| `emg-bruto-sem-atenuacao-<M>` | série | mV | O EMG sem ruído, sem filtro e sem atenuação: a soma pura dos potenciais |
| `emg-bruto-um-<M>-<n>`, `emg-bruto-um-sem-atenuacao-<M>-<n>` | série | mV | O potencial de uma unidade motora guardada, no EMG |
| `musculo-comprimento-<M>`, `musculo-velocidade-<M>`, `musculo-aceleracao-<M>` | série | m, m/s, m/s² | A cinemática do fascículo |
| `musculo-comprimento-normalizado-<M>` | série | normalizado | O comprimento dividido pelo comprimento ótimo |
| `musculo-ativacao-<M>`, `musculo-ativacao-s-<M>`, `musculo-ativacao-f-<M>` | série | normalizada | A ativação total, das unidades lentas e das rápidas (músculo de Hill) |
| `musculo-forca-ativa-s-<M>`, `musculo-forca-ativa-f-<M>`, `musculo-forca-paralela-<M>`, `musculo-forca-viscosa-<M>` | série | normalizada | As parcelas da força no músculo de Hill |
| `musculo-forca-normalizada-<M>` | série | % CVM | A força em porcentagem da contração voluntária máxima |
| `musculo-angulo-penacao-<M>` | série | graus | O ângulo de penação |
| `tendao-comprimento-<M>`, `tendao-forca-<M>` | série | m, N | O tendão (músculo de Hill) |
| `mt-comprimento-<M>`, `mt-braco-momento-<M>` | série | m | O comprimento do conjunto músculo-tendão e o braço de momento no tornozelo |
| `tabela-unidades-motoras-<M>` | tabela | | Uma linha por unidade motora (veja abaixo) |

### Articulação

| Nome | Tipo | Unidade | O que é |
|---|---|---|---|
| `torque` | série | N·m | O torque total no tornozelo. Negativo é flexão plantar; positivo, dorsiflexão |
| `articulacao-angulo` | série | graus | O ângulo do tornozelo. 0° é o pé a 90° da perna; positivo é dorsiflexão |
| `articulacao-velocidade` | série | graus/s | A velocidade angular |
| `articulacao-torque-muscular`, `articulacao-torque-gravitacional`, `articulacao-torque-passivo` | série | N·m | As parcelas do torque |
| `articulacao-disturbio` | série | N·m | O torque de perturbação |
| `articulacao-centro-massa`, `articulacao-centro-pressao` | série | mm | No pêndulo invertido |

### Proprioceptores

| Nome | Tipo | Unidade | O que é |
|---|---|---|---|
| `fuso-ia-<M>`, `fuso-ii-<M>` | série | Hz | A taxa que o fuso comanda para as fibras Ia e II do músculo |
| `otg-ib-<M>` | série | Hz | A taxa que o órgão tendinoso comanda para as fibras Ib |

### Disparos

| Nome | O que é |
|---|---|
| `disparos-<M>` | Os motoneurônios do músculo, **no terminal** do axônio (a placa motora): o que o músculo recebe |
| `disparos-soma-<M>` | Os mesmos motoneurônios, **no soma**: o que a medula decidiu |
| `disparos-<M>-Ia`, `disparos-<M>-II`, `disparos-<M>-Ib` | As fibras aferentes do músculo, no terminal (chegando à medula) |
| `disparos-estimulo-<M>-Ia` (e `-II`, `-Ib`) | As mesmas fibras, no ponto do estímulo elétrico do nervo |
| `disparos-IN_ext-RC`, `-IaIn`, `-IbIn`, `-gII` (e `IN_flex`) | Os interneurônios de cada lado, por tipo |
| `disparos-DT-<trato>` | Os axônios de um trato descendente ou de uma fonte de ruído |

Nos arquivos, os tratos têm os nomes internos do modelo:

| Na tela | No arquivo |
|---|---|
| CM_ext, CM_flex | `CM_ext`, `CM_flex` |
| ExcINs_ext, ExcINs_flex | `RBE_ext`, `RBE_flex` |
| InhINs_ext, InhINs_flex | `RBI_ext`, `RBI_flex` |

A diferença entre `disparos-<M>` e `disparos-soma-<M>` é a condução pelo axônio: o atraso, a colisão com
disparos antidrômicos e o bloqueio de condução. Para a força e o EMG, vale o terminal; para a taxa de
disparo do motoneurônio, os dois dão o mesmo, salvo nesses casos.

### Tratos

| Nome | Tipo | Unidade | O que é |
|---|---|---|---|
| `trato-isi-medio-<trato>` | série | ms | O intervalo médio entre disparos que o cenário comanda para o trato, ao longo do tempo |

### Sinais de um neurônio guardado

`sinais-<M>-<tipo>-<n>` (motoneurônio, por exemplo `sinais-SOL-S-1`) e `sinais-IN_ext-<tipo>-<n>`
(interneurônio) são tabelas com uma linha por passo e uma coluna por sinal:

| Coluna | Unidade | O que é |
|---|---|---|
| `t_ms` | ms | O tempo |
| `Vs`, `Vd` | mV | O potencial do soma e o do dendrito (só motoneurônios), em relação ao repouso |
| `gNa`, `gKf`, `gKs` | nS | As condutâncias de sódio, de potássio rápido e de potássio lento |
| `gCa` | nS | A condutância de cálcio do dendrito (só motoneurônios) |
| `gExc-dend`, `gInib-dend`, `gExc-soma`, `gInib-soma` | nS | As condutâncias sinápticas, excitatória e inibitória, em cada compartimento |

Só os neurônios marcados para guardar sinais têm esse arquivo (no editor, *Índice dos MNs com sinais
guardados*).

### Tabelas de propriedades

| Nome | Uma linha por | Colunas |
|---|---|---|
| `tabela-motoneuronios-<M>` | motoneurônio | `unidade`, `tipo`, `cd` (o nome, como `MN S 1`), `limiar[mV]`, `velocidade_axonio[m/s]`, `resistencia_entrada[MOhm]`, `reobase[nA]`, `limiar_axonio[mA]`, `posicao`, `guardado` |
| `tabela-unidades-motoras-<M>` | unidade motora | `unidade`, `tipo`, `cd`, `pico_abalo[N]`, `tempo_contracao[ms]`, `meia_relaxacao[ms]`, `amplitude_muap[mV]`, `posicao_y[mm]`, `posicao_z[mm]`, `atenuacao[%]`, `alargamento[%]`, `guardada` |
| `tabela-aferentes-<M>` | fibra aferente | `unidade`, `tipo`, `cd`, `limiar_recrutamento`, `velocidade_axonio[m/s]`, `limiar_axonio[mA]` |
| `tabela-interneuronios-IN_ext` (e `IN_flex`) | interneurônio | `unidade`, `tipo`, `cd`, `limiar[mV]`, `resistencia_entrada[MOhm]`, `reobase[nA]`, `posicao`, `guardado` |

São os valores que cada célula recebeu **naquela simulação**, depois dos sorteios.

### Tabelas gerais

| Nome | O que é |
|---|---|
| `tabela-resumo` | Uma linha por neurônio do cenário inteiro: `nucleo`, `categoria` (MN, AF, IN, TR), `tipo`, `cd`, `unidade`, `disparos`, `freq_primeiro_intervalo[Hz]`, `freq_regime[Hz]`, `freq_intervalo_1[Hz]` a `freq_intervalo_4[Hz]`, `gmax_exc_dendrito[uS]`, `gmax_inib_dendrito[uS]`, `disparos_recebidos_exc`, `disparos_recebidos_inib`, `limiar[mV]`, `resistencia_entrada[MOhm]` |
| `tabela-parametros` | O passo (`passo`, em ms), a duração (`duracao`, em ms) e a relação ruído/EMG (`ruido_emg`) da simulação |
| `catalogo` | O índice descrito acima |

## Quanto espaço ocupa

O tamanho cresce com a duração simulada, com o número de saídas em série e com o número de disparos. Para
uma ordem de grandeza: a contração do sóleo (A1), com 0,3 s simulados, grava 48 arquivos que somam cerca de
2 MB comprimidos; cada série de 1 s com o passo padrão tem 20.000 linhas. Um cenário com os quatro
músculos, o músculo de Hill e 30 s simulados pode chegar a centenas de megabytes. Se o espaço for um problema,
aumente o passo de integração só depois de conferir que o resultado não muda (`remoto converge`), ou
analise e apague.

## Abrir sem o ReMoto

Os arquivos são CSV comuns, com ponto decimal e vírgula entre as colunas:

```python
import pandas as pd

forca = pd.read_csv("resultados/soleus/results/forca-SOL.csv.gz")
print(forca.columns.tolist())        # ['t_ms', 'valor[N]']
print(forca["valor[N]"].mean())
```

No R, `read.csv(gzfile("forca-SOL.csv.gz"))`. No MATLAB, descomprima antes (`gunzip`) e use `readtable`.
No Excel, descomprima e abra o `.csv`; em sistemas configurados para vírgula decimal, use *Dados → De
Texto/CSV* e escolha o ponto como separador decimal.

O pacote `pyremoto`, descrito nos próximos capítulos, poupa esse trabalho: ele lê a pasta ou o `.zip` e
entrega cada saída como vetores do NumPy, com a unidade.
