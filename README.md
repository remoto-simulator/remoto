<img src="remoto-web/src/main/resources/static/img/remoto-icon.svg" alt="" width="64" align="left">

# ReMoto

**Website and simulator:** <https://remoto-simulator.github.io/remoto/>

[![DOI](https://zenodo.org/badge/DOI/10.5281/zenodo.24488862.svg)](https://doi.org/10.5281/zenodo.24488862)

ReMoto simulates the networks of the human spinal cord that control the muscles of the ankle, from the ionic channels of a motoneuron to the force, the EMG and the reflexes. It is for researchers and teachers of neurophysiology: to interpret an experiment, to test a hypothesis about the spinal cord, or to check a protocol before running it.

## Start here

| To | Do this | You need |
|---|---|---|
| see a simulation now | open [the simulator](https://remoto-simulator.github.io/remoto/simulator/) and press **Run** on a scenario | a browser; no account |
| use it from Python | `pip install pyremoto`, then [the example below](#a-first-result-in-python) | Python 3.10 or newer; Java comes with the package |
| read the results in MATLAB | [the example below](#the-same-result-in-matlab) | MATLAB |
| run the simulator on your computer | [the programs of a release](#run-a-release-without-building) | Java 25 |
| compare it with what you know of NEURON | [the page for NEURON users](https://remoto-simulator.github.io/remoto/guide/neuron/): the same quantities, their names and their units | a browser |
| teach with it | [the teaching guide](https://remoto-simulator.github.io/remoto/guide/teaching/), with seven tasks and a section for the teacher | a browser |

The [guide](https://remoto-simulator.github.io/remoto/guide/) explains the screens, the scenarios and the models, in English and Portuguese.

## A first result in Python

With `pip install pyremoto` (on PyPI from 4.10.0 on), this runs a contraction of the soleus for 2 s of simulated time and measures it:

```python
from pyremoto import run_local

run = run_local("legacy-soleus-contraction", "results/soleus", duration_ms=2000)

force = run["force-SOL"]                     # every output has its times in ms
steady = force.times_ms >= 1000
print(f"mean force of the soleus from 1 to 2 s: {force.values[steady].mean():.1f} {force.unit}")

spikes = run["spikes-SOL"]                   # one array of times per motor unit
rates = [1000 * (len(t) - 1) / (t[-1] - t[0]) for t in spikes.trains if len(t) > 1]
print(f"{len(rates)} motor units firing, at {sum(rates) / len(rates):.1f} spikes/s on average")
```

```
mean force of the soleus from 1 to 2 s: 345.0 N
321 motor units firing, at 11.2 spikes/s on average
```

It takes less than a minute on a notebook, and the numbers are the same on any computer: the same scenario, seed and version of the engine give the same result, bit for bit. `run.outputs()` lists everything the run recorded, and `public_scenario_ids()` the scenarios. Changing a parameter, repeating over seeds, sweeps, calibration and the export to Neo and NWB are in [python/README.md](python/README.md).

## The same result in MATLAB

A run is a folder of CSV files, so MATLAB reads it with functions of its own. This reads the folder that the example above wrote:

```matlab
folder = fullfile('results', 'soleus', 'results');
gunzip(fullfile(folder, '*.csv.gz'));

force = readmatrix(fullfile(folder, 'forca-SOL.csv'));       % time (ms), force (N)
steady = force(:, 1) >= 1000;
fprintf('mean force of the soleus from 1 to 2 s: %.1f N\n', mean(force(steady, 2)));

spikes = readtable(fullfile(folder, 'disparos-SOL.csv'));    % time (ms), motor unit
[~, ~, unit] = unique(spikes{:, 2});
count = accumarray(unit, 1);
span = accumarray(unit, spikes{:, 1}, [], @(t) max(t) - min(t));
rates = 1000 * (count(count > 1) - 1) ./ span(count > 1);
fprintf('%d motor units firing, at %.1f spikes/s on average\n', numel(rates), mean(rates));
```

It prints the same two lines. The **Export (ZIP)** of a result in the simulator has the same files, already decompressed: extract it into `results/soleus` and leave out the `gunzip`. The files have the names the engine writes, in Portuguese (`forca` is force, `disparos` are spikes); [the table of names](https://remoto-simulator.github.io/remoto/guide/scripting/#output-names) has them all.

## What it can answer, and where it fails

The system includes motoneurons, muscle fibers (electrical activity and force generation), Renshaw cells, Ia reciprocal, Ib and group II interneurons, Ia, II and Ib afferents with muscle spindles and Golgi tendon organs, descending tracts and the ankle joint. Neurons are connected by chemical synapses, which can show depression or facilitation. The simulated nuclei control flexion and extension of the human ankle: Medial Gastrocnemius (MG), Lateral Gastrocnemius (LG), Soleus (SOL) and Tibialis Anterior (TA).

Every measure compared with data from people is a row of the [validity matrix](https://remoto-simulator.github.io/remoto/guide/validity/), with the condition of the measure and the result. More rows fail than pass, and the matrix says which: **look for your measure there before you draw a conclusion from a run**. The reasons are in the [model notes](MODEL-NOTES.md).

## How to cite

To cite the software itself, use its DOI: [10.5281/zenodo.24488862](https://doi.org/10.5281/zenodo.24488862). That is the concept
DOI, which always resolves to the latest version; each release also gets its own DOI.

If you use ReMoto, please cite the following papers:

- CISI, R. R. L.; KOHN, A. F. Simulation system of spinal cord motor nuclei and associated nerves and muscles, in a Web-based architecture. *Journal of Computational Neuroscience*, v. 25, n. 3, p. 520–542, 2008. DOI: [10.1007/s10827-008-0092-8](https://doi.org/10.1007/s10827-008-0092-8).
- ELIAS, L. A.; CHAUD, V. M.; KOHN, A. F. Models of passive and active dendrite motoneuron pools and their differences in muscle force control. *Journal of Computational Neuroscience*, v. 33, n. 3, p. 515–531, 2012. DOI: [10.1007/s10827-012-0398-4](https://doi.org/10.1007/s10827-012-0398-4).
- ELIAS, L. A.; KOHN, A. F. Individual and collective properties of computationally efficient motoneuron models of types S and F with active dendrites. *Neurocomputing*, v. 99, p. 521–533, 2013. DOI: [10.1016/j.neucom.2012.06.038](https://doi.org/10.1016/j.neucom.2012.06.038).
- WATANABE, R. N. et al. Influences of premotoneuronal command statistics on the scaling of motor output variability during isometric plantar flexion. *Journal of Neurophysiology*, v. 110, n. 11, p. 2592–2606, 2013. DOI: [10.1152/jn.00073.2013](https://doi.org/10.1152/jn.00073.2013).
- ELIAS, L. A.; WATANABE, R. N.; KOHN, A. F. Spinal mechanisms may provide a combination of intermittent and continuous control of human posture: predictions from a biologically based neuromusculoskeletal model. *PLoS Computational Biology*, v. 10, n. 11, p. e1003944, 2014. DOI: [10.1371/journal.pcbi.1003944](https://doi.org/10.1371/journal.pcbi.1003944).
- WATANABE, R. N.; KOHN, A. F. Fast oscillatory commands from the motor cortex can be decoded by the spinal cord for force control. *Journal of Neuroscience*, v. 35, n. 40, p. 13687–13697, 2015. DOI: [10.1523/JNEUROSCI.1950-15.2015](https://doi.org/10.1523/JNEUROSCI.1950-15.2015).
- OLIVEIRA, M. C.; WATANABE, R. N.; KOHN, A. F. Electrophysiological and functional signs of Guillain–Barré syndrome predicted by a multiscale neuromuscular computational model. *Journal of Neural Engineering*, v. 19, n. 5, p. 056022, 2022. DOI: [10.1088/1741-2552/ac91f8](https://doi.org/10.1088/1741-2552/ac91f8).

The BibTeX entries of these papers, and of the other journal papers listed on the website (Publications), are in [ref.bib](ref.bib), with their DOIs.

Which scenarios to use: the papers above used the parameters of the model as they were then, and the scenarios that keep them are under *Legacy* in each theme of the simulator, to validate that published work; a new study starts from the calibrated scenarios (at the top of each theme), whose parameters were recalibrated against data from people (see [Reading the list](docs/guide/scenarios/index.html#read) in the scenario guide).

## Run a release without building

From 4.10.0 on, each [release](https://github.com/remoto-simulator/remoto/releases) has the programs ready to run; [4.8.0](https://github.com/remoto-simulator/remoto/releases/tag/v4.8.0) has them too. Install Java 25 (`java -version` must say 25), extract the source code (zip) of the release, copy `remoto-web-X.Y.Z.jar` and `remoto-cli-X.Y.Z.jar` into the extracted folder and, inside it:

```bash
java -jar remoto-web-X.Y.Z.jar
java -jar remoto-cli-X.Y.Z.jar run scenarios/legacy-soleus-contraction.json --duration-ms 500 -o results/soleus
```

The first command is the simulator, at http://localhost:8081/simulator/; it keeps its data in the folder `data`, and Ctrl+C stops it. The folder matters: the programs read the public scenarios and the site from it.

## Features

- **No login, no database:** each browser has its own area for scenarios, runs and results, kept by a cookie and deleted after 30 days without use. Scenarios are exported and imported as JSON, and runs are downloaded as a ZIP with every result in CSV. No personal data is stored.
- **In English and Portuguese:** the pages, the editor, the results, and the names and descriptions of the public scenarios.
- **Public scenarios ready to run,** each one explained in the [scenario guide](docs/guide/scenarios/index.html): those of the old site and of its database, the examples of the Fortran versions ([projectFR](https://github.com/rnwatanabe/projectFR) and [ReMoto_AIDP](https://github.com/oliveiramarina/ReMoto_AIDP), for demyelinating diseases), experiments built for this version, and clones calibrated against data from people. Those of the old site gave results identical to the original in release 4.0.0; the later releases corrected defects (see [CHANGELOG.md](CHANGELOG.md)).
- **Scenario editor and results screen modeled on the original site:** the same fields, limits, menus and graphics, regrouped, with statistics, FFT, multiple subplots, and CSV and PNG downloads.
- **Model options that the original did not have,** all off by default: from the Fortran versions, an imposed ankle angle, a time-varying fusimotor drive, nerve stimulation with a chosen pulse width and threshold model, synaptic weights that fall with distance, tract commands that follow any rate series and a conduction block; new in ReMoto 4, a motoneuron membrane with continuous channel kinetics and a neuromodulation level. The [page of the models](docs/guide/models/index.html) describes them.
- **Batch protocols:** `remoto sweep` runs a scenario once for each value of a parameter and writes the measures of every run to a table (see [Command line](#command-line)). On the site, a scenario can be repeated over several seeds.
- **Fair simulation queue:** a large batch from one browser does not block the others, and there are limits per address and for the whole queue.
- **Reproducible runs:** every run stores the exact scenario, the random seed and the engine version.
- **The papers** behind the models, each with its DOI, in the publications section of the project site.
- Live progress, interactive charts and a REST API.

## About ReMoto

ReMoto is a neuronal simulation system for studying the spinal cord networks responsible for muscle control. These networks are driven by descending commands, afferent feedback and electrical nerve stimulation. The simulator can be used to investigate phenomena at several levels of organization, from the neuronal membrane to whole-muscle behavior such as force generation. This is possible because each element (neurons, synapses, muscle fibers) has its own mathematical model, usually involving voltage- or neurotransmitter-dependent ionic channels.

ReMoto is a research instrument. It is built to interpret neurophysiological experiments in humans, to propose and test hypotheses about neuronal dynamics and spinal network processing, and to check an experimental protocol before running it. For that, a run is reproducible bit for bit (the same scenario, seed and engine version give the same result on any platform), can be repeated over seeds and parameters (`remoto sweep`, `remoto converge`), measured the way an experiment measures it (discharge statistics per motor unit, CV₂ of the interspike interval, coverage against a recorded distribution), calibrated against targets from Python (`pyremoto.calibrate`) and exported to Neo and NWB for the analysis tools of the field. The same models are also used to teach neurophysiology, with a group of teaching scenarios and a guide for the classroom.

ReMoto was developed over more than a decade at the Biomedical Engineering Laboratory (LEB) of the University of São Paulo, by the authors of the papers listed in [How to cite](#how-to-cite).

## License

ReMoto is released under the [MIT License](LICENSE).

## Support

Ask questions in the [Discussions](https://github.com/remoto-simulator/remoto/discussions), in English or in Portuguese. To report a problem, open an issue in this repository.

## Working on the code

Detailed documentation, including the REST API and the data layout, is in [docs/current-version.md](docs/current-version.md).

What the model does where it is likely to surprise you, and how it compares with data from people, is written down in the model notes. [MODEL-NOTES.md](MODEL-NOTES.md) has the validity matrix, with one row per measure, and leads to one file per theme in [docs/model-notes/](docs/model-notes/): the engine, the motoneurons, the descending command, the stimulation of the nerve, the reflexes, the muscle, the EMG, the neuropathies and the calibration. Each file opens with what was found and what it changes for who uses the model. The test suite points at it: each characterization test says in its Javadoc which behaviour it pins and why, so a change that breaks an assertion is a conversation and not a surprise.

The rules this repository holds itself to — language, the reproducibility contract, fidelity to the original model, what a test has to carry, and what belongs in a public repository — are in [CONSTITUTION.md](CONSTITUTION.md). For build, tests, invariants, commits and pull requests, see [CONTRIBUTING.md](CONTRIBUTING.md). Read both before a first contribution.

### Repository status

This repository contains the new version of ReMoto. Of the legacy version, only the parts the new one still uses are kept; the rest (the Struts/JSP site, applets and classes outside the build) was removed and remains in the Git history and in the parent repository, [rnwatanabe/remoto](https://github.com/rnwatanabe/remoto). This repository started as a fork of it; the fork link was detached on GitHub so that the project shows up in search (issue #4), and the lineage is kept here and in [CITATION.cff](CITATION.cff).

| | Legacy version | New version |
|---|---|---|
| Location | [rnwatanabe/remoto](https://github.com/rnwatanabe/remoto); here only `legacy-db/` (the original database, as a text file) | `remoto-*/` Maven modules, `scenarios/` |
| Stack | Java 8, Struts 1, JSP, Java applets, Apache Tomcat 7, HSQLDB | Java 25, Spring Boot 4, Thymeleaf + htmx + uPlot, file storage (no database), a single executable JAR (no Docker) |
| Simulation models | All published models | The same published models, ported to `remoto-core` with bit-for-bit identical results (`legacy` engine) in release 4.0.0 and corrected since, plus the features of the Fortran versions as options, off by default |
| Users | Local accounts stored in HSQLDB | No login: each browser has its own area, kept by a 30-day cookie; scenarios are exported and imported as files |
| Language | English only | English and Portuguese, chosen by the browser language and switchable on every page; the simulator serves any language declared in `remoto.languages`, from the same pages |
| Status | Unmaintained; depends on software without security updates | Maintained and tested; release 4.0.0 gives results identical bit for bit to the original code and database, apart from a few deliberate differences listed on the project site, and the later 4.x releases correct defects, each recorded in [CHANGELOG.md](CHANGELOG.md) |

### Repository layout

```
remoto-core/          scenario format, the ReMoto models and engine ("legacy"), reader of the old database (plain Java)
remoto-storage/       file-based persistence (JSON scenarios, CSV.gz results)
remoto-web/           web application (Spring Boot, no login), including the scenario editor
remoto-cli/           command-line runner for scripts and clusters, and export of old configurations
python/               pyremoto: run scenarios and read results from Python, export to Neo and NWB
scenarios/            public scenarios (JSON)
deploy/               systemd service, configuration template and the reverse-proxy examples (nginx, Caddy)
docs/                 project website (`/`, `/pt/`, `/guide/`, `/guide/pt/`), in English and Portuguese, served from the root of the domain by the application itself, and, in English, the technical documentation of the new version (`current-version.md`) and the model notes (`model-notes/`)
legacy-db/            original HSQLDB database (text script), read by export-legacy without HSQLDB
ref.bib               BibTeX references
```

### Requirements

JDK 25. Maven is downloaded automatically by the Maven Wrapper (`./mvnw`, or `mvnw.cmd` on Windows).

### Build and test

```bash
./mvnw verify
```

### Run locally

Use the start script for your shell. It finds a JDK 25 (from `JAVA_HOME`, the `PATH` or the usual install folders), so it works even if your default Java is older. What comes up is one process — the application, with its embedded Tomcat — serving both halves of the system on one port: the simulator under `/simulator` and the descriptive site at the root (see below). An optional argument sets the port (default 8081, the same port the service listens on in production, because 8080 is often already taken by something else).

| Shell | Command |
|---|---|
| Windows (cmd) | `scripts\start.cmd` or `scripts\start.cmd 9090` |
| Windows (PowerShell) | `.\scripts\start.ps1` or `.\scripts\start.ps1 -Port 9090` |
| Linux, macOS, Git Bash | `scripts/start.sh` or `scripts/start.sh 9090` |

If PowerShell refuses to run scripts, use `powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1`, or the `.cmd` version.

Without the scripts, the equivalent command is below. Keep the quotes, because PowerShell otherwise splits the argument at the dots, and point `JAVA_HOME` to a JDK 25 first if needed:

```bash
./mvnw -pl remoto-web -am spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Then open http://localhost:8081/simulator/ (or http://localhost:8081/simulator/pt/ for Portuguese), and http://localhost:8081/ for the site. The port comes from `application.yml` (`server.port`, overridable by `SERVER_PORT`), so it is 8081 with or without the start scripts. There is no login. The simulator lives under `/simulator` in development too, because that is where it is served in production, with the descriptive site at the root of the domain.

#### The site and the simulator together

Both sides are one domain, and the links between them are relative to it: `/pt/` in the simulator's menu, `simulator/` in the pages of the site. The same Tomcat serves both, so that holds in development as it does in production: the path decides who answers, with `/simulator/**` going to the Spring application and everything else to the pages of [docs/](docs/), served from a second context by Tomcat's own file servlet (`SiteConfig`). Nothing else runs: no static server beside it, and no proxy in front of it to stitch the two together.

The folder is `remoto.site-dir` (`REMOTO_SITE_DIR`), `./docs` by default, which is where it is in the repository; in production it is the copy the deployment mirrors. If the folder is not there, the root answers nothing and the simulator comes up alone, which is what happens when the JAR runs by itself.

### Command line

```bash
./mvnw -pl remoto-cli -am package -DskipTests
java -jar remoto-cli/target/remoto-cli.jar run scenarios/legacy-soleus-contraction.json --duration-ms 500 --threads 4 -o results/soleus
java -jar remoto-cli/target/remoto-cli.jar sweep scenarios/legacy-h-reflex-m-wave.json --protocol hm --range 9:25:0.5 -o results/hm-curve
java -jar remoto-cli/target/remoto-cli.jar validate scenarios/*.json
java -jar remoto-cli/target/remoto-cli.jar export-legacy --db legacy-db/remoto --list
java -jar remoto-cli/target/remoto-cli.jar emg-noise recording.csv --fs 2048 --rest 0:3 --rest 20:23
java -jar remoto-cli/target/remoto-cli.jar threshold-tracking --axon motor --temperature 34 -o results/tracking.json
```

`sweep` runs a scenario once for each value of a parameter and writes one row of measures per run to `sweep.csv`: `--protocol hm` is the H-reflex and M-wave recruitment curve (stimulus intensity), `--protocol ct` the conditioning of the H reflex (the interval between the conditioning pulse on one nerve and the test pulse on the other), `--protocol force` the force variability (ISI mean of a descending tract), and `--param` with `--measure` any other batch, whose measures include the discharge statistics of each unit (mean rate, ISI CV and ISI CV₂) and the geometric coverage of a reference distribution of recorded units, given with `--reference` (see `sweep --help`, and the page [Outside the browser](docs/guide/scripting/index.html) of the guide, which covers every command and option, the output folder, the exit codes and batches on a cluster). `export-legacy` converts configurations from the old HSQLDB database file into JSON scenarios (it reads the file directly; HSQLDB is not needed). `emg-noise` measures the noise of a real EMG recording on its rest segments and writes the levels of the layered noise of the EMG screen (floor, spectral slope, mains, baseline drift), ready for the screen and for the API. `--threads` sets how many threads update the neurons (default: CPU cores); the results are identical, bit for bit, with any value.

A run needs little memory: while it lasts, the stored series go to a temporary file, deleted at the end, and are read back when the results are written. `run` puts the file in its output folder, `sweep` and `converge` in the system's temporary directory (`-Djava.io.tmpdir=...`, before `-jar`, changes it). On `legacy-position-task-ia`, 30 s, the heap stays below 500 MB during the simulation and peaks at about 850 MB while the results are written, so the run finishes with `-Xmx1g` (about 30 minutes with 4 threads); the cost moves to disk, about 3.6 GB while the run lasts (measured for 4.1.0, in the CHANGELOG). A run that still will not fit in the heap is stopped as soon as the projection of its memory crosses the limit, instead of failing near the end, with exit code 3 and a message saying how much it needs, which `-Xmx` to use, at which fraction of the simulation it stopped and after how long. The projection is redone as the run goes: a run whose activity is steady stops in its first few percent, one whose activity grows stops later.

### Python

`python/` holds **pyremoto**, which runs scenarios (with the runner above or on a server, through the API), reads the results into NumPy arrays and exports them to [Neo](https://neo.readthedocs.io) and to [Neurodata Without Borders](https://nwb.org), so that simulated spike trains, EMG and force go through the tools used for recordings. Each export carries the seed, the engine version and the scenario that ran. See [python/README.md](python/README.md).

From 4.10.0 on it is on PyPI, and the package brings the runner, Java 25 and the public scenarios, so running from Python needs neither this repository nor a JDK:

```bash
pip install "pyremoto[neo,nwb]"
```

```python
from pyremoto import run_local

run = run_local("legacy-soleus-contraction", "results/soleus", duration_ms=500)
run.spikes("spikes-SOL").trains        # one array of times (ms) per motoneuron
```

`python -m pyremoto nwb results/soleus soleus.nwb` then writes the NWB file. From a clone, `pip install "./python[neo,nwb]"` installs the code of the clone, which uses the runner built there.

A server given a Python with this package (`REMOTO_PYTHON_COMMAND`, see `deploy/remoto.env.example`) also makes the NWB file itself: the results screen gets **Export (NWB)**, and the API `GET /api/runs/{id}/export.nwb`. Without it, the screen shows **Use in Python**, with the commands for that run.

### Installing on a server, and deploying

The site and the simulator are one system on one domain, and one service serves both: a single executable JAR with an embedded web server, installed as a systemd service, which answers at `/simulator` with the simulator and at the root with the descriptive pages of [docs/](docs/), read from the folder the deployment mirrors (`REMOTO_SITE_DIR`). The reverse proxy in front (nginx or Caddy) does the TLS and the compression and passes the whole domain through. There are no accounts to manage: no login, passwords or identity providers.

| Address | What |
|---|---|
| `/`, `/pt/` | the project description, in English and Portuguese |
| `/guide/`, `/guide/pt/` | the quick guide |
| `/guide/scenarios/`, `/guide/pt/scenarios/` | what each public scenario is, what to look at in it and what to change |
| `/guide/simulation/`, `/guide/pt/simulation/` | how time advances and what each iteration computes |
| `/guide/models/`, `/guide/pt/models/` | scientific reference of each model, in words |
| `/guide/equations/`, `/guide/pt/equations/` | the equations the engine computes, block by block, with the source and a table of every parameter of a scenario: symbol, unit, value and key in the file; `EquationsPageTest` keeps the tables equal to the code |
| `/guide/validity/`, `/guide/pt/validity/` | the validity matrix: what the model reproduces and what it does not, one row per measure, with a filter by status and by what its data had already served for, and the works the rows cite, in full; built at each release from `MODEL-NOTES.md` by `scripts/validity-page.mjs` |
| `/guide/ankle-model/`, `/guide/pt/ankle-model/` | the ankle profile, with the history of its versions: every value with its source, the scenarios that use it, what it reproduces and what it does not; built at each release from its profile by `scripts/model-page.mjs` |
| `/guide/scripting/`, `/guide/pt/scripting/` | outside the browser: every command of the CLI, batches on a cluster, pyremoto, the REST API, NWB and Neo |
| `/guide/neuron/`, `/guide/pt/neuron/` | for people who use NEURON: what each of its terms is here, in which units, what has no counterpart and when to use each program; `NeuronPageTest` compares its values with the scenario |
| `/guide/glossary/`, `/guide/pt/glossary/` | quick-reference glossary of abbreviations and terms |
| `/guide/teaching/`, `/guide/pt/teaching/` | seven-task teaching guide, the last three in health and disease, with questions, expected answers and guided variations for students |
| `/simulator/`, `/simulator/pt/` | the simulator itself |

The pages redirect to the reader's language on the first visit, and the language selector of every page keeps the choice.

**The deployment domain is not in this repository.** Addresses inside the pages are relative, and the contact e-mail is built from the host the page is served from — `remoto@<domain>`, see [docs/assets/site.js](docs/assets/site.js).

#### Installing the service (start here)

Installing and deploying are two different things. To put ReMoto on a Linux server you only need the installation; the GitHub Actions deployment described after it is optional, and is worth setting up once the service already runs.

The installation is a dozen commands and needs nothing from GitHub: the DNS record, JDK 25, building the JAR, the `remoto` system user, `/opt/remoto`, `/var/lib/remoto` and `/var/www/remoto` (the pages of the site, which the service itself serves at the root), the `remoto.env` configuration, the systemd unit, and the reverse proxy with TLS. They are in the **"Installing on the server (Linux, no Docker)"** section of [docs/current-version.md](docs/current-version.md#installing-on-the-server-linux-no-docker), which also explains why the application serves the site itself and answers at `/simulator`. The files that section installs are in [deploy/](deploy/):

| File | What |
|---|---|
| [`remoto.service`](deploy/remoto.service) | the systemd unit |
| [`remoto.env.example`](deploy/remoto.env.example) | the configuration: port, folders, limits |
| [`nginx-remoto.conf.example`](deploy/nginx-remoto.conf.example) | the reverse proxy for nginx, with the `certbot` command for the certificate |
| [`Caddyfile.example`](deploy/Caddyfile.example) | the same for Caddy, which obtains the certificate by itself |

With the service running, updating it by hand is replacing `/opt/remoto/remoto-web.jar` and `sudo systemctl restart remoto`. Everything below automates exactly that.

#### Every release tag deploys

Where to deploy is not in this repository either: it comes from this repository's GitHub settings, in the two tables below.

`master` is where development happens, and it carries the next version with `-SNAPSHOT`. A push to `master` runs the tests and stops there. **A push of a release tag `vX.Y.Z` that passes the tests deploys the whole system**, so the public server always runs a version that has a tag, an entry in [CHANGELOG.md](CHANGELOG.md) and, once released on GitHub, a DOI. The procedure is in [RELEASING.md](RELEASING.md).

The `deploy` job of [.github/workflows/ci.yml](.github/workflows/ci.yml) builds the JAR, keeps it as a workflow artifact (so a rollback needs no rebuild), mirrors `docs/` and `scenarios/` to the server with `rsync --delete`, installs the JAR, restarts the service and waits for its health endpoint to answer. Before that, the build refuses a tag whose version in the pom is not exactly the version of the tag. It can also be started by hand, with "Run workflow" on the Actions tab, choosing a tag: that is how to go back to an earlier release. Started on a branch, it does not deploy.

Two things worth knowing: anyone who can push a tag can deploy, so protect tags if that is not what you want; and the restart cancels running simulations and marks queued ones as interrupted, while stored scenarios and finished simulations are kept. Until the secrets below exist, the job deploys nothing and does not fail the build, so forks and clones keep working.

#### Secrets (Settings → Secrets and variables → Actions)

The address is a secret rather than a variable so that it stays masked in the public run logs. The user is not: it is a common word, and masking it would hide `deploy` from the whole log, step names and error messages included.

| Secret | What |
|---|---|
| `DEPLOY_HOST` | the server, by name or address |
| `DEPLOY_SSH_KEY` | that user's private key, whole, **with no passphrase** (the workflow has no way to type one) — `ssh-keygen -t ed25519 -f deploy_key -N ""`, with the public half in its `authorized_keys` |
| `DEPLOY_KNOWN_HOSTS` | the server's host key, so the connection is verified — `ssh-keyscan your-server` |

#### Variables (same page, Variables tab), all optional

| Variable | Default |
|---|---|
| `DEPLOY_USER` | `deploy` |
| `DEPLOY_PORT` | `22` |
| `DEPLOY_SITE_DIR` | `/var/www/remoto` |
| `DEPLOY_SCENARIOS_DIR` | `/opt/remoto/scenarios` |
| `DEPLOY_JAR_PATH` | `/opt/remoto/remoto-web.jar` |
| `DEPLOY_SERVICE` | `remoto` |
| `DEPLOY_HEALTH_URL` | `http://127.0.0.1:8081/simulator/actuator/health` — the port is the `SERVER_PORT` of `remoto.env` (8081 by default), so set this variable if the service does not listen on 8081 |
| `SITE_URL` | empty — the public address of the site, such as `https://example.org/`. Link previews (`og:image`, `og:url`) need an absolute address, so the deployment adds them to the pages only when this is set |

#### One site, the one of the version online

The site describes the version that the server runs, and the header of every page shows its number, which the pages ask the server for (`api/site`), so it is never other than the version online, not even after a rollback. There is one simulator online, so there is one site: a copy of the documentation of an older release would send its *Simulator* buttons to a simulator that is no longer that release. The documentation of each release stays with its tag on GitHub and its archive on Zenodo, together with what is needed to run it.

The site was also mirrored on GitHub Pages until 2026-12-01. The mirror followed `master`, so it described changes that the server did not run yet. The branch `gh-pages` now only redirects to the site. It was kept because the `CITATION.cff` of the releases up to 4.2.1, two of them archived on Zenodo (4.1.0 and 4.2.0), gives `https://rogeriocisi.github.io/remoto/` as its `url`. Since the repository moved to the organization `remoto-simulator` on 2026-12-09, this redirect answers at `https://remoto-simulator.github.io/remoto/`. GitHub redirects the pages, issues and clones of a transferred repository, but not its GitHub Pages, so the old address is kept by a copy of the redirect in the user site of the first author (repository `rogeriocisi/rogeriocisi.github.io`), which sends any path under `/remoto/` to the same path on the site.

**The permanent address** of ReMoto is <https://remoto-simulator.github.io/remoto/>: it redirects to wherever the site is hosted, and any path under it goes to the same path on the site. A link to ReMoto from outside its site (an article, a catalogue, a document that people keep) uses it, and so does a link of the site that has to outlive a change of host. Its root answers 200; an inner page answers 404 and redirects with a script, which takes a browser to the page and looks like an error to a link checker. So inner pages are for links that people click, and the root is for catalogues and citations. A change of host updates the address in `index.html` and `404.html` of the branch `gh-pages` in the same step.

#### On the server, once (what the deployment needs)

This is only for the automatic deployment: the installation above does not need it. It comes
after the installation, and hands the folders it writes — `/opt/remoto` and `/var/www/remoto` —
to the `deploy` user; the `remoto` user only reads them.

```bash
# the deploy user, and rsync, which the deployment needs on both ends
sudo useradd --system --create-home --shell /bin/bash deploy
sudo apt install rsync
sudo install -d -o deploy -g deploy -m 755 /var/www/remoto /opt/remoto /opt/remoto/scenarios

# the public half of DEPLOY_SSH_KEY
sudo install -d -o deploy -g deploy -m 700 ~deploy/.ssh
sudo -u deploy tee ~deploy/.ssh/authorized_keys < deploy_key.pub

# restarting the service is the only thing the deploy user may do as root
echo 'deploy ALL=(root) NOPASSWD: /usr/bin/systemctl restart remoto' \
  | sudo install -m 440 /dev/stdin /etc/sudoers.d/remoto-deploy
```

The files it writes are read by the `remoto` user that runs the service: the JAR and the public scenarios under `/opt/remoto` (mode 644) and the pages of the site under `/var/www/remoto`. The service itself — the `remoto` user, `/etc/remoto/remoto.env`, the systemd unit — and the reverse proxy are set up once, as described in the "Installing on the server" section of [docs/current-version.md](docs/current-version.md), with [deploy/nginx-remoto.conf.example](deploy/nginx-remoto.conf.example) or [deploy/Caddyfile.example](deploy/Caddyfile.example) for the proxy.

#### Adding a language

The four dictionaries in `remoto-web/src/main/resources` — a complete `messages_<tag>.properties`, and `editor-<tag>.properties`, `result-labels_<tag>.properties` and `scenario-texts_<tag>.properties` — and the tag in `remoto.languages` (`REMOTO_LANGUAGES=en,pt,es`). Without the last three, the editor, the results menus and the scenarios show in English. The simulator's pages are the same in every language — only the texts change — and its entry points follow the list: `/simulator/`, `/simulator/pt/`, `/simulator/es/`. `MessagesTest` fails while a key is missing from any of the files. The descriptive pages in `docs/` are one document per language, so a new language there means a new document (`/es/`, `/guide/es/`).

### The modernization

The modernization of the original site is done. Its record, with what was done, what stays open (such as parameter sweeps in the web application) and what waits for a decision, is in [docs/modernization.md](docs/modernization.md).

### Legacy version

> [!WARNING]
> The legacy web application is no longer in this repository. It depends on software that no longer receives security updates (Struts 1, Tomcat 7) and on Java applets, which no current browser runs. To run it for reference, use the parent repository, [rnwatanabe/remoto](https://github.com/rnwatanabe/remoto).
