# Analisar na própria tela

Boa parte da análise de um experimento pode ser feita sem sair da tela de resultados. Abaixo dos menus do
gráfico ficam quatro blocos de opções, que aparecem conforme o gráfico escolhido: **EMG**, **Estatísticas
por unidade**, **Análise** e **Ajustes avançados do gráfico**. Depois de mudar uma opção, clique em
**Plotar**. O que a tela calcula é o que o **Baixar CSV** leva.

## O EMG: amostragem, filtro, ruído e atenuação

Com o gráfico *EMG*, o bloco **EMG** controla como o sinal é processado, como num amplificador de
eletromiografia. O EMG padrão (filtrado de 50 a 1000 Hz, com ruído e atenuação) é o que o motor grava; com
outras opções, a tela o refaz a partir do EMG bruto.

| Opção | O que faz | Padrão |
|---|---|---|
| **Amostragem** | Todas as amostras, ou 1 a cada 2, ou 1 a cada 5 | todas |
| **Filtragem do EMG** | Liga o filtro passa-banda | ligada |
| **De [Hz] até [Hz]** | A banda do filtro. Tem de ficar acima de 0 Hz e abaixo da metade da frequência de amostragem do EMG (uma amostra por passo de integração); se passar, o servidor diz qual é o limite daquela simulação | 50 a 1000 |
| **Filtro** | Passa-baixas de 1ª ordem com passa-altas de 2ª ordem, ou de 3ª ordem os dois | 1ª/2ª |
| **Ruído do EMG** | Soma ruído ao sinal | ligado |
| **Modelo de ruído** | *Branco*, o ruído do ReMoto original, proporcional ao sinal; ou *Em camadas*, o ruído de um registro real | Branco |
| **Atenuação do EMG** | Aplica a atenuação e o alargamento do potencial de cada unidade conforme a profundidade dela no músculo | ligada |

Desligue o filtro, o ruído e a atenuação para ver o **EMG bruto**: a soma pura dos potenciais das unidades
motoras. Escolha uma unidade guardada no menu *Unidades motoras* para ver o potencial de uma unidade só.

### O ruído em camadas

O modelo *Em camadas* reproduz o ruído de um registro de verdade, que é o mesmo em repouso e durante a
contração, e não some quando o músculo está parado. Cada camada tem o seu nível:

| Campo | O que é | Padrão |
|---|---|---|
| **SNR (dB)** | Quantos dB o piso de ruído fica abaixo do RMS do EMG simulado; as outras camadas seguem na mesma proporção. Vazio: valem os níveis em µV como estão | 20 |
| **Piso (µV RMS)** | O ruído de fundo do amplificador e do eletrodo | 5 |
| **Inclinação do espectro** | 0 é ruído branco; −1 é rosa | −0,5 |
| **Acoplamento AC (Hz)** | O passa-altas do amplificador | 10 |
| **Piso até (Hz)** | Até que frequência o piso vai | 1000 |
| **Rede elétrica (µV RMS)** e **Frequência da rede** | A interferência de 60 Hz ou de 50 Hz | 2; 60 Hz |
| **Deriva da linha de base (µV RMS)** | A oscilação lenta da linha de base | 20 |

Um nível 0 desliga a camada. A banda de 50 a 1000 Hz do filtro remove a deriva: desligue o filtro para
vê-la. Para usar os níveis de **um registro seu**, a linha de comando tem o `remoto emg-noise`, que mede o
ruído dos trechos de repouso de um arquivo e devolve os valores prontos para estes campos (capítulo *Linha
de comando e Python, passo a passo*).

## Estatísticas por unidade: taxa, CV e CV₂

Os gráficos *Taxa média de disparo por unidade*, *CV do ISI por unidade* e *CV₂ do ISI por unidade* existem
para motoneurônios, aferentes, tratos e interneurônios. Cada um desenha **um ponto por unidade** e resume a
distribuição: quantas unidades foram medidas, a mediana, a média e o desvio-padrão entre elas. São as
medidas com que se compara uma simulação com registros de unidades motoras isoladas.

| Grandeza | Definição |
|---|---|
| **Taxa média** | O número de intervalos dividido pela soma deles, em Hz: a taxa de disparo da unidade enquanto ela dispara |
| **CV do ISI** | O desvio-padrão dos intervalos entre disparos da unidade dividido pela média deles. 0 é disparo perfeitamente regular; 1 é o de um processo de Poisson |
| **CV₂** | A média de 2·\|ISI₂ − ISI₁\| / (ISI₂ + ISI₁) sobre os pares de intervalos vizinhos. Mede a irregularidade local, e por isso não é inflado por uma mudança lenta da taxa |

O bloco **Estatísticas por unidade** define o que entra na conta:

| Campo | O que faz |
|---|---|
| **Janela de [ms] até [ms]** | Só os disparos dentro da janela contam. Vazio: a simulação inteira |
| **Maior intervalo [ms]** | Um intervalo acima deste valor é uma pausa, não um intervalo: fica de fora, e com ele os pares do CV₂ que ele ligaria. Vazio: sem limite |

Só entra a unidade que tem **três intervalos ou mais** na janela. Escolha a janela do disparo estável (o
platô de uma contração), não a execução inteira: o início de uma contração, em que as unidades estão sendo
recrutadas, infla a variabilidade.

### Comparar com unidades registradas: a cobertura geométrica

Em **Distribuição de referência (CSV)**, envie um arquivo com a mesma grandeza medida em unidades
registradas num experimento, uma unidade por linha (colunas separadas por vírgula, ponto e vírgula ou
tabulação; decimal com ponto), e escolha a **Coluna**. O arquivo é lido no seu navegador, e só os valores da
coluna escolhida acompanham cada pedido: nada é guardado no servidor.

Com a referência, o gráfico mostra as duas distribuições (a simulada e a registrada) e a **cobertura
geométrica**: de 0 % (nada em comum) a 100 % (a simulação reproduz toda a distribuição registrada). As
densidades são estimadas por núcleo gaussiano com a largura de banda de Scott, cada uma dividida pelo seu
pico. A cobertura precisa de pelo menos duas unidades medidas com valores diferentes de cada lado. Por
depender dessas escolhas, uma cobertura calculada aqui se compara com outra calculada aqui; com valores
publicados por outro programa, só aproximadamente.

## Análise: estatísticas básicas e FFT

Marque **Análise** e escolha o **Tipo de análise**.

### Parâmetros estatísticos básicos

Calcula, sobre a série que está no gráfico: o **número de pontos**, a **média**, a **variância**, o
**desvio-padrão**, o **coeficiente de variação** (desvio-padrão dividido pela média, sem unidade), o
**valor mínimo** e o **valor máximo**. Cada um tem a sua caixa de marcação, para mostrar só os que
interessam. A variância e o desvio-padrão são os da série inteira (divisor n). O gráfico ganha três linhas
horizontais: a média, a média menos um desvio-padrão e a média mais um.

### A janela da análise

Por padrão, a análise vale para a série inteira. Para analisar **só um trecho**, marque *Ajustes avançados
do gráfico* e preencha o **Eixo X** (de... até...), em ms: as estatísticas e a FFT passam a valer só para o
que está dentro desses limites. O limite do eixo Y só recorta o desenho, e não entra na conta. Aproximar o
gráfico com o mouse também não muda a análise.

É assim que se mede, por exemplo, a força média e o coeficiente de variação da força no platô de uma
contração: gráfico *Força do músculo*, *Análise* ligada, *Ajustes avançados* ligados, eixo X de 2000 até
5000.

### FFT

O espectro de amplitude da série, contra a frequência em Hz. Serve para ver quanto de uma oscilação do
comando chega à força ou ao EMG, o tremor, o conteúdo de frequência do EMG.

| Campo | O que faz |
|---|---|
| **Número de pontos usados na FFT** | Quantas amostras entram, a partir do início da janela. O número é arredondado para a potência de 2 seguinte, completando com zeros. Vazio: a janela inteira |
| **Sinal periódico** | Desmarcado, a amplitude é o módulo da transformada. Marcado, é 2 × módulo / n, que devolve a amplitude de cada componente senoidal na unidade do sinal |
| **Eixo X**, **Eixo Y** (de... até...) | Os limites do gráfico do espectro: por exemplo, de 0 a 50 Hz para olhar a força |

A resolução em frequência é a frequência de amostragem dividida pelo número de pontos: com o passo de
0,05 ms (20 kHz) e 5 s de sinal, cerca de 0,15 Hz. Tire a média antes de interpretar o primeiro ponto do
espectro (0 Hz), que é o nível médio do sinal.

A FFT só existe para séries amostradas a passo de tempo constante: uma força, um potencial, o EMG, um
ângulo. Instantes de disparo, taxas instantâneas, intervalos e gráficos de uma grandeza contra outra não
têm FFT, e a opção não aparece para eles.

## Ajustes avançados do gráfico: comparar lado a lado

Marque **Ajustes avançados do gráfico** para montar uma figura com vários gráficos.

| Opção | O que faz |
|---|---|
| **Número de subgráficos** | De 1 a 8, um abaixo do outro |
| **Subgráfico** | Qual deles é o atual: é nele que o próximo *Plotar* desenha, e é dele que saem o *Baixar CSV* e o *Baixar PNG*. Um clique num subgráfico também o torna o atual |
| **Sobrepor (Hold On)** | O próximo *Plotar* desenha por cima do que já está no subgráfico atual, em vez de substituí-lo. As duas curvas precisam ter eixos com as mesmas unidades; senão, a tela avisa |
| **Eixo X**, **Eixo Y** (de... até...) | Os limites dos eixos. O do eixo X é também a janela da análise |
| **Título**, **Rótulo do eixo X**, **Rótulo do eixo Y**, **Legenda** | Os textos da figura |
| **Cor do gráfico**, **Mais escuro**, **Cores aleatórias** | A cor da curva |
| **Altura do gráfico** | De 100 a 2000 px (padrão 300) |
| **Tamanho da fonte** | De 6 a 40 px (padrão 12) |

Dois usos comuns:

- **Alinhar no tempo o que entra e o que sai.** Três subgráficos: o raster dos motoneurônios no primeiro, o
  EMG no segundo, a força no terceiro. Como dividem o eixo do tempo, aproximar um aproxima todos.
- **Sobrepor duas curvas.** Com *Hold On*, plote a força do sóleo e depois a do gastrocnêmio medial no mesmo
  subgráfico, cada uma com a sua cor e a sua legenda.

Para comparar **duas simulações diferentes** (duas condições, duas sementes), a tela não sobrepõe uma na
outra: baixe o CSV de cada uma, ou use o resumo de um lote (capítulo seguinte), a linha de comando ou o
Python (Parte V).

## Levar os dados

| O que | Como | Formato |
|---|---|---|
| O gráfico da tela, com as opções aplicadas | **Baixar CSV**, **Baixar PNG** | CSV com as colunas do gráfico; figura PNG |
| Uma saída bruta | **arquivos**, no alto do painel | Um CSV por saída, com todos os pontos |
| A simulação inteira | **Exportar (ZIP)** | Manifesto, configuração e todos os CSVs |
| Para Python, Neo e NWB | **Exportar (NWB)** ou **Usar em Python** | Arquivo NWB, ou os comandos do `pyremoto` |

Os arquivos de resultado, com o nome e a unidade de cada saída, estão descritos no capítulo *Os arquivos
de resultado*.
