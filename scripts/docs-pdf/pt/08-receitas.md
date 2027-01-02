# Como montar cada tipo de simulação

Este capítulo é um livro de receitas. Cada seção trata de um tipo de experimento e diz de qual cenário
público partir, o que mudar no editor (tela → campo), o que olhar nos resultados e como medir. O caminho é
sempre o mesmo: **Editar** o cenário público (o que cria a sua cópia), mudar, **Salvar** a tela, **Rodar
este cenário**.

Três conselhos valem para todas as receitas:

- **Mude uma coisa de cada vez** e anote na *Descrição* do cenário o que mudou.
- **Experimente com uma duração curta** (*Simulação → Duração e passo*) e só depois rode a duração inteira.
- **Um número precisa de várias sementes.** Para qualquer comparação, use um lote de repetições (capítulo
  *Repetições com várias sementes*) ou `remoto sweep --seeds` na linha de comando.

Quando a receita pede uma curva inteira (uma simulação para cada valor de um parâmetro), o navegador roda
um valor por vez; a linha de comando faz a curva num comando só, com `remoto sweep` (Parte IV). Os comandos
aparecem ao fim de cada receita.

## Contração isométrica: força, EMG e recrutamento

**Parta de** A1 · Contração do sóleo (um núcleo, 5 s), A2 · Contração isométrica (o tríceps sural) ou A3 ·
Recrutamento (comando em rampa, 20 s).

**Mude** a intensidade do comando em *Estrutura → Comandos descendentes*, linha **CM_ext**: a **Média do ISI
[ms]** é o intervalo médio entre disparos de cada axônio, e diminuí-la aumenta o comando (10 ms são 100
disparos/s; 5 ms são 200). O número de **Axônios** e a **Conectividade** da via *CM_ext → MN* (em *Sinapses
- conexões*) também o graduam.

**Olhe** o layout *Geral para Sóleo*: o raster dos motoneurônios, o EMG e a força na mesma linha do tempo.
No raster, as unidades de menor limiar ficam embaixo; conforme o comando cresce, unidades novas aparecem de
baixo para cima (o princípio do tamanho) e as que já disparavam vão mais rápido.

**Meça** a força no platô com *Análise → Parâmetros estatísticos básicos* e, em *Ajustes avançados do
gráfico*, o eixo X limitado ao platô (média, desvio-padrão e CV da força). A tabela *Resumo* diz quantos motoneurônios dispararam e a taxa de
cada um.

**Para um comando em rampa,** na linha do CM_ext: *Modulação* rampa, *Alvo* taxa, *Pico* a taxa a
acrescentar (disparos/s), *Início* e *Fim* a janela, *Largura* a duração da subida. Para subir e descer,
use o triângulo ou o trapézio (a janela tem de caber em 2 ou 3 larguras), ou a **série**, que aceita
qualquer perfil: `0 0; 2000 100; 4000 100; 6000 0`.

## Curva força × comando e variabilidade da força

**Parta de** A7 · Variabilidade da força (comando gama de ordem 4) ou A8 · Contração isométrica com um comando mais forte.

**Mude,** em *Comandos descendentes*: a **Média do ISI** (o nível de força), a **Distribuição** (Poisson ou
Gama) e, na gama, a ordem, no campo **Desvio padrão**. Com a mesma taxa média, um comando mais regular
(ordem maior) dá uma força mais firme.

**Meça** a média, o desvio-padrão e o CV da força na **segunda metade** da simulação, depois que a força se
acomodou: *Análise*, com o eixo X (em *Ajustes avançados*) de metade até o fim, ou, num lote, `mean(forca-SOL,8000,16000)`,
`sd(forca-SOL,8000,16000)` e `cv(forca-SOL,8000,16000)`.

**A curva inteira,** na linha de comando, com um valor de intervalo médio para cada nível de força:

```
remoto sweep scenarios/legacy-force-variability.json --protocol force --tract CM_ext --values 10.5,9.1,8,7.1,6.5,5.9,5.4,5,4 --seeds 5
```

## Corrente injetada: curva f-I e recrutamento sem sinapses

**Parta de** A4 · Ativação em rampa do gastrocnêmio medial (rampa de corrente no soma de todos os
motoneurônios), A6 (corrente constante no dendrito) ou D3 (células de Renshaw com corrente).

**Mude,** em *Estimulação → Corrente injetada*: o núcleo, o **Compartimento**, a **Amplitude** (constante) e
o **Sinal modulante** com o seu **Pico**, uma linha por tipo de neurônio. Para um degrau de corrente, sinal
*constante* com Início e Fim; para a curva f-I num só ensaio, *rampa* lenta.

**Olhe,** nos *Elementos neurais → Motoneurônios*, escolhendo um neurônio guardado (*MN S 1*): a *Corrente
injetada*, o *Potencial do soma* e a *Taxa de disparo instantânea*. Com três subgráficos, os três ficam
alinhados no tempo, e a taxa contra a corrente é a curva f-I daquela célula. O raster de *Todos os MNs*
mostra a ordem de recrutamento, e *Reobase* e *Limiar de recrutamento* mostram por quê.

**Para ver outra célula,** mude o *Índice dos MNs com sinais guardados* em *Parâmetros → Motoneurônios*.

## Reflexo H e onda M: a curva de recrutamento

**Parta de** B12 · Reflexo H e onda M do sóleo (um pulso de 1 ms no nervo tibial posterior, 50 ms).

**Mude** a **Intensidade [mA]** do PTN em *Estimulação → Estimulação do nervo*. A cada intensidade, uma
simulação. Neste cenário o reflexo H aparece primeiro, perto de 4,5 mA, porque as fibras sensoriais Ia
precisam de menos corrente que os axônios motores, e fica perto do máximo de 7 a 11 mA. Os primeiros axônios
motores disparam de 6,5 a 8 mA, e a onda M cresce até saturar, perto de 25 mA, quando todos os axônios motores
disparam. Enquanto ela cresce o reflexo H diminui,
até quase nada sobrar: os disparos que sobem pelos axônios motores em direção à medula colidem com os do
reflexo, que descem.

| Intensidade | Onda M, pico a pico | Reflexo H, pico a pico | MNs na onda M | MNs no reflexo H |
|---|---|---|---|---|
| 4 mA | 0 | 0 | 0 | 0 |
| 6 mA | 0,14 mV | 5,68 mV | 0 | 562 |
| 10 mA | 1,27 mV | 8,69 mV | 32 | 719 |
| 12 mA | 4,62 mV | 7,56 mV | 143 | 659 |
| 14 mA | 8,40 mV | 5,08 mV | 374 | 497 |
| 16 mA | 11,58 mV | 2,56 mV | 605 | 293 |
| 20 mA | 13,90 mV | 0,79 mV | 861 | 40 |

*Em 6 mA nenhum axônio motor dispara: o que a janela da onda M mostra ali não é onda M. Cenário B12 como
está, média de três sementes (1 a 3), janelas de 2 a 20 ms (M) e de 20 a 50 ms (H) depois
do pulso; motor remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1-hfv1-wno1-one1-exp1-num1. O sóleo tem 900
motoneurônios.*

**Olhe** o EMG do sóleo. A latência de cada resposta depende das distâncias do eletrodo à medula e à placa
motora e das velocidades de condução.

**Meça** o pico a pico de cada resposta em sua janela. No cenário B12 o pulso sai em 5 ms; a onda M fica
entre 7 e 25 ms e o reflexo H entre 25 e 50 ms. Num lote: `p2p(emg-SOL,7,25)` e `p2p(emg-SOL,25,50)`.

**A curva inteira,** de 4 a 25 mA de 0,5 em 0,5:

```
remoto sweep scenarios/h-reflex-m-wave.json --protocol hm --range 4:25:0.5
```

O arquivo `sweep.csv` sai com uma linha por intensidade e as colunas da onda M e do reflexo H; a razão
Hmáx/Mmáx sai dele.

**Variações.** A largura do pulso e o tipo de limiar do axônio (*Pulso e limiar do axônio*): com o limiar
*por carga*, um pulso mais longo favorece as fibras sensoriais e aumenta o reflexo H em relação à onda M.
O nível de contração de fundo: ligue o **CM_ext** em *Comandos descendentes* para medir o reflexo durante
uma contração.

## Reflexo H condicionado e inibição recíproca

**Parta de** B7 · Reflexo H condicionado (pulso teste no PTN e pulso condicionante no CPN) ou B6 · Inibição
recíproca (duas respostas na mesma simulação, com e sem condicionamento).

**Mude** o instante do pulso condicionante: *Estimulação do nervo*, campo **Início** do CPN. O intervalo
condicionamento-teste é a diferença entre o Início do PTN e o do CPN. Mude também a **Intensidade** do CPN.

**Olhe** o reflexo H no EMG do sóleo, os disparos dos interneurônios (*Elementos neurais → Interneurônios →
Todos os IaIn*) e o potencial do soma de um motoneurônio guardado, onde o potencial inibitório aparece.

**A curva de condicionamento,** com o intervalo de 0 a 20 ms:

```
remoto sweep scenarios/legacy-h-reflex-conditioned.json --protocol ct --range 0:20:1
```

**Para montar outra via condicionante,** veja em *Sinapses - conexões* quais sinapses chegam aos
motoneurônios do sóleo e aos interneurônios, e ligue as que interessam: Ib (inibição autogênica), grupo II,
Renshaw.

## Estimulação repetitiva e depressão da sinapse

**Parta de** B3 (pulsos a 5 Hz durante uma contração) ou de B1.

**Mude,** em *Estimulação do nervo*: a **Frequência [Hz]** e a janela (**Início** e **Fim**) para ter um
trem de pulsos, e a duração da simulação para caber o trem. Em *Parâmetros → Sinapses - dinâmica*, escolha
o núcleo e ponha a via *SOL → SOL (AF Ia-MN)* como **Depressora**, com a **Variação [%]** e a **Constante de
tempo [ms]**.

**Olhe** o EMG pulso a pulso: com a sinapse depressora, o reflexo H de cada pulso é menor que o do
anterior, e tanto menor quanto maior a frequência.

## Reflexo de estiramento

**Parta de** B5 · Reflexo de estiramento do tornozelo (um estiramento em trapézio imposto ao tornozelo, com
o músculo de Hill).

**Mude,** em *Parâmetros → Articulação*, o **Ângulo imposto do tornozelo**: o *Pico* (a amplitude, em graus;
positivo é dorsiflexão, que estira o tríceps sural), a *Largura* (a duração da subida, que com a amplitude
dá a velocidade do estiramento), o *Início* e o *Fim*. Em *Parâmetros → Proprioceptores*, o **Gama
dinâmico** e o **Gama estático**, que decidem a sensibilidade do fuso.

**Olhe,** nesta ordem: o *Comprimento do músculo*, a *Taxa média de disparo* das aferentes Ia, os disparos
dos motoneurônios, o *EMG* e a *Força*. O layout *Geral para Sóleo* mostra todos de uma vez. É a alça
reflexa inteira, com as latências de cada etapa.

**Lembre:** o estiramento só chega ao fuso com o **modelo de músculo do tipo Hill** (*Músculos e EMG*) e
com as fibras Ia ativas (*Elementos neurais*).

## Inibição recorrente: células de Renshaw

**Parta de** D4 · Identificação: sóleo com células de Renshaw (o sóleo com a alça), D1 (os parâmetros do projectFR, com decaimento com a
distância) ou D2 (a alça movida por estímulo antidrômico).

**Mude,** para comparar com e sem a alça: desmarque **RC** em *Estrutura → Elementos neurais*
(interneurônios dos extensores) e rode de novo. Em *Sinapses - conexões*, a condutância e a conectividade
das vias *MN S SOL → IN RC* (núcleo alvo: Interneurônios) e *IN RC → MN S* (núcleo alvo: o músculo), e os
fatores de decaimento.

**Olhe** os disparos das células de Renshaw ao lado dos dos motoneurônios, e a força: sem a alça a força é
maior e menos lisa. Compare a FFT da força nos dois casos.

## Fuso muscular e órgão tendinoso

**Parta de** E1 · Fuso muscular (o receptor sozinho, num estiramento senoidal lento), E2 · Malha fechada com
realimentação Ia, ou E6 · Tarefa de posição - Ib (o órgão tendinoso).

**Mude,** em *Proprioceptores*: o **Modelo** do fuso (Mileusnic ou Prochazka), o **Gama dinâmico** e o
**Gama estático**, e o comando fusimotor ao longo do tempo. Em *Articulação*, a senoide do ângulo imposto
(amplitude e frequência).

**Olhe** a *Taxa média de disparo* das aferentes Ia e II ao lado do *Comprimento* e da *Velocidade do
músculo*: a resposta dinâmica do fuso é o avanço de fase da Ia em relação ao comprimento. Para o órgão
tendinoso, a taxa das Ib contra a *Força do tendão*.

**Para fechar ou abrir a malha,** desmarque as fibras Ia em *Elementos neurais*, ou desligue a via *AF Ia →
MN* em *Sinapses - conexões*, e compare.

## Tarefa de posição

**Parta de** E3 · Tarefa de posição (o pé contra uma carga, 30 s) e das variantes E4, E5 e E6 (com fibras
II, sem Ia, com Ib).

**Mude,** em *Articulação*: a **Carga da tarefa de posição** (fração da CVM: 0,15 é 15 %) e o **Ângulo
inicial**. Em *Comandos descendentes*, a Média do ISI, que tem de sustentar a carga. Em *Elementos neurais*,
quais aferentes existem.

**Olhe** o *Ângulo da articulação* ao longo do tempo, o *Torque* e os disparos. A variabilidade do ângulo é
a medida da tarefa: *Análise → Parâmetros estatísticos básicos* sobre o ângulo, depois do transitório
inicial, e a FFT dele.

## Postura ereta

**Parta de** F1 · Controle postural (o corpo como pêndulo invertido sobre o tornozelo, com os quatro
músculos, músculos de Hill e todas as vias aferentes).

**Mude** o comando descendente, os comandos fusimotores e as vias aferentes.

**Olhe** o *Centro de massa*, o *Centro de pressão*, o *Ângulo da articulação* e o *Torque*. Com os valores
gravados, o corpo fica parado por cerca de um segundo e cai para trás: o equilíbrio depende do ajuste fino
entre o comando e a realimentação.

**Em lote,** variando o gama dinâmico e medindo o quanto o corpo caiu:

```
remoto sweep scenarios/legacy-postural-control.json --param settings.gammaDynamic --values 30,37.1,45 --measure "min(articulacao-angulo)" --duration-ms 3000
```

## Impedância do tornozelo e mecânica do músculo

**Parta de** F2 · Impedância do tornozelo (o ângulo imposto como a soma de muitas senoides, músculos
passivos) ou F3 · Músculo de Hill com ângulo imposto.

**Mude,** em F2: ligue o **CM_ext** em *Comandos descendentes* para medir a impedância durante uma
contração. Em F3: a senoide do ângulo e, em *Músculos e tendões*, os parâmetros do modelo de Hill.

**Olhe** *Ângulo × torque* (o laço de histerese, cuja inclinação é a rigidez), e, para o músculo, *Força do
músculo*, *Comprimento* e *Velocidade* juntos, ou *Comprimento do músculo × força do tendão*.

## Comandos oscilatórios e resposta em frequência

**Parta de** C1 · Comando de 20 Hz modulado a 1 Hz (um comando com uma senoide de 20 Hz modulada em amplitude a
1 Hz), C4 (senoide de 20 Hz) ou C8.

**Mude,** em *Comandos descendentes*, linha do CM_ext: *Modulação* senoide ou AM, **Frequência**, **Pico**
(a amplitude da oscilação, em disparos/s com o alvo *taxa*), e na AM a **Frequência da modulante** e o
**Fator de modulação**.

**Olhe** a **FFT** da *Força do músculo* e a do *EMG* (*Análise → FFT*, com o eixo X do espectro de 0 a
50 Hz): o quanto de cada frequência do comando chega a cada sinal. Em *Ajustes avançados*, limite o eixo X
do gráfico ao trecho depois do início da oscilação, e marque *Sinal periódico* para ler as amplitudes na
unidade do sinal.

**Para conferir o comando em si,** os cenários C2 e C3 têm um trato sozinho: o raster, o histograma dos
intervalos e o CV dos intervalos por unidade mostram se a estatística é a pedida.

## Corrente persistente, biestabilidade e neuromodulação

**Parta de** A10 · Biestabilidade e disparo autossustentado (membrana de cinética contínua, comando em
rampas cíclicas que termina em 4 s).

**Mude** o **Nível de neuromodulação**, no fim da tela *Parâmetros → Motoneurônios*: entre 0,2 e 0,3 o
núcleo passa de um comportamento ao outro. Com o nível alto, parte dos motoneurônios continua disparando
depois que o comando acaba.

**Olhe** os disparos do sóleo, a força e a condutância de cálcio do dendrito (*Condutância*, especificação
**gCa**) de um motoneurônio guardado, que continua aberta depois do comando.

**Em outro cenário,** a mesma coisa pede o **Modelo de membrana** *Cinética contínua* na tela
*Motoneurônios*.

## Doenças desmielinizantes: condução lenta e bloqueio

**Parta de** G1 a G3 (tarefa de força: saudável, desmielinizado, desmielinizado com bloqueio) ou G4 a G6
(tarefa de posição).

**Mude,** em *Parâmetros → Motoneurônios*: a **Velocidade de condução do axônio [m/s]** ("de" e "até", por
tipo), que é o que a desmielinização reduz, e a **Fração bloqueada do núcleo** (0 a 1), a fração dos axônios
cujo disparo não chega ao músculo. Em *Fibras sensoriais*, a velocidade das aferentes.

**Olhe** a força contra os disparos dos motoneurônios (*Instantes dos disparos* com a especificação *no
soma* e *no terminal*): no bloqueio, o soma dispara e o terminal não. Na tarefa de posição, a variabilidade
do ângulo.

## O axônio: curva intensidade-duração, colisão e nó de Ranvier

**Parta de** B8 (três motoneurônios com o nó de Ranvier no ponto do estímulo) ou D2 (estímulo antidrômico).

**Mude,** em *Estimulação do nervo → Pulso e limiar do axônio*: o **Limiar do axônio** (por corrente, por
carga, nó de Ranvier), a **Largura do pulso** e a **Intensidade**. A curva intensidade-duração se levanta
achando, para cada largura, a menor intensidade que faz o axônio disparar. Com o nó de Ranvier, aumente a
**Frequência** para ver a refratariedade e a acomodação.

**Olhe** os *Instantes dos disparos* dos motoneurônios *no soma* e *no terminal*, e os das aferentes *no
ponto de estímulo* e *no terminal*: a diferença é a condução, e a colisão entre disparos que sobem e que
descem pelo mesmo axônio é explícita.

O modelo do nó exige um passo de integração fino: o cenário B8 usa 0,005 ms.

Os protocolos clínicos no mesmo nó, o **rastreamento de limiar**, não precisam de um cenário: o `remoto
threshold-tracking` (Parte IV) dá a curva intensidade-duração, o eletrotônus de limiar, a relação
corrente-limiar e o ciclo de recuperação, com as medidas deles.

## O EMG e as unidades motoras

**Parta de** A6 · EMG de um conjunto de unidades motoras (sem sinapses: cada unidade com uma corrente
constante) ou de A1.

**Mude,** em *Parâmetros → Músculos e EMG*: os fatores de escala e de duração do MUAP por tipo, a
distribuição das unidades na seção do músculo, as espessuras do músculo e da pele e as constantes de
atenuação.

**Olhe** o EMG com e sem filtro, ruído e atenuação (bloco *EMG* da tela de resultados), o EMG de uma unidade
guardada, a *Amplitude do MUAP* e a *Posição da unidade motora*. A FFT do EMG dá o espectro.

**Para um ruído realista,** use o modelo *Em camadas*; para calibrá-lo com um registro seu, `remoto
emg-noise` (Parte IV).

## Montar um cenário novo

Não há cenário em branco: todo cenário começa como cópia de outro. Escolha o ponto de partida pela
**estrutura**, e não pelo experimento:

- **H1 · Modelo completo** tem tudo ligado. Desligue o que não precisa em *Elementos neurais* e em
  *Comandos descendentes*.
- **B4 · Contração isométrica com os quatro músculos do tornozelo** tem os quatro músculos, as aferentes Ia e o comando, com o tornozelo isométrico, e
  nenhuma tabela faltando.
- **A1** tem só o sóleo com um comando: o mais simples para acrescentar uma via.

Depois, na ordem:

1. **Simulação:** nome, descrição, semente, duração e passo.
2. **Elementos neurais:** quais células existem e quantas. Menos células, simulação mais rápida.
3. **Comandos descendentes, Corrente injetada, Estimulação do nervo:** o que move o sistema.
4. **Sinapses - conexões:** confira, para cada núcleo alvo, se as vias de que o experimento depende estão
   ativas, com condutância e conectividade maiores que zero. Uma via inativa é o motivo mais comum de "as
   células existem mas não disparam".
5. **Articulação, Músculos e EMG, Proprioceptores:** o modelo de articulação e o de músculo. Para qualquer
   coisa que dependa do fuso, músculo de Hill.
6. **Motoneurônios e Interneurônios:** quais neurônios guardam sinais, se você quer ver potenciais e
   condutâncias.
7. Rode com uma duração curta, abra a tabela *Resumo* e confira quem disparou. Depois, a duração inteira.

O capítulo *Problemas comuns*, no fim do manual, lista o que conferir quando o resultado não é o esperado.
