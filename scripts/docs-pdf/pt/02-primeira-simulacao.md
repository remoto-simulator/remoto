# A primeira simulação, em três minutos

Este capítulo leva do navegador aberto a um resultado na tela, sem explicar tudo: o objetivo é ver o
caminho inteiro uma vez. Os capítulos seguintes voltam a cada tela com calma.

## Abrir o simulador

Abra {{site}}simulator/ num navegador (ou `http://localhost:8081/simulator/`, se o ReMoto estiver rodando
na sua máquina). Não há cadastro nem senha: o que você fizer fica guardado numa área ligada a este
navegador. O seletor **EN · PT**, no alto da página, troca o idioma das telas.

<figure>
<img src="../../../docs/assets/guia/inicio-pt.jpg" alt="A tela inicial do simulador">
<figcaption><b>Figura 1.</b> A tela inicial. À esquerda, os cenários, as simulações e <i>Meus dados</i>; à
direita, enquanto nenhuma simulação está aberta, o ponto de partida.</figcaption>
</figure>

## Passo 1: abrir um resultado pronto

Clique em **Abrir um exemplo**. O servidor mostra, sem espera, uma simulação terminada do cenário *Curva do
reflexo H e da onda M, aferentes Ia (calibrada)*: um pulso elétrico de 1 ms no nervo tibial posterior e, no eletromiograma do sóleo,
as duas respostas clássicas. A **onda M** aparece poucos milissegundos depois do pulso (cerca de 13 ms no
gráfico): é a resposta direta, pelos axônios motores que o pulso excitou. O **reflexo H**, o maior dos dois
nesta corrente, vem cerca de 23 ms mais tarde (perto de 36 ms): é a volta pela medula, pelas fibras sensoriais Ia que o mesmo pulso
excitou e que excitam os motoneurônios.

<figure>
<img src="../../../docs/assets/guia/resultados-pt.jpg" alt="A tela de resultados com o EMG do sóleo">
<figcaption><b>Figura 2.</b> A tela de resultados, com o EMG do sóleo no cenário do reflexo H: a onda M,
logo depois do pulso, e o reflexo H, maior, cerca de 23 ms depois.</figcaption>
</figure>

## Passo 2: trocar de gráfico

Na barra **Resultados**, logo acima do gráfico, estão os menus que escolhem o que é mostrado:

1. Em **Gráfico**, troque *EMG* por *Força do músculo* e clique em **Plotar**: é o abalo que a onda M e o
   reflexo H produzem no sóleo.
2. Em **Tipo**, troque *Elementos biomecânicos* por *Elementos neurais*; em **Elemento neural**, escolha
   *Motoneurônios*; em **Gráfico**, *Instantes dos disparos*. Cada ponto é o disparo de um motoneurônio:
   os que o pulso excitou direto no axônio e, depois, os que o reflexo recrutou.
3. **Baixar CSV** e **Baixar PNG** levam os números e a figura do gráfico que está na tela.

## Passo 3: mudar um parâmetro e rodar

1. Logo acima dos resultados, clique em **Editar uma cópia**. Os cenários públicos são só de leitura; o
   botão cria uma cópia sua e abre o editor nela.
2. No menu da esquerda do editor, abra **Estimulação → Estimulação do nervo**.
3. Na linha do **PTN** (nervo tibial posterior), mude a **Intensidade** de 12 para 20 mA e clique em
   **Salvar**.
4. Clique em **Rodar este cenário**. A página volta ao simulador com a simulação nova aberta e o progresso
   ao vivo; este cenário simula 50 ms e termina em poucos segundos.
5. Olhe de novo o EMG: com 20 mA a onda M é muito maior e o reflexo H praticamente some. O pulso mais forte
   excita quase todos os axônios motores, e os disparos que sobem por eles em direção à medula colidem com
   os do reflexo, que descem. É a curva de recrutamento do reflexo H e da onda M, que o capítulo *Como
   montar cada tipo de simulação* ensina a levantar inteira.

## O que aconteceu

Você usou as três telas do simulador: a **lista** (cenários e simulações, à esquerda), os **resultados** (à
direita) e o **editor**. Toda simulação fica em **Minhas simulações**, com o cenário exato que rodou, a
semente dos sorteios e a versão do motor, de modo que pode ser aberta de novo, exportada num arquivo e
repetida com os mesmos números.

Três boas portas de entrada para continuar explorando:

- **A1 · Contração do sóleo:** um núcleo motor movido por um comando descendente, o cenário padrão do
  ReMoto. Mostra força, EMG e o disparo de 900 motoneurônios.
- **B12 · Curva do reflexo H e da onda M, aferentes Ia (calibrada):** o que você acabou de rodar, 50 ms.
- **H1 · Modelo completo:** todos os elementos ligados ao mesmo tempo. Não é um experimento, mas tem dados
  em todos os gráficos, e serve para passear pela tela de resultados.
