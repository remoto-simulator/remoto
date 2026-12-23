# Repetições com várias sementes

Quase todo cenário sorteia alguma coisa: os instantes de disparo dos axônios descendentes, o ruído
sináptico, quais neurônios se ligam a quais. Esses sorteios saem de um gerador de números aleatórios
iniciado pela **semente** do cenário. Com a mesma semente, o resultado é idêntico; com outra, é outra
amostra do mesmo experimento, como outro sujeito ou outra tentativa num laboratório.

Daí a regra: **uma simulação é uma amostra, e um número tirado de uma só não tem barra de erro.** Para
afirmar que a condição A dá mais força que a condição B, é preciso rodar cada uma com várias sementes e
comparar as médias com os seus intervalos de confiança. O **lote de repetições** faz isso sem sair do
navegador.

## Como abrir um lote

Há dois caminhos, e os dois dão no mesmo lugar:

- **Na tela de resultados**, o botão **Várias sementes** pergunta quantas simulações rodar e roda a mesma
  configuração daquela simulação com as sementes seguintes.
- **No editor**, ao lado de *Rodar este cenário*, o campo **Repetições** diz quantas vezes rodar. Com mais
  de uma, o botão abre a página do lote em vez de uma simulação.

A repetição *i* (de 0 a N − 1) usa a semente do cenário mais *i*: com a semente 1 e cinco repetições, as
sementes são 1, 2, 3, 4 e 5. A primeira repetição é, portanto, a simulação que o cenário daria sozinho. Um
lote tem no máximo 20 simulações, e elas entram na fila como quaisquer outras. Para
lotes maiores, ou para repetir cada valor de um parâmetro com várias sementes, use `remoto sweep --seeds`
na linha de comando, que segue a mesma regra e faz as mesmas contas.

## A página do lote

<figure>
<img src="../img/lote-pt.jpg" alt="A página de um lote de cinco repetições">
<figcaption><b>Figura 3.</b> O alto da página de um lote de cinco repetições do cenário do reflexo H: a
identificação do lote e o resumo de cada medida entre as sementes.</figcaption>
</figure>

A página se atualiza sozinha enquanto as simulações rodam, e o resumo inclui as que já terminaram. Ela tem
quatro partes.

**O cabeçalho** identifica o lote: o código dele, o cenário, as sementes usadas e a versão do motor.

**O resumo** tem uma linha por medida:

| Coluna | Significado |
|---|---|
| **Medida** e **O que é** | A medida como foi escrita, e a saída a que ela se refere |
| **Unidade** | A unidade da medida (N, N·m, mV, Hz, disparos...) |
| **n** | Quantas simulações terminadas entraram na conta |
| **Média** | A média entre as simulações |
| **Desvio-padrão** | Entre as simulações, com n − 1 no denominador |
| **Erro-padrão** | O desvio-padrão dividido por √n |
| **IC 95 % da média** | O intervalo de confiança de 95 % da média, pela distribuição t de Student |

Cada simulação conta como uma amostra independente. *Resumo (CSV)* e *Valores de cada simulação (CSV)*
baixam as duas tabelas.

**As medidas** são um campo de texto, uma por linha, que você pode trocar; **Calcular** refaz o resumo. Não
é preciso rodar nada de novo: as medidas são calculadas sobre os resultados que já estão guardados.

**As simulações do lote** aparecem uma por linha, com a semente, a situação e o valor de cada medida
naquela simulação. **Abrir** leva à tela de resultados daquela simulação.

O lote também ganha uma entrada própria no alto de *Minhas simulações* (*Lote de N repetições*), e cada
simulação dele mostra o botão *Ver o lote*.

## Escrever uma medida

Uma medida é `função(saída)` ou `função(saída, de, até)`, com a janela em milissegundos. Sem janela, vale a
simulação inteira.

- `mean(forca-SOL, 1000, 5000)` é a força média do sóleo de 1 s a 5 s.
- `p2p(emg-SOL, 20, 50)` é a amplitude pico a pico do EMG do sóleo de 20 a 50 ms: o reflexo H.
- `count(disparos-SOL)` é o número de disparos dos motoneurônios do sóleo na simulação inteira.

A **saída** é o nome de um arquivo de resultado: `forca-SOL`, `emg-MG`, `torque`, `articulacao-angulo`,
`disparos-SOL`, `disparos-SOL-Ia`... A página lista as que aquelas simulações têm, em *Saídas disponíveis
nestas simulações*, e o capítulo *Os arquivos de resultado* tem o catálogo completo. Esses nomes são os
mesmos da linha de comando e, por isso, não mudam com o idioma.

As funções dependem do tipo da saída:

| Função | Vale para | O que calcula |
|---|---|---|
| `mean` | séries | A média na janela |
| `sd` | séries | O desvio-padrão na janela |
| `cv` | séries | O coeficiente de variação: desvio-padrão dividido pela média |
| `max`, `min` | séries | O maior e o menor valor |
| `p2p` | séries | Pico a pico: o maior menos o menor |
| `latency` | séries | Do estímulo ao início de uma resposta evocada (onda M, reflexo H), em ms |
| `duration` | séries | Do início da resposta ao fim da primeira fase dela, em ms |
| `amp` | séries | Da linha de base ao pico da primeira fase da resposta, na unidade da série |
| `area` | séries | A área da primeira fase, do início ao fim dela, nessa unidade vezes ms |
| `count` | disparos | O número de disparos na janela, somando todas as unidades |
| `units` | disparos | Quantas unidades dispararam ao menos uma vez |
| `rate` | disparos | A taxa média de disparo, em Hz, unidade por unidade; o valor é a **mediana** entre as unidades |
| `isicv` | disparos | O CV dos intervalos entre disparos, unidade por unidade; a mediana |
| `cv2` | disparos | O CV₂ dos intervalos, unidade por unidade; a mediana |
| `rate_mean`, `rate_sd`, `isicv_mean`, `isicv_sd`, `cv2_mean`, `cv2_sd` | disparos | A média e o desvio-padrão entre as unidades, em vez da mediana |
| `coherence` | disparos, de um núcleo ou de dois | A coerência média, numa faixa de frequência, entre os trens de disparo de dois grupos de unidades: a entrada comum delas, de 0 a 1 |

`rate`, `isicv` e `cv2` só contam a unidade com três intervalos ou mais na janela, e aceitam um quarto
argumento, o maior intervalo que conta, em ms (acima dele é uma pausa): `cv2(disparos-SOL, 2000, 5000,
300)`. Num cenário de reflexo, em que cada motoneurônio dispara uma vez só, essas três não têm o que medir
(n = 0); use `count` ou `units`.

`coherence(disparos-SOL, 1000, 11000, 1, 5, 12)` é a coerência média de 1 a 5 Hz entre dois grupos de 12
unidades, de 1 a 11 s. Ela precisa da janela, de 2 s ou mais, e da faixa em Hz; o número de unidades por
grupo é opcional (sem ele, metade das que disparam). `disparos-SOL+disparos-MG` dá um grupo de cada núcleo.
Ela cresce com o número de unidades por grupo: compare com um registro no mesmo número.

`latency` e `duration` são as medidas do CMAP no estudo dos cenários do ReMoto_AIDP (Cardoso de Oliveira et al.,
2022): a resposta começa quando sai da linha de base, a média da série antes do estímulo, por 5 % da maior
excursão dela na janela, e a primeira fase termina no primeiro cruzamento da linha de base depois disso.
Elas precisam da janela da resposta e aceitam um quarto argumento, o instante do estímulo em ms (sem ele, o
começo da janela): com o pulso em 5 ms, `latency(emg-bruto-SOL, 28, 50, 5)` é a latência do reflexo H. Use
o `emg-bruto-SOL`, sem ruído: o ruído do `emg-SOL` pode passar dos 5 % antes da resposta. Uma resposta que
começou antes da janela, ou uma primeira fase que não volta dentro dela, dá célula vazia.

`amp` e `area` medem essa primeira fase como os laudos e os critérios de bloqueio de condução medem: a
amplitude da linha de base ao pico dela, e a área entre ela e a linha de base, em mV·ms no EMG. As duas são
tamanhos, qualquer que seja o sinal da fase, que os eletrodos decidem; no EMG do ReMoto a primeira fase da
onda M e do reflexo H desce, a fase negativa da montagem clínica.

A página propõe medidas iniciais conforme o cenário: a força média dos músculos, o torque, e a taxa ou a
contagem de disparos.

## Ler o resumo

O exemplo da figura é o cenário do reflexo H com as sementes de 1 a 5:

| Medida | n | Média | Desvio-padrão | IC 95 % da média |
|---|---|---|---|---|
| `mean(forca-SOL)` | 5 | 43,98 N | 2,18 | 41,27 a 46,68 |
| `mean(torque)` | 5 | −1,815 N·m | 0,090 | −1,926 a −1,703 |
| `count(disparos-SOL)` | 5 | 252,2 disparos | 41,8 | 200,3 a 304,1 |

O número de disparos vai de 203 a 312 entre as cinco sementes. Quem olhasse só a semente 3 (203) e a
semente 5 (312) concluiria que são duas condições diferentes, e é o mesmo cenário. Esse é o tamanho da
variação que qualquer comparação entre condições tem de superar.

Três cuidados ao ler:

- **O sinal do torque.** No tornozelo, negativo é flexão plantar (sóleo e gastrocnêmios) e positivo é
  dorsiflexão (tibial anterior). Um torque médio de −1,8 N·m é o tríceps sural empurrando o pé para baixo.
- **A janela.** Numa contração, meça no platô: `mean(forca-SOL, 2000, 5000)`, e não a simulação inteira,
  que inclui a subida da força.
- **O intervalo de confiança é da média.** Ele diz onde a média verdadeira deve estar, e encolhe com mais
  sementes; o desvio-padrão diz quanto uma simulação difere da outra, e não encolhe.

## Comparar duas condições

1. Rode um lote com a condição de referência (por exemplo, o cenário como está), com dez sementes.
2. Edite o cenário, mude **uma coisa só**, e rode outro lote com as mesmas dez sementes.
3. Use as mesmas medidas, com as mesmas janelas, nos dois lotes.
4. Compare as médias e os intervalos de confiança. Se os intervalos não se sobrepõem, a diferença não é
   obra da semente. Para um teste estatístico, baixe *Valores de cada simulação (CSV)* dos dois lotes.

Usar as mesmas sementes nas duas condições mantém a comparação honesta, mas **não emparelha** as amostras:
mudar um parâmetro pode mudar quantos sorteios a simulação faz, e a partir daí as duas sequências de números
aleatórios se separam. Trate as duas condições como amostras independentes.
