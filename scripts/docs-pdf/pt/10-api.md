# A API REST: referência

Tudo o que as telas do simulador fazem passa por uma API HTTP, que qualquer programa pode usar: enviar
simulações, acompanhar, baixar resultados, pedir os mesmos gráficos e as mesmas estatísticas da tela. O
capítulo anterior mostra o caminho com o `Client` do Python e com `curl`; este é a lista completa das
operações.

A descrição oficial, gerada do próprio código e com um botão para testar cada pedido, está em cada
servidor, em `/simulator/swagger-ui.html` (a descrição OpenAPI, em `/simulator/v3/api-docs`).

## Regras gerais

- **Endereço.** Todos os caminhos abaixo ficam depois de `/simulator`: num servidor local,
  `http://localhost:8081/simulator/api/...`.
- **Sem login, com cookie.** O primeiro pedido (por exemplo, `GET /api/me`) devolve um cookie que
  identifica a sua área. Guarde-o e mande-o em todos os pedidos seguintes; sem ele, cada pedido é uma área
  nova e vazia.
- **Token contra CSRF.** Todo pedido que muda dados (`POST`, `PUT`, `DELETE`) leva, no cabeçalho
  `X-XSRF-TOKEN`, o valor do cookie `XSRF-TOKEN` que o servidor mandou.
- **Erros.** Vêm em JSON, no formato da RFC 9457, com o motivo no campo `detail`: `400` para um pedido
  inválido, `403` sem o token, `404` para o que não existe na sua área, `429` quando um limite de fila, de
  espaço ou de pedidos por minuto foi atingido.
- **Códigos.** Cenários, simulações e lotes têm códigos de 26 letras e números
  (`01M95PQK3GVEKYXW4RFKZWJTTD`). Os cenários públicos são identificados pelo nome do arquivo
  (`projectfr-h-reflex-m-wave`).

## A área

| Método | Caminho | O que faz |
|---|---|---|
| GET | `/api/me` | O código da área e quanto espaço ela ocupa |
| GET | `/api/me/export` | Baixa a área inteira num `.zip` |
| DELETE | `/api/me` | Apaga a área e tudo o que ela tem |

## Cenários

| Método | Caminho | O que faz |
|---|---|---|
| GET | `/api/scenarios/public` | Lista os cenários públicos |
| GET | `/api/scenarios/public/{id}` | Um cenário público, em JSON |
| GET | `/api/scenarios/public/{id}/export` | O mesmo, como arquivo `.json` para baixar |
| POST | `/api/scenarios/public/{id}/copy` | Cria na sua área uma cópia editável do cenário público |
| GET | `/api/scenarios` | Lista os cenários da área |
| POST | `/api/scenarios` | Cria um cenário (o JSON no corpo) |
| GET | `/api/scenarios/{id}` | Um cenário da área, com o seu `ETag` |
| PUT | `/api/scenarios/{id}` | Substitui um cenário da área |
| DELETE | `/api/scenarios/{id}` | Apaga um cenário da área |
| GET | `/api/scenarios/{id}/export` | Baixa o cenário como `.json` |
| GET | `/api/scenarios/export` | Baixa todos os cenários da área num `.zip` |
| POST | `/api/scenarios/import` | Importa arquivos `.json` ou `.zip` (campo `files`, `multipart/form-data`); responde com os criados e os recusados |

## Simulações

| Método | Caminho | O que faz |
|---|---|---|
| POST | `/api/runs` | Envia uma simulação. O corpo, em JSON, é uma das três formas: `{"publicScenarioId": "..."}`, `{"scenarioId": "..."}` (um cenário da área) ou `{"scenario": {...}}` (o cenário inteiro) |
| GET | `/api/runs` | Lista as simulações da área |
| GET | `/api/runs/{id}` | Uma simulação: o manifesto (`status`, `seed`, `engineVersion`...), o progresso de 0 a 1, o lugar na fila e os nomes dos resultados |
| GET | `/api/runs/{id}/events` | O progresso ao vivo, como *server-sent events* |
| GET | `/api/runs/{id}/config` | O cenário com que a simulação foi enviada |
| PUT | `/api/runs/{id}/pinned` | Guarda ou solta a simulação (o alfinete): o corpo é `true` ou `false`, em JSON |
| DELETE | `/api/runs/{id}` | Cancela a simulação que está rodando, ou apaga a que terminou |
| POST | `/api/runs/import` | Importa uma simulação de um `.zip`, o do `export.zip` ou a pasta do `remoto run` compactada (campo `file`, `multipart/form-data`) |

Os estados de uma simulação são `QUEUED`, `RUNNING`, `DONE`, `FAILED` e `CANCELLED`.

## Resultados

| Método | Caminho | O que faz |
|---|---|---|
| GET | `/api/runs/{id}/export.zip` | A simulação inteira: manifesto, configuração e todos os CSVs |
| GET | `/api/runs/{id}/export.nwb` | A simulação num arquivo NWB, nos servidores com o conversor |
| GET | `/api/runs/{id}/results/{nome}.csv` | Uma saída, em CSV: `results/forca-SOL.csv` |
| GET | `/api/runs/{id}/results/{nome}.png` | A mesma saída, como figura |
| GET | `/api/runs/{id}/results/{nome}/preview` | Uma prévia reduzida da série (`max` pontos), para desenhar |
| GET | `/api/runs/{id}/menu` | O menu de resultados daquela simulação: quais músculos, elementos, neurônios e gráficos ela tem |
| GET, POST | `/api/runs/{id}/view` | Um gráfico, uma tabela ou as estatísticas dele, em JSON: o que a tela de resultados desenha |
| GET, POST | `/api/runs/{id}/view.csv` | O mesmo, como CSV |

### Os parâmetros de `/view`

`/view` aceita os campos da tela de resultados; os que faltam valem o padrão da tela.

| Parâmetro | Valores |
|---|---|
| `type` | `biomechanical`, `neural`, `properties`, `summary`, ou um layout pronto |
| `nucleus` | O músculo (`SOL`, `MG`, `LG`, `TA`) ou o núcleo de interneurônios |
| `element` | Nos neurais: `mns`, `afs`, `dts`, `ins` |
| `neuron` | `todos`, um tipo (`S`, `Ia`, `RC`, `CM_ext`...) ou um neurônio guardado, `tipo:índice` |
| `graphic` | O gráfico: `muscleForce`, `EMG`, `jointAngle`, `spikeTimes`, `firingRate`, `unitRate`, `unitIsiCv`, `unitCv2`... O menu (`/menu`) lista os que a simulação tem |
| `spec` | A especificação: o ponto do disparo ou a condutância |
| `emgFilter`, `fcLow`, `fcHigh`, `emgNoise`, `emgNoiseModel`, `emgAttenuation`, `emgDecimation` | O processamento do EMG. Com `emgNoiseModel=layered`: `emgSnrDb`, `emgFloorUv`, `emgSlope`, `emgAcHz`, `emgFloorUpToHz`, `emgMainsUv`, `emgMainsHz`, `emgDriftUv` |
| `unitFrom`, `unitTo`, `unitMaxIsi` | A janela e o maior intervalo das estatísticas por unidade |
| `reference` | Os valores da distribuição de referência, separados por vírgula, para a cobertura geométrica. Uma referência longa vai no corpo de um `POST` |
| `analysis`, `fftPoints`, `periodic` | `parameters` (estatísticas básicas) ou `fft` |
| `xmin`, `xmax`, `ymin`, `ymax` | A janela da análise (x) e o recorte do desenho (y) |

## Lotes de repetições

| Método | Caminho | O que faz |
|---|---|---|
| POST | `/api/batches` | Envia um lote: o corpo de `/api/runs` mais `"repetitions": N` |
| GET | `/api/batches/{id}` | As simulações do lote, na ordem das sementes |
| GET | `/api/batches/{id}/summary` | O resumo: por medida, `n`, `mean`, `sd`, `se`, `ci95Low` e `ci95High`. As medidas vão em `measure`, que pode se repetir: `?measure=mean(forca-SOL)&measure=count(disparos-SOL)` |
| GET | `/api/batches/{id}/summary.csv` | O resumo, em CSV |
| GET | `/api/batches/{id}/runs.csv` | O valor de cada medida em cada simulação, em CSV |

## Um exemplo completo

Enviar o cenário do reflexo H, esperar e baixar o EMG, com `curl`:

```
B=http://localhost:8081/simulator
curl -s -c jar -b jar $B/api/me
T=$(awk '$6=="XSRF-TOKEN"{print $7}' jar)
curl -s -c jar -b jar -H "X-XSRF-TOKEN: $T" -H "Content-Type: application/json" -d '{"publicScenarioId":"projectfr-h-reflex-m-wave"}' $B/api/runs
curl -s -b jar $B/api/runs/CODIGO
curl -s -b jar -o emg.csv $B/api/runs/CODIGO/results/emg-SOL.csv
```

A segunda linha abre a área e guarda o cookie no arquivo `jar`; a terceira lê o token; a quarta envia e
devolve o código da simulação (`runId`), que entra no lugar de `CODIGO` nas seguintes. Repita a quinta até o
`status` ser `DONE`.

Em Python, o `Client` do `pyremoto` faz tudo isso em uma linha (capítulo anterior).
