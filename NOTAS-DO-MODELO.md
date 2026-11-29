# Notas do modelo

Contexto técnico para quem lê o código e os testes: o que o motor faz, o que foi medido sobre ele,
e o que é deliberado. Os testes do `remoto-core` apontam para cá quando o *porquê* de uma asserção
não cabe no Javadoc. Cada nota é verificável pelas ferramentas e pelos testes citados nela.

Isto não substitui a obra publicada, que está em [How to cite](README.md#how-to-cite). Onde o
modelo surpreende, a nota diz se é fidelidade ao ReMoto original ou consequência da modernização.

## 1. Reprodutibilidade bit a bit

**O mesmo cenário, com a mesma semente e a mesma versão do motor, dá o mesmo resultado byte a byte
em qualquer arquitetura.** Isso vale desde a migração de `Math` para `StrictMath` no núcleo.

Antes dela, não valia. A especificação da linguagem permite a `Math.pow` e `Math.exp` um erro de 1
a 2 ulp, com implementação livre por plataforma: a JVM usa intrínsecos da arquitetura, que
coincidiam entre Linux e Windows no x86-64 e divergiam no arm64. Medido no CI, com a suíte do motor
rodando nas três plataformas: 59/59 no Linux e no Windows, **50/59 no macOS arm64**. Divergiam seis
das configurações do banco antigo e as saídas completas de dois cenários — coerente com a causa,
porque 1 ulp só vira diferença de byte quando o erro acumula o bastante para mover um disparo de
passo.

A migração custou **11,8%** de tempo de simulação, medido antes da decisão, e exigiu **regerar
todas as referências de golden master num commit só**, porque `StrictMath` difere dos intrínsecos
em todas as plataformas, o Linux incluído. Depois dela, as três dão 59/59.

Consequência prática para quem mexe no motor: uma suíte vermelha depois de mudar código **não** é
ruído de plataforma. Regerar referências é mudança deliberada de bits e precisa do motivo escrito
no arquivo de referências, como está lá.

## 2. O passo de integração

O passo padrão é **0,05 ms**, com **Runge-Kutta de 4ª ordem** na membrana. É o valor da obra
publicada, e não convém mudá-lo sem reajustar o que foi publicado com ele.

A membrana tem erro local O(h⁴), e com τ de membrana em milissegundos o erro da EDO é ordens de
magnitude menor que os efeitos abaixo. **Baixar o passo "para integrar melhor" ataca a causa
errada.** O ReMoto é um sistema híbrido — equações contínuas mais eventos discretos de limiar — e a
sensibilidade ao passo vem da detecção de evento presa à grade, não do integrador. Três canais:

| canal | o que é | ordem |
|---|---|---|
| instante do disparo | o disparo era carimbado na fronteira do passo, não no cruzamento | O(h) |
| existência do disparo | um pico que cruza o limiar entre duas amostras não existe | categórico |
| portão refratário | `t − último > refratário` compara instantes já quantizados | O(h), composto |

O primeiro e o terceiro estão **corrigidos**: `Membrane.somaSpikeTime()` interpola o instante
dentro do passo. O efeito era mensurável e tinha sinal — com refratário de 5 ms e passo de
0,05 ms, 5 ÷ 0,05 dá 100 exatamente, o primeiro ponto elegível é o 101º, e o intervalo saía
**5,05 ms**, isto é 198,02 Hz em vez de 200. O segundo canal é decisão de modelagem, não correção
numérica: detectar pico sub-passo **cria disparos que o modelo original não tem**.

`StepConvergenceTest` prende o que é defeito — o **conjunto** de séries de saída não pode depender
do passo — e deliberadamente **não** prende tolerância sobre valores. Congelar um número de hoje
como limite trataria o estado atual como o certo.

Para medir um cenário, use `remoto converge <cenário>`: ele roda com o passo do arquivo, a metade e
a quarta parte, compara força média, contagem de disparos e instante do primeiro disparo, e devolve
0 quando estável e 3 quando sensível. Disparo que aparece ou desaparece é tratado como categórico,
sem tolerância. O comando aceita `--seeds` porque **parte da variação entre passos é realização do
sorteio, não discretização**: com uma realização fixa, a convergência é de ordem ≈ 1 e o erro em
0,05 ms fica por volta de 0,15%. Comparar dois passos com uma execução de cada mede as duas coisas
somadas, e a dispersão entre sementes é da mesma ordem da diferença entre passos.

## 3. Os 45 cenários públicos e as configurações do banco antigo

São conjuntos **diferentes**, e a diferença é grande. `LegacyEngineTest` roda as configurações
exportadas do banco legado; `PublicScenariosTest` roda os 45 cenários públicos, que são os que as
pessoas abrem na interface. Dois exemplos medidos:

| cenário | banco antigo | público | causa |
|---|---|---|---|
| 24 | **zero** disparos, em qualquer duração | **92.074** disparos no sóleo em 30 s | `DISTRIBUTION` de `Gm` para `P` |
| 42 | **1** disparo em 5 s | **21.322** | `DISTRIBUTION` de `Gm` para `P` |

A causa está na seção 4 desta nota: no banco, o trato descendente usa um processo gama cuja ordem
nunca foi gravada, e não dispara. Por isso a nota no arquivo de referências do golden master, sobre
nada disparar no cenário 24, **não é efeito da duração curta**: aquela configuração não dispara em
duração nenhuma.

Quem for mexer em recrutamento, força ou conectividade deve conferir nos **dois** conjuntos: um
cenário público pode estar ativo onde a configuração do banco está muda.

## 4. O processo gama do comando descendente

`NEURON_TYPE.DISTRIBUTION = 'Gm'` escolhe intervalos gama para o trato, e a **ordem** do processo é
um parâmetro separado. No banco antigo ela nunca foi gravada: as linhas `Gm` têm todas `STD = 0`.
O ReMoto 4 grava, no mapa `legacy.settings.tractStd`, uma entrada por trato, que o montador aplica
por cima da tabela. A coluna `STD` continua 0 nos arquivos porque a gravação só escreve a entrada
quando o valor difere de zero — **quem for procurar a ordem tem de olhar o mapa, não a coluna.**

**Ordem 0 deixa o trato mudo, sem erro nenhum.** O limiar é `Draws.gamma(1/ordem, ordem)`, que
multiplica `ordem` sorteios uniformes e devolve `−(1/ordem)·log(produto)`. Com ordem 0 o laço não
roda, o produto fica 1, o logaritmo dá 0, e o resultado é `−Infinity · 0 = NaN`; como
`yInt >= NaN` é sempre falso, o trato anota o disparo inicial do `reset()` e não dispara mais.
Medido: um trato de 400 fibras soma exatamente 400 disparos numa corrida inteira, o pool fica em
silêncio, e a simulação completa e reporta sucesso. Com ordem entre 0 e 1 o limiar sai exatamente 0
e o trato dispara **a cada passo**.

Isto é fidelidade ao original, que faz a mesma conta com o mesmo resultado, e é o estado das
configurações do banco. Os 45 cenários públicos escapam porque as conversões trouxeram a ordem
explícita. `TractSpikeGeneratorTest` prende os dois comportamentos para que não sejam descobertos
outra vez por acidente.

**A ordem não é constante do modelo: é função do nível de força.** Na literatura do grupo ela vai
de 7 em 10% da contração voluntária máxima a 2 em 80%, com 5 em 20% e 4 entre 30 e 50%; a própria
CVM usa ordem 1, que é o caso exponencial, equivalente a Poisson. O coeficiente de variação dos
intervalos de um processo gama de ordem *k* é `1/√k`, e é por isso que a ordem **cai** quando a
força sobe. O gerador entrega esse CV, medido para as ordens de 1 a 25.

## 5. Os aferentes

As fibras aferentes disparam por um processo gama sobre a taxa do receptor, com ordens declaradas
de **25** para a Ia, **30** para a Ib e **400** para o grupo II.

Duas notas sobre o que o código faz com isso, as duas fiéis ao original:

- **A ordem 400 do grupo II vale só no primeiro intervalo.** O `reset()` sorteia o limiar inicial
  com a ordem do tipo, mas o sorteio seguinte, depois de cada disparo, usa a ordem da Ia para o
  grupo II também. Como uma simulação roda milhares de intervalos, a constante é inerte na
  prática: as fibras do grupo II ficam tão irregulares quanto as Ia (CV 0,20) em vez de quatro
  vezes mais regulares (CV 0,05).
- **A taxa recebe um sorteio gaussiano a cada passo.** A equação publicada soma à taxa do receptor
  uma taxa de disparo inicial por fibra; o código sorteia esse termo de novo em cada passo, de uma
  gaussiana de média 5 Hz e desvio 0,5 Hz. O efeito medido na irregularidade é pequeno diante da
  variabilidade do limiar gama, mas o termo é por passo e não por fibra.

Nenhum dos 45 cenários sobrescreve a ordem dos aferentes; a configuração `afferentGammaOrder`
existe e está vazia em todos.

## 6. O fuso neuromuscular

O modelo de Mileusnic é o padrão, e **está fiel à fonte**: reproduz, em malha aberta, a figura de
validação do artigo original.

**O que foi medido.** Com estiramento triangular *imposto* de 0,90 a 1,08 L0 a ±0,18 L0/s, em fuso
isolado e sem realimentação aferente, a taxa da fibra Ia (pps, na fase de encurtamento, ignorando
os 50 ms do canto do triângulo):

| condição | pico alongando | média encurtando | mínimo encurtando |
|---|---|---|---|
| sem acionamento fusimotor | 27,76 | 0,86 | 0,00 |
| só dinâmico, 35 pps | 47,25 | 0,54 | 0,00 |
| só dinâmico, 70 pps | 71,76 | 0,21 | 0,00 |
| só dinâmico, 200 pps | 97,36 | 0,38 | 0,00 |
| só estático, 35 pps | 28,44 | 4,09 | 0,00 |
| só estático, 70 pps | 30,11 | 12,08 | 7,78 |
| só estático, 200 pps | 35,96 | 20,53 | 16,11 |

Os três critérios do artigo se verificam: **sem acionamento estático a atividade cessa no
encurtamento** — o mecanismo é a viscosidade da fibra bag1, que deixa a zona de transdução frouxa;
**com acionamento estático a atividade é mantida** e não chega a zero; e o **pico fica em torno de
100 pps**, que é a faixa em que a validação do artigo foi feita.

**A consequência prática.** Quando um cenário de **malha fechada** produz saída de fuso muito acima
disso — centenas ou mais de mil hertz —, o modelo não é o que mudou. Três fatos da formulação
bastam para explicá-lo, e nenhum é erro de código:

- o termo de velocidade `|v|^0,3` tem **derivada infinita em zero**;
- dentro de uma fase nominal de encurtamento a malha reflexa faz a velocidade **cruzar zero**
  muitas vezes, de forma que o fuso responde a alongamento real, repetidamente, numa janela
  rotulada de encurtamento;
- a equação de saída do aferente primário é linear no estiramento sensorial e **não tem teto**.

Toda a validação publicada foi com cinemática imposta e suave, em fuso isolado. Um cenário de malha
fechada opera o modelo fora dessa faixa, e é aí que a saída infla. Duas coisas a mais que convém
saber: os ganhos foram ajustados para casar **taxas médias** humanas, não transientes; e a faixa de
recrutamento dos aferentes foi desenhada para taxas da ordem de dezenas de hertz, de forma que uma
saída muito acima disso põe as fibras fora da faixa para que a conversão taxa → disparo foi
parametrizada — o efeito observável é sincronia entre fibras.

`SpindleShorteningPauseTest` prende a reprodução da figura, com a tabela acima e o critério do
artigo; `SpindleResponseTest` prende o comportamento dentro dos cenários. Juntos, separam as duas
perguntas que se confundem facilmente: se o modelo do fuso está errado, e se o **regime em que ele
é operado** está fora da faixa validada. Pelo que está medido, a segunda.

## 7. O músculo e a unidade motora

**Força-comprimento** é um sino com pico exato em 1,0 no comprimento ótimo, e a curva das fibras
rápidas é mais larga que a das lentas.

**Força-velocidade** vale exatamente 1,0 na isometria, cai monotonicamente no encurtamento, e
**passa de 1** no alongamento, chegando a cerca de 1,58 nas lentas e 1,45 nas rápidas — a
potenciação excêntrica, que a literatura põe entre 1,4 e 1,8 vezes a isométrica.

**A procedência das constantes está verificada por execução.** Dezenove das vinte constantes da
força-velocidade e da força-comprimento são as da tabela de parâmetros humanos da fonte publicada,
e as dezenove batem exatamente: `Vmax` −7,88 e −9,15; `cv0` 5,88 e −5,70; `cv1` 0 e 9,18; `av0`,
`av1`, `av2` iguais a −4,70, 8,41, −5,34 e a −1,53, 0, 0; `bv` 0,35; e ω, β, ρ iguais a 1,12, 2,30,
1,62 e a 0,75, 1,55, 2,12. A forma das equações também é a publicada, literalmente. A vigésima,
o `bv` das fibras rápidas, **não é tabelada na fonte** — o bloco da fibra lenta tem quatro
parâmetros e o da rápida tem três, e a fonte indica obter esse valor por escalonamento ou pelo
pacote de software que a acompanha. O valor em uso, 0,69, é herdado da versão anterior do
simulador, e de onde ele veio não se decide com o que está verificado.

**A relação força-velocidade não é limitada em zero.** Além de `MAXIMUM_VELOCITY` ela devolve força
**negativa**, com cruzamento exatamente em −7,88 L0/s nas lentas e −9,15 nas rápidas, que são os
valores das constantes. **Isso não é desvio da fonte, e o motivo está nela:** o ajuste publicado foi
feito sobre dados de velocidades de encurtamento *lentas a moderadas*, não foi restringido por um
`Vmax` realista, e os autores **fixaram o `Vmax` à mão** num valor plausível justamente porque o
ajuste livre o punha em lugar implausível — registrando que a mudança teve efeito desprezível
dentro da faixa ajustada. O `Vmax`, portanto, é **um cruzamento extrapolado e não um valor medido**,
e a região além dele está fora do ajuste por construção. A força negativa ali é a aritmética de uma
função racional continuada depois da sua raiz, não uma afirmação do modelo.

As velocidades que os cenários exercitam ficam em ±1 L0/s, quase uma ordem de grandeza abaixo do
limite: é borda, não defeito corrente. `MuscleMechanicsTest` prende a tabela de constantes e o
comportamento; se alguém limitar a força em zero, a asserção falha de propósito, para que a mudança
seja conversada. Há precedente na própria fonte para limitar: ela mexeu no `Vmax` exatamente porque
o que acontece na ponta extrapolada deve ser plausível, e mediu que isso não altera a faixa útil.

**A constante de saturação `b` de cada unidade é calibrada contra a relação twitch-tétano:**
`tanh(b/2) = 1/twTet`. O critério vem da parametrização publicada — `b` é escolhido para que um
abalo isolado valha exatamente `gpeak` — e vale nos pares publicados com erro máximo de 0,183%. Sem
essa calibração a tabela de forças mente: `twTet` deixa de ser a razão tetania/abalo e vira só um
fator de escala.

## 8. Eventos sinápticos coincidentes

A agregação de condutância sináptica segue o esquema de Lytton, com somas acumuladas por grupo. Dois
ou mais eventos **no mesmo passo de integração** perdiam carga, porque a soma era atualizada como se
fosse um evento só. Corrigido: a contribuição de cada evento entra pelo número de eventos daquele
passo.

O efeito na rede não é pequeno. Medido em quatro sementes, a força no passo padrão subiu cerca de
**17%**, e o viés de passo descrito na seção 2 deixou de ter direção — de oito incrementos
positivos em oito, para zero em oito. A correção **mudou referências do motor e dos cenários
públicos**, regeradas num commit só com o motivo escrito no arquivo de referências.
`SynapseCoincidenceTest` prende o comportamento corrigido.
