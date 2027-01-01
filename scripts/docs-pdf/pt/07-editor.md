# O editor de cenários

O editor é onde um cenário é montado ou alterado: quais células existem, o que as estimula, como se ligam e
com que parâmetros. Este capítulo descreve como o editor funciona e percorre as 17 telas, campo por campo.
O capítulo seguinte usa essas telas em receitas, uma para cada tipo de experimento.

## Como o editor funciona

**Abrir.** O botão *Editar* de um cenário, na tela inicial, ou *Editar uma cópia*, na tela de resultados.
Um cenário público é só de leitura: o editor trabalha sempre numa cópia sua, que fica em *Meus cenários*.

<figure>
<img src="../../../docs/assets/guia/editor-pt.jpg" alt="O editor de cenários na tela Estimulação do nervo">
<figcaption><b>Figura 4.</b> O editor, na tela <i>Estimulação do nervo</i>: à esquerda o menu das telas, no
alto o nome do cenário e o botão <i>Rodar este cenário</i>.</figcaption>
</figure>

**O menu.** À esquerda, as telas em quatro grupos:

| Grupo | Telas | O que decide |
|---|---|---|
| **Simulação** | Cenário; Duração e passo | O nome, a semente, quanto tempo simular e com que passo |
| **Estimulação** | Corrente injetada; Estimulação do nervo | O que o experimentador aplica de fora |
| **Estrutura** | Comandos descendentes; Elementos neurais; Sinapses - conexões | Quais células existem, o que desce do cérebro e quem se liga a quem |
| **Parâmetros** | Articulação; Condutâncias; Fibras sensoriais; Interneurônios; Motoneurônios; Músculos e EMG; Músculos e tendões; Proprioceptores; Sinapses - cinética; Sinapses - dinâmica | Os valores de cada modelo |

A tela *Cenário* mostra também um diagrama da estrutura do modelo, em que cada parte leva à tela que a
configura; o que está fora do cenário aparece esmaecido.

**Salvar.** Cada tela tem o seu botão **Salvar**, e só ele grava o que foi mudado naquela tela. Sair de
uma tela com alterações não salvas pede confirmação, e *Rodar este cenário* avisa que a simulação usa o
cenário salvo, sem as alterações pendentes.

**Todos os parâmetros numa página.** *Todos os parâmetros*, no alto do menu, traz todos os campos do cenário em
doze blocos funcionais, com um só **Salvar** para todos. Uma busca encontra o campo pelo nome, pelo músculo ou pela
unidade, e uma lista mostra o que muda antes de salvar. Se um valor for recusado, nada é gravado. Os campos sem
efeito no cenário ficam escondidos até você pedir. **Imprimir** abre uma folha com os valores, para a impressora ou
um PDF, e **Exportar (CSV)** baixa todos numa tabela.

**Valores fora dos limites.** O editor diz, ao lado do campo, a faixa válida (*válido: 0 ou mais*). Um valor
fora dela é ajustado ao limite ao salvar, e a mensagem mostra o que foi digitado e o que ficou gravado
(*Salvo, mas não exatamente como digitado*).

**Campos esmaecidos.** Um campo que não tem efeito com as escolhas atuais aparece esmaecido, com uma nota
que diz de qual escolha ele depende (por exemplo, os parâmetros do músculo de Hill quando o modelo de
músculo é outro). O valor continua gravado, e volta a valer quando a escolha mudar.

**Telas por núcleo.** Várias telas mostram um núcleo de cada vez (Sóleo, Gastrocnêmio medial, Gastrocnêmio
lateral, Tibial anterior, Interneurônios dos extensores, Interneurônios do flexor). O seletor **Núcleo**,
no alto, troca de um para outro com **Trocar**, e marca os que têm células ativas no cenário.

**"de" e "até".** Muitos parâmetros de motoneurônios, fibras e unidades motoras têm duas colunas: o valor
da primeira célula do tipo e o da última. As células intermediárias recebem valores entre os dois, na
ordem do índice. É isso que ordena o recrutamento: o primeiro motoneurônio S tem o menor limiar, o último
FF tem o maior.

**"novo no ReMoto 4".** Marca os recursos acrescentados nesta versão. O valor padrão de cada um é sempre o
comportamento do ReMoto original, de modo que um cenário que não mexe neles dá os resultados publicados.

**Saiba mais.** Cada tela tem um texto de ajuda próprio, com o que o modelo faz e de onde ele vem.

**A equação de um parâmetro.** O sinal *ƒ* ao lado de um campo abre a linha dele em *Equações e parâmetros*, a
página do guia no site com todas as equações do simulador.

**Rodar.** *Rodar este cenário*, no alto, roda o cenário salvo e volta ao simulador com a simulação
aberta. O campo **Repetições**, ao lado, roda várias sementes de uma vez (capítulo anterior).

## Os sinais ao longo do tempo

Corrente injetada, estimulação do nervo, comandos descendentes, ângulo imposto e comando fusimotor usam o
mesmo bloco de campos para dizer como uma grandeza varia no tempo. O sinal vale zero fora da janela entre
**Início** e **Fim**.

| Modulação | Forma do sinal | Campos usados |
|---|---|---|
| **nenhum** | Sem sinal: a grandeza fica no valor de base | — |
| **constante** | O valor do **Pico** do Início ao Fim: um degrau | Início, Fim, Pico |
| **rampa** | Sobe em linha reta de 0 ao Pico durante a **Largura** e fica no Pico até o Fim | Início, Fim, Pico, Largura |
| **senoide** | Pico × sen(2π × **Frequência** × (t − **Atraso**)) | Início, Fim, Pico, Frequência, Atraso |
| **quadrada** | Pulsos de altura Pico e duração Largura, repetidos na Frequência | Início, Fim, Pico, Frequência, Largura |
| **triângulo** | Sobe até o Pico durante a Largura e desce durante outra Largura | Início, Fim, Pico, Largura |
| **trapézio** | Sobe durante a Largura, fica no Pico durante outra Largura e desce durante a terceira | Início, Fim, Pico, Largura |
| **aleatório** | A cada passo, um valor sorteado entre 0 e o Pico | Início, Fim, Pico |
| **AM** | Uma senoide modulada em amplitude: Pico × sen(2π × Frequência × (t − Atraso)) × (1 + **Fator de modulação** × sen(2π × **Frequência da modulante** × t)) | Início, Fim, Pico, Frequência, Atraso, Frequência da modulante, Fator de modulação |
| **série** | Segue os **pontos** que você escrever, com interpolação linear entre eles | Pontos da série |

Dois cuidados:

- **Triângulo e trapézio precisam caber na janela.** O intervalo entre Início e Fim tem de ser no máximo
  2 × Largura (triângulo) ou 3 × Largura (trapézio). Uma janela maior é recusada, com a mensagem dizendo
  que Fim ou que Largura usar.
- **A série** se escreve como pares de tempo (ms) e valor separados por espaço, com os pontos separados por
  ponto e vírgula e decimal com ponto: `0 20; 1000 40; 1000 10; 3000 10`. Dois pontos no mesmo tempo fazem
  um degrau. A janela vai do primeiro ao último ponto, e os campos Início, Fim e os demais não são usados.
  Com a série, qualquer perfil pode ser imposto.

## Simulação

### Cenário

| Campo | O que é |
|---|---|
| **Nome** | O nome que aparece na lista. Numa cópia, renomear é o que a torna sua: enquanto o nome é o do cenário público, a lista a mostra como *cópia de* |
| **Descrição** | Um texto livre: o que o cenário simula e o que você mudou |
| **Semente** | O número inteiro que inicia os sorteios. A mesma semente dá sempre o mesmo resultado; outra dá outra realização do mesmo experimento |
| **Semente do sujeito** (novo no ReMoto 4) | Opcional, ao lado da semente: um inteiro até 2<sup>53</sup> de onde saem os sorteios que montam a pessoa (limiares e velocidades dos axônios, limiares dos neurônios, posições das unidades, conexões, o MUAP do Fortran e as velocidades da gaussiana). Com ela, duas sementes dão a mesma pessoa com outro ruído; vazia, a semente sorteia também a pessoa |

### Duração e passo

| Campo | O que é | Limites |
|---|---|---|
| **Passo de tempo [ms]** | O passo de integração de todos os modelos e o intervalo em que os sinais são guardados. Menor é mais preciso e mais lento. O padrão é 0,05 ms | 0,0001 ms ou mais |
| **Duração [ms]** | Quanto tempo é simulado (e não quanto a execução demora) | Maior que 0; a duração dividida pelo passo não passa de 2.000.000 de passos (100.000 ms com o passo padrão) |

Um estímulo de nervo ativo cujo *Fim* fica depois do fim da simulação estende a duração, e a mensagem ao
salvar avisa.

## Estimulação

### Corrente injetada

Corrente aplicada direto nas células de um núcleo, sem passar por sinapses, como um eletrodo intracelular
em todas as células de um tipo. Uma linha por tipo de neurônio do núcleo escolhido (S, FR, FF, ou os tipos
de interneurônio).

| Campo | O que é |
|---|---|
| **Ativo** | Liga a corrente para aquele tipo |
| **Compartimento do neurônio** | Soma ou dendrito (nos motoneurônios; o interneurônio tem um só) |
| **Amplitude [nA]** | Uma corrente constante durante toda a simulação, no máximo 1000 nA |
| **Sinal modulante** e os campos dele | Um sinal somado à amplitude: nenhum, constante, rampa, aleatório, senoide, quadrada, trapézio ou triângulo, com Início, Fim, Pico [nA], Frequência, Atraso e Largura |

O seletor de núcleo marca com um ponto os núcleos que têm corrente ativa.

Com o sinal **aleatório**, o valor sorteado entre 0 e o Pico vale o passo inteiro. A corrente é então um ruído, e o efeito dele no potencial depende do passo de tempo: um passo com metade do
tamanho dá um ruído 1,4 vez mais fraco. Compare só simulações com o mesmo passo.

### Estimulação do nervo

Pulsos elétricos nos dois nervos do modelo. É como se produzem as ondas M e os reflexos H.

| Nervo | O que inerva |
|---|---|
| **PTN**, nervo tibial posterior | Sóleo e gastrocnêmios |
| **CPN**, nervo fibular comum | Tibial anterior |

| Campo | O que é |
|---|---|
| **Ativo** | Liga o estímulo naquele nervo |
| **Início [ms]**, **Fim [ms]** | A janela em que há pulsos. O primeiro pulso sai no Início |
| **Intensidade [mA]** | A amplitude de cada pulso |
| **Frequência [Hz]** | A taxa de repetição dos pulsos. Para um pulso só, use uma janela mais curta que o período |
| **Modulação** e **Largura** | Como a intensidade varia de um pulso para o outro: nenhum, constante, rampa, senoide, aleatório, trapézio, triângulo ou estocástico. Esta *Largura* é a da rampa, e não a do pulso |
| **Distância até a entrada na medula [m]** | Do eletrodo até a medula: com a velocidade de condução, decide a latência do reflexo H |
| **Distância até a placa motora [m]** | Do eletrodo até o músculo: decide a latência da onda M |
| **Ordem de recrutamento das unidades motoras** | Como o limiar dos axônios se ordena |

O bloco **Pulso e limiar do axônio** (novo no ReMoto 4) decide como cada axônio responde ao pulso:

| Campo | O que é |
|---|---|
| **Largura do pulso [ms]** | A duração de cada pulso; 1 ms no original |
| **Limiar do axônio** | *Por corrente (original)*: o axônio dispara quando a intensidade passa do limiar dele, qualquer que seja a largura. *Por carga, com vazamento*: o axônio integra o estímulo com uma constante de tempo e dispara quando a carga passa do limiar, o que dá a curva intensidade-duração; pulsos longos favorecem os axônios sensoriais. *Nó de Ranvier*: cada axônio tem um nó com os canais do modelo de axônio humano, de onde saem a curva intensidade-duração, a refratariedade, a supernormalidade e a acomodação |
| **Constante de tempo, axônios motores / sensoriais [ms]** | Só no limiar por carga. A cronaxia é a constante de tempo × ln 2 |
| **Passos de cada pulso** | Com o limiar por carga ou o nó de Ranvier. *Pelo tempo desde o início dele (original)*: um pulso que começa entre dois passos de tempo dura um passo a menos que o que começa num passo; assim, num trem cujo período não é um número inteiro de passos, como a 0,3 ou a 60 Hz, o primeiro pulso leva mais carga que a maioria dos outros, e uma resposta perto de um limiar muda ao longo do trem só por isso. *Os mesmos do primeiro pulso* e *Largura do pulso / passo de tempo* dão a todo pulso a mesma duração |
| **Flutuação do limiar** | O coeficiente de variação do limiar de cada axônio de um estímulo para o outro, em fração. Com 0, o original, o mesmo estímulo dispara sempre os mesmos axônios; acima de 0, cada axônio sorteia um limiar novo a cada pulso, e as unidades perto do limiar se alternam. Em nove axônios motores humanos foi de 0,0165 (Hales et al., 2004) |
| **Coeficiente de variação do limiar do axônio** e **da velocidade do axônio** | A dispersão entre os axônios, motores e sensoriais, em torno dos valores das telas *Motoneurônios* e *Fibras sensoriais* |
| **Temperatura dos nós [°C]** | Só com o limiar *Nó de Ranvier*, de 15 a 45, por nervo; mostra 36 °C, o valor do original, quando o cenário não tem nenhuma. As taxas e as condutâncias do nó a seguem com os Q10 do axônio humano. Com outro limiar não tem efeito e não é gravada |

O bloco **O membro** (novo no ReMoto 4) reúne o que depende da pessoa:

| Campo | O que é |
|---|---|
| **Temperatura da pele [°C]** | De 15 a 45. Mostra 32 °C quando o cenário não tem nenhuma: as velocidades das tabelas, tomadas como as de 32 °C. Cada axônio motor muda 1,1 m/s e cada aferente 1,7 m/s por grau |
| **Tamanho da pessoa em relação ao sujeito do cenário (1,70 m)** | Um fator acima de 0, que mostra 1,0, e multiplica uma vez, ao salvar, as duas distâncias de cada nervo, como o `Scenario.scale_nerves` do pyremoto: a altura da pessoa dividida por 1,70 m, 1,80/1,70 = 1,06 para uma pessoa de 1,80 m. Não é gravado, e a mensagem depois de salvar dá as distâncias novas |

O ReMoto declara o sujeito dos cenários com 1,70 m de altura. É uma convenção do ReMoto 4: a tese que dá as distâncias dos nervos (Cisi, 2007) não informa a altura do sujeito modelado.

## Estrutura

### Comandos descendentes

Os tratos que descem do cérebro e movem os núcleos. Cada trato é um conjunto de axônios independentes; cada
axônio dispara segundo um processo aleatório cuja taxa média o cenário comanda.

Cada trato tem um cartão. Os ligados vêm primeiro, abertos; um desligado ocupa uma linha, e **Ligar** o abre. O
cartão mostra só os campos que as escolhas feitas nele usam: a largura, por exemplo, aparece com uma rampa e não
com um comando constante. Um campo fora da vista guarda o valor quando o cenário é salvo. Um trato desligado
guarda os axônios e o processo, mas não a modulação. No alto do cartão fica a maior taxa que o comando pede a
cada axônio, em 100 ms, que acompanha o que se digita; ela fica vermelha acima de 100 disparos/s, mais do que se
sabe que um neurônio descendente sustenta. *Todos os parâmetros* tem os tratos lado a lado, com todos os campos.

O alto do cartão também diz de onde vêm os disparos do trato (novo no ReMoto 4.15): **Disparos gerados pelo
ReMoto**, pelo processo que os campos descrevem, ou **Disparos importados de um arquivo**. Os trens importados
substituem os disparos gerados naquele trato, e os outros tratos continuam com os deles. O cartão diz então quantos
trens o trato dispara, e os campos que não comandam mais os disparos dele ficam esmaecidos; eles guardam os valores
quando o cenário é salvo. **Retirar os trens importados** devolve o trato ao ReMoto: antes, avisa que os trens saem
do cenário e traz o link para baixá-los; **Retirar e salvar** então os retira e salva o cenário.

Abaixo dos cartões ficam *Salvar*, a importação de trens de um arquivo CSV e, no fim, as notas de cada campo.

<figure>
<img src="../img/tratos-pt.jpg" alt="O cartão de um trato com trens importados, na tela Comandos descendentes">
<figcaption><b>Figura 5.</b> <i>Comandos descendentes</i>, com um trato que dispara 400 trens importados: o cartão
diz de onde vêm os disparos, e os campos que não os comandam mais ficam esmaecidos.</figcaption>
</figure>

| Trato | Quem ele alcança |
|---|---|
| **CM_ext**, **CM_flex** | Corticomotor direto: os motoneurônios dos extensores (SOL, MG, LG) e do flexor (TA). Com o perfil calibrado do tornozelo, da versão 3 em diante, os axônios representam o comando descendente inteiro, e os nomes são Comando descendente do tríceps sural e do tibial anterior; onde cada músculo do tríceps sural tem um trato próprio, o nome é o do músculo, também nos tratos indiretos, e uma frase acima dos cartões avisa que o código entre parênteses não diz se o trato excita ou inibe |
| **ExcINs_ext**, **ExcINs_flex** | Indireto, por interneurônios excitatórios |
| **InhINs_ext**, **InhINs_flex** | Indireto, por interneurônios inibitórios |
| **Ruído sináptico** excitatório e inibitório | Uma entrada de fundo independente, excitatória ou inibitória, nos motoneurônios |

| Campo | O que é |
|---|---|
| **Ligar**, **Ligado** | Se o trato entra na simulação |
| **Axônios** | Quantos axônios o trato tem |
| **Distribuição** | Dos intervalos entre disparos de cada axônio: *Poisson* (irregular, CV 1), *Gama* (mais regular quanto maior a ordem) ou *Gaussiano* |
| **Média do ISI [ms]** | O intervalo médio entre disparos de cada axônio. A taxa em disparos/s é 1000 dividido por ele: 10 ms são 100 disparos/s, como diz a linha sob o campo |
| **Ordem do processo gama**, **Desvio padrão do ISI [ms]** | Um campo só, *Desvio padrão* em *Todos os parâmetros*. Na **gama**, a ordem do processo (o CV dos intervalos é 1/√ordem). Na gaussiana, o desvio-padrão do intervalo. A de Poisson não o usa |
| **Modulação** | Como o comando varia no tempo: qualquer um dos sinais descritos acima, incluindo AM e série |
| **Alvo** | O que o sinal modula: *ISI* (o Pico é somado à média do ISI, em ms) ou *taxa* (o Pico é somado à taxa, em disparos/s) |
| **Início, Fim, Pico, Frequência, Atraso, Largura, Frequência da modulante, Fator de modulação** | Os campos do sinal |
| **Modulação por série** (novo no ReMoto 4) | Os pontos, tempo [ms] e valor. Com o alvo *taxa* e a média do ISI em 0, o valor é a própria taxa: qualquer perfil de taxa |
| **Ordem do processo gama no tempo** (novo no ReMoto 4), em *Avançado* | Para um trato com processo gama, pares de um tempo [ms] e uma ordem, como `0 10; 2000 1`: cada ordem vale do seu tempo até o próximo, e o Std antes do primeiro. É o comando do ReMoto_AIDP, com ordem 10 nos primeiros 2 s. Vazio, a ordem do Std a simulação inteira |
| **Trens de disparo importados** (novo no ReMoto 4.6) | Um trato que recebeu trens feitos fora do ReMoto (`tractSpikeTrains`, gravado por **Trens de disparo de um arquivo CSV**, abaixo, ou pelo `Scenario.set_tract_trains` do pyremoto) dispara esses trens, um por axônio: a distribuição, a média do ISI, o desvio padrão e a modulação dele não chegam às sinapses, mas ainda definem os números que o gerador sorteia (mudá-los dá outra realização do resto da corrida, como outra semente daria), e os **Axônios** têm de continuar sendo o número de trens; para mudá-los, retire antes os trens. Em *Todos os parâmetros*, os trens são retirados por *Trens*: *Mantidos* ou *Retirados* |
| **Trens de disparo de um arquivo CSV** (novo no ReMoto 4.7), abaixo da tela | Dá ao trato escolhido os trens de um arquivo CSV e salva o cenário na hora. Um disparo por linha, `axônio,instante_ms`: os axônios contados a partir de 0, em qualquer ordem, e uma linha de cabeçalho permitida, pelas mesmas regras do `Scenario.set_tract_trains`, de modo que o mesmo arquivo dá os mesmos trens nos dois. O trato fica com tantos axônios quanto o maior axônio mais um, ou o número em *Axônios*, que guarda os axônios sem disparos no fim. Um arquivo que quebra uma regra é recusado com o número da linha, e o cenário fica como estava; um trato recebe no máximo 5.000 axônios e 1.000.000 de disparos. A página avisa quando os axônios do trato mudaram, quando há disparos depois do fim da simulação (eles não chegam às sinapses) e quando o trato não está ativo. *Baixar os trens de …* dá os trens de cada trato num arquivo assim, que importado de novo dá os mesmos trens |

Atenção ao sentido: com o alvo *ISI*, um Pico **negativo** diminui o intervalo e, portanto, **aumenta** a
taxa. Para comandar em disparos/s, use o alvo *taxa*.

O que cada trato faz chegar a cada célula (a força da sinapse, quantas células ele alcança) se decide em
*Sinapses - conexões*.

### Elementos neurais

Quais células existem, e quantas. Marque um tipo para que ele exista; o número é quantas células ele tem,
de 0 a 1000.

| Bloco | Tipos |
|---|---|
| **Motoneurônios**, por músculo (SOL, MG, LG, TA) | S (lento, resistente à fadiga), FR (rápido, resistente à fadiga), FF (rápido, fatigável) |
| **Aferentes sensoriais**, por músculo | Ia (do fuso: comprimento e velocidade), II (do fuso: comprimento), Ib (do órgão tendinoso: força) |
| **Interneurônios dos extensores** e **do flexor** | IaIn (inibição recíproca), IbIn (inibição Ib), RC (célula de Renshaw, inibição recorrente), gII (interneurônio do grupo II) |
| **Posição anatômica dos neurônios espinhais** | Onde cada núcleo começa e termina ao longo da medula, em mm |

Um tipo desmarcado, ou com quantidade zero, **não é construído**: não custa tempo nem memória, não produz
resultado, e tudo o que dependia dele perde essa entrada. Desmarcar é a forma de tirar uma via do circuito
(por exemplo, as células de Renshaw) para comparar com e sem ela.

Não há liga e desliga para os receptores: existe um fuso e um órgão tendinoso por músculo, e o que eles
alcançam são as fibras Ia, II e Ib daquele músculo. Sem nenhuma delas ativa, o receptor não aciona nada.

A posição anatômica só muda um resultado onde a distância conta: o *Decaimento com a distância* das
sinapses e os fatores de decaimento da alça de Renshaw.

### Sinapses - conexões

Todas as conexões do circuito. Escolha o **Núcleo alvo**; as sinapses que chegam a ele aparecem em cartões
pela célula de origem (tratos descendentes, aferentes sensoriais, interneurônios, ruído de fundo), uma
linha por tipo de sinapse, como *CM_ext → MN S (excitatória)* ou *IN RC → MN FF (inibitória)*. Um gráfico
no alto da tela mostra as conexões ativas.

| Campo | O que é |
|---|---|
| **Ativo** | Liga aquela via |
| **Compartimento** | Onde a sinapse chega no motoneurônio: dendrito ou soma |
| **Condutância máxima [nS]** | A força de cada sinapse |
| **Conectividade [%]** | A probabilidade de cada célula de origem se ligar a cada célula alvo: 30 % quer dizer que cada motoneurônio recebe, em média, 30 % dos axônios |
| **Atraso de transmissão [ms]** | O tempo entre o disparo pré-sináptico e o efeito na célula alvo |
| **Decaimento com a distância [mm²]** (novo no ReMoto 4) | Cada sinapse recebe o peso dec / (dec + d²), com d a distância entre as duas células ao longo da medula. 0 é sem decaimento |
| **Fator de decaimento da sinapse RC-MN** e **MN-RC** | O decaimento com a distância da alça de Renshaw, quando o campo acima é 0. Vale para todos os núcleos |

A parte **Inibição pré-sináptica dos terminais das aferentes** (novo no ReMoto 4) tem uma linha por tipo de
aferente (Ia, II, Ib) cujos terminais chegam aos motoneurônios do núcleo alvo:

| Campo | O que é |
|---|---|
| **Origem** | O grupo de neurônios cujos disparos inibem esses terminais: as aferentes de um músculo (*TA:Ia*), um trato descendente (*DT:CM_flex*) ou um grupo de interneurônios (*IN_flex:IaIn*). Com *nenhum*, o padrão, não há inibição |
| **Ganho** | De 0 a 1: a fração da liberação que um disparo de cada neurônio da origem tira; as inibições se somam até, no máximo, a liberação inteira |
| **Latência [ms]** | O tempo entre um disparo da origem e o efeito nos terminais |
| **Constante de tempo [ms]** | A rapidez com que a inibição decai |

Age só nos terminais sobre motoneurônios. A latência (5 ms) e a constante de tempo (100 ms) que a tela mostra
por padrão são valores de partida, não calibrados.

Os filtros **Célula de origem** e **Célula alvo** (ativas ou todas) reduzem a lista ao que existe no
cenário, ou mostram todas as vias que o modelo tem.

As vias que o modelo oferece são estas:

| Núcleo alvo | Origem | Efeito |
|---|---|---|
| **Motoneurônios** de um músculo | Tratos CM e ExcINs do mesmo lado | Excitatório |
| | Trato InhINs do mesmo lado | Inibitório |
| | Aferentes Ia do próprio músculo e dos sinergistas (SOL, MG e LG entre si) | Excitatório: o reflexo monossináptico |
| | Interneurônios do grupo II (gII) | Excitatório |
| | Interneurônios IaIn | Inibitório: a inibição recíproca |
| | Interneurônios IbIn | Inibitório: a inibição pelo órgão tendinoso |
| | Células de Renshaw (RC) | Inibitório: a inibição recorrente |
| | Ruído excitatório e inibitório | Entrada de fundo |
| **Interneurônios** de um lado | Tratos CM, ExcINs e InhINs do mesmo lado | Sobre os quatro tipos. As linhas para as células de Renshaw (desde a 4.4) vêm desligadas em todos os cenários públicos, e os valores delas são provisórios, ainda não validados |
| | Aferentes Ia do músculo **antagonista** → IaIn | Excitatório: é por aqui que o estímulo no nervo do antagonista inibe o músculo |
| | IaIn do lado oposto → IaIn | Inibitório: a inibição mútua entre os dois lados |
| | Aferentes Ib → IbIn | Excitatório |
| | Aferentes II e Ia → gII | Excitatório |
| | Motoneurônios (S, FR, FF) → RC | Excitatório: a entrada da alça de Renshaw |
| | Ruído excitatório e inibitório → RC | Entrada de fundo |

## Parâmetros

### Articulação

| Campo | O que é |
|---|---|
| **Modelo de articulação** | *Isométrica*: o tornozelo não se move. *Pêndulo invertido*: o corpo em pé, equilibrado sobre o tornozelo. *Tarefa de posição*: o pé livre, contra uma carga. *Ângulo imposto (perturbação)*: o tornozelo segue um sinal que você define |
| **Ângulo inicial do tornozelo [deg]** | De onde o tornozelo parte. 0° é o pé a 90° da perna; positivo é dorsiflexão, negativo é flexão plantar |
| **Ângulo do joelho [deg]** | Fixa a geometria dos gastrocnêmios, que cruzam o joelho. 0° é o joelho estendido. A geometria do MG e do LG só está definida para o joelho a 0° (e a 90°, na tarefa de posição e no pêndulo invertido): com outro valor, o comprimento e o torque deles ficam zerados |
| **Carga da tarefa de posição** | A fração do torque voluntário máximo (79 N·m) que o pedal opõe ao pé, de 0 a 1: 0,15 é 15 %. Só na tarefa de posição |
| **Ângulo imposto do tornozelo** | Com o ângulo imposto: o sinal, em graus, somado ao ângulo inicial (um estiramento em trapézio, uma senoide, uma série de pontos) |

Os fusos só veem o movimento com o modelo de músculo de Hill, que calcula o comprimento do fascículo; veja
*Músculos e EMG*.

### Condutâncias

Os canais dependentes de voltagem de cada tipo de neurônio, um núcleo e um tipo de cada vez: sódio (gNaM,
ativação, e gNaH, inativação), potássio rápido (gKN) e lento (gKQ), e a corrente de cálcio do dendrito
(gCaP). Para cada um: a **condutância máxima [mS/cm²]**, o **potencial de equilíbrio [mV]** (em relação ao
repouso), o **tempo até o pico [ms]** e os **valores de pico de alfa e de beta [1/ms]**, as taxas das
comportas.

O potássio lento é o que dá a pós-hiperpolarização e, com ela, a relação entre corrente e taxa de disparo.
A condutância de cálcio do dendrito é a da corrente persistente de entrada.

### Fibras sensoriais

Para cada músculo e cada tipo de fibra (Ia, Ib, II), com "de" e "até":

| Campo | O que é |
|---|---|
| **Limiar do axônio [mA]** | A intensidade de estímulo no nervo acima da qual a fibra dispara |
| **Velocidade de condução do axônio [m/s]** | Decide quando o disparo chega à medula |
| **Ordem gama** | A regularidade do disparo que o receptor comanda: o CV dos intervalos é 1/√ordem. 0 mantém as ordens do original (Ia 25, Ib 30, II 400) |
| **Fração perdida das fibras** (novo no ReMoto 4) | Um valor por tipo, de 0 (nenhuma, como no original) a 1: a fração das fibras contada da maior para baixo, as mais rápidas e as de limiar mais baixo, as primeiras que um pulso no nervo dispara. Uma fibra perdida não dispara nem pelo receptor nem pelo estímulo; as fibras que ficam são as mesmas que sem a perda. Para deixar as fibras mais lentas sem perdê-las, baixe a velocidade de condução do axônio delas |
| **Velocidades dos axônios de uma gaussiana truncada** (novo no ReMoto 4) | Para cada tipo, quatro números em m/s, a média, o desvio-padrão, o mínimo e o máximo (`62 3 55 70`): as velocidades das fibras são sorteadas dessa distribuição, como no ReMoto em Fortran, a mais lenta para a primeira fibra. Vazio, as velocidades de "de" a "até" |
| **Período refratário absoluto do axônio sensorial [ms]** | Um valor para todos os núcleos, de no mínimo 1 ms |

### Interneurônios

Para cada lado (extensores ou flexor) e cada tipo (IaIn, IbIn, RC, gII):

| Campo | O que é |
|---|---|
| **Limiar [mV]** ("de" e "até") | O limiar de disparo, da primeira à última célula do tipo |
| **Capacitância específica da membrana [μF/cm²]**, **Resistência específica [Ωcm²]**, **Área total [μm²]** | O interneurônio tem um compartimento só; estes três decidem como ele carrega |
| **Índice dos INs com sinais guardados** | Quais interneurônios têm potencial, condutâncias e corrente gravados para os gráficos. Por padrão, o primeiro de cada tipo |
| **Período refratário absoluto** de cada tipo [ms] | Um valor para todos os núcleos |
| **Taxa de disparo espontâneo das RCs**: média [Hz] e coeficiente de variação | O disparo de fundo das células de Renshaw |

### Motoneurônios

Para cada núcleo, tipo a tipo (S, FR, FF), com "de" e "até":

| Bloco | Campos |
|---|---|
| **Membrana** (novo no ReMoto 4) | **Modelo de membrana**: *Canais de pulso (original)*, o padrão, ou *Cinética contínua (Na persistente e Ca)*, que dá a corrente persistente de entrada, a biestabilidade e o disparo autossustentado. **Corrente persistente de cálcio**, com os canais de pulso: *Pouco abaixo do disparo, mantida (Elias et al., 2012)*, a de um cenário novo, ou *No limiar da tabela (original)*, a de um cenário salvo antes de a escolha existir. Com a original e o **Nível de neuromodulação** acima de 0, o resultado depende do passo de integração, e a tela avisa |
| **Parâmetros eletrotônicos gerais** | Resistência específica do dendrito e do soma [Ωcm²], limiar do soma [mV], limiar do canal de Ca⁺⁺ do dendrito [mV], limiar do axônio [mA], velocidade de condução do axônio [m/s], capacitância específica da membrana [µF/cm²], resistividade do citoplasma [Ωcm]; com a cinética contínua, a **condutância do sódio persistente do soma** [mS/cm²] (novo no ReMoto 4), que por padrão corre ao longo do núcleo, de 0,43 no primeiro motoneurônio a 0,67 no último, e o **potencial de ativação do potássio lento** [mV] (novo no ReMoto 4), o potencial, medido a partir do repouso, em que a taxa de abertura da condutância por trás da hiperpolarização pós-potencial é metade da máxima; 55 por padrão, e um valor menor a faz abrir em potenciais mais baixos |
| **Parâmetros geométricos** | Diâmetro e comprimento do soma e do dendrito [µm] |
| **Configuração adicional** | **Índice dos MNs com sinais guardados** (1) e (2): quais motoneurônios de cada tipo têm potencial, condutâncias e corrente gravados. Por padrão, o primeiro e o do meio |
| **Bloqueio de condução** (novo no ReMoto 4) | **Fração bloqueada do núcleo**, de 0 a 1: a fração dos axônios motores, a partir do mais lento, cujo disparo não chega ao músculo. É o bloqueio de condução das doenças desmielinizantes |
| **Perda de motoneurônios** (novo no ReMoto 4) | **Fração perdida do núcleo**, de 0 a 1: a fração dos motoneurônios, a partir do maior, que nunca disparam, nem no soma nem no axônio. Eles não fazem força nem EMG e não excitam células de Renshaw; os que ficam são os mesmos de sem a perda. **Fração reinervada das fibras dos motoneurônios perdidos**, de 0 a 1: a fração das fibras dos perdidos que as unidades que ficam adotam, todas na mesma proporção; o abalo e o MUAP de cada unidade que fica crescem pelo mesmo fator, e com 1 o núcleo recupera a força máxima do núcleo inteiro |
| **Modulação das correntes persistentes** (novo no ReMoto 4) | **Fator das correntes persistentes**, 0 ou mais, um valor para o núcleo: escala juntos o ganho da corrente de cálcio do dendrito (com o nível de neuromodulação de todos os núcleos) e, na cinética contínua, o sódio persistente do soma, como fazem a serotonina e a noradrenalina do tronco encefálico. 1, o padrão, as deixa como no original; 0 as desliga. Com a membrana de pulsos e o nível de neuromodulação em 0, como nos cenários do banco original, não muda nada |
| **Todos os núcleos** | Período refratário absoluto do soma e do axônio motor [ms]; coeficiente de variação do limiar do motoneurônio e do limiar do canal de cálcio; **Nível de neuromodulação**, de 0 a 1, que na cinética contínua é o ganho da corrente de cálcio do dendrito |
| **Velocidades dos axônios de uma gaussiana truncada** (novo no ReMoto 4) | Quatro números em m/s para o núcleo, a média, o desvio-padrão, o mínimo e o máximo (`52 6 40 64`): as velocidades dos axônios motores são sorteadas dessa distribuição, como o ReMoto em Fortran faz para as doenças desmielinizantes, a mais lenta para a primeira unidade. Vazio, as velocidades de "de" a "até" de cada tipo |

O limiar do axônio (em mA) é o que decide quais unidades um pulso no nervo excita direto; a velocidade de
condução decide a latência da onda M e é o parâmetro que a desmielinização altera.

### Músculos e EMG

O que cada disparo de motoneurônio produz no músculo. Um músculo de cada vez.

| Campo | O que é |
|---|---|
| **Modelo de músculo** | *Sistema de segunda ordem criticamente amortecido* (o padrão: cada disparo soma um abalo), *Modelo de Raikova-Aladjov* (abalo com subida e descida independentes), *Modelo do tipo Hill* (com comprimento, velocidade, tendão e penação) ou *Modelo de momentos distribuídos* (calcula a ativação, mas não a força) |
| **Modelo de MUAP** | A forma do potencial de ação da unidade motora: Hermite-Rodriguez |
| **Distribuição das unidades motoras numa secção do músculo** | Onde cada unidade fica: predefinida, aleatória ou linear. Decide a atenuação de cada potencial no EMG |
| **Pico do abalo [N]**, **Tempo até o pico do abalo [ms]** | A força e a rapidez do abalo isolado de cada tipo, "de" e "até" |
| **Razão tetania/abalo**, **Fator de saturação** | Quantas vezes a contração fundida excede o abalo, e a curva de saturação entre os dois |
| **Fator de escala do MUAP [mV]**, **Fator de duração do MUAP [ms]** | A amplitude e a largura do potencial de cada tipo de unidade |
| **Espessura média** de cada músculo e **da camada de pele [mm]** | A geometria do volume condutor |
| **Constante da atenuação da amplitude [mm]** e **do alargamento da duração do MUAP [1/mm]** | Quanto o potencial cai e se alarga com a profundidade da unidade |
| **Relação ruído/EMG** | O ruído branco somado ao EMG, antes do filtro: a média do seu valor absoluto sobre a do EMG |
| **Curvas do MUAP** (novo no ReMoto 4) | Uma escolha para o músculo: as do original ou as do ReMoto em Fortran, cujas duas curvas não são normalizadas pelo pico (cerca de 0,51 e 0,69 do fator de escala) e cuja curva, amplitude e duração são sorteadas para cada unidade. Muda o EMG e nenhum disparo ou força |

**A escolha do modelo de músculo decide o que os proprioceptores veem.** Só o modelo do tipo Hill calcula
o comprimento do fascículo, e por isso só com ele o fuso vê o movimento do tornozelo. Com os modelos de
abalo, o fuso não vê estiramento; e, se além disso o tornozelo é isométrico ou tem o ângulo imposto, o fuso
nem é integrado, e as aferentes Ia e II ficam no cenário sem disparar. Para estudar reflexo de estiramento
e realimentação pelo fuso, use o **modelo do tipo Hill**.

### Músculos e tendões

Os parâmetros do modelo de músculo que estiver em uso; os dos outros modelos aparecem esmaecidos.

| Modelo | Campos |
|---|---|
| Segunda ordem | Pico [N] e tempo até o pico [ms] do abalo, por tipo |
| Raikova-Aladjov | Os mesmos, mais o tempo de meia relaxação [ms]. O modelo do tipo Hill também os lê quando a ativação dele é a de Raikova-Aladjov |
| Tipo Hill | Comprimento ótimo [m], força máxima do músculo [N], massa [kg], coeficiente de viscosidade, coeficiente elástico do elemento paralelo, ângulo de penação [deg], comprimento frouxo do tendão [m], curvatura da região de pé do tendão [L0T], rigidez do tendão [F0/L0T], comprimento no início da região linear |
| Tipo Hill: ativação e aceleração (novo no ReMoto 4) | Uma de cada para o músculo. **Ativação**: o abalo de segunda ordem do original, ou o abalo de Raikova-Aladjov do ReMoto_AIDP, somado sobre os disparos e saturado. **Aceleração**: a do original, ou a do ReMoto_AIDP, que é a primeira dividida pelo cos² do ângulo de penação; o equilíbrio é o mesmo |

### Proprioceptores

| Bloco | Campos |
|---|---|
| **Fuso muscular** | **Modelo**: Mileusnic ou Prochazka. **Gama dinâmico** e **Gama estático [spikes/s]**: o comando fusimotor, que decide a sensibilidade do fuso à velocidade e ao comprimento. Os ganhos da atividade aferente primária (bag1; bag2 e chain) e da secundária. **Fibra chain**, no fuso de Mileusnic: *Não dá nada às aferentes (original)*, e então os ganhos de bag2 e chain só chegam à bag2, ou *Com os ganhos da bag2*, como na fonte: a taxa do grupo II quase dobra, e a Ia responde mais ao comprimento e ao comando estático. **Massa das fibras intrafusais**, no fuso de Mileusnic: *A da fonte (original)* ou *Sem massa*. A fonte a acrescentou depois do ajuste, para a estabilidade numérica; nos estiramentos rápidos de um reflexo ela faz a aceleração do músculo aumentar o disparo das aferentes Ia |
| **Comando fusimotor ao longo do tempo** | Um sinal somado ao gama dinâmico e outro ao estático (só no fuso de Mileusnic) |
| **Órgão tendinoso de Golgi** | Modelo de Crago: a força do músculo move o disparo das fibras Ib |

O fuso é integrado com o modelo de músculo de Hill, ou com qualquer modelo de músculo quando a articulação
é o pêndulo invertido ou a tarefa de posição.

### Sinapses - cinética

A cinética das sinapses que chegam a cada núcleo, uma linha por tipo de célula alvo e por sinal
(excitatória ou inibitória):

| Campo | O que é |
|---|---|
| **Transmissor [mM]** | A concentração de transmissor que um disparo libera |
| **Tempo até o pico [ms]** | Quanto dura o pulso de transmissor |
| **Taxa direta [1/ms]**, **Taxa inversa [1/ms]** | Com que rapidez os receptores ligam e soltam o transmissor: a subida e a queda da condutância |
| **Potencial de reversão [mV]** | Em relação ao repouso: positivo despolariza (excitatória), negativo hiperpolariza (inibitória) |

### Sinapses - dinâmica

A plasticidade de curto prazo de cada via, como *SOL → SOL (AF Ia-MN S)*:

| Campo | O que é |
|---|---|
| **Tipo** | *nenhum* (todo disparo tem a mesma condutância), *Depressora* ou *Facilitadora* |
| **Variação [%]** | Quanto a condutância cai (depressora) ou sobe (facilitadora) a cada disparo pré-sináptico |
| **Constante de tempo [ms]** | Com que rapidez ela volta ao valor de repouso |

É com uma sinapse Ia-motoneurônio depressora que se estuda a queda do reflexo H quando o estímulo se
repete (a depressão pós-ativação).
