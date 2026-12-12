# Guardar, levar e rodar na sua máquina

O simulador no navegador não tem conta: o que você faz fica numa área ligada ao navegador e é apagado depois
de um tempo sem uso. Este capítulo mostra como guardar o trabalho em arquivos, levá-lo de um lugar para
outro (outro navegador, outro computador, a linha de comando) e como rodar o simulador inteiro na sua
própria máquina.

## Os arquivos do ReMoto

Tudo o que o ReMoto guarda cabe em três tipos de arquivo:

| Arquivo | O que contém | De onde sai | Onde entra |
|---|---|---|---|
| **Cenário** (`.json`) | A configuração inteira de uma simulação: estrutura, parâmetros, duração, passo e semente | *⋯ → Exportar* no cartão do cenário; *Configuração (JSON)* na tela de resultados | *Importar…* em *Meus cenários*; `remoto run` na linha de comando; `Scenario.load` em Python |
| **Vários cenários** (`.zip`) | Um `.json` por cenário | *Exportar todos*, em *Meus cenários* | *Importar…* em *Meus cenários* |
| **Simulação** (`.zip`) | O manifesto (semente, versão do motor, datas), a configuração usada e todos os resultados em CSV | *Exportar* na lista de simulações; *Exportar (ZIP)* na tela de resultados | *Importar…* em *Minhas simulações*; `Run("arquivo.zip")` em Python |

**Meus dados → Exportar tudo** junta num `.zip` todos os cenários e todas as simulações da área.

## Guardar o trabalho

- **Um cenário que deu trabalho para montar:** exporte o `.json`. É um arquivo de texto pequeno, que pode
  ir para um repositório, para o material suplementar de um artigo ou para um colega.
- **Uma simulação cujo resultado importa:** marque o alfinete **Guardar**, que a protege da limpeza
  automática de 30 dias, e exporte o `.zip`. O `.zip` é completo: com ele, a simulação pode ser reaberta em
  qualquer servidor do ReMoto, mesmo depois de apagada do original.
- **Antes de trocar de navegador ou de limpar os cookies:** *Meus dados → Exportar tudo*.

## Levar de um lugar para outro

### De um navegador para outro, ou para o servidor de outra pessoa

Exporte no primeiro e importe no segundo. O *Importar…* de *Meus cenários* aceita `.json` e `.zip` com
vários cenários (até 100 por vez, 5 MB cada); cada cenário é conferido como o editor o conferiria, e os
recusados são listados com o motivo. O *Importar…* de *Minhas simulações* aceita o `.zip` de uma simulação
terminada (até 5.000 arquivos e 2 GB descompactados), seja o que o *Exportar* grava, seja a pasta do
`remoto run` compactada; ela entra com um código novo e fica marcada como importada.

### Do navegador para a linha de comando

O cenário exportado é o arquivo que a linha de comando roda:

```
remoto run meu-cenario.json -o resultados/meu-cenario
```

Os números são os mesmos do navegador: mesmo cenário, mesma semente e mesma versão do motor dão resultados
idênticos, bit a bit.

### Da linha de comando para o navegador

Compacte a pasta que o `remoto run` gravou, como ela está, e importe o `.zip` em *Minhas simulações*. Não é
preciso descomprimir os resultados (`results/*.csv.gz`), e o `.zip` pode guardar a pasta ou só o conteúdo
dela:

```
# Windows (PowerShell)
Compress-Archive -Path resultados\meu-cenario -DestinationPath meu-cenario.zip

# Linux e macOS
zip -r meu-cenario.zip resultados/meu-cenario
```

O comando de compactar do gerenciador de arquivos faz o mesmo. A simulação abre na tela de resultados, com
todos os gráficos e as ferramentas de análise: é um bom modo de olhar uma simulação longa feita num cluster.

Um `.zip` com mais de uma simulação é recusado: importe uma pasta de cada vez. As pastas `run-1`, `run-2`…
de uma varredura (`remoto sweep --keep-runs`) não têm `manifest.json` e não podem ser importadas.

## Rodar o simulador na sua máquina

O mesmo simulador do servidor público roda em qualquer computador com Java. Vale a pena quando as
simulações são longas, quando há muitas, ou quando não se quer depender da rede.

### O que é preciso

- **Java 25** (JDK). `java -version` no terminal diz qual está instalado.
- **O código do ReMoto**, do repositório <https://github.com/remoto-simulator/remoto>: com `git clone`, ou
  pelo botão *Code → Download ZIP* da página.

Não é preciso instalar mais nada: o Maven, que compila o programa, é baixado na primeira vez.

### Subir

Na pasta do ReMoto, use o script do seu terminal:

| Terminal | Comando |
|---|---|
| Windows (PowerShell) | `.\scripts\start.ps1` |
| Windows (cmd) | `scripts\start.cmd` |
| Linux, macOS, Git Bash | `scripts/start.sh` |

O script acha o Java 25, compila na primeira vez (alguns minutos) e sobe o simulador. Quando a mensagem
de que a aplicação iniciou aparecer, abra <http://localhost:8081/simulator/pt/>. Para usar outra porta:
`.\scripts\start.ps1 -Port 9090`, ou `scripts/start.sh 9090`. Se o PowerShell recusar o script, use
`powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1`, ou a versão `.cmd`.

Para parar, feche o terminal ou tecle Ctrl+C nele.

### O que muda em relação ao servidor público

- **A máquina é sua.** As simulações usam todos os núcleos; duas rodam ao mesmo tempo e as outras esperam
  na sua fila.
- **Não há limite de espaço.** Os dados ficam na pasta `data`, dentro da pasta do ReMoto. Apagar essa pasta
  apaga tudo.
- **As mesmas regras de tempo:** a área do navegador e as simulações sem alfinete duram 30 dias.
- **Exportar (NWB)** só aparece se houver um Python com o pacote `pyremoto` configurado para o servidor;
  sem ele, a tela mostra *Usar em Python*, com os comandos.
- **Os endereços são os mesmos**, trocando o domínio por `localhost:8081`: o simulador em `/simulator/`, a
  documentação da API em `/simulator/swagger-ui.html`.

Para instalar o ReMoto num servidor para um laboratório ou uma turma, veja o arquivo `README.md` do
repositório (*Installing on a server*).

### Navegador ou linha de comando?

Na sua máquina, as duas coisas estão disponíveis, e se completam:

| Use o navegador para | Use a linha de comando ou o Python para |
|---|---|
| Montar e alterar cenários | Rodar a mesma coisa muitas vezes |
| Olhar os gráficos e explorar | Varrer um parâmetro (`remoto sweep`) |
| Lotes de até 20 sementes | Lotes de qualquer tamanho, com resumo estatístico |
| Mostrar a alguém | Deixar rodando num servidor ou num cluster, sem tela |
| | Analisar os resultados com as suas próprias ferramentas |
