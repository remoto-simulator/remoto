# The REST API: reference

Everything the screens of the simulator do goes through an HTTP API, which any program can use: submit
simulations, follow them, download results, ask for the same charts and the same statistics as the screen.
The previous chapter shows the way with the `Client` of Python and with `curl`; this one is the complete
list of the operations.

The official description, generated from the code itself and with a button to try each request, is on
each server, at `/simulator/swagger-ui.html` (the OpenAPI description, at `/simulator/v3/api-docs`).

## General rules

- **Address.** Every path below comes after `/simulator`: on a local server,
  `http://localhost:8081/simulator/api/...`.
- **No login, with a cookie.** The first request (for example, `GET /api/me`) returns a cookie that
  identifies your area. Keep it and send it in every request that follows; without it, each request is a
  new, empty area.
- **CSRF token.** Every request that changes data (`POST`, `PUT`, `DELETE`) carries, in the header
  `X-XSRF-TOKEN`, the value of the cookie `XSRF-TOKEN` that the server sent.
- **Errors.** They come in JSON, in the format of RFC 9457, with the reason in the field `detail`: `400`
  for an invalid request, `403` without the token, `404` for what does not exist in your area, `429` when
  a limit of queue, of space or of requests per minute was reached.
- **Codes.** Scenarios, simulations and batches have codes of 26 letters and digits
  (`01M95PQK3GVEKYXW4RFKZWJTTD`). The public scenarios are identified by the name of the file
  (`projectfr-h-reflex-m-wave`).

## The area

| Method | Path | What it does |
|---|---|---|
| GET | `/api/me` | The code of the area and how much space it takes |
| GET | `/api/me/export` | Downloads the whole area in a `.zip` |
| DELETE | `/api/me` | Erases the area and everything it has |

## Scenarios

| Method | Path | What it does |
|---|---|---|
| GET | `/api/scenarios/public` | Lists the public scenarios |
| GET | `/api/scenarios/public/{id}` | A public scenario, in JSON |
| GET | `/api/scenarios/public/{id}/export` | The same, as a `.json` file to download |
| POST | `/api/scenarios/public/{id}/copy` | Creates in your area an editable copy of the public scenario |
| GET | `/api/scenarios` | Lists the scenarios of the area |
| POST | `/api/scenarios` | Creates a scenario (the JSON in the body) |
| GET | `/api/scenarios/{id}` | A scenario of the area, with its `ETag` |
| PUT | `/api/scenarios/{id}` | Replaces a scenario of the area |
| DELETE | `/api/scenarios/{id}` | Deletes a scenario of the area |
| GET | `/api/scenarios/{id}/export` | Downloads the scenario as `.json` |
| GET | `/api/scenarios/export` | Downloads every scenario of the area in a `.zip` |
| POST | `/api/scenarios/import` | Imports `.json` or `.zip` files (field `files`, `multipart/form-data`); answers with the ones created and the ones refused |

## Simulations

| Method | Path | What it does |
|---|---|---|
| POST | `/api/runs` | Submits a simulation. The body, in JSON, is one of three forms: `{"publicScenarioId": "..."}`, `{"scenarioId": "..."}` (a scenario of the area) or `{"scenario": {...}}` (the whole scenario) |
| GET | `/api/runs` | Lists the simulations of the area |
| GET | `/api/runs/{id}` | A simulation: the manifest (`status`, `seed`, `engineVersion`...), the progress from 0 to 1, the place in the queue and the names of the results |
| GET | `/api/runs/{id}/events` | The progress as it happens, as *server-sent events* |
| GET | `/api/runs/{id}/config` | The scenario the simulation was submitted with |
| PUT | `/api/runs/{id}/pinned` | Keeps or releases the simulation (the pin): the body is `true` or `false`, in JSON |
| DELETE | `/api/runs/{id}` | Cancels the simulation that is running, or deletes the one that has finished |
| POST | `/api/runs/import` | Imports a simulation from a `.zip`, the one of `export.zip` or the folder of `remoto run` zipped (field `file`, `multipart/form-data`) |

The states of a simulation are `QUEUED`, `RUNNING`, `DONE`, `FAILED` and `CANCELLED`.

## Results

| Method | Path | What it does |
|---|---|---|
| GET | `/api/runs/{id}/export.zip` | The whole simulation: manifest, configuration and every CSV |
| GET | `/api/runs/{id}/export.nwb` | The simulation in an NWB file, on the servers with the converter |
| GET | `/api/runs/{id}/results/{name}.csv` | One output, in CSV: `results/forca-SOL.csv` |
| GET | `/api/runs/{id}/results/{name}.png` | The same output, as a picture |
| GET | `/api/runs/{id}/results/{name}/preview` | A reduced preview of the series (`max` points), for drawing |
| GET | `/api/runs/{id}/menu` | The results menu of that simulation: which muscles, elements, neurons and charts it has |
| GET, POST | `/api/runs/{id}/view` | A chart, a table or its statistics, in JSON: what the results screen draws |
| GET, POST | `/api/runs/{id}/view.csv` | The same, as CSV |

### The parameters of `/view`

`/view` takes the fields of the results screen; the ones left out take the default of the screen.

| Parameter | Values |
|---|---|
| `type` | `biomechanical`, `neural`, `properties`, `summary`, or a ready-made layout |
| `nucleus` | The muscle (`SOL`, `MG`, `LG`, `TA`) or the pool of interneurons |
| `element` | In the neural ones: `mns`, `afs`, `dts`, `ins` |
| `neuron` | `todos` (all), a type (`S`, `Ia`, `RC`, `CM_ext`...) or a stored neuron, `type:index` |
| `graphic` | The chart: `muscleForce`, `EMG`, `jointAngle`, `spikeTimes`, `firingRate`, `unitRate`, `unitIsiCv`, `unitCv2`... The menu (`/menu`) lists the ones the simulation has |
| `spec` | The specification: the point of the spike or the conductance |
| `emgFilter`, `fcLow`, `fcHigh`, `emgNoise`, `emgNoiseModel`, `emgAttenuation`, `emgDecimation` | The processing of the EMG. With `emgNoiseModel=layered`: `emgSnrDb`, `emgFloorUv`, `emgSlope`, `emgAcHz`, `emgFloorUpToHz`, `emgMainsUv`, `emgMainsHz`, `emgDriftUv` |
| `unitFrom`, `unitTo`, `unitMaxIsi` | The window and the longest interval of the statistics per unit |
| `reference` | The values of the reference distribution, separated by commas, for the geometric coverage. A long reference goes in the body of a `POST` |
| `analysis`, `fftPoints`, `periodic` | `parameters` (basic statistics) or `fft` |
| `xmin`, `xmax`, `ymin`, `ymax` | The window of the analysis (x) and the cropping of the drawing (y) |

## Batches of repetitions

| Method | Path | What it does |
|---|---|---|
| POST | `/api/batches` | Submits a batch: the body of `/api/runs` plus `"repetitions": N` |
| GET | `/api/batches/{id}` | The simulations of the batch, in the order of the seeds |
| GET | `/api/batches/{id}/summary` | The summary: per measure, `n`, `mean`, `sd`, `se`, `ci95Low` and `ci95High`. The measures go in `measure`, which can be repeated: `?measure=mean(forca-SOL)&measure=count(disparos-SOL)` |
| GET | `/api/batches/{id}/summary.csv` | The summary, in CSV |
| GET | `/api/batches/{id}/runs.csv` | The value of each measure in each simulation, in CSV |

## A complete example

Submit the scenario of the H reflex, wait and download the EMG, with `curl`:

```
B=http://localhost:8081/simulator
curl -s -c jar -b jar $B/api/me
T=$(awk '$6=="XSRF-TOKEN"{print $7}' jar)
curl -s -c jar -b jar -H "X-XSRF-TOKEN: $T" -H "Content-Type: application/json" -d '{"publicScenarioId":"projectfr-h-reflex-m-wave"}' $B/api/runs
curl -s -b jar $B/api/runs/RUN_ID
curl -s -b jar -o emg.csv $B/api/runs/RUN_ID/results/emg-SOL.csv
```

The second line opens the area and keeps the cookie in the file `jar`; the third reads the token; the
fourth submits and returns the code of the simulation (`runId`), which goes in place of `RUN_ID` in the
following ones. Repeat the fifth until the `status` is `DONE`.

In Python, the `Client` of `pyremoto` does all of this in one line (previous chapter).
