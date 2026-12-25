# A tela de resultados

Abrir uma simulação terminada a mostra na aba **Resultados**: no alto, o que a simulação é e o
que fazer com ela; abaixo, os menus que escolhem um gráfico; e o gráfico. Este capítulo percorre o painel de
cima para baixo e lista todos os gráficos que existem. As ferramentas de análise que ficam na mesma tela
(filtro do EMG, estatísticas, FFT, subgráficos) estão no capítulo seguinte.

## Qual simulação, e comparada com qual

Dois menus vêm primeiro. **Simulação aberta** lista todas as suas, pelo cenário e pela semente, e troca a que
está na tela. **Comparar com** lista as outras que já terminaram e simulam o mesmo tempo, e desenha a
escolhida nos mesmos eixos, com as mesmas opções: cada curva leva o nome da simulação dela, as linhas da
segunda saem tracejadas, e as estatísticas têm uma coluna para cada uma. Um gráfico que a segunda não tem nos mesmos eixos
fica só com a aberta, e a página avisa. *Baixar CSV* e *Exportar* levam só a simulação aberta.

## O cabeçalho: o que é esta simulação

A primeira linha diz de onde vem o cenário (*Cenário público · B. Reflexos e estimulação do nervo*, *Meu
cenário · cópia de B1*, *Cenário apagado* ou *Simulação importada de um .zip*), o código e o nome dele,
quando a simulação foi feita e quanto tempo ela simula.

| Botão | O que faz |
|---|---|
| **Rodar de novo** | Roda de novo a mesma configuração com a mesma semente, como uma simulação nova. Os resultados são os mesmos, bit a bit |
| **Próxima semente** | Roda a mesma configuração com a semente seguinte (a desta simulação mais um): outra amostra do mesmo experimento |
| **Várias sementes** | Pede quantas simulações rodar e abre um lote de repetições, com o resumo estatístico entre elas (capítulo *Repetições com várias sementes*) |
| **Ver o lote** | Aparece quando a simulação faz parte de um lote: abre a página dele |
| **Editar uma cópia** | Num cenário público: cria uma cópia sua do cenário, exatamente como rodou nesta simulação, e a abre no editor |
| **Editar** | Num cenário seu: abre-o no editor |
| **Mostrar o cenário** | Mostra o texto do cenário, e o lugar dele na lista |
| **Simulações deste cenário (n)** | Abre *Minhas simulações* só com as deste cenário |
| **Imprimir** | Mostra a folha antes de imprimir: os gráficos, as opções com que foram feitos, as estatísticas e a proveniência, sem botões. A janela de impressão do navegador também a salva em PDF |

Quando o cenário não está mais na sua lista, o botão de edição vira *Cenário apagado - editar uma cópia*; numa
simulação importada, *Simulação importada - editar uma cópia do cenário*. Os dois recriam o cenário como ele
rodou naquela simulação. Ou seja: **uma simulação guardada sempre permite recuperar o cenário que a
produziu**.

Debaixo dos gráficos de uma simulação concluída, uma nota lembra que **uma simulação é uma amostra**: o que o cenário
sorteia (os disparos dos tratos descendentes, das aferentes, o ruído) vem da semente, e outra semente dá
outros números. Para comparar duas condições, rode cada uma com várias sementes.

### Proveniência e exportação

Debaixo dos gráficos, *Origem do resultado e arquivos* abre a proveniência e os arquivos; as exportações ficam
entre os botões do alto. A proveniência identifica a simulação sem ambiguidade: o código da **simulação** e o do **cenário**, o
**SHA-256 do cenário** (a impressão digital do arquivo de configuração), a **semente**, a **versão do
motor** e o instante em que terminou. Anote a versão do motor junto com qualquer número que for publicar
(capítulo *Reprodutibilidade*).

| Botão | O que leva |
|---|---|
| **Exportar (ZIP)** | A simulação inteira: o manifesto, a configuração usada e todos os resultados em CSV. É o arquivo que o *Importar…* de *Minhas simulações* aceita de volta, e que o pacote Python abre |
| **Exportar (NWB)** | A simulação num arquivo *Neurodata Without Borders*, para as ferramentas que analisam registros. Só aparece nos servidores que têm o conversor instalado; o primeiro download de uma simulação longa pode levar minutos |
| **Usar em Python** | Mostra os comandos para abrir esta simulação em Python, como arquivo NWB ou bloco Neo |
| **Configuração (JSON)** | O cenário exato desta simulação, pronto para rodar na linha de comando |
| **arquivos (n resultados em CSV)** | A lista de todas as saídas gravadas, cada uma com o seu CSV |

## Os menus: escolher um gráfico

Cada cenário abre direto no gráfico próprio do experimento (o EMG num cenário de reflexo, a força numa
contração). Para ver outro, escolha nos menus acima do gráfico e clique em **Plotar**. O primeiro
menu, **Tipo**, decide quais são os seguintes:

| Tipo | Menus seguintes | O que mostra |
|---|---|---|
| **Elementos biomecânicos** | Músculo, Gráfico, Unidades motoras | Músculo, tendão, EMG, unidades motoras e articulação |
| **Elementos neurais** | Elemento neural (Motoneurônios, Fibras aferentes, Tratos descendentes, Interneurônios), Grupo ou núcleo, o neurônio ou tipo, Gráfico, Especificação | Disparos, taxas, intervalos, potenciais, condutâncias e propriedades das células |
| **Propriedades** | Tabela | As propriedades sorteadas de cada célula e unidade motora |
| **Resumo** | — | Uma linha por neurônio: quantos disparos, taxas, condutâncias recebidas |
| **Disparos dos MNs, Disparos das Ia, Forças, Comprimentos, Geral, Geral para Sóleo...** | — | Layouts prontos: vários gráficos de uma vez, um por subgráfico |

**Só aparece o que a simulação tem.** Um cenário sem aferentes não mostra *Fibras aferentes*; um músculo
com o modelo de abalo não mostra o comprimento do tendão, que só o modelo de Hill calcula; os gráficos da
articulação dependem do modelo de articulação. Se um gráfico que você espera não está no menu, falta ligar
o elemento ou escolher o modelo no cenário (capítulo *O editor de cenários*).

O menu de neurônio escolhe **de quem** é o gráfico: *Todos os MNs*, *Todos os MNs S* (ou FR, FF), ou um
**neurônio guardado**, como *MN S 1*. Os gráficos de potencial, condutância e corrente só existem para os
neurônios guardados, isto é, aqueles cujos sinais intracelulares o cenário mandou gravar (no editor,
*Parâmetros → Motoneurônios* ou *Interneurônios*, campo *Índice dos MNs com sinais guardados*). Por padrão,
são o primeiro e o do meio de cada tipo de motoneurônio e o primeiro de cada tipo de interneurônio.

### Ler, aproximar e baixar

- **Valores sob o cursor:** passe o mouse sobre um gráfico, ou toque nele, e os valores aparecem embaixo,
  com as unidades. Com duas curvas ou mais, cada uma tem uma caixa que a esconde e mostra.
- **Aproximar:** arraste o mouse sobre um trecho do gráfico para ampliá-lo; um duplo clique volta à
  visão inteira. Contra o tempo, só o tempo é ampliado; nos demais, a caixa que você desenhar. Com
  vários subgráficos, eles dividem o eixo do tempo e o cursor: aproximar um aproxima todos.
- **Prévia:** numa série longa, a tela desenha uma prévia reduzida, como envelope de mínimo e máximo que
  preserva os picos, e avisa quantos pontos mostra de quantos existem. O CSV tem sempre todos os pontos.
- **Baixar CSV** leva os números do gráfico que está na tela, com as opções escolhidas (por exemplo, o EMG
  já filtrado). **Baixar PNG** leva a figura.
- As tabelas (*Propriedades*, *Resumo*) mostram as primeiras linhas; o CSV tem todas.

## Gráficos dos elementos biomecânicos

Escolha o **Músculo** (Sóleo, Gastrocnêmio medial, Gastrocnêmio lateral, Tibial anterior) e o **Gráfico**.

| Gráfico | Unidade | O que mostra |
|---|---|---|
| **Força do músculo** | N | A força total do músculo ao longo do tempo: a soma dos abalos de todas as unidades motoras |
| **EMG** | mV | O eletromiograma de superfície: a soma dos potenciais de ação das unidades, com filtro, ruído e atenuação (capítulo seguinte) |
| Ativação do músculo - tipo S, tipo F, total | normalizada | A ativação das unidades lentas, das rápidas e do músculo inteiro (modelo de Hill) |
| Força ativa do tipo S, do tipo F; força do elemento paralelo; força do elemento viscoso | normalizada | As parcelas da força no modelo de Hill, divididas pela força máxima do músculo |
| Comprimento, velocidade e aceleração do músculo | m, m/s, m/s² | A cinemática do fascículo |
| Comprimento normalizado do músculo | normalizado | O comprimento dividido pelo comprimento ótimo |
| Ângulo de penação | graus | O ângulo das fibras em relação ao tendão |
| Comprimento e força do tendão | m, N | O tendão do músculo |
| Força musculotendínea normalizada | % da CVM | A força em porcentagem da contração voluntária máxima do músculo |
| Comprimento e braço de momento musculotendíneos | m | A geometria do conjunto músculo-tendão em relação ao tornozelo |
| Comprimento MT × força do tendão; comprimento do tendão × força do tendão; comprimento do músculo × força do tendão | — | Uma grandeza contra a outra (curvas de trabalho) |
| **Torque da articulação** | N·m | O torque total no tornozelo. **Sinal:** negativo é flexão plantar (sóleo e gastrocnêmios), positivo é dorsiflexão (tibial anterior) |
| Torque muscular, gravitacional e passivo | N·m | As parcelas do torque |
| **Ângulo da articulação** | graus | O ângulo do tornozelo: 0° é o pé a 90° da perna; positivo é dorsiflexão |
| Velocidade angular | graus/s | A velocidade do tornozelo |
| Centro de massa, centro de pressão | mm | No pêndulo invertido (postura ereta) |
| Perturbação | N·m | O torque de perturbação aplicado |
| Ângulo × torque; ângulo × velocidade angular | — | Laços de histerese e plano de fase da articulação |
| Pico do abalo, tempo de contração, tempo de meia relaxação, amplitude do MUAP | N, ms, ms, mV | Um ponto por unidade motora, na ordem do recrutamento: as propriedades de cada uma |
| Posição da unidade motora | mm | Onde cada unidade fica na seção transversal do músculo (largura × profundidade), o que decide a atenuação do seu potencial no EMG |

O menu **Unidades motoras** escolhe de quem é o gráfico: o músculo inteiro (*Todas as UMs*); só um tipo,
nos gráficos de propriedades (*Todas as UMs S*, *FR* ou *FF*); ou uma unidade guardada (*UM S 1*), para ver a
força de uma unidade sozinha e o potencial dela no EMG. As unidades guardadas são as dos motoneurônios
guardados.

## Gráficos dos elementos neurais

### Motoneurônios

Escolha o núcleo (o músculo) e de quem é o gráfico: todos, um tipo ou um neurônio guardado.

| Gráfico | O que mostra |
|---|---|
| **Instantes dos disparos** | O *raster*: um ponto por disparo, o tempo no eixo horizontal e o índice do motoneurônio no vertical (os de menor limiar embaixo). A **Especificação** escolhe onde o disparo é contado: *no terminal* (na placa motora, que é o que o músculo recebe) ou *no soma* |
| **Taxa de disparo instantânea (TDI)** | O inverso de cada intervalo entre disparos, em Hz, ao longo do tempo |
| **Intervalo entre disparos (ISI)** | Cada intervalo, em ms, ao longo do tempo |
| **Histograma dos ISI** | A distribuição dos intervalos, com o número de intervalos e a largura das classes |
| **Taxa média de disparo por unidade** | Um ponto por unidade: a taxa média dela numa janela (capítulo seguinte) |
| **CV do ISI por unidade** | Um ponto por unidade: o coeficiente de variação dos intervalos dela |
| **CV₂ do ISI por unidade** | Um ponto por unidade: a variabilidade local, entre intervalos vizinhos |
| **Potencial do soma**, **Potencial do dendrito** | O potencial de membrana de um neurônio guardado, em mV, em relação ao repouso |
| **Condutância** | Uma condutância de um neurônio guardado, em nS. A Especificação escolhe qual: gNa, gKf, gKs (os canais do soma), gCa e gNap (do dendrito), gExc-dend, gInib-dend, gExc-soma, gInib-soma (as sinápticas, excitatória e inibitória, em cada compartimento) |
| **Corrente injetada** | A corrente que o cenário injeta naquele neurônio, em nA |
| **Vs × dV/dt** | O plano de fase do soma |
| Limiar de recrutamento, reobase, resistência de entrada do soma | Um ponto por motoneurônio: as propriedades elétricas, na ordem do índice |
| Velocidade de condução do axônio, limiares do axônio | Um ponto por motoneurônio: o axônio |
| Posições dos neurônios | Onde cada um fica ao longo da medula |
| Limiar × condutância de entrada | Uma propriedade contra a outra |
| Taxa de estímulo normalizada; taxa de estímulo × força | A taxa de disparo de uma unidade multiplicada pelo tempo de contração dela, e a relação disso com a força: quanto a unidade está fundida |

### Fibras aferentes

Para cada músculo, *Todas as aferentes Ia*, *II* ou *Ib*.

| Gráfico | O que mostra |
|---|---|
| **Taxa média de disparo** | A saída do receptor: a taxa que o fuso (Ia, II) ou o órgão tendinoso (Ib) comanda para as fibras daquele músculo. É uma curva por músculo, não o disparo de uma fibra |
| **Instantes dos disparos** | O raster das fibras: *no terminal* (chegando à medula) ou *no ponto de estímulo* (o que o pulso elétrico excitou) |
| TDI, ISI, histograma dos ISI, taxa média, CV e CV₂ por unidade | Como nos motoneurônios |
| Velocidade de condução do axônio, limiares do axônio, limiar de recrutamento | As propriedades de cada fibra |

### Tratos descendentes

Um trato de cada vez: CM_ext, CM_flex, ExcINs_ext, ExcINs_flex, InhINs_ext, InhINs_flex e os ruídos
sinápticos.

| Gráfico | O que mostra |
|---|---|
| **ISI médio** | O intervalo médio que o cenário comanda para o trato ao longo do tempo: a forma do comando (constante, rampa, senoide...) |
| **Instantes dos disparos** | O raster dos axônios do trato |
| TDI, ISI, histograma dos ISI, taxa média, CV e CV₂ por unidade | A estatística dos disparos de cada axônio: é onde se confere se o comando tem a regularidade pedida |

### Interneurônios

Para cada lado (extensores ou flexor): *Todas as células de Renshaw*, *Todos os IaIn*, *IbIn* ou *gII*, ou
um interneurônio guardado.

| Gráfico | O que mostra |
|---|---|
| **Instantes dos disparos**, TDI, ISI, histograma, estatísticas por unidade | Como nos motoneurônios |
| **Potencial do soma**, **Condutância**, **Corrente injetada** | De um interneurônio guardado. O interneurônio tem um compartimento só |
| Limiar de recrutamento, resistência de entrada, reobase, limiar × condutância de entrada | As propriedades de cada célula |

## Propriedades e Resumo

**Propriedades** mostra as tabelas com os valores que cada célula recebeu naquela simulação: motoneurônios
(limiar, limiar do axônio, velocidade do axônio, resistência de entrada, reobase, posição), unidades motoras
(pico do abalo, tempo de contração, tempo de meia relaxação, amplitude do MUAP, posição y e z, alargamento e
atenuação), fibras aferentes e interneurônios, uma tabela por núcleo.

**Resumo** tem uma linha por neurônio com o que aconteceu com ele: o núcleo, a categoria, o tipo, o código,
quantos **disparos** deu, a taxa do primeiro intervalo e a taxa em regime, as condutâncias máximas
excitatória e inibitória que ele recebeu no dendrito, quantos disparos pré-sinápticos excitatórios e
inibitórios chegaram a ele, o limiar e a resistência de entrada. É a forma mais rápida de responder
"quantos motoneurônios dispararam?" e "quem não disparou?".

## Os layouts prontos

Os últimos itens do menu *Tipo* montam de uma vez vários subgráficos, alinhados no tempo:

| Layout | Subgráficos |
|---|---|
| **Disparos dos MNs** | O raster dos motoneurônios de cada músculo |
| **Disparos das Ia** | O raster e a taxa das aferentes Ia de cada músculo |
| **Forças** | A força de cada músculo |
| **Comprimentos** | O comprimento do músculo e o do tendão, de cada músculo |
| **Geral** | O EMG dos flexores plantares, o torque e o ângulo |
| **Geral para Sóleo** (ou MG, LG, TA) | Tudo de um músculo: EMG, disparos dos motoneurônios, disparos e taxa das Ia, comprimento, força, torque e ângulo |

O *Geral para* um músculo é a melhor primeira visão de um experimento: mostra, na mesma linha do tempo, o
que entra (aferentes), o que a medula faz (motoneurônios) e o que sai (EMG, força, movimento).

## Simulações antigas

Uma simulação feita antes da tela completa de resultados só tem força, disparos, torque e EMG, e a tela
avisa. *Rodar de novo* refaz a simulação com todos os gráficos.
