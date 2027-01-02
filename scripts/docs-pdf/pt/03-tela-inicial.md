# A tela inicial: cenários e simulações

A página do simulador tem três abas, cada uma com a largura toda: **Cenários**, onde o trabalho começa,
**Minhas simulações**, com o que você já rodou, e **Resultados**, com a simulação aberta. No rodapé da
página, **Meus dados** exporta ou apaga tudo o que este navegador guardou.

## A aba Cenários

Um **cenário** é a configuração inteira de uma simulação: quais células existem, como se ligam, o que as
estimula, os parâmetros de cada modelo, a duração, o passo de integração e a semente dos sorteios. A lista
fica à esquerda e o texto do cenário escolhido, à direita; enquanto você não escolhe nenhum, a página mostra
*Abrir um exemplo*, os quatro passos e as suas simulações recentes (*Continue de onde parou*). A lista tem
duas partes.

**Meus cenários** vem primeiro: as suas cópias de cenários públicos e os cenários que você importou. São os
únicos que podem ser editados. **Importar…**, no alto da lista, traz cenários exportados antes (um `.json`,
ou vários num `.zip`); **Exportar todos**, no pé do grupo, baixa todos os seus num `.zip`.

**Os cenários públicos** vêm em seguida, reunidos por tema e identificados por uma letra e um número:

| Letra | Tema | O que reúne |
|---|---|---|
| A | Contração e recrutamento | O núcleo motor movido por um comando descendente ou por corrente, com o tornozelo parado |
| B | Reflexos e estimulação do nervo | Reflexo H, onda M, reflexo de estiramento, inibição recíproca |
| C | Comando descendente e identificação | A estatística do comando e quanto dele chega à força e ao EMG |
| D | Inibição recorrente | Motoneurônios e células de Renshaw |
| E | Proprioceptores e tarefa de posição | Fusos, órgãos tendinosos e a realimentação aferente |
| F | Postura e biomecânica | Pêndulo invertido, impedância do tornozelo, músculo de Hill |
| G | Doenças desmielinizantes | Tarefas de força e de posição num sujeito de referência e em dois doentes |
| H | Modelo completo | Tudo ligado ao mesmo tempo |
| I | Cenários de ensino | Cenários dos temas acima, pelas tarefas de uma disciplina |

Antes dos temas vem **Comece por aqui**, com os cenários de onde parte um estudo novo: experimentos em uma
pessoa saudável, na versão atual do modelo do tornozelo. O modelo está em teste, e o texto de cada um diz o que
não reproduz. Em cada tema os cenários estão em camadas: os para começar; as **variantes**, que mudam algo
na pessoa, como no envelhecimento ou em uma doença; os **outros experimentos** do mesmo modelo, cuja
medida principal não reproduz as pessoas; e os **legados**, com os valores do modelo como publicado. A
**busca**, no alto, filtra a lista inteira por nome, código, id ou descrição, nos dois idiomas. Os botões
debaixo dela mostram todos os cenários, só os legados ou só os calibrados, que são os das três primeiras
camadas.

### O texto de um cenário

Um clique num cenário mostra o texto dele: o que ele simula, **o que observar** nos resultados e **o que
mudar** no editor. Os números e de onde eles vieram ficam em *Detalhes e fontes*. Ao lado do texto estão o id
(o nome do arquivo do cenário) e a origem; nos cenários recuperados do banco de dados do ReMoto original
aparece também *banco original nº N*, o número pelo qual os artigos citam aquela configuração.

| Botão | O que faz |
|---|---|
| **Rodar** | Roda o cenário e abre a simulação na aba *Resultados* |
| **Editar** | Num cenário público, cria uma cópia em *Meus cenários* e abre o editor nela. Se você já tem cópias dele, pergunta se quer abrir uma delas, com as mudanças que fez, ou criar uma nova (o nome leva a data e a hora). Num cenário seu, abre o editor direto |
| **Guia** | Abre, em outra aba, a explicação daquele cenário (a mesma do capítulo *Os cenários públicos*) |
| **Copiar** | Só cria a cópia em *Meus cenários* |
| **Exportar** | Baixa o cenário em JSON, para guardar, importar depois ou rodar na linha de comando |
| **Apagar** | Só nos seus cenários |

Uma cópia de um cenário público aparece com o nome dele e o selo *cópia de B1* enquanto você não a renomear
(na tela *Cenário* do editor). Depois de rodar um cenário, as suas últimas seis simulações dele ficam ao lado
do texto, cada uma com a hora, a semente e o estado (✓ concluída, … rodando ou na fila, ✕ falhou, –
cancelada); um clique abre os resultados, e *+n* mostra todas.

## Rodar e acompanhar

**Rodar** abre a simulação na aba *Resultados*, com uma barra de progresso e, assim que a execução engrena,
a estimativa do tempo que falta. A aba mostra o código do cenário e quanto a simulação já andou, e você pode
voltar aos *Cenários* enquanto isso. **Cancelar**, ao lado da barra, a interrompe.

Uma simulação passa por estes estados:

| Estado | Significado |
|---|---|
| **na fila** | Esperando uma vaga. O painel diz quantas vagas estão em uso e quantas simulações esperam antes da sua |
| **rodando** | Em execução, com o progresso ao vivo |
| **concluída** | Terminou; os resultados estão disponíveis |
| **falhou** | Parou com erro; abrir a simulação mostra o motivo |
| **cancelada** | Você a interrompeu |

Você pode fechar o navegador: a simulação continua no servidor, e aparece em *Minhas simulações* quando
você voltar.

### Quanto tempo leva

Os modelos são detalhados e, por isso, lentos. O tempo de execução cresce com a duração simulada e com o
número de neurônios; a duração de cada cenário está na lista, e vai de 50 ms a 60 s simulados.

| Cenário | 1 thread | 4 threads |
|---|---|---|
| Contração do sóleo | 14 s | 12 s |
| Contração isométrica com os quatro músculos do tornozelo | 35 s | 27 s |
| Comando de 20 Hz modulado a 1 Hz | 16 s | 12 s |

*Tempo de relógio para um segundo simulado, pela linha de comando, contando a partida do Java e a gravação
dos resultados: mediana de três medidas num notebook com Intel Core i3-8130U (2 núcleos, 4 threads), com o
motor da versão 4.15.0. Num servidor compartilhado leva mais.*

Comece com durações curtas. Para experimentar um parâmetro, reduza a duração em *Simulação → Duração e
passo* no editor; para a simulação definitiva, volte à duração inteira.

### Os limites do servidor público

Num servidor compartilhado, as simulações de todos entram numa fila em rodízio, e há limites para que
ninguém ocupe a máquina sozinho. Quando um deles é atingido, a página diz qual e o que fazer:

- **Fila:** há um número máximo de simulações suas esperando ao mesmo tempo. Espere algumas terminarem.
- **Memória:** uma simulação que precisaria de mais memória do que o servidor oferece é interrompida, e a
  mensagem diz quanto ela pedia e qual é o limite. Diminua a duração simulada, ou rode o cenário na sua
  máquina.
- **Espaço:** a sua área tem um tamanho máximo. Apague simulações de que não precisa mais, ou exporte-as e
  apague a área.
- **Lotes:** um lote de repetições tem no máximo 20 simulações.

Com o simulador rodando na sua máquina, a fila é só sua, não há limite de espaço, e a memória é a da
própria máquina (capítulo *Guardar, levar e rodar na sua máquina*).

## A aba Minhas simulações

Lista tudo o que você rodou, da mais recente para a mais antiga: o cenário, a semente, o estado,
quando foi criada e quanto tempo levou para rodar. Um clique numa linha abre os resultados.

| Ação | O que faz |
|---|---|
| **Ver resultados / Acompanhar / Ver o motivo** | Abre a simulação, conforme o estado dela |
| **Guardar** (alfinete) | Protege a simulação da limpeza automática (veja abaixo) |
| **Exportar** | Baixa a simulação num `.zip`: a configuração usada e todos os resultados em CSV |
| **×** | Cancela a simulação que está rodando, ou apaga a que já terminou |
| **Importar…** | Traz de volta uma simulação exportada antes (`.zip`), ou a pasta do `remoto run` compactada, para ver os resultados de novo. Ela entra como uma simulação nova da sua área |

Os **lotes de repetições** (capítulo *Repetições com várias sementes*) têm uma entrada própria no alto da
lista, *Lote de N repetições*, que abre a página do lote. Quando a lista é aberta a partir de um cenário
(*Simulações deste cenário*), ela mostra só as dele; *Mostrar todas* desfaz o filtro. *Só as
guardadas* deixa na lista as que têm o alfinete.

## Sem login: quanto tempo as coisas duram

Não há conta. Cada navegador ganha uma área própria, identificada por um cookie, e nenhum dado pessoal é
guardado. As regras são:

- **Cenários seus e simulações guardadas com o alfinete** duram enquanto este navegador voltar ao simulador
  ao menos uma vez a cada 30 dias.
- **Simulações terminadas sem alfinete** são apagadas 30 dias depois de acabar.
- Outro navegador, ou o mesmo navegador em modo anônimo, é outra área: não vê as suas simulações. Para
  levar o trabalho de um para outro, exporte e importe.

Para guardar de vez, use os botões **Exportar** (de um cenário, de uma simulação) ou **Meus dados →
Exportar tudo**, que baixa um `.zip` com todos os cenários e simulações da área. **Meus dados → Apagar
tudo** apaga a área na hora, sem esperar a limpeza automática; não há como desfazer. Para limpar só um
dos dois, use **Apagar as simulações** (as terminadas, mesmo com alfinete) ou **Apagar os meus cenários**.
