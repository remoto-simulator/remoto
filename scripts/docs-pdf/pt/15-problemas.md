# Problemas comuns

O que conferir quando alguma coisa não sai como esperado. A primeira parte trata do resultado de uma
simulação; a segunda, do simulador no navegador; a terceira, da linha de comando e do Python.

## O resultado não é o que eu esperava

| O que acontece | O que conferir |
|---|---|
| **Nenhum neurônio dispara; a força é zero** | Quase tudo num cenário pode estar desligado. Confira, nesta ordem: em *Elementos neurais*, se as células existem (marcadas e com quantidade maior que zero); em *Comandos descendentes*, *Corrente injetada* ou *Estimulação do nervo*, se há algo ativo movendo o sistema; em *Sinapses - conexões*, se a via que liga a entrada às células está **ativa**, com condutância e conectividade maiores que zero. A tabela *Resumo* dos resultados mostra quem disparou e quantos disparos cada célula recebeu |
| **Mudei um campo e nada mudou** | Cada tela do editor grava separadamente: sem **Salvar**, a mudança não entra. Confira também se o campo não está esmaecido, isto é, sem efeito com o modelo escolhido |
| **As aferentes existem, mas não disparam** | O fuso só vê o movimento com o **modelo de músculo de Hill** (*Músculos e EMG*). Com os modelos de abalo e o tornozelo isométrico ou com o ângulo imposto, o fuso não é integrado, e as fibras Ia e II ficam mudas. Com estímulo elétrico, confira se a intensidade passa do limiar do axônio das fibras |
| **As aferentes disparam, mas os motoneurônios não respondem** | A via *AF Ia → MN* em *Sinapses - conexões* está inativa ou com conectividade zero. O mesmo vale para os interneurônios: uma via com dois elos (aferente → interneurônio → motoneurônio) precisa dos dois ativos |
| **A força do músculo é sempre zero, mas há disparos** | O *Modelo de momentos distribuídos* (*Músculos e EMG*) calcula a ativação, mas não a força. Escolha outro modelo. No bloqueio de condução, confira a *Fração bloqueada do núcleo* |
| **O gráfico que eu quero não está no menu** | Só aparece o que a simulação tem. Tendão, ativação e penação pedem o músculo de Hill; centro de massa e de pressão, o pêndulo invertido; os gráficos de uma aferente, que ela exista no cenário |
| **Não há Potencial do soma nem Condutância** | Esses sinais só são gravados para os neurônios guardados. Escolha no menu um neurônio guardado (*MN S 1*), ou mude quais são em *Motoneurônios* e *Interneurônios*, campo *Índice dos MNs com sinais guardados* |
| **O comprimento ou o torque do MG e do LG é zero** | A geometria dos gastrocnêmios só está definida para o joelho a 0° (e a 90°, na tarefa de posição e no pêndulo invertido): *Articulação → Ângulo do joelho* |
| **O torque é negativo** | É a convenção: no tornozelo, negativo é flexão plantar (sóleo e gastrocnêmios) e positivo é dorsiflexão (tibial anterior) |
| **O ângulo dispara para valores absurdos** | Um triângulo ou um trapézio cuja janela é maior que a forma. O editor recusa esse caso; num arquivo alterado à mão, `remoto validate` aponta. Na tarefa de posição e no pêndulo invertido, o comando pode ser fraco ou forte demais para a carga |
| **O reflexo H não aparece** | A intensidade está abaixo do limiar das fibras Ia, ou tão alta que a colisão antidrômica o anula; a via *AF Ia → MN* está inativa; ou a simulação é curta demais para a latência (cerca de 30 ms depois do pulso) |
| **A rampa do comando fez a força cair em vez de subir** | Com o alvo *ISI*, o Pico é somado ao intervalo: um Pico positivo **aumenta** o intervalo e diminui a taxa. Use um Pico negativo, ou o alvo *taxa* |
| **O EMG parece ruído mesmo em repouso** | O EMG padrão tem ruído somado. Desligue *Ruído do EMG* na tela de resultados, ou olhe `emg-bruto` |
| **A estatística por unidade diz "0 unidades medidas"** | Só entra a unidade com três intervalos ou mais na janela. Num reflexo, cada motoneurônio dispara uma vez: use a contagem de disparos (`count`, `units`), não a taxa |
| **Rodei de novo e os números mudaram** | Com o mesmo cenário, a mesma semente e a mesma versão do motor, eles não mudam. Confira a semente (*Próxima semente* e os lotes usam outras), se o cenário foi alterado, e a versão do motor na proveniência |
| **Duas condições deram resultados diferentes: é efeito ou é sorteio?** | Uma simulação de cada não responde. Rode cada condição com várias sementes e compare as médias com os intervalos de confiança |

## No navegador

| O que acontece | O que fazer |
|---|---|
| **A simulação está "na fila" há muito tempo** | Num servidor compartilhado, as simulações de todos entram em rodízio. O painel diz quantas esperam antes da sua. Simulações longas podem ser feitas na sua máquina |
| **"Limite de N simulações aguardando na fila"** | Há um máximo de simulações suas esperando. Aguarde algumas terminarem, ou cancele as que não importam |
| **"A sua área chegou ao limite"** | A área tem um tamanho máximo. Apague simulações e cenários de que não precisa mais, ou exporte-os antes |
| **"Esta simulação pede mais memória do que este servidor oferece"** | A mensagem diz quanto ela precisaria e qual é o limite. Diminua a duração simulada (*Simulação → Duração e passo*), ou rode na sua máquina, pela linha de comando |
| **"Falhou"** | Abra a simulação: a tela mostra o motivo. Em geral é uma configuração que o modelo recusa; o texto diz qual |
| **Minhas simulações e meus cenários sumiram** | A área é ligada ao navegador por um cookie. Outro navegador, o modo anônimo, a limpeza dos cookies ou 30 dias sem uso dão uma área vazia. Simulações terminadas e sem alfinete são apagadas depois de 30 dias. Para não perder: alfinete, *Exportar* e *Meus dados → Exportar tudo* |
| **Erro 404 ao abrir um endereço guardado** | O endereço de uma simulação ou de um lote só vale na área em que ela foi feita. Para mostrar a outra pessoa, exporte o `.zip` |
| **O gráfico mostra menos pontos do que a simulação tem** | É a prévia, que preserva os picos. O *Baixar CSV* tem todos os pontos |
| **A importação recusou um arquivo** | A lista de recusados diz o motivo de cada um. Um cenário passa pela mesma conferência do editor; uma simulação precisa ser o `.zip` de uma simulação terminada, seja o que o *Exportar* grava, seja a pasta do `remoto run` compactada, com uma simulação só. Sobre a pasta da linha de comando, veja *Guardar, levar e rodar na sua máquina* |
| **Não há botão Exportar (NWB)** | Aquele servidor não tem o conversor instalado. *Usar em Python* mostra os comandos para gerar o arquivo no seu computador |
| **A FFT não aparece em Análise** | Ela só existe para séries amostradas a passo constante (força, EMG, potencial, ângulo), e não para disparos, taxas e intervalos |

## Na linha de comando e no Python

| O que aparece | Causa e solução |
|---|---|
| `java` não é reconhecido como comando | O Java não está instalado ou não está no `PATH`. Instale o JDK 25 e abra um terminal novo |
| `UnsupportedClassVersionError` | O Java achado é anterior ao 25. Confira `java -version` e ajuste `JAVA_HOME` e o `PATH` |
| `mvnw` não é reconhecido (PowerShell) | Escreva `.\mvnw`, com o ponto e a barra |
| `Unable to access jarfile` | O caminho do JAR está errado, ou a compilação não terminou. Confira se `remoto-cli/target/remoto-cli.jar` existe |
| `the output folder already exists and is not empty` (a pasta de saída já existe e não está vazia) | Use outra pasta em `-o`, ou apague a anterior |
| Um `--values 5,15,30` vira três argumentos (PowerShell) | Ponha o valor entre aspas: `--values "5,15,30"` |
| A simulação para dizendo quanta memória precisaria (código de saída 3) | Dê mais memória ao Java com `-Xmx`, antes do `-jar`, com o valor que a mensagem sugere: `java -Xmx6g -jar ...` |
| `the simulation stopped: model: the Hill muscle SOL has no pennation angle at ...` (código de saída 4) | As fibras desse músculo encurtaram além do último comprimento em que o modelo de Hill tem valor. Use uma duração menor, um comando mais fraco nesse músculo ou a chave `hillCompression`, que impede as fibras de chegar lá |
| Uma medida da varredura sai vazia (`nan`, no Python) | A saída não existe naquela simulação, a janela está fora da duração, nenhuma unidade tem três intervalos, ou o modelo parou aquela simulação: o fim da saída do `sweep` (um `RuntimeWarning`, no Python) diz quais foram e por quê |
| `FileNotFoundError: remoto-cli.jar not found` (Python) | O pacote foi instalado de um clone, que não tem o JAR dentro. Instale com `pip install pyremoto`, ou compile o JAR e defina a variável `REMOTO_JAR` com o caminho dele |
| `ModuleNotFoundError: No module named 'pyremoto'` | O ambiente virtual não está ativo, ou o pacote foi instalado em outro Python. Ative o ambiente e rode o `pip install` de novo |
| Acentos trocados no console do Windows | Só a exibição: os arquivos são gravados certos. `chcp 65001` muda o console para UTF-8 |

## Onde pedir ajuda

Dúvidas, defeitos e sugestões vão para as *issues* do repositório do projeto, em
<https://github.com/remoto-simulator/remoto/issues>. Ao relatar um problema, anexe o arquivo do cenário
(`.json`), diga a semente e a versão do motor, e descreva o que esperava e o que obteve: com isso, quem
responder consegue refazer exatamente a sua simulação.
