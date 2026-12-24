# Linha de comando e Python, passo a passo

Este capítulo leva quem nunca rodou o ReMoto fora do navegador do zero até um script que roda simulações
e lê os resultados, explicando cada passo, e traz a referência de todas as opções da linha de comando. O
capítulo seguinte, *Fora do navegador*, vai mais fundo no uso de cada comando; *Receitas de análise em
Python* mostra como tirar medidas e figuras dos resultados.

## Por que sair do navegador

O simulador no navegador roda uma simulação de cada vez, numa fila compartilhada, com limite de
duração. Fora dele, o mesmo arquivo de cenário roda na sua máquina, sem fila nem limite além da
memória e do disco, e dá os mesmos números, bit a bit. Há três maneiras, e elas se combinam:

| Caminho | O que é | Quando usar |
|---|---|---|
| **Linha de comando** (`remoto`) | Um programa Java, um único arquivo `remoto-cli.jar`, rodado num terminal | Simulações longas, varreduras de um parâmetro, repetições com várias sementes, scripts de shell e clusters |
| **Python** (`pyremoto`) | Um pacote Python que edita cenários, chama a linha de comando e lê os resultados como arrays do numpy | Análise, gráficos, calibração, exportar para Neo e NWB |
| **API REST** | Pedidos HTTP a um servidor do ReMoto | Integrar com outra linguagem ou usar a máquina de um servidor |

O pacote Python **não tem um segundo motor**: para simular, ele chama o mesmo `remoto-cli.jar`, que vem
dentro dele, assim como o Java. Quem só vai usar Python pode ir direto para *Python: instalar o pyremoto*;
as duas seções seguintes são para a linha de comando.

## O que instalar

| Programa | Para quê | Como conferir |
|---|---|---|
| **Git** | Baixar o código | `git --version` |
| **JDK 25** (Java 25 ou mais novo; por exemplo, o Eclipse Temurin de adoptium.net) | Compilar e rodar a linha de comando | `java -version` deve dizer 25 ou mais |
| **Python 3.10** ou mais novo (opcional) | O pacote `pyremoto` | `python --version` |

Não é preciso instalar o Maven: o repositório traz o *wrapper* (`mvnw`, e `mvnw.cmd` no Windows), que
baixa a versão certa na primeira vez. Se `java -version` mostrar uma versão antiga, o terminal está
achando outro Java: ajuste a variável `JAVA_HOME` para a pasta do JDK 25 e ponha `JAVA_HOME/bin` no começo
do `PATH`.

Os comandos deste capítulo aparecem para dois terminais: o **bash** (Linux, macOS e o Git Bash do Windows)
e o **PowerShell** (o terminal padrão do Windows). Quando só uma forma aparece, ela serve aos dois.

## Compilar a linha de comando

```
git clone https://github.com/remoto-simulator/remoto.git
cd remoto
```

Depois, no bash:

```
./mvnw -pl remoto-cli -am package -DskipTests
```

ou no PowerShell (o `.\` é obrigatório: o PowerShell não roda programas da pasta atual sem ele):

```
.\mvnw -pl remoto-cli -am package -DskipTests
```

O que cada parte diz: `-pl remoto-cli` compila o módulo da linha de comando; `-am` compila também os
módulos de que ele depende (o motor); `package` gera o JAR; `-DskipTests` pula os testes, que levam muito
mais tempo que a compilação. A primeira vez baixa o Maven e as bibliotecas e demora alguns minutos; as
seguintes, menos de um minuto. O resultado é **`remoto-cli/target/remoto-cli.jar`**, um arquivo só, que
pode ser copiado para qualquer máquina com Java 25 (um servidor, um nó de cluster) sem o resto do
repositório.

Confira:

```
java -jar remoto-cli/target/remoto-cli.jar --version
```

A primeira linha é a versão do código; a segunda, a **versão do motor** (`remoto-legacy-2b5-…`). Dois
resultados só se comparam número por número quando a versão do motor é a mesma.

### Um atalho: o comando `remoto`

Escrever `java -jar remoto-cli/target/remoto-cli.jar` toda vez cansa. O resto do capítulo escreve
`remoto` no lugar disso. Para o atalho funcionar, crie-o com o caminho completo do JAR na sua máquina.

No bash, acrescente esta linha ao `~/.bashrc` (ou ao `~/.zshrc` no macOS) e abra um terminal novo:

```
alias remoto='java -jar ~/remoto/remoto-cli/target/remoto-cli.jar'
```

No PowerShell, abra o seu perfil com `notepad $PROFILE` (crie o arquivo se o Bloco de Notas perguntar),
cole a função abaixo e abra um terminal novo:

```
function remoto {
  $OFS = ','
  $a = @($args | ForEach-Object { if ($_ -is [array]) { "$_" } else { $_ } })
  java -jar C:\remoto\remoto-cli\target\remoto-cli.jar @a
}
```

A função é mais longa que um simples apelido por causa das vírgulas: o PowerShell lê `--values 5,15,30`
como uma lista de três itens e passaria ao Java três argumentos soltos. A função junta de novo o que tinha
vírgulas. Se o PowerShell recusar o perfil por causa da política de execução de scripts, rode
`Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` uma vez.

## A primeira simulação

Da pasta do repositório (onde está a pasta `scenarios/`, com os cenários públicos):

```
remoto run scenarios/legacy-soleus-contraction.json --duration-ms 300 -o resultados/soleus
```

Em palavras: rode (`run`) o cenário da contração do sóleo, por 300 ms de tempo simulado
(`--duration-ms 300`, no lugar da duração gravada no cenário), e grave tudo na pasta `resultados/soleus`
(`-o`, de *output*). A pasta tem de ser nova ou estar vazia; se já tiver arquivos, o comando para e diz
isso, para que duas simulações nunca se misturem.

Enquanto roda, o terminal mostra o progresso de 10 em 10 % e, no fim, o caminho completo da pasta:

```
    0%
   10%
   ...
  100%
C:\remoto\resultados\soleus
```

Na máquina em que este texto foi escrito (Windows 11, todas as threads), estes 300 ms simulados
levaram cerca de 10 s, contando a partida do Java. O tempo cresce na proporção da duração simulada e do
número de neurônios do cenário.

### O que ficou na pasta

```
resultados/soleus/
  manifest.json      a semente, a versão do motor, o hash do cenário, o estado (DONE, CANCELED, FAILED)
  config.json        o cenário exatamente como rodou, com --seed e --duration-ms aplicados
  results/
    catalogo.csv.gz  o que é cada saída: tipo, núcleo, grandeza, unidade, descrição em inglês
    forca-SOL.csv.gz       a força do sóleo, em N
    disparos-SOL.csv.gz    os instantes dos disparos dos motoneurônios
    emg-SOL.csv.gz         o EMG filtrado, em mV
    ...              (nesta simulação, 47 saídas além do catálogo)
```

Cada saída é um CSV compactado com gzip. O Excel, o LibreOffice, o R e o pandas o abrem depois de
descompactar (no bash, `gzip -dc arquivo.csv.gz > arquivo.csv`; no Windows, o 7-Zip). Há três formas de
saída:

| Tipo | Colunas | Exemplo |
|---|---|---|
| **série** | `t_ms` e o valor, com a unidade no cabeçalho (`valor[N]`); uma linha por passo de integração | `forca-SOL`, `emg-SOL`, `torque`, `articulacao-angulo` |
| **disparos** | `t_ms` e `unidade` (o número do neurônio); uma linha por disparo | `disparos-SOL`, `disparos-SOL-Ia` |
| **tabela** | as propriedades de cada neurônio, ou os sinais de um neurônio guardado | `tabela-motoneuronios-SOL`, `sinais-SOL-S-1` |

Para saber o que é cada saída, leia o `catalogo.csv.gz`; com o Python instalado (adiante), `python -m pyremoto info
resultados/soleus` lista tudo de uma vez.

## Como se lê um comando

Todo comando tem a mesma forma:

```
remoto <comando> <arquivo do cenário> [opções]
```

- O **comando** é um de sete: `run`, `sweep`, `converge`, `validate`, `emg-noise`, `threshold-tracking` e
  `export-legacy`.
- As **opções** começam com `--` (ou `-` na forma curta, como `-o`). O valor vem depois de um espaço ou
  de um `=`: `--seed 3` e `--seed=3` são iguais. A ordem das opções não importa.
- Um valor com espaços, parênteses ou aspas vai **entre aspas**: `--measure "H=p2p(emg-SOL,25,55)"`.
- Um comando longo pode ser quebrado em várias linhas: com `\` no fim da linha, no bash; com o acento
  grave `` ` ``, no PowerShell. Ou escreva tudo numa linha.
- `remoto --help` lista os comandos, e `remoto <comando> --help` explica todas as opções de um deles.

A ajuda e as mensagens dos comandos são em inglês; os nomes das saídas, em português (`forca`,
`disparos`). Num pipe ou redirecionadas para um arquivo, as mensagens saem em UTF-8; um console antigo do
Windows pode mostrar errado um símbolo como µ, o que não afeta os arquivos gravados.

## Referência dos comandos

### remoto run — uma simulação

| Opção | O que faz | Padrão |
|---|---|---|
| `<arquivo>` | o cenário, um arquivo JSON | obrigatório |
| `-o`, `--out` | a pasta dos resultados, nova ou vazia | `./resultados/<id>` |
| `--duration-ms` | a duração simulada, em ms, no lugar da do cenário | a do cenário |
| `--seed` | a semente dos sorteios, no lugar da do cenário | a do cenário |
| `--threads` | quantas threads o motor usa; o resultado é o mesmo com qualquer valor | todos os núcleos |

Se a duração pedida passa do fim do último comando do cenário (o trato descendente, o estímulo), o
comando avisa: depois desse instante nada mais age sobre o sistema. Para estender a tarefa, aumente
também o fim do comando no cenário.

### remoto sweep — uma varredura

Roda o cenário uma vez para cada valor de um parâmetro e grava, em `sweep.csv`, uma linha por valor com
as medidas pedidas. Há duas maneiras de dizer o que variar e o que medir.

**Os protocolos prontos** (`--protocol`):

| Protocolo | O que varia | O que mede | Opções próprias (padrão) |
|---|---|---|---|
| `hm` | a intensidade do estímulo do nervo, em mA | o pico a pico do EMG e quantos motoneurônios dispararam nas janelas da onda M e do reflexo H | `--nerve` (PTN), `--muscle` (SOL), `--m-window` (2:20), `--h-window` (20:50) |
| `ct` | o intervalo condicionamento-teste, em ms | o mesmo do `hm`, em janelas presas ao pulso teste | `--nerve` (PTN), `--cond-nerve` (CPN), `--cond-peak` (a do cenário), `--muscle`, `--m-window`, `--h-window` |
| `force` | o intervalo médio dos disparos de um trato descendente, em ms | a média, o desvio-padrão e o coeficiente de variação da força, e quantos motoneurônios dispararam | `--tract` (CM_ext), `--muscle` (SOL), `--from` (metade da simulação), `--to` (o fim) |

**Ou qualquer parâmetro** (`--param`), com as medidas que você escreve (`--measure`). O parâmetro é um de:

| Forma | Exemplo | O que muda |
|---|---|---|
| `TABELA:CHAVE=VALOR[,CHAVE=VALOR]:COLUNA` | `NERVE:CD_NERVE=PTN:PEAK` | uma célula das tabelas do cenário (aqui, a intensidade do nervo PTN) |
| `settings.caminho` | `settings.nerveStimulus.PTN.pulseWidth` | um valor dos *settings* do cenário |
| `seed` | `--param seed --range 1:20:1` | a semente: repetições do mesmo cenário |
| `durationMs` | `--param durationMs --values 500,1000` | a duração |

Os valores vêm de `--values 5,10,20` (uma lista) ou de `--range 5:40:1` (de 5 a 40, de 1 em 1).

Cada **medida** é `[nome=]função(saída[,de,até])`: a função, o nome da saída (o nome do arquivo sem
`.csv.gz`) e, opcionalmente, uma janela em ms. O nome antes do `=` vira o cabeçalho da coluna.

| Função | Aplica-se a | O que dá |
|---|---|---|
| `mean`, `sd`, `cv` | séries | a média, o desvio-padrão e o coeficiente de variação na janela |
| `max`, `min`, `p2p` | séries | o máximo, o mínimo e o pico a pico |
| `latency`, `duration` | séries | do estímulo ao início de uma resposta evocada, e daí ao fim da primeira fase dela (ms); o quarto argumento é o instante do estímulo |
| `amp`, `area` | séries | da linha de base ao pico da primeira fase de uma resposta evocada, e a área dessa fase (a unidade da série, e ela vezes ms); o mesmo quarto argumento |
| `count` | disparos | quantos disparos houve na janela |
| `units` | disparos | quantos neurônios dispararam ao menos uma vez |
| `rate` | disparos | a taxa de disparo de cada unidade (Hz); o número é a mediana entre as unidades |
| `isicv` | disparos | o coeficiente de variação dos intervalos entre disparos, unidade por unidade |
| `cv2` | disparos | o CV2 dos intervalos, unidade por unidade |
| `rate_mean`, `rate_sd` (e o mesmo para `isicv` e `cv2`) | disparos | a média e o desvio-padrão entre as unidades, no lugar da mediana |
| `rate_coverage` (e `isicv_`, `cv2_`) | disparos | a cobertura, em %, de uma distribuição registrada, dada com `--reference` |
| `coherence` | disparos, de um núcleo ou de dois | a coerência média, numa faixa de frequência, entre os trens de disparo de dois grupos de unidades: `coherence(disparos-TA,2000,32000,1,5,12)`, de 1 a 5 Hz, entre dois grupos de 12 unidades; com `disparos-SOL+disparos-MG`, um grupo de cada núcleo. A janela tem 2 s ou mais, e sem o último argumento cada grupo tem metade das unidades que disparam |

`rate`, `isicv` e `cv2` só contam a unidade com três intervalos ou mais, e aceitam um quarto argumento, o
maior intervalo que conta, em ms (acima dele é pausa): `cv2(disparos-SOL,2000,5000,300)`. Uma medida que
não existe numa simulação (nenhuma unidade disparou com regularidade) fica em branco, nunca zero.

Outras opções do `sweep`:

| Opção | O que faz | Padrão |
|---|---|---|
| `-o`, `--out` | a pasta onde ficam `sweep.csv` e o resto | `./varredura` |
| `--seeds N` | roda cada valor com N sementes (a do cenário, mais 1, mais 2...) e grava também `sweep-summary.csv`, com n, média, desvio-padrão, erro-padrão e intervalo de confiança de 95 % de cada medida | sem repetição |
| `--design ARQUIVO.csv` | um plano no lugar de um parâmetro: uma linha por simulação, uma coluna por parâmetro (o endereço de `--param` no cabeçalho, entre aspas quando tem vírgulas) e a coluna `seed`, opcional; cada linha roda como o cenário dela rodaria sozinho, e `sweep.csv` traz os parâmetros como o plano os escreve, a semente, o motor (`engineVersion`) e as medidas; com `--keep-runs`, a `run-k/` tem o `manifest.json` e o `config.json` de uma simulação. Uma coluna traz um número (não um texto, uma série ou uma linha nova). Não combina com `--protocol`, `--param`, `--values`, `--range` nem `--seeds` | — |
| `--keep-runs` | guarda também a pasta completa de cada simulação (`run-1/`, `run-2/`...) | não guarda |
| `--reference GRANDEZA=ARQUIVO[:COLUNA]` | a distribuição registrada das medidas `_coverage` | — |
| `--seed`, `--duration-ms`, `--threads` | como no `run` | os do cenário |

As simulações de uma varredura rodam uma depois da outra: o tempo total é o de uma vezes o número de
valores (vezes N, com `--seeds N`).

### remoto converge — o passo de integração importa?

Roda o cenário com o passo do arquivo, com a metade e com a quarta parte, e compara, para cada núcleo, a
força média, o número de disparos e o instante do primeiro disparo. Antes, mede o **piso de ruído**: a
variação entre sementes no passo mais grosso, porque mudar o passo também muda os sorteios. Diferença
abaixo do piso é sorteio, não passo.

| Opção | O que faz | Padrão |
|---|---|---|
| `--refinements` | quantos passos comparar, cada um a metade do anterior | 3 |
| `--tolerance` | a variação aceita entre dois passos, em % | 1 |
| `--seeds` | quantas sementes medem o piso de ruído (1 desliga) | 3 |
| `--window-ms INÍCIO:FIM` | a janela comparada, em ms (`2000:` vai até o fim) | da primeira entrada com janela do cenário até o fim |
| `--seed`, `--duration-ms`, `--threads` | como no `run` | os do cenário |

Cada metade do passo dobra o tempo: três passos custam sete simulações, mais as do piso.

### remoto validate — conferir antes de rodar

`remoto validate a.json b.json ...` diz, de cada arquivo, `ok` ou `invalid` com os erros. É o teste
barato antes de gastar horas de máquina num cenário editado à mão.

### remoto emg-noise — o ruído de um registro real

Lê um registro de EMG (texto ou CSV, uma amostra por linha) e mede o ruído nos trechos de repouso, dando
os níveis que a tela de EMG do simulador aceita. Opções: `--fs` (a frequência de amostragem, em Hz,
obrigatória), `--column` (a coluna do sinal, a partir de 1; padrão, a última), `--unit` (uV, mV ou V;
padrão uV), `--rest INÍCIO:FIM` (um trecho de repouso, em s, de pelo menos 1 s; repita para vários;
padrão, o registro inteiro), `--mains` (a frequência da rede; padrão, detectada entre 50 e 60 Hz),
`--up-to` (o passa-baixas do amplificador; padrão, metade da amostragem) e `--ac-coupling` (padrão
10 Hz).

### remoto threshold-tracking — a excitabilidade do nervo

Roda no nó de Ranvier do modelo os quatro protocolos clínicos do rastreamento de limiar:
intensidade-duração, eletrotônus de limiar, corrente-limiar e ciclo de recuperação. Não precisa de arquivo de
cenário. Ele mostra as medidas, e `-o rastreamento.json` grava também as curvas. Opções: `--axon motor`,
`sensory` (sensitivo) ou `both` (os dois, o padrão), `--temperature` (do nó, em °C; padrão 36, a dos
parâmetros, enquanto um exame está à temperatura da pele), `--test-width` (o pulso de teste; padrão 1 ms),
`--conditioning` (o pulso que começa o ciclo de recuperação, em limiares; padrão 3) e `--step` (padrão
0,05 ms).

### remoto export-legacy — do banco do site antigo

Converte as configurações do banco do ReMoto original (`--db legacy-db/remoto`, que vem no repositório)
em cenários JSON. `--list` só lista; `--id 17,24,42` escolhe quais; `--owner guest`, as de um usuário do
site antigo; `--out`, a pasta (padrão `./exported`); `--force` sobrescreve arquivos que já existem.

### Os códigos de saída

Um script sabe o que aconteceu pelo código com que o comando termina (`$?` no bash, `$LASTEXITCODE` no
PowerShell):

| Código | Significado |
|---|---|
| 0 | deu certo |
| 2 | erro no pedido: cenário inválido, arquivo que não existe ou não é JSON, opção errada, pasta de saída não vazia |
| 3 | a simulação não cabe na memória dada ao Java (a mensagem diz qual `-Xmx` usar); no `converge`, também quer dizer que o resultado não é estável |
| 130 | interrompido com Ctrl+C (o manifesto fica `CANCELED`) |

## Receitas

**A curva de recrutamento do reflexo H e da onda M**, com três intensidades:

```
remoto sweep scenarios/legacy-h-reflex-m-wave.json --protocol hm --values 12,13,20 -o resultados/curva-hm
```

A tabela sai na tela e em `resultados/curva-hm/sweep.csv`.

**Uma medida própria em cada intensidade**, de 5 a 40 mA:

```
remoto sweep scenarios/legacy-h-reflex-m-wave.json --param NERVE:CD_NERVE=PTN:PEAK --range 5:40:1 --measure "M=p2p(emg-SOL,7,25)" --measure "H=p2p(emg-SOL,25,55)" -o resultados/lote
```

**Cinco sementes de cada nível do comando descendente**, com a média e o intervalo de confiança:

```
remoto sweep scenarios/legacy-soleus-contraction.json --protocol force --values 3,4 --seeds 5 --duration-ms 1000 -o resultados/forca-sementes
```

O resumo fica em `resultados/forca-sementes/sweep-summary.csv`.

**Várias simulações ao mesmo tempo** (cada uma é um processo, com a sua pasta), no bash:

```
for s in 1 2 3 4; do
  java -Xmx2g -jar remoto-cli.jar run cenario.json --seed $s --threads 2 -o res/semente-$s &
done
wait
```

`-Xmx2g` (antes do `-jar`) dá 2 GB de memória ao Java. Uma simulação comum precisa de bem menos; uma tarefa
de 30 s chega a cerca de 850 MB ao gravar os resultados. O capítulo *Fora do navegador* tem o exemplo para
clusters com SLURM.

## Python: instalar o pyremoto

O `pip install pyremoto` instala tudo de que uma simulação precisa: o pacote, o motor, os cenários públicos e
o Java 25. Basta ter o Python 3.10 ou mais novo; não é preciso o repositório nem um JDK. Use um ambiente
virtual, para não misturar com outros projetos. No bash:

```
python -m venv .venv
source .venv/bin/activate
pip install "pyremoto[neo,nwb]"
```

ou no PowerShell:

```
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install "pyremoto[neo,nwb]"
```

Os colchetes são os **extras**, as partes opcionais. Sem nenhum, o pacote roda simulações, edita
cenários, lê resultados e fala com um servidor.

| Extra | Acrescenta | Para |
|---|---|---|
| `neo` | neo, quantities | `to_neo`: o resultado como um `neo.Block`, para o Elephant e o SpikeInterface |
| `nwb` | pynwb | `to_nwb`, `write_nwb`: o arquivo Neurodata Without Borders |
| `calibrate` | optuna, scipy | `calibrate`: achar o comando descendente que dá uma taxa, uma força ou uma coerência |
| `analysis` | scipy | `steady`, `emg_spectrum` e `emg_periodogram`: os filtros e o espectro para medir uma contração como num experimento |
| `datasets` | scipy, h5py | `pyremoto.datasets`: os leitores dos conjuntos públicos (arquivos MAT, inclusive a versão 7.3) |

Confira com `python -m pyremoto version`, que mostra as versões do pacote e do motor, e quais JAR e Java ele
usa.

O Java vem com o pacote no Linux e no macOS (x86-64 e arm64) e no Windows (x86-64). Em outra máquina, como um
Windows em ARM, instale o JDK 25 à parte. Para usar o código de um clone do repositório, rode
`pip install "./python[neo,nwb]"` na pasta dele e compile o JAR como no começo deste capítulo.

### Onde o pyremoto acha o Java e o JAR

Para simular, o `pyremoto` chama o `remoto-cli.jar`. Ele procura o JAR, nesta ordem: no argumento `jar=`
da função; na variável de ambiente `REMOTO_JAR`; em `remoto-cli/target/remoto-cli.jar` a partir da pasta
atual; e dentro do pacote. Ou seja: quem instalou com `pip install pyremoto` não precisa dizer nada, e um
script que roda na pasta do repositório usa o JAR compilado ali. Para usar esse JAR de outra pasta, defina a
variável (no bash, `export REMOTO_JAR=~/remoto/remoto-cli/target/remoto-cli.jar`; no PowerShell,
`$env:REMOTO_JAR = "C:\remoto\remoto-cli\target\remoto-cli.jar"`, ou `setx REMOTO_JAR ...` para que fique
gravada).

O Java vem de `java=`, de `REMOTO_JAVA`, de `JAVA_HOME`, do `PATH` ou do pacote, nessa ordem. Em `JAVA_HOME` e
no `PATH`, um mais velho que o 25 é pulado.

## Python: o primeiro script

Salve como `primeiro.py`, em qualquer pasta, e rode com `python primeiro.py`:

```
from pyremoto import Scenario, run_local

cenario = Scenario.load("legacy-soleus-contraction")
cenario.seed = 3                                   # muda a semente, só nesta cópia na memória

run = run_local(cenario, "resultados/py-soleus", duration_ms=300)

forca = run.series("force-SOL")                    # uma série: times_ms, values, unit
fim = forca.times_ms >= 150                        # a segunda metade
print("força média:", forca.values[fim].mean(), forca.unit)

mns = run.spikes("spikes-SOL")                     # um trem de disparos (ms) por motoneurônio
ativos = sum(1 for trem in mns.trains if len(trem) > 0)
print(ativos, "de", len(mns.trains), "motoneurônios dispararam")
```

Linha a linha: `Scenario.load` lê o cenário, pelo id de um público ou pelo caminho de um arquivo
(`public_scenario_ids()` lista os públicos); mudar `cenario.seed` não altera o arquivo, só a cópia na
memória. `run_local` grava essa cópia num arquivo temporário, roda `remoto run` com ele, espera o fim e
devolve o resultado já aberto (um `Run`). `run.series` devolve uma série com dois arrays do numpy,
`times_ms` e `values`, e a unidade; `run.spikes` devolve os trens de disparo, um por neurônio, inclusive
os que não dispararam. Se a simulação falha, `run_local` levanta `RunFailed` com a mensagem do comando.

Para abrir um resultado que já existe, sem rodar de novo, use `Run`: ele aceita a pasta do `remoto run`
ou o `.zip` do *Exportar (ZIP)* do site.

```
from pyremoto import Run

run = Run("resultados/soleus")
print(run.provenance())          # semente, versão do motor, hash do cenário, passo, duração
print([o.english_name for o in run.outputs("series")])
```

E, num terminal, sem escrever código: `python -m pyremoto info resultados/soleus` mostra a procedência e
lista as saídas de cada tipo; `python -m pyremoto nwb resultados/soleus soleus.nwb` grava o arquivo NWB.

## Python: referência do pacote

| Nome | O que é |
|---|---|
| `public_scenario_ids()` | os ids dos cenários públicos, que `Scenario.load`, `run_local` e `sweep_local` aceitam no lugar de um caminho |
| `Scenario.load(caminho)` | lê um cenário, pelo caminho de um arquivo ou pelo id de um público; `.seed`, `.duration_ms`, `.step_ms` e `.name` leem e mudam; `.tables` lista as tabelas; `.table(nome)` dá uma `Table`; `.settings` é um dict; `.copy()` e `.save(caminho)` |
| `Table` | `.rows(CHAVE=valor)` lê as linhas que casam; `.set({"COLUNA": valor}, CHAVE=valor)` muda essas linhas e diz quantas mudou |
| `run_local(cenário, pasta, duration_ms=, seed=, threads=, jar=, java=)` | roda com a linha de comando e devolve um `Run`; sem pasta, usa uma temporária |
| `Run(pasta ou zip)` | um resultado: `.provenance()`, `.outputs(tipo)` (com o que o catálogo diz de cada saída), `run["force-SOL"]` (qualquer saída pelo nome, em inglês ou o do arquivo), `.series(nome)`, `.spikes(nome)`, `.signals(nome)`, `.table(nome)`, `.neurons` |
| `Series` | `times_ms`, `values` (arrays do numpy) e `unit` |
| `SpikeOutput` | `trains` (um array de instantes, em ms, por neurônio), `neurons` (núcleo, tipo e nome de cada um) e `count`, o total de disparos |
| `Signals` | os sinais de um neurônio guardado: `columns["Vs"]`, com as unidades em `units` |
| `sweep_local(cenário, parâmetro, valores, medidas, pasta, seeds=, design=, ...)` | o `remoto sweep` chamado do Python; devolve uma linha (um dict) por simulação, e `.summary` com `--seeds`; com `design=` (um CSV ou uma lista de dicts), uma linha por linha do plano |
| `Client(endereço)` | um servidor do ReMoto: `.run(...)`, `.run_batch(...)`, `.submit`, `.wait`, `.download`, `.public_scenarios()`, `.scenarios()` |
| `calibrate(cenário, alvos, ...)`, `rate_targets(...)`, `set_descending_command(...)`, `common_modulation(...)` | procurar ou gravar o comando descendente, de um trato ou de vários, com uma modulação comum se ela for pedida (extra `calibrate`) |
| `maximal_contraction(cenário, músculos, tract=, seeds=, from_hz=, to_hz=, parallel=)` | a contração máxima do núcleo inteiro, com o comando dela e as taxas das unidades; `.percent(torque)` dá um nível em % dela. Num terminal: `python -m pyremoto maximal` |
| `steady(série, de, até, ...)`, `discharge_statistics(...)`, `power_law(...)`, `emg_spectrum(...)`, `emg_periodogram(...)`, `population_synchrony(...)`, `cumulative_coherence(...)`, `evoked_response(...)`, `parallel_cascade(...)` | medir uma contração como num experimento (extra `analysis`) |
| `threshold_tracking("motor", temperature_c=34)` | os quatro protocolos da excitabilidade de nervos no nó de Ranvier, num `ThresholdTracking`: as curvas e, pelo nome, as medidas (`measures`), as unidades (`units`) e como cada uma é tirada (`how`) |
| `cmap_scan(cenário, nervo, saída, intensidades, ...)`, `incremental_mune(scan)`, `staircase_mune(scan)`, `munix(onda_m, contrações)` | o número de unidades motoras como a clínica o estima: a varredura da onda M, o método incremental, a escada e o índice (`munix` precisa do extra `analysis`) |
| `morris_design(...)`, `morris(...)`, `sobol_design(...)`, `sobol(...)`, em `pyremoto.sensitivity` | que parâmetro mexe em que medida: a triagem de Morris e os índices de Sobol, a partir das corridas de um design |
| `prior_design(...)`, `fit_surrogate(...)`, `Bank(...).posterior(...)`, `recovery(...)`, em `pyremoto.inference` | os parâmetros a partir das medidas de um exame, com a incerteza: um substituto do ReMoto, o posterior com o ruído do exame e o teste de recuperação |
| `load_hug2021(pasta)`, `load_caillet2023(pasta)` e uma função a mais por conjunto, em `pyremoto.datasets` | um conjunto público que o usuário baixou, com os arquivos conferidos contra o seu registro em `datasets/`, lido nos objetos de uma corrida (extra `datasets`) |
| `read_exam(arquivo)`, `read_edf(arquivo)`, `read_otb(arquivo)` | o exame de uma pessoa em EDF, EDF+, BDF ou OTB+, como um `Exam`: uma `Series` por canal, as `Annotation`s, `.stimuli(...)`, `.sweep(...)` e `.to_neo()` (só NumPy; o Neo para o `to_neo`) |
| `Subject(cenário, nome, subject_seed=, height_m=)`, com `add_visit(data, exams=, disease=)`, `run(pasta)`, `measures(pasta)` e `Subject.load(pasta)` | um sujeito simulado em várias visitas: cada `Visit` com a doença e os exames dela (`ExamProtocol.m_wave`, `.h_reflex`, `.f_wave`), um `VisitRecord` com as sementes, os hashes e as medidas, e `verify_visit(pasta)` |
| `to_neo(run)`, `to_nwb(run)`, `write_nwb(run, arquivo)` | exportar (extras `neo` e `nwb`) |

Cada função tem a sua documentação, em inglês, que o Python mostra com `help(nome)`, por exemplo
`help(run_local)`. O `README.md` da pasta `python/` e o capítulo *Fora do navegador* têm exemplos de
varredura, calibração, servidor e exportação.

## Quando algo dá errado

| O que aparece | Causa e solução |
|---|---|
| `java` não é reconhecido como comando | O Java não está instalado ou não está no `PATH`. Instale o JDK 25 e abra um terminal novo |
| `UnsupportedClassVersionError` | O Java achado é anterior ao 25. Confira `java -version` e ajuste `JAVA_HOME` e o `PATH` |
| `mvnw` não é reconhecido (PowerShell) | Escreva `.\mvnw`, com o ponto e a barra |
| `Unable to access jarfile` | O caminho do JAR está errado, ou a compilação não terminou. Confira se `remoto-cli/target/remoto-cli.jar` existe |
| `the output folder already exists and is not empty` (a pasta de saída já existe e não está vazia) | Use outra pasta em `-o`, ou apague a anterior |
| Um `--values 5,15,30` vira três argumentos (PowerShell) | Use a função `remoto` de *Um atalho*, ou ponha o valor entre aspas: `--values "5,15,30"` |
| A simulação para dizendo quanta memória precisaria | Dê mais memória ao Java com `-Xmx`, antes do `-jar`, com o valor que a mensagem sugere |
| `FileNotFoundError: remoto-cli.jar not found` no Python | O pacote foi instalado de um clone, que não tem o JAR dentro. Compile-o, ou instale com `pip install pyremoto` (veja *Onde o pyremoto acha o Java e o JAR*) |
| `ModuleNotFoundError: No module named 'pyremoto'` | O ambiente virtual não está ativo, ou o pacote foi instalado noutro Python. Ative o `.venv` e rode o `pip install` de novo |
| Acentos trocados no console do Windows | Só a exibição: os arquivos são gravados certos. `chcp 65001` muda o console para UTF-8 |
