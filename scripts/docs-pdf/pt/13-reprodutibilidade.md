# Reprodutibilidade

Uma simulação do ReMoto é determinística: três coisas bastam para refazê-la, número por número, em
qualquer computador. Este capítulo diz quais são, onde achá-las e o que escrever num relatório ou num
artigo para que outra pessoa possa refazer o seu resultado.

## As três coisas

| O quê | O que é | Onde está |
|---|---|---|
| **O cenário** | A configuração inteira: estrutura, parâmetros, duração e passo | O arquivo `.json` do cenário; em toda simulação, o `config.json` (na tela: *Configuração (JSON)*) |
| **A semente** | O número que inicia os sorteios | Na tela *Cenário* do editor; na proveniência da simulação; no `manifest.json` |
| **A versão do motor** | Qual versão dos modelos fez as contas | Na proveniência da simulação (*Versão do motor*); no `manifest.json` (`engineVersion`); em Python, `run.provenance()` |

Com as três iguais, o resultado é o mesmo **bit a bit**: no servidor público, na sua máquina ou num
cluster; no navegador, na linha de comando ou pelo Python; com qualquer número de threads; em Windows,
Linux ou macOS; em processadores x86-64 ou arm64.

## A versão do motor

A versão do motor é um nome como `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1-hfv1-wno1-one1`. Cada
sufixo marca uma mudança no que o motor calcula (uma correção, um modelo novo). Ela não é a versão do
programa (4.3.1, por exemplo): várias versões do programa podem ter o mesmo motor, e é o motor que decide
os números.

Duas regras:

- **Resultados de versões diferentes do motor não se comparam.** Se uma campanha começou com um motor,
  termine com ele, ou refaça tudo com o novo.
- **Para trabalho novo, use a versão mais recente.** Ela traz as correções; o registro de mudanças do
  projeto diz o que cada sufixo mudou e quanto isso mexe nos resultados.

## Uma simulação é uma amostra

O que a semente fixa é uma realização dos sorteios, e não "o" resultado do cenário. Um número tirado de
uma semente só não diz quanto ele mudaria com outra. Por isso:

- Para qualquer número que vá para um texto, rode **várias sementes** e relate a média, o desvio-padrão e
  quantas foram (lotes de repetições, `remoto sweep --seeds` ou um laço em Python).
- Para comparar duas condições, compare as distribuições entre sementes, e não uma simulação de cada.
- Guarde as sementes usadas: a regra do ReMoto é a semente do cenário mais 0, 1, 2...

## O passo de integração

O passo padrão, 0,05 ms, é o do ReMoto original. Antes de confiar numa medida nova (sobretudo com modelos
rápidos, como o nó de Ranvier, ou com medidas sensíveis ao instante dos disparos), confira se ela não muda
com um passo menor. A linha de comando faz isso sozinha:

```
remoto converge meu-cenario.json --window-ms 1000:5000
```

O comando roda o cenário com o passo dele, com a metade e com a quarta parte, e compara, para cada núcleo,
a força média, o número de disparos e o instante do primeiro disparo na janela. Antes, mede a variação
entre sementes no passo original, para separar o efeito do passo do efeito do sorteio, e no fim diz se o
resultado é estável dentro da tolerância (capítulo *Linha de comando e Python, passo a passo*).

## O que guardar

Para cada resultado que importa:

- o arquivo do **cenário** (`.json`), ou o `.zip` da simulação, que o contém;
- a **versão do motor** e as **sementes**;
- o **comando** ou o **script** que fez as simulações e as medidas, com as janelas de tempo;
- se couber, os próprios resultados (o `.zip` de cada simulação, ou o `sweep.csv`).

O `.zip` de uma simulação tem as três coisas dentro, e pode ser reaberto no navegador de qualquer servidor
do ReMoto com o *Importar…* de *Minhas simulações*.

## O que relatar num artigo

1. **O programa e a versão do motor:** "ReMoto, motor `remoto-legacy-…`", com o DOI do programa.
2. **O cenário:** o cenário público de que partiu (pelo código e pelo id, como *B1,
   legacy-h-reflex-m-wave*) e **cada alteração** feita nele, com o nome do campo e os valores. Melhor
   ainda: o arquivo `.json` como material suplementar.
3. **A duração simulada e o passo de integração.**
4. **As sementes:** quantas e quais.
5. **As medidas:** a saída, a função e a janela de tempo de cada uma (`mean(forca-SOL)` de 1 a 5 s), e o
   processamento do sinal (o filtro e o ruído do EMG; o filtro e a remoção de tendência da força).
6. **A estatística:** média, desvio-padrão e n entre as sementes; o teste usado.
7. **Os artigos dos modelos** que o cenário usa (capítulo *Os modelos*), além do artigo do simulador.

Como citar o programa e o artigo do simulador está no primeiro capítulo. O capítulo *Fora do navegador*,
na seção *O que guardar para alguém refazer*, explica o SHA-256 do cenário e por que a semente basta.
