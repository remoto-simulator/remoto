# O arquivo de cenário

Um cenário é um arquivo JSON, um texto que qualquer editor abre. É o mesmo arquivo em todo lugar: o que o
editor do navegador grava, o que *Exportar* baixa, o que `remoto run` roda e o que `Scenario.load` lê.
Normalmente não é preciso abri-lo: o editor do navegador muda tudo. Este capítulo serve para quem vai
alterar cenários por programa (varreduras, otimização, geração de muitos cenários) e precisa saber onde
fica cada coisa.

## A estrutura

```json
{
  "name": "Soleus contraction",
  "description": "...",
  "schemaVersion": 1,
  "seed": 17,
  "durationMs": 5000,
  "stepMs": 0.05,
  "engine": "legacy",
  "legacy": {
    "format": "remoto-legacy-db/1",
    "idConfiguration": 17,
    "tables": { "NEURON_TYPE": { "columns": [...], "rows": [[...], [...]] }, "...": {} },
    "settings": { "cdMuscleModel": "hill" }
  }
}
```

| Campo | O que é |
|---|---|
| `name`, `description` | O nome e a descrição, como aparecem na lista |
| `origin` | Só nos cenários públicos: de onde cada um veio e o nome que tinha até a versão 4.9.0. A simulação não o lê |
| `schemaVersion` | A versão do formato: 1 |
| `seed` | A semente dos sorteios, um inteiro |
| `durationMs` | A duração simulada, em ms |
| `stepMs` | O passo de integração, em ms |
| `engine` | O motor: `"legacy"`, os modelos publicados do ReMoto |
| `legacy.tables` | A configuração do modelo, em tabelas: as mesmas do banco de dados do ReMoto original |
| `legacy.settings` | As opções acrescentadas no ReMoto 4 (modelos de músculo e de articulação, largura do pulso, séries...). Ausente ou vazio: tudo como no original |

Cada tabela tem `columns`, a lista dos nomes das colunas, e `rows`, uma lista de linhas, cada linha uma
lista de valores na ordem das colunas.

## As tabelas e as telas do editor

| Tabela | O que guarda | Tela do editor |
|---|---|---|
| `NEURON_TYPE` | Uma linha por tipo de neurônio de cada núcleo: motoneurônios (S, FR, FF), aferentes (Ia, II, Ib), interneurônios (RC, IaIn, IbIn, gII) e tratos (núcleo `DT`). Quantidade, ativo, limiares, axônio, geometria; nos tratos, a distribuição e o intervalo médio | Elementos neurais; Motoneurônios; Fibras sensoriais; Interneurônios; Comandos descendentes |
| `DESCENDING_COMMANDS` | O sinal que modula cada trato | Comandos descendentes |
| `CONDUCTANCE_TYPE` | Uma linha por via sináptica: condutância máxima, conectividade, atraso, compartimento, ativa | Sinapses - conexões |
| `MARKOV_TYPE` | A cinética das sinapses de cada tipo de célula e os canais dependentes de voltagem (`gNaM-S`, `gKQ-FF`...) | Sinapses - cinética; Condutâncias |
| `SYNAPTIC_DYNAMICS` | Depressão e facilitação de cada via | Sinapses - dinâmica |
| `INJECTED_CURRENT` | A corrente injetada em cada tipo de neurônio | Corrente injetada |
| `NERVE` | O estímulo de cada nervo (PTN, CPN) | Estimulação do nervo |
| `MOTORUNIT_TYPE` | O abalo e o MUAP de cada tipo de unidade motora | Músculos e EMG; Músculos e tendões |
| `HILL_TYPE_MUSCULOTENDON_PARAMETERS` | Os parâmetros do músculo de Hill, por músculo | Músculos e tendões |
| `MU_POSITION` | A posição de cada unidade motora na seção do músculo | Músculos e EMG |
| `MISCELLANEOUS` | Propriedades gerais, uma por linha (`PROPERTY`, `VALUE`): períodos refratários, dispersões, espessuras, posições dos núcleos, ruído do EMG | As seções "todos os núcleos" de várias telas |
| `CONFIGURATION`, `NUCLEUS`, `CATEGORY`, `JOINTS`, `INTERFACE_PARAMETERS`, `SCENARIO_MODELS`, `NOTHING` | Tabelas de apoio do banco original. Não precisam ser alteradas | — |

### As colunas que mais se alteram

| Tabela | Como achar a linha | Colunas |
|---|---|---|
| `NEURON_TYPE` | `CD_NUCLEUS` (`SOL`, `MG`, `LG`, `TA`, `IN_ext`, `IN_flex`, `DT`) e `CD_NEURON_TYPE` (`S`, `FR`, `FF`, `Ia`, `II`, `Ib`, `RC`, `IaIn`, `IbIn`, `gII`, `CM_ext`...) | `QUANTITY`, `ACTIVE` (1 ou 0); `THRESHOLD1` e `THRESHOLD2` (o limiar, "de" e "até", em mV); `AXON_VELOCITY1/2` (m/s); `AXON_THRESHOLD1/2` (mA). Nos tratos: `DISTRIBUTION`, `MEAN` (a média do ISI, em ms), `STD` |
| `NERVE` | `CD_NERVE` (`PTN` ou `CPN`) | `ACTIVE`, `START`, `STOP` (ms), `PEAK` (mA), `FREQUENCY` (Hz), `STIMULUS_SPINAL_ENTRY`, `STIMULUS_END_PLATE` (m) |
| `CONDUCTANCE_TYPE` | `CD_NUCLEUS` (o alvo), `CD_NUCLEUS_PRE` (a origem) e `CD_CONDUCTANCE_TYPE` (`AF Ia-MN S`, `TR CM_ext-MN FF`, `IN RC-MN S`, `MN S-IN RC`...) | `GMAX` (nS), `CONNECTIVITY` (%), `DELAY` (ms), `COMPARTMENT` (`S` soma, `D` dendrito), `ACTIVE` |
| `INJECTED_CURRENT` | `CD_NUCLEUS` e `CD_NEURON_TYPE` | `ACTIVE`, `IMAX` (nA), `COMPARTMENT`, `CD_SIGNAL`, `TINI`, `TFIN`, `AMP`, `FREQ`, `WIDTH`, `DELAY` |
| `DESCENDING_COMMANDS` | `CD_NEURON_TYPE` (o trato) | `CD_SIGNAL` (a forma), `MOD_TYPE` (`ISI` ou taxa), `TINI`, `TFIN`, `AMP`, `FREQ`, `WIDTH`, `DELAY` |
| `MISCELLANEOUS` | `PROPERTY` | `VALUE` |

Com `MOD_TYPE` `rate`, a taxa de cada axônio de um trato é `1000/MEAN` (o `MEAN` da sua linha em
`NEURON_TYPE`, em ms: o platô, em disparos/s) mais o valor do sinal de `DESCENDING_COMMANDS`; com
`MEAN` 0, é só o sinal. O motor lê `MEAN` como um número inteiro de ms, como o banco original o
guardava (7,06 roda como 7 ms, 142,9 disparos/s), e o platô de `MEAN` é então 1000/n disparos/s;
qualquer outro platô vai no sinal, com `MEAN` 0. Um platô com uma oscilação é, portanto, um `MEAN`
e um sinal `sine` ou `AM`,
como em C4, C5, C8 e C1; uma soma abaixo de zero recebe o intervalo de uma taxa
nula, 2000 ms (motor `rate1`). Um trato tem uma linha em `DESCENDING_COMMANDS`, portanto um sinal, e
o platô vale desde o início da simulação: uma oscilação sobre uma rampa ou uma série (os cenários do
ReMoto_AIDP) tem de ser escrita na série (`tractSeries`), com pontos densos o bastante para a sua
frequência, já que a série é interpolada linearmente entre eles.

Nos arquivos, os tratos indiretos têm os nomes internos: `RBE_ext` e `RBE_flex` (na tela, ExcINs) e
`RBI_ext` e `RBI_flex` (InhINs).

O jeito mais seguro de descobrir onde fica um campo é mudá-lo no editor do navegador, exportar o cenário
antes e depois, e comparar os dois arquivos.

### As opções do ReMoto 4 (`settings`)

| Chave | O que é |
|---|---|
| `cdJointModel` | O modelo de articulação (isométrica, pêndulo invertido, tarefa de posição, ângulo imposto) |
| `cdMuscleModel` | O modelo de músculo (por exemplo `"hill"`) |
| `cdSpindleModel`, `cdGtoModel`, `cdEMGModel`, `cdMotoneuronModel` | Os modelos do fuso, do órgão tendinoso, do MUAP e da membrana do motoneurônio |
| `jointAngle`, `kneeAngle`, `percentageOfMVC` | O ângulo inicial do tornozelo, o ângulo do joelho e a carga da tarefa de posição |
| `gammaDynamic`, `gammaStatic` e os ganhos do fuso | O comando fusimotor |
| `spindleMass` | A massa das fibras intrafusais do fuso de Mileusnic: `"original"` (o padrão), a da fonte, ou `"none"` |
| `spindleChain` | O que a fibra chain do fuso de Mileusnic dá às aferentes: `"original"` (o padrão), nada, e então `primaryBag2AndChainGain` e `secondaryBag2AndChainGain` só chegam à bag2, ou `"source"`, uma parte dela com os mesmos dois ganhos, como em Mileusnic et al. (2006) |
| `persistentCalcium` | A corrente persistente de cálcio da membrana de pulsos: `"sustained"`, de 5,2 a 4 mV abaixo do limiar do disparo e ligada enquanto o soma está acima dele, como em Elias, Chaud e Kohn (2012), ou `"original"`, no limiar das tabelas, cujo resultado depende do passo de integração. Um cenário novo e os públicos com essa membrana têm `"sustained"`, e o editor sempre escreve a chave. Um arquivo sem ela significa `"original"`, onde quer que seja lido, e o `remoto` avisa quando um cenário roda com essa regra. Precisa de `gammaCa` acima de 0 |
| `fastDepressionTau`, `fastDepressionVariation` | Uma segunda componente, rápida, da depressão das sinapses com `"D"` em `SYNAPTIC_DYNAMICS`: cada disparo baixa um fator em `fastDepressionVariation` por cento (de 0 a menos de 100), que volta a 1 com `fastDepressionTau` ms, multiplicado pela depressão lenta. 0, o padrão, é nenhuma (issue #163) |
| `jointAngleSignal`, `gammaDynamicSignal`, `gammaStaticSignal`, `jointTorqueSignal` | Sinais ao longo do tempo: `shape`, `tini`, `tfin`, `amp`, `freq`, `width`, `delay`, `modFreq`, `modFactor` e, na série, `points`. `jointTorqueSignal` é um torque externo no pé na tarefa de posição (N·m, positivo em dorsiflexão), a mão de um examinador, somado ao torque dos músculos |
| `positionJoint` | A mecânica do pé na tarefa de posição: `stiffness` (N·m/rad) e `viscosity` (N·m·s/rad) da articulação e `inertia` (kg·m²) do pé em torno do tornozelo; qualquer uma pode faltar. Sem elas, as do original: 320, 1,1 e 0,0072 |
| `nerveStimulus` | Por nervo: `pulseWidth` (ms), `thresholdModel` e as constantes de tempo `tauMotor` e `tauSensory`; com `thresholdModel` `"node"`, a `temperature` dos nós de Ranvier (°C, de 15 a 45; 36 sem ela), com as taxas e as condutâncias corrigidas pelos Q10; `pulseSteps`, quantos passos cada pulso dura: `"original"` (o padrão), `"first"`, os mesmos do primeiro pulso do trem, ou `"width"`, a largura do pulso sobre o passo; `thresholdFluctuation`, o coeficiente de variação do limiar de cada axônio de um estímulo para o outro (0, o padrão, é um limiar só na corrida inteira; 0,0165 em axônios motores humanos, Hales et al., 2004); `secondPulseInterval` (ms), um segundo pulso no mesmo nervo, esse tempo depois do início de cada pulso, e `secondPulsePeak` (mA), a intensidade dele, a do primeiro quando falta. O segundo pulso só sai se começa até o fim do estímulo (`STOP`) |
| `tractSeries` | Os pontos da modulação por série de cada trato |
| `tractOrderSeries` | A ordem do processo gama de cada trato ao longo do tempo, em pares `[tempo (ms), ordem]`; cada ordem vale até a seguinte, e `tractStd` antes da primeira |
| `tractSpikeTrains` | Trens de disparo no lugar do processo gama de um trato (`"DT:CM_ext": [[12.5, 30.1], [], ...]`): uma lista de instantes (ms) por axônio, a partir de 0 e sempre avançando, tantas listas quanto a quantidade do trato. Cada disparo chega às sinapses no passo mais próximo do seu instante, e dois disparos de um axônio a menos de um passo um do outro chegam juntos, no mesmo passo. O gerador continua sorteando, e o resto da simulação é a mesma realização da semente; a taxa, a ordem e a modulação dele não chegam mais às sinapses, mas ainda definem quantos números ele sorteia, e mudá-las dá outra realização. Em Python, `Scenario.set_tract_trains` os lê de um arquivo CSV de linhas `axônio,instante_ms`, e o editor, na tela *Comandos descendentes*, lê o mesmo arquivo pelas mesmas regras e baixa os trens de um trato num arquivo assim |
| `storedNeurons` | Quais neurônios guardam sinais |
| `axonConductionBlock` | A fração bloqueada de cada núcleo |
| `axonSegment` | Um trecho dos axônios motores de cada núcleo, em m a partir da placa motora (`from`, `to`), onde os bloqueados ficam bloqueados e todos conduzem a `velocityFactor` vezes a própria velocidade; sem ele, o bloqueio vale no axônio inteiro |
| `axonVelocityDistribution` | As velocidades de condução sorteadas de uma gaussiana truncada, como no ReMoto_AIDP: por núcleo (`"SOL"`) ou aferente (`"SOL:Ia"`), `mean`, `sd`, `min` e `max` em m/s; ordenadas, a mais lenta na primeira unidade S |
| `subjectSeed` | A semente do sujeito, um número inteiro: os sorteios que montam o sujeito (limiares e velocidades dos axônios, limiares dos neurônios, posições aleatórias das unidades motoras, conexões, MUAP do Fortran e velocidades da gaussiana truncada) seguem essa semente, e a `seed` do cenário fica com o resto. Um sujeito com duas sementes dá duas tentativas da mesma pessoa |
| `skinTemperature` | A temperatura da pele do membro (°C, de 15 a 45): cada axônio motor muda a velocidade em 1,1 m/s e cada aferente em 1,7 m/s por grau a partir de 32 °C, depois de todos os sorteios. Sem ela, as velocidades das tabelas |
| `hillActivation` | A ativação de cada músculo de Hill: `"raikova"` (`"SOL": "raikova"`) para a do ReMoto_AIDP, com o abalo de Raikova de cada unidade no lugar do de segunda ordem |
| `hillAcceleration` | A aceleração de cada músculo de Hill: `"fortran"` (`"SOL": "fortran"`) para a do ReMoto_AIDP, (F_T − F·cos α)/(m·cos α), no lugar de (F_T·cos α − F·cos² α)/m; o equilíbrio é o mesmo, e a inércia efetiva passa de m/cos α a m·cos α |
| `momentArmScale` | O braço de momento de cada músculo no tornozelo vezes um fator (`"SOL": 1.25`), mais que 0 e no máximo 3, e a mudança do comprimento do músculo com o tendão a partir de 0° vezes o mesmo fator; o comprimento a 0° não muda. 1, ou nenhuma chave, é o braço do original |
| `hillShortRangeStiffness` | A rigidez de curto alcance das pontes cruzadas em cada músculo de Hill, que o original não tinha: `[gama, estiramento crítico, constante de tempo em ms]` (`"SOL": [280, 0.0057, 100]`), uma força em paralelo com o elemento ativo, gama vezes a força ativa no comprimento da fibra vezes o seu estiramento a partir de um comprimento de referência, sobre o comprimento ótimo; nenhuma no encurtamento e constante além do estiramento crítico (De Groote, Allen e Ting, 2017, Eq. 3, com o gama e o estiramento crítico deles); o comprimento de referência, que a fonte não define, segue a fibra com a constante de tempo, nunca acima dela e nunca mais que o estiramento crítico abaixo; gama 0, ou sem a chave, é o original |
| `hillCompression` | A força que resiste à compressão das fibras em cada músculo de Hill em comprimentos curtos, que está na fonte do modelo e o original não tinha: `[intensidade, taxa, comprimento]` (`"SOL": [0.020, 21, 0.70]`, os valores da fonte para o músculo humano). Com as fibras abaixo de `comprimento`, sobre o comprimento ótimo, a força do músculo perde a ativação vezes intensidade·(e^(taxa·(comprimento − l)) − 1) da força máxima (Cheng, Brown e Loeb, 2000, Tabela 1); intensidade 0, ou sem a chave, é o original |
| `muapModel` | O MUAP de cada músculo: `"fortran"` (`"SOL": "fortran"`) para o do ReMoto em Fortran, com curvas de pico 0,51 e 0,69 do fator de amplitude e dispersão de 5% por unidade |
| `muapFirstOrderFraction` | A fração das unidades de cada músculo cujo MUAP tem a curva de Hermite-Rodriguez de 1ª ordem (`"SOL": 0.9`), de 0 a 1: com o MUAP do original elas ficam espalhadas por igual ao longo do núcleo, com o do Fortran cada unidade a sorteia; 0,5, ou nenhuma chave, é o original, que dá cada curva a metade das unidades |
| `motoneuronLoss` | A fração perdida de cada núcleo (`"SOL": 0.3`), contada do maior motoneurônio para baixo; os perdidos nunca disparam |
| `afferentLoss` | A fração perdida de cada tipo de aferente (`"SOL:Ia": 0.2`), contada da maior fibra para baixo; as perdidas não disparam nem pelo receptor nem por um estímulo |
| `presynapticInhibition` | Por tipo de aferente e núcleo de motoneurônios (`"Ia>SOL"`, os terminais Ia sobre os motoneurônios do sóleo): `source` (`"TA:Ia"`), `gain` (0 a 1), `latency` e `tau` (ms), os quatro obrigatórios; os disparos da origem reduzem a liberação desses terminais |
| `reinnervation` | A fração das fibras dos motoneurônios perdidos de cada núcleo que os que ficam adotam (`"SOL": 1`); o abalo e o MUAP de cada unidade que fica crescem pelo mesmo fator, e com 1 o núcleo recupera a força máxima do núcleo inteiro |
| `reinnervationRule` | Como essas fibras são repartidas, por núcleo: `"uniform"` (o padrão, o mesmo fator para todas as unidades) ou `"neighbors"` (`"SOL": "neighbors"`), a regra de Sleutjes et al. (2023), em que as fibras de cada unidade perdida vão para oito unidades que ficam, sorteadas e ordenadas pelo tamanho; as fibras adotadas no total são as mesmas |
| `recurrentDischarge` | A onda F, por núcleo: a probabilidade, de 0 a 1, de uma invasão antidrômica de um soma mandar uma descarga de volta pelo axônio, 1 ms depois (`"SOL": 0.01`); cada invasão sorteia por si, de um gerador de cada motoneurônio. Sem ela, 0: a invasão para no soma, como no original |
| `fasciculationRate` | As fasciculações, por núcleo: a taxa média, em Hz, de 0 a 100, dos disparos ectópicos de cada motoneurônio (`"SOL": 0.001`), ao acaso, como um processo de Poisson, de um gerador de cada motoneurônio. Sem ela, 0: nenhuma fasciculação, como no original |
| `fasciculationOrigin` | Onde esses disparos começam, por núcleo: `"distal"` (o padrão), no terminal do axônio, de onde chegam ao músculo na hora e sobem o axônio inteiro até o soma, colidindo com os disparos que descem, como o disparo de um estímulo do nervo; ou `"proximal"` (`"SOL": "proximal"`), na ponta do axônio junto ao soma, onde disparam o soma e descem o axônio como um disparo do soma |
| `tractSizeWeight` | O peso das sinapses dos tratos descendentes pelo tamanho do motoneurônio, por núcleo (`"TA": 1.75`): um expoente k de 0 (o padrão, o original) a 4. Uma sinapse de um trato num motoneurônio de resistência de entrada Rn pesa max(1, (Rn0 / Rn)^k), Rn0 a da unidade S de menor resistência de entrada, então as unidades S ficam com a condutância do original e as FR e FF ganham mais; as sinapses das aferentes e dos interneurônios não mudam |
| `tractSynapticDelay` | A dispersão dos atrasos das sinapses de um trato descendente nos motoneurônios, por trato (`"DT:CM_ext": 10`), em ms, de 0 a 20. Cada uma dessas sinapses recebe o atraso do seu tipo mais um número sorteado uma vez para ela, uniforme de 0 à dispersão, de um gerador próprio (o do sujeito, quando há um), então as conexões, as condutâncias e todos os outros sorteios ficam os da corrida sem a chave. Um disparo de um axônio chega então aos motoneurônios que ele contata em instantes diferentes, o que alarga o pico da sincronia de curto prazo entre eles (seção 21.4 do `MODEL-NOTES.md`). Sem ela, 0: toda sinapse tem o atraso do seu tipo, como no original |
| `emgCrosstalk` | O crosstalk do EMG de superfície, por par de músculos "origem>eletrodo" (`"MG>SOL": 0.1`): a fração, de 0 a 1, do EMG da origem que o eletrodo sobre o outro músculo capta. Um músculo com alguma fração sobre ele ganha as saídas `emg-eletrodo-bruto-<músculo>` e `emg-eletrodo-<músculo>`, o EMG dele mais essas frações, bruto e com o ruído e o filtro de `emg-<músculo>`; o EMG dele não muda. Sem a chave, 0: nenhuma saída de eletrodo, como no original |
| `muscleFatigue` | A fadiga das unidades motoras, por tipo (`"MG:FF": 0.0186`): a fração da sua força que uma unidade perde a cada segundo de ativação plena, e o tempo até o pico do seu abalo cresce 0,379 vez a porcentagem perdida, sem recuperação (Potvin e Fuglevand, 2017). Sem ela, ou com 0, as unidades nunca cansam |
| `persistentModulation` | O fator das correntes persistentes de cada núcleo (`"SOL": 1.5`), 0 ou mais: escala juntos o ganho da corrente de cálcio do dendrito e, na cinética contínua, o sódio persistente do soma; 1 as deixa como estão |
| `persistentSodium` | Por tipo de motoneurônio (`"SOL:S"`): `from` e `to`, a condutância do sódio persistente da membrana de cinética contínua no primeiro e no último motoneurônio do tipo, em mS/cm². Sem ela, a condutância corre ao longo do núcleo, de 0,43 a 0,67 |
| `slowPotassiumActivation` | Por tipo de motoneurônio (`"SOL:S"`): `from` e `to`, o potencial em que o potássio lento da membrana de cinética contínua se ativa (a meia-ativação da taxa de abertura da comporta) no primeiro e no último motoneurônio do tipo, em mV a partir do repouso. Sem ela, 55 em todos os tipos |
| `afferentGammaOrder`, `synapseDistanceDecay`, `muDistribution` | A ordem gama das aferentes, o decaimento das sinapses com a distância e a distribuição das unidades motoras |

Uma chave ausente vale o padrão, que é sempre o comportamento do ReMoto original.

## Alterar por programa

Em Python, `Scenario` abre o arquivo e `table` dá acesso a cada tabela:

```python
from pyremoto import Scenario

s = Scenario.load("legacy-h-reflex-m-wave")
print(s.name, s.seed, s.duration_ms, s.step_ms)
print(s.tables)                                        # os nomes das tabelas

print(s.table("NERVE").rows(CD_NERVE="PTN"))           # as linhas que casam com o filtro
s.table("NERVE").set({"PEAK": 20}, CD_NERVE="PTN")     # a intensidade do pulso, 20 mA
s.table("NEURON_TYPE").set({"QUANTITY": 400}, CD_NUCLEUS="SOL", CD_NEURON_TYPE="S")

s.seed = 3
s.duration_ms = 100
s.name = "Reflexo H, 20 mA"
s.save("reflexo-h-20mA.json")
```

`rows(...)` devolve as linhas como dicionários; `set(valores, filtro)` muda as colunas dadas em todas as
linhas que casam com o filtro e devolve quantas mudou. Confira que mudou as que você esperava. `s.settings`
é o dicionário das opções do ReMoto 4, e pode ser alterado direto: `s.settings["cdMuscleModel"] = "hill"`.

Na linha de comando, `remoto sweep --param` aponta para uma célula com a mesma lógica,
`TABELA:CHAVE=VALOR:COLUNA`, ou para uma opção, `settings.caminho`:

```
remoto sweep cenario.json --param NERVE:CD_NERVE=PTN:PEAK --range 9:25:1 --measure "p2p(emg-SOL,25,50)"
remoto sweep cenario.json --param settings.nerveStimulus.PTN.pulseWidth --values 0.2,0.5,1 --measure "p2p(emg-SOL,25,50)"
```

## Conferir um arquivo

Um cenário alterado à mão pode ficar inconsistente. Antes de rodar uma campanha:

```
remoto validate meu-cenario.json
```

O comando lê o arquivo como o motor o leria e diz o que está errado (uma tabela faltando, um sinal cuja
janela não cabe na forma, uma duração que passa do limite de passos). O *Importar…* do navegador faz a
mesma conferência.
