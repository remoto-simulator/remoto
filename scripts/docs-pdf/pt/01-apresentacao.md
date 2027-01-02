# O que é o ReMoto e como usar este manual

O ReMoto é um simulador científico da medula espinhal humana e do que ela controla. Ele reproduz, neurônio
por neurônio, os núcleos motores que comandam os músculos do tornozelo, as fibras sensoriais que voltam
desses músculos, os interneurônios que ligam uns aos outros, os comandos que descem do cérebro, os próprios
músculos e a articulação. Uma simulação é um experimento: você escolhe o que estimula o sistema e observa o
que um laboratório mediria (força, torque, eletromiograma, ângulo) e também o que um laboratório não
consegue medir (o disparo de cada motoneurônio, o potencial de membrana, cada condutância).

Este manual ensina a usar o ReMoto: rodar qualquer uma das simulações que ele oferece, montar as suas e
analisar os resultados, no navegador ou fora dele. Não é preciso conhecer o código nem instalar nada para
começar.

## O que o ReMoto simula

| Parte do sistema | O que o modelo tem |
|---|---|
| **Núcleos motores** | Os motoneurônios alfa de quatro músculos da perna: sóleo (SOL), gastrocnêmio medial (MG), gastrocnêmio lateral (LG) e tibial anterior (TA). Cada núcleo tem unidades dos tipos S (lentas), FR (rápidas resistentes à fadiga) e FF (rápidas fatigáveis), de 0 a 1000 células por tipo, cada uma com soma, dendrito e os seus canais iônicos |
| **Comandos descendentes** | Tratos de axônios que disparam como processos de Poisson, gama ou gaussianos, com taxa constante ou modulada no tempo (rampa, senoide, série de pontos...) |
| **Vias sensoriais** | Fibras aferentes Ia e II (do fuso muscular) e Ib (do órgão tendinoso de Golgi), movidas pelos modelos dos receptores ou por estímulo elétrico |
| **Interneurônios** | Células de Renshaw (inibição recorrente), interneurônios Ia (inibição recíproca), Ib e do grupo II |
| **Sinapses** | Por condutância, com cinética, conectividade, atraso, depressão ou facilitação de curto prazo |
| **Estimulação** | Pulsos elétricos nos nervos tibial posterior (PTN) e fibular comum (CPN), e corrente injetada direto nas células |
| **Músculos e EMG** | A força de cada unidade motora (três modelos de músculo, entre eles o do tipo Hill) e o potencial de ação de cada unidade somado no eletromiograma de superfície |
| **Articulação** | O tornozelo: isométrico, como pêndulo invertido (postura ereta), numa tarefa de posição contra uma carga, ou com o ângulo imposto (estiramento) |

Os capítulos *Por dentro de uma simulação* e *Os modelos* explicam cada um desses elementos, com as
equações e os artigos de origem.

## O que o ReMoto reproduz, e o que não reproduz

Toda comparação do ReMoto com dados de pessoas ou de animais, ou com valores publicados, é uma linha da
*matriz de validade*: a medida, o cenário, a referência, o resultado, a condição da medida e um status. O
status é o que a comparação achou, só naquela condição: *reproduz* (dentro da dispersão das pessoas, ou dos
valores publicados), *não reproduz* (fora dela), *em aberto* (a comparação depende de algo que o modelo não
representa), *ausente* (o modelo não tem mecanismo para a medida) ou *não conferida* (existem dados
abertos, mas nenhuma comparação foi feita). As medidas que não reproduzem estão listadas com as outras.

Cada linha tem também uma origem, que diz para que os dados dela já tinham servido: *escolhida* (um valor do
modelo foi escolhido com esta medida, então não é uma validação), *fonte já usada* (a fonte escolheu outro
valor, ou orienta uma escolha) ou *só comparada* (nenhum valor foi escolhido com a fonte, o mais perto de uma
previsão).

Procure a linha de uma medida antes de usá-la como alvo de uma inferência: uma medida que não reproduz, ou
que não foi conferida, não pode ser. A matriz não está impressa neste manual, porque cada comparação nova
a muda. A da versão no ar está em {{site}}guide/pt/validity/, onde dá para filtrar por status, por origem e por texto;
as linhas dela estão em inglês.

O ReMoto ajuda a raciocinar sobre o mecanismo por trás de um sinal clínico ou de um exame dos nervos, na
pesquisa e no ensino. Ele não faz diagnóstico e não deve orientar o cuidado de um paciente. O que já foi
comparado com dados de pessoas, e com que resultado, está na matriz acima.

## O que dá para fazer

A tabela resume os tipos de experimento que o ReMoto roda e de onde partir para cada um. Os códigos (A1,
B1...) são os dos cenários públicos, que vêm prontos com o simulador e estão descritos um por um no
capítulo *Os cenários públicos*; o capítulo *Como montar cada tipo de simulação* diz o que mudar em cada um.

| Você quer estudar | Parta de | O que se mede |
|---|---|---|
| Recrutamento e força numa contração isométrica | A1, A2, A3 | Força, EMG, disparos e taxa de cada unidade motora |
| Variabilidade da força e estatística do comando | A7, A8, C1 | Média, desvio-padrão e CV da força; CV dos intervalos entre disparos |
| Reflexo H e onda M, e a curva de recrutamento | B12 | Pico a pico da onda M e do reflexo H no EMG |
| Condicionamento do reflexo H, inibição recíproca | B6, B7 | A amplitude do H contra o intervalo condicionamento-teste |
| Reflexo de estiramento | B4, B5 | EMG, disparos das aferentes Ia, força, ângulo |
| Inibição recorrente (células de Renshaw) | D1 a D4 | Disparos dos motoneurônios com e sem a alça |
| Fuso muscular, órgão tendinoso e realimentação | E1, E2 | Taxa das aferentes, força em malha fechada |
| Tarefa de posição, com e sem cada via aferente | E3 a E6 | Ângulo do tornozelo, torque, disparos |
| Postura ereta (pêndulo invertido), impedância do tornozelo | F1, F2 | Centro de massa, centro de pressão, torque × ângulo |
| Mecânica do músculo de Hill | F3 | Força × comprimento × velocidade |
| Comandos oscilatórios e identificação de sistemas | C1 a C8 | Espectros da força e do EMG, resposta em frequência |
| Corrente injetada direto nas células, sem sinapses | A4, A6, D3 | Potencial do soma, taxa de disparo, recrutamento por corrente |
| Corrente persistente, biestabilidade e neuromodulação | A10 | Disparo autossustentado depois que o comando acaba |
| Condução no axônio, colisão, nó de Ranvier | D2, B8 | Disparos no soma e no terminal, instante de chegada |
| Doenças desmielinizantes (condução lenta, bloqueio) | G1 a G6 | Força e posição num sujeito de referência e em dois doentes |
| Conhecer todos os gráficos de uma vez | H1 | Tudo ligado ao mesmo tempo |

## Três maneiras de usar

| Maneira | O que é preciso | Para quê |
|---|---|---|
| **No navegador, no servidor público** | Só um navegador: {{site}}simulator/ | Aprender, dar aula, rodar os cenários públicos e variações deles. As simulações entram numa fila compartilhada com os outros usuários, e a máquina é dividida entre todos |
| **No navegador, na sua máquina** | Java 25 e o código do ReMoto (capítulo *Guardar, levar e rodar na sua máquina*) | As mesmas telas, com a máquina inteira para as suas simulações |
| **Fora do navegador** | Java 25 para a linha de comando; Python 3.10 ou mais novo para o pacote `pyremoto` | Simulações longas, varreduras de um parâmetro, muitas sementes, clusters, análise em Python, exportação para Neo e NWB |

As três usam o mesmo motor e o mesmo arquivo de cenário (um JSON): com o mesmo cenário, a mesma semente e
a mesma versão do motor, os números são idênticos, bit a bit, em qualquer uma. É comum montar o cenário no
navegador, exportá-lo e rodar a campanha na linha de comando.

## As siglas que aparecem em toda parte

| Sigla | Significado |
|---|---|
| SOL, MG, LG, TA | Os músculos e os seus núcleos motores: sóleo, gastrocnêmio medial, gastrocnêmio lateral (os três flexores plantares, o tríceps sural) e tibial anterior (dorsiflexor). GM e GL nas figuras do editor |
| MN, UM (MU) | Motoneurônio; unidade motora (o motoneurônio e as fibras musculares que ele comanda) |
| S, FR, FF | Tipos de unidade motora: lenta, rápida resistente à fadiga, rápida fatigável |
| Ia, II, Ib | Fibras aferentes: Ia e II vêm do fuso muscular (comprimento e velocidade), Ib do órgão tendinoso de Golgi (força) |
| RC (CR), IaIn, IbIn, gII | Interneurônios: célula de Renshaw, interneurônio inibitório Ia, interneurônio Ib, interneurônio do grupo II |
| CM, DT | Trato corticomotoneuronal; trato descendente em geral |
| PTN, CPN | Nervos estimulados: tibial posterior (SOL, MG e LG) e fibular comum (TA) |
| EMG, MUAP | Eletromiograma; potencial de ação da unidade motora |
| ISI | Intervalo entre disparos (*interspike interval*) |
| CV, CV₂ | Coeficiente de variação; CV local de intervalos vizinhos |
| CVM (MVC) | Contração voluntária máxima |

O capítulo *Glossário* tem todos os termos.

## Como este manual está organizado

- **Parte I, primeiros passos:** este capítulo e uma primeira simulação em três minutos.
- **Parte II, o simulador no navegador:** cada tela (a lista de cenários, as simulações, os resultados, as
  análises, os lotes de repetições, o editor), receitas para montar cada tipo de experimento e como guardar
  o trabalho.
- **Parte III, os cenários públicos:** um por um, o que cada um simula, o que olhar e o que mudar.
- **Parte IV, fora do navegador:** a linha de comando e o Python, do zero, com a referência de todas as
  opções; depois, a fundo; e a API REST.
- **Parte V, analisar os resultados:** os arquivos que uma simulação grava, o catálogo de todas as saídas,
  receitas de análise em Python e o que guardar para alguém refazer o seu resultado.
- **Parte VI, entender o modelo:** o que acontece dentro de uma simulação e o que cada elemento é.
- **Parte VII, ensino e referência:** um roteiro de aulas, o glossário, o formato do arquivo de cenário e os
  problemas mais comuns, com a solução.

Quem só quer rodar um experimento pronto lê as Partes I e II. Quem vai produzir resultados para um artigo
deve ler também a Parte V, sobretudo as seções sobre sementes e reprodutibilidade.

## Como citar

Para citar o programa, use o DOI dele: [10.5281/zenodo.24488862](https://doi.org/10.5281/zenodo.24488862),
que leva sempre à versão mais recente. Num artigo, informe também a **versão do motor** que aparece em
toda simulação (capítulo *Reprodutibilidade*). O artigo que descreve o simulador é:

- Cisi, R. R. L.; Kohn, A. F. Simulation system of spinal cord motor nuclei and associated nerves and
  muscles, in a Web-based architecture. *Journal of Computational Neuroscience*, v. 25, n. 3, p. 520–542,
  2008. DOI: [10.1007/s10827-008-0092-8](https://doi.org/10.1007/s10827-008-0092-8).

Os modelos acrescentados depois (dendritos ativos, variabilidade da força, controle postural, comandos
oscilatórios, desmielinização) têm os seus próprios artigos, citados no capítulo *Os modelos* e na descrição
de cada cenário público. Cite o artigo do modelo que o seu trabalho usa.
