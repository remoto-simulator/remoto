# ReMoto — current version (Java 25, no database, no login)

The current version of ReMoto, the result of modernizing the original site (Struts 1 + Tomcat 7).
The numerical models were ported to `remoto-core`, with output identical, bit for bit, to that of
the original code, apart from the deliberate differences listed in
[Original engine](#original-engine-legacy) (a seed, the synaptic decay of 2011); of the legacy,
only the original database is kept, in `legacy-db/`, read without
HSQLDB. The JSP site and the original code remain in the history and in the parent repository,
[rnwatanabe/remoto](https://github.com/rnwatanabe/remoto). This repository started as a fork of
it; the fork link was detached on GitHub on 2026-12-07 so that the project shows up in search
(issue #4), and the README and `CITATION.cff` record the lineage and the credits.

> **State:** the infrastructure (login-free areas, queue, storage, API, interface, CLI, CI) works
> and is tested. The **original ReMoto models run on the new platform** (the `legacy` engine, see
> [Original engine](#original-engine-legacy)), ported to `remoto-core`, with no database at any
> step, with reproducible results checked against the original code and database. It is the only
> engine: the provisional one, which served only for demonstration, was removed.

## Stack

| Layer | Technology |
|---|---|
| Language | Java 25 LTS (records, enums, `RandomGenerator`) |
| Build | multi-module Maven + Maven Wrapper (`./mvnw`) |
| Web | Spring Boot 4.1 (Spring MVC, Spring Security 7, Actuator) |
| Login | none: each browser has its own area (a 30-day cookie); scenarios go in and out as files (.json, .zip) |
| Interface | Thymeleaf + htmx 2 + uPlot (interactive charts) |
| Languages | English and Portuguese, from the browser language, with a selector on every page |
| Figures | JFreeChart 1.5 (PNG for papers) |
| Persistence | Files: JSON (scenarios, manifests) and CSV.gz (results) — **no database** |
| Execution | A fair queue per area, a limit per origin address and a pool of platform threads (CPU-bound) |
| Progress | Server-Sent Events |
| Delivery | one executable JAR (embedded web server) running as a systemd service; CI on GitHub Actions |

**No Docker.** With no database, ReMoto is a single Java process that writes to a folder. All the
server needs is JDK 25 and the `remoto-web.jar` file; a container would only add one more tool to
install and maintain.

## Modules

```
remoto-core          scenario, the ReMoto models, the "legacy" engine, reader of the old database (plain Java, no dependencies)
remoto-storage       file-based repositories: scenarios, runs and the area of each browser
remoto-web           Spring Boot application with no login (REST API + pages), including the scenario editor
remoto-cli           running without a server: remoto run / sweep / converge / validate / export-legacy / emg-noise / threshold-tracking
python/              pyremoto: runs and results from Python, export to Neo and NWB (not a Maven module)
scenarios/           public scenarios versioned in Git (the old "guest" user)
```

## How to run

Requires JDK 25. Maven is downloaded by the wrapper.

The simplest way to bring the site up in development mode is the start script for your shell. It
looks for a JDK 25 (in `JAVA_HOME`, in the `PATH` or in the usual install folders), so it works
even if the machine's default Java is older. The optional argument is the port (8081 by default,
the same port the service listens on in production, because 8080 is often already taken):

| Shell | Command |
|---|---|
| Windows (cmd) | `scripts\start.cmd` or `scripts\start.cmd 9090` |
| Windows (PowerShell) | `.\scripts\start.ps1` or `.\scripts\start.ps1 -Port 9090` |
| Linux, macOS, Git Bash | `scripts/start.sh` or `scripts/start.sh 9090` |

If PowerShell refuses to run scripts, use
`powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1`, or the `.cmd` version.

One server comes up with both halves of the system, because the links between them are relative
to the domain (`/pt/` in the simulator's menu, `simulator/` in the pages of the site) and so need
the two of them in the same place. The same Tomcat serves both: the path decides who answers, with
`/simulator/**` going to the Spring application and everything else to the pages of `docs/`, from
a second context whose file servlet reads the folder `remoto.site-dir` (`REMOTO_SITE_DIR`, `./docs`
by default) — see `SiteConfig`. So <http://localhost:8081/> is the site,
<http://localhost:8081/simulator/> is the simulator, and the menus work in both directions, with
nothing else running. If the folder is not there, the root answers nothing and the simulator comes
up alone.

The equivalent commands, without the scripts:

```bash
# tests of every module
./mvnw verify

# server in development mode (templates re-read on every request)
./mvnw -pl remoto-web -am spring-boot:run "-Dspring-boot.run.profiles=dev"
# → http://localhost:8081/simulator/  (and /simulator/pt/ for Portuguese)

# CLI
./mvnw -pl remoto-cli -am package -DskipTests
java -jar remoto-cli/target/remoto-cli.jar run scenarios/legacy-soleus-contraction.json --duration-ms 500 -o results/test
# batch protocol: the H/M curve, from 9 to 25 mA (see "Batch protocols")
java -jar remoto-cli/target/remoto-cli.jar sweep scenarios/legacy-h-reflex-m-wave.json --protocol hm --range 9:25:0.5 -o results/hm-curve
```

On Windows, use `mvnw.cmd` instead of `./mvnw`. In PowerShell, keep the quotes in
`"-Dspring-boot.run.profiles=dev"`: without them, PowerShell breaks the argument at the dots. If
the machine's default Java is older than 25, point `JAVA_HOME` at the JDK 25 first
(`$env:JAVA_HOME = "C:\Program Files\Java\jdk-25.0.2"`, adjusting the path).

## Installing on the server (Linux, no Docker)

The supporting files are in `deploy/`: the systemd unit (`remoto.service`), the configuration
template (`remoto.env.example`) and the reverse-proxy examples (`nginx-remoto.conf.example` and
`Caddyfile.example`).

```bash
# 0. The name, before anything else: an A record for the domain pointing at this machine, since
#    the certificate is only issued once it resolves. In the firewall, 80 and 443 are enough. To
#    make the service listen only on loopback, set SERVER_ADDRESS=127.0.0.1 in remoto.env (step 3):
#    the template only mentions it in a comment, and without it the service listens on every address.
dig +short your-domain

# 1. JDK 25 (Temurin, Corretto or the distribution's package). The service needs a JRE; building
#    the JAR needs the JDK. If the machine's "java" is an older one, leave it alone and point the
#    unit at the right binary (step 4): systemctl edit remoto, then
#    ExecStart=/usr/lib/jvm/java-25-openjdk-amd64/bin/java $JAVA_OPTS -jar /opt/remoto/remoto-web.jar
java -version

# 2. Build the JAR (on your machine or on the server itself)
./mvnw -pl remoto-web -am package -DskipTests

# 3. System user, folders and files
sudo useradd --system --home-dir /var/lib/remoto --shell /usr/sbin/nologin remoto
sudo install -d -o remoto -g remoto -m 750 /var/lib/remoto
sudo install -D -m 644 remoto-web/target/remoto-web-*.jar /opt/remoto/remoto-web.jar
sudo mkdir -p /opt/remoto/scenarios && sudo cp scenarios/*.json /opt/remoto/scenarios/
sudo install -d -m 755 /var/www/remoto     # the pages of the site (REMOTO_SITE_DIR), readable by everyone
sudo cp -a docs/. /var/www/remoto/         # the folder belongs to whoever writes it: root by hand, and
                                           # the deploy user once the automatic deployment mirrors it
sudo install -D -m 600 deploy/remoto.env.example /etc/remoto/remoto.env   # edit: address, port, folders, limits

# 4. Service
sudo cp deploy/remoto.service /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now remoto

# 5. Follow it, and check that both halves answer
systemctl status remoto
journalctl -u remoto -f
curl -s http://localhost:8081/simulator/actuator/health      # {"status":"UP"}
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8081/              # 200: the site
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8081/simulator/    # 200: the simulator

# 6. The reverse proxy, from the example of your server (deploy/), with the domain changed
sudo cp deploy/nginx-remoto.conf.example /etc/nginx/sites-available/remoto
sudo ln -s /etc/nginx/sites-available/remoto /etc/nginx/sites-enabled/
sudo nginx -t && sudo systemctl reload nginx
sudo certbot --nginx -d your-domain          # Caddy obtains the certificate by itself
```

The app runs with `context-path` `/simulator` (`application.yml`, overridable by
`SERVER_SERVLET_CONTEXT_PATH`), because on the domain it shares the place with the descriptive
site, which sits at the root — and which it serves itself, from `REMOTO_SITE_DIR`
(`/var/www/remoto`, the folder the deployment mirrors). What puts each thing on its own path is
therefore the app, the same way in development and on the server; the reverse proxy in front does
the TLS, the compression and the repassing of the whole domain.
`deploy/nginx-remoto.conf.example` has the `proxy_pass` with no path rewriting and what live
progress (SSE) needs — `proxy_buffering off` and a generous `proxy_read_timeout` — on
`/simulator/`; `deploy/Caddyfile.example` is the same thing for Caddy, which streams and accepts
any body size without being told to. In both, the port is the `SERVER_PORT` of `remoto.env` (8081,
the default of `application.yml`), and the actuator is kept off the public address — the
deployment's health check asks for it on the machine itself.

- **Updating:** it is automatic, at each release. Every release tag `vX.Y.Z` that passes the
  tests sends the site, the public scenarios and the new JAR to the server and restarts the
  service; a push to `master` only runs the tests (see `RELEASING.md`; the `deploy` job of
  `.github/workflows/ci.yml`; the *Secrets* and *Variables* are in the README, section
  "Installing on a server, and deploying"). By hand, replace `/opt/remoto/remoto-web.jar` and run
  `sudo systemctl restart remoto`. Either way, running simulations are cancelled and queued ones
  are marked as interrupted; the scenarios and finished simulations of each area stay where they
  are.
- **A server set up before the application served the site:** two things on the machine, which
  the deployment does not touch. In `/etc/remoto/remoto.env`, `REMOTO_SITE_DIR=/var/www/remoto`
  (the folder the deployment already mirrors), and then `sudo systemctl restart remoto`; after
  that, `curl -s http://127.0.0.1:8081/ | head -3` answers with the site. Then the reverse proxy:
  the examples in `deploy/` no longer have a static root, so copy the new one and reload
  (`sudo nginx -t && sudo systemctl reload nginx`). In this order nothing goes down, because until
  the proxy is reloaded it keeps serving the same files itself.
- **Backup:** optional. The areas live in `/var/lib/remoto/sessions` and last up to 30 days
  without use; copying that folder preserves the work of whoever is using the site (when moving to
  another machine, for example). The public scenarios are in Git, and what is meant to last each
  person keeps by exporting.
- **HTTPS:** the proxy in front (nginx, Caddy or Apache) takes care of 443; uncomment
  `SERVER_FORWARD_HEADERS_STRATEGY=native` in `remoto.env`. Without it, the per-origin limit sees
  everyone with the proxy's address.
- **New public scenarios:** copy the JSON to `/opt/remoto/scenarios/`; no restart needed.
- **Windows:** the same `java -jar` can become a service with WinSW, using the variables of
  `remoto.env.example`.

## No login and no database

### Areas and the cookie

There are no accounts and no login. Each browser gets an area of its own, identified by a random
id (`g-` + 32 hexadecimal digits) in the `remoto-area` cookie (HttpOnly, SameSite=Lax and Secure
under HTTPS), which lasts **30 days** and is renewed on every visit; everything the person does
(copies of scenarios, edits, simulations) lives in that area. That is why scenarios and
simulations survive server restarts and crashes, and closing the browser. The area is only deleted
after 30 days without use, by the daily cleanup task, or when the person asks
(`DELETE /api/me`). The period is a single one, `remoto.retention.area-days` (30 by default): it
governs the cleanup, the cookie and the notice on the page. Since merely reading does not change
the files' dates, each area records its last use in a hidden file (`.ultimo-uso`), at most once an
hour. The id is also kept in the session, so that whoever blocks cookies stays in the same area
while it lasts. A tampered cookie cannot reach another folder: `UserId` only accepts the format it
generates itself.

To keep the work for longer, or take it to another computer or browser, the person **exports**:
each scenario as JSON (the same file the CLI runs), every scenario in a .zip, a whole simulation in
a .zip (configuration, manifest and every result as CSV). There, or after the period, they
**import** the .json files, or the .zip with them, into "My scenarios". The import checks each
scenario the way the editor and the queue check it (format, duration, steps, engine and the model
configuration), refuses files over 5 MB and imports up to 100 scenarios at a time; the refused ones
are listed with the file name and the reason. The site stores no personal data: the cookie carries
only the area's random id.

The `UserId` arrives in the cookie, which can be changed in the browser, but is only accepted in
the format the server generates; that is why it is always safe as a folder name. Scenario and run
ids are ULIDs validated (`Ids.requireSafe`) against path traversal.

### File layout

```
data/
└── sessions/<userId>/         one folder per area (browser)
    ├── .ultimo-uso            date of last use, for the cleanup
    ├── scenarios/<ulid>.json
    └── runs/<ulid>/
        ├── manifest.json      status, seed, engine version, configuration hash, dates
        ├── config.json        frozen copy of the configuration used
        └── results/*.csv.gz   time series and spikes
```

### What replaces the database's guarantees

| Guarantee | How |
|---|---|
| Atomicity | writes to a temporary file and renames it (`StorageFiles.writeAtomically`) |
| Concurrency between areas | one lock per area (`UserLocks`); different areas write in parallel |
| Editing in two tabs | ETag = SHA-256 of the file; `PUT` with a stale `If-Match` → `412` |
| Isolation | every access goes through the `UserId` of the `Caller`; another browser gets `404` |
| Recovery after a crash | on startup, `QUEUED`/`RUNNING` runs become `FAILED` ("interrupted"); the areas remain reachable through the cookie |
| Taking the data away | exporting each scenario (or all of them in a `.zip`) and each simulation; through the API, the whole area as well (`/api/me/export`) |
| Cleanup | a daily task: areas unused for 30 days and old runs that are not pinned |

### Several people simulating at the same time

- Up to `remoto.simulation.slots` simulations in parallel (by default: the CPU cores); each one
  takes a thread because the work is CPU-bound. Inside a simulation, the original engine updates
  the neurons with `threads-per-run` threads. By default the cores are shared out among the
  simulations under way at the moment each one starts: a simulation that is alone on the machine
  uses all of them, and with every slot busy each one gets its share. The result does not change
  with the number of threads, only the wait.
- **Fair queue** (`FairQueue`): one queue per area, dispatched round-robin. A sweep of 50 runs from
  one area does not block another area's single simulation.
- Quotas per area: `max-active-per-user` (2 by default) and `max-queued-per-user` (20 by default →
  `429`).
- With no login, opening another area is easy (another browser, a private window), so there is also
  `max-per-origin` (60 by default), which adds up the simulations running or queued across every
  area of the same address, and `max-queued-total` (200 by default), the ceiling of the server's
  queue; both answer `429` and accept 0 to turn them off. A room with everyone behind the same
  address (NAT) shares the per-origin limit: the default is two simulations for each of 30 students,
  so raise it for a larger class. `scripts/class-rehearsal.py` rehearses a class on a copy of the
  server.
- The queue limits bound the CPU; what bounds the disk is `remoto.storage`:
  `max-area-bytes`, what one area may hold, and `max-total-bytes`, what every area together may
  hold. Both are 0 (no limit) by default, which is the right thing on a personal computer, and
  both answer `429` with the reason when reached. On an open server the two work as a pair: the
  first holds back the heavy visitor acting in good faith, the second protects the machine from
  the one who is not, since a new cookie is a new area. They are checked before the writes that
  grow — submitting a run, importing, saving a scenario — and never during a run, so a simulation
  that started finishes writing its results. Reading, exporting and deleting keep working at the
  ceiling, which is how someone gets back under it.
- Those limits count simulations; what counts requests is `remoto.limits.api-writes-per-minute`,
  a bucket of tokens per address that refills over the minute, applied to `POST`, `PUT`, `PATCH`
  and `DELETE` under `/api/**` and answering `429` with `Retry-After`. It is the limit the
  per-area quotas cannot give: a new cookie is a new area, but the address stays the same. It is
  0 (off) by default, and it leaves the pages alone — they send htmx fragments, which do not swap
  on a 4xx, and they already meet the queue and disk limits, which they know how to show.
- A real limit: **one server instance**. Several machines would need a shared queue and common
  storage (S3/MinIO) — see the proposal.

## Languages

The simulator comes out **in English or in Portuguese** today, and the person can switch at any
time. They are always the same pages: what changes are the texts, which come from
`messages_<code>.properties` and, for the editor, the results screen and the scenarios, from three
dictionaries of their own (below).

The languages are declared in `remoto.languages` (`RemotoProperties`; the `REMOTO_LANGUAGES`
variable), in order — the first is the default. Adding a language is adding its text files and the
code to that list: no new page, no new route, no language `if` in the code. `MessagesTest`
fails while a key is missing from any of the files, and `ThirdLanguageIntegrationTest` brings the
application up with a third, made-up language to prove that the path does not depend on there
being two.

### Which language

In order (`RemotoLocaleResolver`):

1. the `?lang=` of the selector, in this very request;
2. the **language entry point** in the address itself (`/simulator/pt`): the path states the
   language, so it beats the cookie — it is what makes the link from the project site open in its
   own language;
3. the person's earlier choice, in the `remoto-lang` cookie (HttpOnly, SameSite=Lax, Secure under
   HTTPS), which lasts a year;
4. the browser's `Accept-Language`, which carries the language of the region the visit comes from:
   any variant of a declared language will do (pt, pt-BR and pt-PT open in Portuguese);
5. the first declared language, for all the others and for the browser that says nothing.

It is the browser's language, not the country of the address: there is no geolocation database in
the project, and the header gets it right more often (someone outside Brazil with the browser in
Portuguese keeps reading in Portuguese).

The entry point is resolved in `RemotoLocaleResolver`, and not in the controller, because the
language has to be decided before the page starts being built: `LocaleModelAdvice`, which builds
the selector and the `hreflang` links, runs before the controller method.

### The selector

It sits in the top right corner of every page and is an ordinary link. On the **entry points**
(`/simulator/` and `/simulator/<code>/`) it leads to the other language's entry point, which is a
linkable address and what the project site uses; on the **inner screens** (editor, results) it
leads to the same screen with `?lang=`, keeping the other parameters, so that switching language
does not take anyone away from where they were. With three languages or more, one link appears for
each of the others (`LangLinks` returns a list, not "the other of the two"). Since the choice
becomes a cookie, the page also works with JavaScript turned off.

### Where the texts live

| Where | What |
|---|---|
| `messages.properties` | English, the default bundle (it serves any language without a file of its own) |
| `messages_pt.properties` | Portuguese |
| `/js/i18n.js` | the `js.*` keys, assembled by `I18nScriptController` for the language of the request; the browser uses `window.T("key", ...)`. It also publishes `window.ReMotoBase`, the application's base path, which `app.js` and `results.js` use to build the API addresses |
| `br.remoto.web.i18n.Messages` | `Messages.msg("key", ...)` on the server, including in objects that are not beans (editor fields, result views) |

`MessagesTest` fails if a key exists in one file and is missing from another, or if some text is
empty: a new text without a translation would show up on the page as the raw key.

The date format of simulations (day/month or month/day) and the decimal separator of durations
("5,0 s simulados" / "5.0 s simulated") also follow the language.

### The editor, the results and the scenarios

They are translated by three dictionaries of their own, each a `.properties` file per language in
`remoto-web/src/main/resources`:

- the **editor screens** (`EditorTexts`, `editor-<code>.properties`);
- the **menus, titles, axes and legends of the results screen** (`ResultLabels`,
  `result-labels_<code>.properties`);
- the **names and descriptions of the public scenarios** (`ScenarioTexts`,
  `scenario-texts_<code>.properties`; the descriptions are the entries of the scenario guide of
  each language, and `ScenarioTextsTest` fails when the two drift apart). A copy of a public
  scenario keeps the English name and description of the file, which is how it is recognized;
  while its description is the one it was copied with, the card and the editor show the public
  one in the language of the page, and the list shows the translated name. Saving without changing
  the description keeps the stored one; the Name field of the editor keeps the English name, with
  a note beside it that says so and how the list shows the name.

The key of each translation is the English text of the original site, the labels, units and names
the papers cite (`LegacyScreens`, `ResultMenu`), so the cited label is the one on the English page.
A text missing from a dictionary, or a language without one, shows in English.

### What does not change with the language

- The **names of the results** (`forca-SOL`, `disparos-SOL`) and the headers of the CSV files. In Python,
  pyremoto takes the English name of each result too (`force-SOL`, `spikes-SOL`; issue #199).
- The **scenario files** in `scenarios/`, whose names and descriptions are the data the API and a
  copy give as they are.
- The **bibliographic data** of the publications section of the site (titles, authors, venues).

### The version

The header shows the version the way the old site did ("Current Version: 2.1"): the number comes
from the `pom` through Maven's resource filtering (`remoto.version: @project.version@`) and the
page shows it whole — "Version 4.1.0" or "Versão 4.1.0".

Whole, not major.minor, because the header answers which version is running, and two releases of
the same series are not the same program. On a release it is exactly the tag: the CI refuses a tag
that does not match the `pom` and refuses to publish a `SNAPSHOT` (see [RELEASING.md](../RELEASING.md)).
Outside a release the page reads "4.1.0-SNAPSHOT", and the suffix is itself the news that this is
not a released version.

### The project site

The presentation in `docs/` is static and is served at the **root of the domain**, with the
simulator at `/simulator`; the header of every page shows the version online, which it asks the
simulator for (`api/site`). There are sixteen
pages, one document per language (they are two parallel texts, not the same HTML with the strings
swapped): the home page and the guide (overview, scenarios, simulation, models, scripting, glossary
and teaching), in English and in Portuguese:

| Address | File |
|---|---|
| `/` | `docs/index.html` |
| `/pt/` | `docs/pt/index.html` |
| `/guide/` | `docs/guide/index.html` |
| `/guide/pt/` | `docs/guide/pt/index.html` |
| `/guide/<section>/` | `docs/guide/<section>/index.html` |
| `/guide/pt/<section>/` | `docs/guide/pt/<section>/index.html` |

where `<section>` is `scenarios`, `simulation`, `models`, `scripting`, `glossary` or `teaching`.

The CSS lives in one place (`docs/assets/site.css`), and `canonical` and `hreflang` are
**relative**, pointing at each other: that way the deployment domain does not enter the repository. In
`docs/pt/guia/` a redirect was left to `/guide/pt/`, the guide's old address.

A small script (`docs/assets/lang.js`), in the `<head>` of every page, sends the first visit to the version for the
browser's language; whoever clicks the selector fixes the choice (`localStorage`, key
`remoto.lang`, written through the `data-lang` attribute of the selector's links), and the redirect
never undoes it. Without JavaScript there is no redirect, and the selector still works.

The **contact e-mail** is not written in the pages: `docs/assets/site.js` builds it from the domain
the page is served from (`remoto@<domain>`, from `remoto.example.com` or `www.example.com` to
`remoto@example.com`, with second-level domains such as `com.br` handled). Where a mailbox makes no
sense — `localhost`, an IP address, a copy on `github.io` — nothing is filled in and the
contact block is left with the GitHub issues alone, which is also what appears with JavaScript
turned off. `scripts/site-domain-test.mjs` checks that rule against a table of hosts, and runs in
CI.

`scripts/pages-figure.mjs` regenerates the opening figure in the two home pages, with the labels of
each language.

## Main page

The page has two columns, each with its own scrolling, so that the results are always in view:

- **On the left**, *My simulations* (scenario, status, creation and run time, from start to finish)
  and, below it, the *Scenarios*, in two tabs (*Public* and *My scenarios*), searchable by name, id
  or description. Each scenario shows the id and the first two lines of the description (a click
  shows the rest) and the buttons Run, Edit, Copy, Export and, on your own, Delete.
- **On the right**, the results of the open simulation. **Run** opens the new simulation there,
  with live progress; the editor's "Run this scenario" goes back to the page with it open. A click
  on a row of *My simulations* (or Enter, from the keyboard) opens another.

Every finished simulation has **Export** (the .zip with the manifest, the configuration and the
results as CSV), and the **Import…** of *My simulations* brings that .zip back, with a new id: the
manifest and the configuration are checked (against the hash recorded in the manifest), the names
of the results are validated, and the .zip may have up to 5,000 files and 2 GB uncompressed. The
same **Import…** takes the folder of `remoto run` zipped as it is: the results may come as
`results/*.csv.gz` (counted against the limit by what they unpack to), and the run may be at the
top of the .zip or inside folders, which is what zipping a folder gives. A .zip with more than one
run in it (a whole area, the runs of a sweep) is refused, not imported in part. On
narrow screens, the two columns sit one below the other.

## REST API

Every path below is relative to the application's base path, which is `/simulator` (see
"Installing on the server"): `GET /api/me` is served at `/simulator/api/me`.

| Method | Path | Description |
|---|---|---|
| GET | `/api/me` | the browser's area (id and space used) |
| GET | `/api/me/export` | the whole area (.zip) |
| DELETE | `/api/me` | cancels the simulations, deletes the area and the cookie |
| GET | `/api/scenarios/public` | public scenarios |
| POST | `/api/scenarios/public/{id}/copy` | copies a public scenario into the area |
| GET | `/api/scenarios/public/{id}/export` | downloads a public scenario (.json) |
| GET / POST | `/api/scenarios` | my scenarios / create |
| GET / PUT / DELETE | `/api/scenarios/{id}` | read (with `ETag`) / replace (`If-Match`) / delete |
| GET | `/api/scenarios/{id}/export` | downloads the scenario (.json, without the id) |
| GET | `/api/scenarios/export` | downloads every scenario of the area (.zip, one .json each) |
| POST | `/api/scenarios/import` | imports `files` (.json or .zip), multipart; returns the created and the refused ones |
| POST | `/api/runs` | runs: `{"scenario": {...}}` or `{"scenarioId"}`, `{"publicScenarioId"}` |
| GET | `/api/runs`, `/api/runs/{id}` | my runs / detail with the names of the results |
| GET | `/api/runs/{id}/events` | live progress (SSE, `progresso` event) |
| DELETE | `/api/runs/{id}` | cancels (if active) or deletes |
| PUT | `/api/runs/{id}/pinned` | pins (`true`) to escape retention |
| GET | `/api/runs/{id}/config` | the exact configuration used |
| GET | `/api/runs/{id}/export.zip` | the whole run: manifest, configuration and results as CSV |
| GET | `/api/runs/{id}/export.nwb` | the finished run as a Neurodata Without Borders file, made by `pyremoto` on servers with Python (`REMOTO_PYTHON_COMMAND`); 404 elsewhere, 409 before the run is done |
| POST | `/api/runs/import` | imports the .zip of a run (`file`, multipart), the one of `export.zip` or the folder of `remoto run` zipped, as a new run of the area |
| GET | `/api/runs/{id}/results/{name}.csv` | result as CSV |
| GET | `/api/runs/{id}/results/{name}.png` | figure as PNG |
| GET | `/api/runs/{id}/menu` | menus of the results screen for the run (original engine) |
| GET | `/api/runs/{id}/view?type=&element=&nucleus=&neuron=&graphic=&spec=...` | one chart or table of the results screen, as JSON |
| GET | `/api/runs/{id}/view.csv?...` | the same, as CSV (the old site's "file" option) |

Requests that change data require the CSRF token (the `XSRF-TOKEN` cookie → the `X-XSRF-TOKEN`
header). Errors follow RFC 9457 (`application/problem+json`), the 403 of a request under
`/api/` without the token, or with an invalid one, included: its `detail` says how to send it.

The same API, described in OpenAPI and generated from the controllers themselves, is at
`/simulator/v3/api-docs`, and Swagger UI shows it at `/simulator/swagger-ui.html` — with
"Try it out", which sends the CSRF header on its own. The description comes from springdoc
(`springdoc.*` in `application.yml`, and `OpenApiConfig`); `SPRINGDOC_APIDOCS_ENABLED=false`
and `SPRINGDOC_SWAGGERUI_ENABLED=false` turn each of the two off. The table above is the
summary; the OpenAPI document is the one that cannot fall out of date.

## Scenario format (schemaVersion 1)

```json
{
  "name": "Soleus contraction",
  "description": "…",
  "schemaVersion": 1,
  "seed": 17,
  "durationMs": 5000,
  "stepMs": 0.05,
  "engine": "legacy",
  "legacy": { "format": "remoto-legacy-db/1", "idConfiguration": 17, "tables": { "…": "…" } }
}
```

The same configuration + the same `seed` + the same engine version reproduce the result bit for
bit.

The `engine` field chooses the engine. There is one, `"legacy"` (the default when the field is
missing), which reads the model configuration from the `legacy` field, described below; the field
remains for future engines that read the same scenario. An unknown engine is refused with `400`. A
provisional engine, with a simplified set of motoneurons per nucleus driven by a command current
and a noise (the `nuclei` field), served as a demonstration while the models were being ported and
was removed; old runs of it still open, with the simple charts.

## Original engine (`legacy`)

The published ReMoto models (S/F motoneurons with active dendrites, conductances, Markov,
interneurons, synapses with depression/facilitation, Hill/Raikova/SOCDS, spindle, GTO, joint) run
on the new platform **with the same results, bit for bit, as the numerical code of the old site**,
apart from the deliberate differences below (a seed, and the synaptic decay of 2011) and the
corrections made since, each with a suffix of its own in the engine version:

- **Ported to `remoto-core`:** the models live in `br.remoto.core.model` (channels, synapses,
  membranes, afferent fibers, tracts, signals, stimuli, motor units, muscles, spindles, GTOs,
  joints), and the assembly of the network and the simulation loop in `br.remoto.core.simulation`:
  the `Simulation`, the factories, the classes of each element (which tie the configuration to the
  models) and, in `simulation.setup`, the `Configuration` with the objects the editor edits. The
  original code (104 files from the `src/` of the parent repository, which used to live in the
  `remoto-legacy-model` module) was replaced slice by slice, and the module ceased to exist;
  Struts, JSPs, applets and the old JFreeChart had already left the repository.
- **Reproducible:** the original code used `Math.random()` and `new Random()` with no seed. Now
  every one of those calls goes through `Rng` (`br.remoto.core.model.random`), one generator per
  thread which the engine initializes with the scenario's `seed`.
- **Synapse decay fix (suffix `syn1`):** in December 2016 the parent repository
  replaced, in `MultSynapticConductance` (today `SynapseGroup`, in `remoto-core`), the time since
  the last event (`t − t0`) by the integration step in the decay of `Ron` and `Roff`. Since `ron`
  and `roff` only change when a pulse begins or ends, the conductance became frozen between
  events: an isolated spike rose to a seventh of the peak and decayed no further. The engine goes
  back to the closed-form solution of Lytton (1996), which is the one of the 2011 version and the
  one in force when the 2015 paper was configured; `SynapseGroupTest` compares the conductance
  with that solution. Results from different engine versions are not comparable.
- **Coincident synaptic events (suffix `syn2`):** when two synaptic events fell in the same
  integration step, the aggregation in `SynapseGroup` overwrote the first contribution instead of
  accumulating it, so the charge of every coincidence but the last was lost. Fixing it raised the
  force of the soleus pool by 17.3% at the default step, and inverted what had looked like a bias
  of the integration step. `SynapseCoincidenceTest` pins it.
- **Interpolated spike instant (suffix `int1`):** the instant of a threshold crossing is now
  interpolated inside the step instead of being rounded to the step grid, which is what a hybrid
  of Runge-Kutta with discrete events needs if the event time is to carry more precision than the
  grid.
- **Portable arithmetic (suffix `strict1`):** the transcendental functions of the core go through
  `StrictMath`, whose result is specified bit for bit, instead of `Math`, which the JVM may replace
  by an intrinsic of the architecture. Before it the same scenario gave different output on x86-64
  and on arm64. It moved the output on x86-64 as well, and eleven golden-master references were
  regenerated, which is why it is a suffix of the version and not only a note about platforms.
- **An exponential of the core (suffix `exp1`, issue #253):** the channels of the motoneurons and the synapses take
  their exponentials from `Exponential`, in plain Java, whose bits are the same on every machine as those of
  `StrictMath` are. The powers of the gates are multiplications, and the end of a step is exactly the start of the
  next. No equation changes, only the last bit of the results. Details in `MODEL-NOTES.md`, section 1.
- **The decimals of the tables (suffix `num1`, issue #264):** a value of the tables of a scenario keeps 10 decimals.
  The old database had columns of 4, and the reader and the save of the editor went on rounding to them without notice:
  one pulse every 15 s, 0.06667 Hz, ran at 0.0667 Hz, and 0.00005 was 0. No public scenario has a value with more than 4.
- **Each synaptic noise reaches its own neuron (suffix `nsw1`, issue #168):** the engine makes one
  noise generator of each type that is on for each motoneuron and each Renshaw cell, but the
  original wired a motoneuron to the generator at its own place in its nucleus, counted among the
  generators of every nucleus, and a Renshaw cell to every generator with its index. With more than
  one nucleus the motoneurons of the MG and of the LG shared the generators of the soleus with its
  motoneurons, and those made for them reached no one; the Renshaw cells of each side had their own
  spontaneous firing and that of the cell of the other side; and with both noises of the
  motoneurons on, each motoneuron took one generator only, made for another. Each generator now
  reaches the neuron of its own nucleus with its index, as in the Fortran of the model. With one
  nucleus and one noise nothing changes; the references of `legacy-full-model`, C4, C5
  and A9 were regenerated. `NoiseWiringTest` pins it.
- **The Golgi tendon organ in seconds (suffix `gto1`, issue #196):** the source writes the filter of
  the tendon organ with the time in seconds, and the original gave it the step in ms, so after a
  rise of the force the Ib rate came down in 0.5 and 5 ms, in place of 0.5 and 5 s. The steady rate
  is the same. Only the scenarios with Ib fibers change, `legacy-full-model`,
  `legacy-postural-control` and `legacy-position-task-ia-ib`, and their references were regenerated.
  `CragoTendonOrganTest` pins it against the solution of the equation; measures in
  `MODEL-NOTES.md`, section 44.
- **Pulses at their own instants, and a stable step (suffix `evt1`, issue #219):** the pulses of the
  channels and of the synapses ended, and those of the synapses also started, at the first evaluation
  that found them due, up to half a step late, which is what the original does. They now do so at their
  own instants, and the sustained calcium current turns on and off where the soma crosses its threshold.
  A synapse whose pulse was extended by a second spike no longer holds open the ones that started
  after it, which gave 11% too much conductance with 120 axons at 300 spikes/s each. The force of
  `legacy-soleus-contraction`, at 333 spikes/s, falls 15.5%; with slow commands it hardly changes
  (`MODEL-NOTES.md`, section 8.2).
  The two compartments of the pulse membrane, and the interneurons, advance by an implicit method of
  fourth order (Lobatto IIIC) in place of the Runge-Kutta, which was unstable at 0.05 ms after each
  spike in part of the FR units of the ankle profile. The same motoneuron in NEURON was the
  reference: `MotoneuronAgainstNeuronTest` keeps the two within 0.1 ms in 1 s at the default step;
  measures in `MODEL-NOTES.md`, section 2.3. Every run with spinal neurons changes, and the
  references were regenerated.
- **The receptor apart from the electrode in the afferent fibers (suffix `aff1`, issue #220):** the
  original writes the spike of a receptor with the instant at which it will pass the point of the
  stimulus, and counts the refractory period from there. So after each spike the fiber also waited for
  the conduction time, even with no stimulus, and a stimulus given in the meantime was ignored. The
  fiber now keeps the two instants: the refractory period of the receptor counts from its own spike,
  the stimulus finds the axon refractory only after a spike has passed, and a spike of the stimulus and
  one of the receptor that meet on the way annihilate, as in the motor axon. Only the runs in which a
  spindle or a tendon organ makes a fiber fire change, and their references were regenerated.
  `AfferentFiberTest` pins it; measures in `MODEL-NOTES.md`, section 5.
- **A sample per step at a step above 0.05 ms (suffix `dec1`):** the series of the muscles, the
  tendons, the receptors and the joint are thinned to 20 kHz by the whole part of the ratio of the
  two frequencies, which is 0 when the step is above 0.05 ms, and each of them came out with its
  first sample only. The simulation itself was right: the spikes, the EMG and the stored signals
  had every step. At 0.05 ms or less nothing changes, and no reference was regenerated.
  `SampleTest` and `CoarseStepSeriesTest` pin it.
- **The persistent sodium of the continuous membrane (suffix `nap1`, issue #221):** the conductance of the
  persistent sodium is a density times the area of the soma, and the area, in cm², was multiplied as
  if it were in µm². The current was 1e8 times too small, so releases 4.1.0 to 4.11.0 ran that
  membrane without it. Only the membrane with continuous kinetics has the current: the pulse
  membrane, and every scenario with it, is untouched. The ten public scenarios with the continuous
  membrane changed, and their references were regenerated; nine of them have a new command, found
  again for the same mean torque or angle. `PersistentSodiumTest` compares the conductance with the density times the
  area, where the test of before compared only the motoneurons with one another; measures in
  `MODEL-NOTES.md`, sections 2.1 and 10.
- **The step of the continuous membrane (suffix `jst1`, issue #223):** in each step the dendrite, the
  gates and the soma took turns, each with the others frozen, so each action potential came a little
  off its time and the errors added up: at 0.05 ms, up to 20 ms in 2 s against NEURON in an isolated
  motoneuron. The two potentials and the six gates now advance together, and an action potential in
  three parts of the step; the difference is 0.04 ms or less. The mean force changes by about 0.1%, the
  number of spikes by 0.2 to 0.4%, and a whole simulation takes about 12% longer (median of 12 pairs of runs). It changes the same ten
  public scenarios as `nap1`, and no other. A step above 0.05 ms is taken, in this membrane, in parts of 0.05 ms or
  less. `ContinuousMembraneStepTest` compares the default step with a fine one; measures in
  `MODEL-NOTES.md`, sections 2.1 and 43.2.
- **The draw of a random injected current (suffix `inj1`, issue #224):** the original drew the *random* shape
  each time the integration asked for the current, 4 times per step. With `jst1` the number of times came to
  depend on the state of the motoneuron, and the draws of the whole network shifted with it. The current now
  takes one draw per step, held during it, in the motoneurons and in the interneurons; the other shapes are
  still evaluated at each instant. With the same peak the noise in the potential is 1.9 times that of the original.
  No public scenario has such a current. `RandomInjectedCurrentTest` counts the draws; measures in
  `MODEL-NOTES.md`, section 43.2.
- **The force-velocity relation of the Hill type muscle (suffix `hfv1`, issue #240):** the original, like the
  Fortran ReMoto_AIDP, kept the formula of the shortening up to a lengthening of 0.1 optimal lengths per second. Its
  sources, Cheng, Brown and Loeb (2000) and Elias (2013), switch to that of the lengthening at 0. So a fibre that
  lengthened slowly had too little force (at 0.05 L0/s, 1.045 of the isometric one in the slow fibres, against 1.079),
  the force jumped by up to 10% at 0.1, and the muscle oscillated there from one step to the next, with an acceleration
  of up to 131 m/s² that the spindle received. The switch is now at 0, where both formulas give 1. It changes 24 of the 26
  public scenarios with the Hill type muscle (two never activate a muscle), and no other. `HillForceVelocitySwitchTest` holds the values of the
  sources and the slow ramp; measures in `MODEL-NOTES.md`, section 7.
- **The white noise of the filtered EMG (suffix `wno1`, issue #241):** the original drew it from 0 to the mean of |EMG| times `noiseEMG`.
  Most of it was a constant level, which the band-pass filter removes, and a quarter of the noise was left. It now goes from −2 to 2 times that
  value: zero mean, and the mean absolute value that Cisi (2007) gives to the ratio. It reaches `emg-<nucleus>`, `emg-eletrodo-<muscle>` and the EMG
  of the results screen; the raw EMG has no noise and does not change. The public scenarios say 0.175 in the place of the 0.7 of the database, so
  their noise after the filter keeps its size. `WhiteEmgNoiseTest`.
- **A type with one motoneuron or motor unit (suffix `one1`, issue #242):** the original gave it the first value of each of its ranges, and now
  it has the middle, as Cisi (2007) says. Of the public scenarios it changes `legacy-identification-soleus` and
  `legacy-identification-soleus-renshaw`, whose lateral gastrocnemius has one unit S. `SingleUnitTypeTest`.
- **A queue per delay in the groups of synapses (suffix `sqo2`, issue #172):** the synapses of one
  compartment of a neuron share one queue of the spikes received, which the original takes out in
  the order they were fired, so where their delays differ a spike through the short delay waited for
  one fired before it through the long one, and started with it. A group with more than one delay
  now keeps one queue per delay; a group with one delay keeps the queue of the original, spike for
  spike. Only `legacy-full-model` and `legacy-postural-control` have groups with two delays (the
  group II interneurons on the motoneurons), and their references were regenerated: in the second
  the body falls 17 to 36 ms later, and in the first the changes stay within the spread of the
  seeds. Since `evt1` every group takes its spikes in the order of their arrival. Measures in
  `MODEL-NOTES.md`, section 21.5.
- **The engine version is the contract.** It is written into every run's manifest and into the
  provenance of every exported CSV, and the whole point of the suffixes is that a number means
  something only next to the engine that produced it. A change in engine behavior and the suffix
  for it belong in the same commit: `strict1`, `syn2` and `int1` were added to the code before they
  were added to the version, and until then runs that produced different numbers were labeled
  `syn1`.
- **No prints in the loop:** the original code printed to the console at every step of every
  descending tract (`"Poisson " + mean`), at every firing of a synapse with dynamics, at every
  step of the position task and of the spindle simulator, and for every neuron and synapse
  created. That was removed, as were the debugging prints of the assembly; the error messages and
  the model creation warnings were kept.
- **Performance:** synapses and muscle force without text lookups at every step, and parallel
  update of the neurons, with the same result bit for bit (see [Performance](#performance)).
- **Configuration without a database:** each configuration of the old HSQLDB becomes a JSON
  scenario with the rows of each table (format `remoto-legacy-db/1`, without the USER table). To
  run, those rows become typed parameters in `remoto-core` (`br.remoto.core.model.config`: one
  record per table, gathered in `ModelConfig`), and `ConfigurationAssembler` (the reading of the
  original `ConfigurationDAO`, without JDBC) builds the `Configuration` from them, with the same
  mapping as always. The reader (`LegacyTablesReader`) reproduces what HSQLDB did:
  the half of the last place going down (at 10 places, and not at the 4 of its columns: suffix
  `num1`, above), a decimal in an integer column truncated,
  null read as 0, and the row order of the `ORDER BY` of each query of the DAO, with the same
  sorting algorithm as HSQLDB 2.7.3. That algorithm is not stable, and the order of ties (the
  tracts of one nucleus, for example) decides the order in which the neurons are created and, with
  it, the order of the draws. Saving from the editor also does without the database:
  `ConfigurationTables` (in `simulation.setup`) generates the rows the original `saveConfiguration`
  inserted, and `LegacySchema` (the original schema, in `legacy-schema.sql`) does to them what
  HSQLDB did: the same types and roundings (`setDouble` goes through `BigDecimal.valueOf`),
  `NOT NULL`, the primary key and the order of the `SELECT` (that of the primary key, or that of
  insertion in the tables without one).
- **Outputs:** `forca-<nucleus>` (N), `disparos-<nucleus>` (motoneurons), `torque` (N·m) and the
  EMG of each muscle, in mV:
  - `emg-bruto-<nucleus>`: the sum of the MUAPs of the motor units (the original
    `instantMuscleEMG`, with attenuation);
  - `emg-<nucleus>`: what the results screen of the old site showed by default — the raw EMG with
    noise (uniform, of zero mean, with a mean absolute value of the mean of |EMG| times the `noiseEMG` of the configuration) and a 50 to 1000 Hz
    band-pass (`emg.BandPassFilter`, the original `ButterworthImpulseInvariance`). In the original code that calculation lived in the
    charting layer (`ResultDisplay`); now the engine does it at the end of the simulation. The
    noise comes from a generator with the scenario's seed instead of `Math.random()`, and has zero mean (engine `wno1`, below).

  Besides those, the engine records the data of the [results screen](#results-screen): the series
  of the muscle (length, velocity, acceleration, activations, forces of the elements, pennation
  angle, normalized force), of the tendon, of the musculotendon, of the spindle (Ia, II) and of
  the GTO (Ib) and of the joint (angle, velocity, centers of mass and of pressure, torques,
  disturbance); the spikes of each group (motoneurons at the soma and at the terminal, afferents
  at the terminal and at the stimulus point, interneurons and tracts by type); the mean ISI each
  type of tract used; tables with the properties of each motoneuron, interneuron, afferent and
  motor unit; the signals of the stored neurons (Vs, Vd, conductances and the injected current,
  one table per neuron); the raw EMG without attenuation and that of each stored unit; the summary
  of the spikes (the "summary" page of the old site); and the `catalogo`, which describes every
  output. All of that is already computed by the simulation: nothing is drawn at random and the
  basic outputs do not change. The mean ISI of the tracts and the injected current are recorded
  during the simulation, with the value the model used, because the random and gamma signals draw
  at every evaluation and cannot be recomputed afterwards. Two series of the original were
  divisions by zero and no longer come out: the rate of the tendon organ of a muscle with no
  active Ib fibers (the original divides the rate by their number: NaN, then infinity) and the
  normalized force of a muscle with no motor units (maximum force 0). No fiber read the first one,
  so the dynamics do not change; only the "complete" hash of the golden master of 17 changed. In
  the summary of the spikes, the frequencies (of the first interval, of the first four and of the
  steady state) come from the distinct instants of the train, in order: the reset of a tract
  records a spike that may coincide with the first one, and the noises of Gaussian intervals
  sometimes repeat an instant, which gave an interval of 0 and an infinite frequency (the
  "complete" hash of 42 changed because of that). The spike count is still that of the train.

### Guarantees (tests in `br.remoto.core.engine.legacy`; those of the editor, in `remoto-web`)

| Test | What it guarantees |
|---|---|
| Original database × reference | The 30 configurations of the original database (40 ms, seed = ID) match hashes generated when the configuration was still assembled by the original `ConfigurationDAO` reading from HSQLDB (before that, a test compared the two paths field by field) |
| Export without HSQLDB | The export reads `remoto.script` directly and reproduces the scenarios of `scenarios/` that came from it, apart from the description, written by hand in those that had none, and the gamma tracts of 24 and 42, published as Poisson (the three of the old site had been exported by HSQLDB) |
| No NaN in the series | In configurations 17 and 18, no series has NaN or infinity: the tendon organ with no Ib fibers and the normalized force of a muscle with no motor units do not come out; the summary of `legacy-descending-tract`, with repeated spikes at t = 0, has no infinite frequency (`LegacyEngineTest`) |
| Complete model | `legacy-full-model.json` turns on every element of the model, and each one (muscles, spindles, GTOs, afferents, interneurons, tracts, joint) appears in the outputs |
| Signals over time | With the imposed angle, the ankle follows the initial angle plus the signal, and the length and the spindles follow it; with the modulated fusimotor drive, nothing changes before the signal starts, and the static one increases the firing of the IIs; in the isolated spindle, the dynamic one increases the Ia on stretch and the static one the II (`SignalsOverTimeTest`, `SpindleTest`); `legacy-stretch-reflex.json` imposes the trapezoid |
| Stimulus and afferents | By current, the pulse width does not change who fires; by charge, the 1 ms pulse recruits almost the same axons and the 0.2 ms one none; each width needs the intensity of the Lapicque curve (`LeakyChargeTest`); the chosen gamma order changes the regularity of the afferents, and 0 is that of the original (`NerveAndAfferentOptionsTest`, `AfferentFiberTest`) |
| Node of Ranvier | At rest, the node sits at the resting state of table 1 of Howells et al. (2012); the threshold of the configuration holds for a 1 ms pulse; the intensity-duration constant comes out of the model, around 0.4 ms in the motor and 0.5 ms in the sensory one; there is refractoriness (`AxonNodeTest`); in the motor one, the 1 ms pulse recruits almost the same axons as the current threshold, and the 0.2 ms one none (`NerveAndAfferentOptionsTest`) |
| projectFR examples | The 16 scenarios of projectFR are what the generator produces, and each one validates and runs (`ProjectFrExamplesTest`) |
| ReMoto_AIDP tasks | The 6 scenarios of ReMoto_AIDP are what the generator produces, and each one validates and runs (`AidpExamplesTest`) |
| Conduction block | With 10% of the nucleus blocked, the 90 slowest motoneurons fire at the soma but carry no spike to the terminal, and the fastest ones do; with the whole nucleus blocked, the soleus produces no force; the fraction is kept in `settings` and comes back on reopening, and outside [0, 1] it is refused (`AxonConductionBlockTest`) |
| Velocities from a truncated Gaussian | With the soleus of S1 of ReMoto_AIDP (mean 18 m/s, deviation 7.4 m/s, from 5 to 40 m/s), the 900 axons of `legacy-h-reflex-m-wave` stay inside the window, grow with the index, and have the mean and the deviation of the cut Gaussian (18.62 and 6.86 m/s, by integration); they are the same with another seed, and the other columns of the tables of motoneurons and afferents are those of the run without the key; an afferent takes its own ("SOL:Ia"); the key is kept in `settings`, and a window that cannot be drawn is refused (`AxonVelocityDistributionTest`, `TruncatedGaussianTest`) |
| Loss of motoneurons | With 10% of the soleus lost, units 811 to 900 fire neither at the soma nor at the terminal in the M wave and the H reflex of `legacy-h-reflex-m-wave`, and their force and EMG are zero; the units that stay fire at the same instants in the M wave, and the tables of motoneurons and motor units are the same, row by row; with the whole pool lost, the Renshaw cells of `legacy-antidromic-stimulation` fire as when the nerve is not stimulated, spike for spike; the fraction is kept in `settings`, and outside [0, 1] it is refused (`MotoneuronLossTest`) |
| Reinnervation | With 10% of the soleus lost, every unit that stays has the same factor, and its maximum force, summed, is that of the units that stay plus the given fraction of that of the lost ones: with 1 that of the whole pool, in the critically damped, Hill, Raikova and Hill–Raikova muscles; with a pulse of 60 mA on the tibial nerve of `legacy-h-reflex-m-wave`, the 810 units that stay fire at the same instants, and the M wave and the force before the H reflex are those without reinnervation times the factor, which the table of the motor units shows in the twitch and the MUAP; without a loss the outputs are the same, bit for bit; the fraction is kept in `settings`, and outside [0, 1] it is refused (`ReinnervationTest`) |
| Unequal reinnervation | On pools built in the test, with any loss and fraction, the units that stay adopt the fraction of the maximum of the lost ones, to 1e-12, and a lost unit adopts nothing; one lost unit hands its fibers to eight units, the two largest 0.35 each, then 0.1, 0.03 and 0.02, and with three units that stay the first three weights scaled to 1; another generator gives other shares (`NeighborReinnervationTest`); with 10% of the soleus lost, the same sum of maximum force as with the uniform rule in the critically damped, Hill, Raikova, Hill–Raikova and distribution-moments muscles, with factors that differ and 200 to 600 of the 810 units that stay adopting nothing; with a pulse of 60 mA the units fire at the same instants as with the uniform rule and the table of the motor units is the same but for the twitch and the MUAP, each multiplied by its own factor; `"uniform"` gives the outputs without the key, bit for bit; the rule is kept in `settings` and comes back, `"uniform"` is not stored, and another value is refused (`ReinnervationTest`) |
| F wave | With probability 1 and without the reflex, every one of the 900 motoneurons of the soleus invaded by a pulse of 60 mA sends one discharge back, which reaches the terminal 2 × (latency from the stimulus to the spinal cord) + 1 ms after its spike of the M wave, within three steps, and the somas fire once; with the reflex, only the somas it did not fire before the volley arrived give an F wave, and the reflex discharges collide with the volley; with 0.05, 49 and 42 of 900 units with two seeds of the run, the same units with the same seed and the same M wave; in the train of `legacy-antidromic-stimulation` (60 and 120 Hz) the discharge collides with the next volley, so each soma gets every other volley and only the last discharge reaches the muscle; 0 gives the outputs without the key, bit for bit; the probability is kept in `settings` and comes back, 0 is not stored, and 1.5 is refused (`FWaveTest`); without the key the invasion stops at the soma (`FWaveAbsenceTest`); the generators of the 900 motoneurons draw as independent draws, 45 ± 6.5 below 0.05 (`RngMembersTest`) |
| Fasciculations | At rest in `legacy-h-reflex-m-wave` with the nerve off, where the soleus never fires and the EMG is 0: a rate of 0, with either origin, gives the outputs without the keys, bit for bit; at 2 Hz for 250 ms, 431 discharges of the 900 units, where 450 ± 21 are expected, and an index of dispersion of the counts of the units of 1.05; each discharge of the terminal invades the soma after the whole axon (the end plate to the stimulus and the stimulus to the spinal cord, each rounded to the step), or a step later, and each one of the soma end reaches the terminal after the same time, 181 discharges each; every potential of the EMG at rest starts at a discharge, one potential per discharge but those that overlap (0.03 Hz for 600 ms: 19 discharges, 14 potentials); with a pulse of 60 mA after discharges at 20 Hz, the units whose discharge was still below the stimulus (73), had passed it less than the refractory period before (15) or left the terminal while the spike of the stimulus came down (65) give no spike at the time of the M wave, and the others answer (747); with the recurrent discharge at 1, each fasciculation with no other spike of its unit within the way there and back comes back 31.35 to 37.50 ms later (169); the same seed draws the same with 1 and 3 threads, and another seed draws others; lost motoneurons do not fasciculate, those that stay fasciculate as without the loss, and with all the fibers of the lost half of the pool adopted by the same rule the EMG is that of the pool without reinnervation times 5.357; the keys are kept in `settings` and come back, the defaults are not stored, and −1, 101 and `"soma"` are refused (`FasciculationTest`; seed 1, 3 for the EMG; step 0.05 ms) |
| Crosstalk of the EMG | In `legacy-h-reflex-m-wave` with the two gastrocnemii turned on and a pulse of 60 mA: fractions of 0 give the outputs without the key, bit for bit, and no electrode output; with 0.1 and 0.2 from the medial and the lateral gastrocnemius to the soleus and 0.05 from the soleus to the lateral gastrocnemius, the raw EMG at each electrode is, at every sample, the raw EMG of its muscle plus those fractions of the others, to the last bit, and the filtered one that sum with the noise and the filter of the muscle, to 1e-12 mV; every other output is the same; −0.1, 1.5 and NaN are refused (`EmgCrosstalkTest`; seed 1, 30 ms, step 0.05 ms); "SOL>SOL" is refused by the validator (`ScenarioValidatorTest`), and the editor writes, reads back and checks the fractions (`LegacyEditorTest`) |
| Presynaptic inhibition | In `legacy-h-reflex-conditioned` with the conditioning pulse 10 ms before the test pulse and the Ia afferents of the tibialis anterior inhibiting the Ia terminals on the soleus motoneurons (latency 1 ms, time constant 100 ms): with a gain of 0 the outputs are those without the key, bit for bit; the H reflex falls from 1.69 mV (408 spikes) to 0.37 mV (57) with a gain of 0.5 and to no spike with 1, while the M wave before 30 ms keeps its spikes and its EMG; with four threads the outputs are those of one; the key is kept in `settings`, and a gain outside [0, 1], a latency or a time constant not above 0, a missing field or a source that is not in the scenario are refused (`PresynapticInhibitionTest`) |
| Latency and duration of a response | On a response of known shape, a first phase from 12 to 16 ms that reaches the threshold at 12.1 ms, the latency from a stimulus at 10 ms is 2.1 ms and the duration 3.9 ms, with or without the stimulus given; a window that begins inside the response, a first phase cut by the window or a series on the baseline give no number, and a measure without a window, or with the stimulus inside it, is refused (`ResponseMeasureTest`); `pyremoto.evoked_response` gives the same numbers on the same response, and on `legacy-h-reflex-m-wave` those of `remoto sweep` (`test_analysis.py`, `test_engine.py`) |
| Modulation of the persistent currents | In `legacy-bistability`, the factor reaches every motoneuron of the soleus, with either membrane, and no other pool; the settings keep it only when it is not 1. On the smallest motoneuron and unit 600, in isolation, under the same triangular ramp of current in the soma (0 to 30 nA and back in 10 s), the paired-unit ΔF is about zero without the persistent currents and grows from 0.25 to 0.5 and to 0.75, the current that recruits the test unit falls and the hysteresis of the current grows (`PersistentModulationTest`). That 1 changes nothing is `PublicScenariosTest`'s |
| Persistent calcium current of the pulse membrane | With `"sustained"` the threshold of the calcium is that of the spike less 5.2 to 4 mV in every motoneuron of `legacy-delta-f-ta`, and the threshold of the spike and its draw do not move; in the soleus of `legacy-command-20-hz`, whose tables already follow the rule, the thresholds are the same with the option and without it, to 1e-9 mV; the channel held open follows 1 − exp(−αt) and closes with exp(−βt), where that of the original stays near α/(α + β); with a gain of 0 the potential of the soma is the same, bit for bit. With the thresholds of Elias, Chaud and Kohn (2012) and a gain of 0.60, the largest current that reaches the soma is 14.9 nA, against 15.04 in the article (14.3 with the thresholds of the tables, 5.7 with the channel of the original), and an S unit recruited at 2.0 nA stops at −0.5 nA, against 1.9 and −0.25; with a gain of 0 there is no hysteresis (`PersistentCalciumOptionTest`) |
| Loss of afferent fibers | In `legacy-h-reflex-m-wave` with the pulse at 14 mA and 25% of the Ia afferents of the soleus lost, the lost ones are the 100 of the highest index, whose mean threshold is below that of the others, and no other type loses any; the fibers that stay draw the same thresholds and velocities. A loss of 0 gives the outputs without the key. With 0, 10%, 20% and 40% lost the H reflex falls at each step and is gone at 40%, with no motoneuron of the soleus firing in it, and the EMG before 28 ms, the M wave, is the same sample by sample; with 20% lost the stimulus fires exactly the fibers it fired among the 320 that stay. The settings keep the loss only when it is above 0, and a fraction below 0, above 1 or not a number is refused (`AfferentLossTest`) |
| Twitch of Raikova as the activation of the Hill muscle | One spike gives at each instant the saturation of the twitch of Raikova, 1 at the contraction time; two spikes add before the saturation, and a spike stops counting at 10 half relaxations; the S unit goes to the first type, the FR to the second, both over the sum of every unit; the key reaches the Hill muscle of its nucleus in the network of `legacy-force-task`, is kept in `settings`, and an unknown activation is refused (`HillRaikovaActivationTest`) |
| Acceleration of the Hill muscle of ReMoto_AIDP | In the same state of the soleus, the acceleration of the original is cos² α times that of the Fortran, both vanish where the tendon force is the contractile force times cos α, and the default is the original's (`HillAccelerationTest`); the key reaches the Hill muscle of its nucleus and no other in the network of `legacy-force-task`, is kept in `settings`, and an unknown acceleration is refused (`HillFortranAccelerationTest`) |
| MUAP of the Fortran ReMoto | With one spike, A = 1 mV and λ = 1 ms, the two curves peak at 0.5104 and 0.69 mV, and those of the original at 1 mV; on `legacy-h-reflex-m-wave` with the soleus in `"fortran"`, every output but the EMG is that of the run without the key, the amplitude of the 900 units is the original's times a factor of mean 1 and deviation 0.05, and it changes with the seed; the key is kept in `settings`, and an unknown model is refused (`FortranMuapTest`) |
| Order series of the tracts | With the order 10 until 2000 ms and 1 afterwards, the 400 fibres of the command of `legacy-force-task` have intervals with the coefficient of variation of each order, 0.316 at 40 Hz and 1 at 250 Hz (median fibre by fibre, within 5%); before the first point the order of `tractStd` holds; the series is kept in `settings`, and one with an order that is not positive, times that go back or no point is refused (`TractOrderSeriesTest`) |
| Spike trains given to a tract | The spikes that the generator of the 400 axons of `legacy-motor-unit-pool` fires in 300 ms, given back as trains, give every output of the motoneurons, the muscles and the joint the same, character by character; only the outputs of the tract change, its spikes without the record of the reset and its mean interval gone; with the step of 0.05 ms, a spike at 100.02 ms goes out at 100.0 ms and one at 100.03 ms at 100.05 ms; a number of trains other than the quantity of the tract, times below 0 or that go back are refused, and the settings keep the trains (`TractSpikeTrainsTest`) |
| Rate series | The "series" shape interpolates the points, makes steps and is 0 outside the window; the 100 axons of CM_ext follow 0 Hz, a step to 200 Hz and a ramp back (around 2000 spikes on the plateau and 1000 on the ramp); the series is kept in `settings` (`ModulationTest`, `TractSeriesTest`) |
| Batch protocols | The parameter changes a table cell, the `settings`, the seed or the duration; the measures; in the H/M curve of configuration 17, with no current no motoneuron fires in the window of the M wave and, with 40 mA, all of them do; in force variability, the longer interval gives less force; in the conditioning of the H reflex, the conditioning pulse of each simulation falls at the interval asked for and the reciprocal inhibition reduces the reflex (`SweepTest`); `remoto sweep` writes one row per simulation (`RemotoCliTest`) |
| Decay with distance | With decay in the synapses of the CM_ext tract on the soleus, the share of the tract in the conductance of each motoneuron falls and is larger in the middle of the nucleus than at the ends; the value is kept in `settings` and comes back on reopening (`SynapseDistanceDecayTest`) |
| Reproducibility | Same seed gives identical outputs; a different seed, different outputs |
| Wiring of the noise | In `legacy-identification-triceps-20-hz` (three motor nuclei; one or both noises of the motoneurons on) and `legacy-full-model` (four motor nuclei and the Renshaw cells of two; their spontaneous firing alone, or every noise on), each generator reaches the motoneuron or the Renshaw cell it was made for and no other, and each of them receives one generator of each type that is on (`NoiseWiringTest`) |
| Golden master | The outputs of configurations 17, 24 and 42 of the database (the three public scenarios of the old site, as they are there), with 40 ms, match the hashes in `golden-master.properties` (force, spikes and torque in one hash; EMG in another; every output, those of the results screen included, in a third) |
| Editor × original DAO | Editing every screen at once and saving gives the same tables the original `saveConfiguration` wrote to an HSQLDB, in the three public scenarios of the old site (`LegacyEditorTest`); saving without editing preserves the tables and the simulation (`LegacyStoreTest`) |
| Synapse × analytical solution | A synapse driven as in the Runge-Kutta follows the closed-form solution of Lytton (1996): it rises during the pulse and decays afterwards (`SynapseGroupTest`, in `remoto-core`) |
| 1 thread × 4 threads | The three public scenarios of the old site give identical outputs with any number of threads, and a worker thread cannot draw at random (`ParallelUpdateTest`) |

When porting or refactoring a model, the golden master shows at once whether the result changed.

### Exporting configurations from the old database

```bash
java -jar remoto-cli/target/remoto-cli.jar export-legacy --db legacy-db/remoto --list
java -jar remoto-cli/target/remoto-cli.jar export-legacy --db legacy-db/remoto --owner guest --out exported
java -jar remoto-cli/target/remoto-cli.jar export-legacy --db legacy-db/remoto --id 34,41 --out my-scenarios
```

The files are named by the number and the title in the database
(`remoto-17-default-soleus-contraction.json`), the names the public scenarios had until release
4.9.0. The folder is `./exported` by default. Not `scenarios/`: the public scenarios that came from
the same configurations were corrected after the export (names, descriptions, the distribution of
CM_ext in 24 and 42), and the page would list the export beside them. A file that already exists is kept, and nothing is written, unless `--force`.

### Batch protocols

`remoto sweep` runs a scenario once for each value of a parameter and writes to `sweep.csv` one
row per simulation, with the value and the measures (`br.remoto.core.protocol`). Three protocols are
ready:

- `--protocol hm`: the recruitment curve of the H reflex and the M wave. It varies the intensity
  (mA) of the stimulus of a nerve (`--nerve`, PTN by default) and measures the peak-to-peak of the
  EMG of the muscle (`--muscle`, SOL by default) and how many motoneurons fired in the windows of
  the M wave (from 2 to 20 ms after the start of the stimulus) and of the H reflex (from 20 to
  50 ms), which `--m-window` and `--h-window` change. The nerve is activated; with no stimulus
  window, it gives a single pulse, at the START of the table. The simulation goes to 10 ms after
  the end of the H window.
- `--protocol ct`: the conditioning of the H reflex. The test pulse stays where the scenario puts
  it, on one nerve (`--nerve`, PTN by default), and the conditioning pulse, on the other
  (`--cond-nerve`, CPN by default, with `--cond-peak` for its intensity in mA), moves: what varies
  is the conditioning-test interval (CT), in ms, counted backwards from the test pulse as in the
  literature, so 3 means the conditioning pulse 3 ms before the test one, and a negative value
  means after it. The measures are those of `--protocol hm`, in windows fixed on the test pulse, so
  the table is the curve of the inhibition (or of the facilitation) of the H reflex against the
  interval, and the first column is the interval itself. Both nerves give a single pulse. In
  `legacy-h-reflex-conditioned`, the reciprocal Ia inhibition of the soleus takes the H reflex from
  2.08 mV at CT = 0 to 0.03 mV at CT = 1 and 2 ms, and it is back at 2.09 mV at CT = 20 ms, with
  the M wave untouched at 3.69 mV.
- `--protocol force`: force variability. It varies the mean interval (ms) of a descending tract
  (`--tract`, CM_ext by default) and measures the mean, the standard deviation and the coefficient
  of variation of the muscle force, and how many motoneurons fired, in a window (`--from` and
  `--to`; the default is the second half of the simulation, after the transient). The value is the
  mean interval of the tract wherever the scenario declares it: in a scenario that gives the tract
  a constant signal (`legacy-force-variability`, 140 spikes/s with the mean interval at zero),
  the interval of the batch replaces the signal, since the engine adds a signal to the mean
  interval; a tract whose rate follows a series of points has no mean interval to vary, and the
  batch is refused.

Any other batch is a `--param` and one or more `--measure`:

```bash
java -jar remoto-cli/target/remoto-cli.jar sweep scenarios/legacy-h-reflex-m-wave.json \
  --param NERVE:CD_NERVE=PTN:PEAK --range 5:40:1 \
  --measure "M=p2p(emg-SOL,7,25)" --measure "H=p2p(emg-SOL,25,55)" -o results/batch
```

The parameter is a cell of the tables (`TABLE:KEY=VALUE[,KEY=VALUE]:COLUMN`; every matching row
changes), a value of the `settings` (`settings.nerveStimulus.PTN.pulseWidth`), the `seed`
(repetitions with different draws) or the `durationMs`. The measure is
`[name=]function(output[,from,to])`, with the window in ms: `p2p`, `max`, `min`, `mean`, `sd` and
`cv` on a series (force, EMG, angle...), and `count` and `units` on a spike train. The values come
from `--values 5,10,20` or from `--range FROM:TO:STEP`; `--keep-runs` also stores the results of
each simulation. The simulations run one after another, or up to P at a time with `--parallel P`,
which writes the same files. The site repeats a scenario over several seeds; it does not have the
other batches yet.

Two functions measure an **evoked response** on a series, with the definitions of the CMAP in
Cardoso de Oliveira et al. (2022): `latency`, from the stimulus to the moment the response leaves
the baseline, and `duration`, from that moment to the first crossing of the baseline after the
first peak, both in ms. The baseline is the mean of the series before the stimulus, which a fourth
argument gives in ms (`latency(emg-bruto-SOL,28,50,5)`; without it, the start of the window), and
the response begins where its distance from the baseline first reaches 5 % of the largest in the
window (`Measure.ONSET_FRACTION`), interpolated between samples. The study gives no number for
"leaves the baseline", so the 5 % is a choice, and it moves the result: in
`legacy-h-reflex-m-wave` (seed 1, step 0.05 ms, `emg-bruto-SOL`, pulse at 5 ms, windows 5–28 and
28–50 ms) the M wave has a latency of 4.47 ms and a first phase of 2.22 ms and the H reflex
28.91 ms and 2.70 ms, and from 1 % to 10 % the latencies go from 4.13 to 4.64 ms and from 28.46 to
29.14 ms. A window that begins inside a response, a first phase that does not come back inside it,
or a series that does not leave the baseline give an empty cell. On `emg-SOL` the noise can cross
the threshold first: in the same run the H reflex has a latency of 23.0 ms there, before the
response. `evoked_response` in `pyremoto` is the same measure, with the fraction as an argument.

Three more functions measure a spike train **unit by unit** (`DischargeStatistics`), the way
simulated and recorded motor units are compared: `rate` (mean discharge rate, 1000 / mean
interval, in Hz), `isicv` (the coefficient of variation of the interspike intervals, with the
standard deviation of n − 1) and `cv2` (CV₂ of Holt et al., 1996: the mean of
2·|ISIₙ₊₁ − ISIₙ| / (ISIₙ₊₁ + ISIₙ) over consecutive intervals, which a slow drift of the rate
hardly moves). All three are fractions, not percentages. A unit is measured when it has three
intervals or more in the window, and a fourth argument is the longest interval that counts, in ms:
a longer one is a pause, left out with the CV₂ pairs it would join
(`cv2(disparos-SOL,2000,5000,300)`); without it every interval of the window counts. The name
alone is the **median** across the measured units; `rate_mean` and `rate_sd` (and the same for
`isicv` and `cv2`) are the mean and the standard deviation across units. No unit measured is an
empty cell, never a zero.

`rate_coverage`, `isicv_coverage` and `cv2_coverage` are the **geometric coverage** of a reference
distribution by the simulated units (eq. 2 of Sîmpetru et al., 2026), in %:
100 · ∫ min(f_ref, f_sim) dx / ∫ f_ref dx, from 0 (no overlap) to 100 (the simulation covers the
whole reference). The reference comes from `--reference QUANTITY=FILE[:COLUMN]`, one column of a
CSV with the values of that quantity across recorded units (the column by its header name or by
its number from 1; without it, the only column or the one named as the quantity):

```bash
java -jar remoto-cli/target/remoto-cli.jar sweep scenario.json \
  --param NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN --values 4,5,6 \
  --measure "rate=rate(disparos-SOL,2000,5000,300)" --measure "cv2=cv2(disparos-SOL,2000,5000,300)" \
  --measure "coverage=rate_coverage(disparos-SOL,2000,5000,300)" \
  --reference rate=recorded-units.csv:rate -o results/coverage
```

The article does not say how the densities are estimated nor how they are normalized, and the
number depends on both, so the two choices made here are stated (`GeometricCoverage`): each
density is a Gaussian kernel estimate with Scott's bandwidth (the default of
`scipy.stats.gaussian_kde`), divided by its own peak, which is the reading under which the measure
is asymmetric and its denominator is needed. A test pins the value against the same definition
computed with scipy. Until the authors of the measure confirm both, a coverage computed here is
comparable with another computed here, and only approximately with published figures.

`coherence` is the **common input** of the motoneurons: the mean coherence, over a band of
frequencies, between the cumulative spike trains of two groups of units (issue #153). It is written
`coherence(disparos-TA,2000,32000,1,5,12)`: the train, the window in ms (2 s or more), the band in Hz
with both ends included and, last, the units of each group (half of the active ones without it).
`disparos-SOL+disparos-MG` takes one group from each of two nuclei. The definition is that of
`cumulative_coherence` of `pyremoto` with its defaults, after Negro et al. (2016): the mean over 100
random pairs of groups, windows of 1 s without overlap, a Hann taper. The groups are drawn by another
generator: where every draw gives the same groups (a group with all the units of each of two nuclei)
the value is that of `pyremoto` to the rounding, and elsewhere the two differ by what 100 draws leave
(a test on 24 units that share a modulation of 2 Hz, 10 s and 6 units per group: a standard deviation
of 0.004 from seed to seed around 0.51 from 1 to 5 Hz). A nucleus with too few active units for the
groups gives an empty cell.

The result screen has the same statistics: the graphics *Mean Discharge Rate per Unit*, *ISI CV
per Unit* and *ISI CV₂ per Unit* of every neural element with spikes, with the window and the
longest interval as fields and, with a reference CSV read in the browser, the two distributions
and their coverage. In the API they are the graphics `unitRate`, `unitIsiCv` and `unitCv2` of
`/api/runs/{id}/view`, with `unitFrom`, `unitTo`, `unitMaxIsi` and `reference` (the values,
separated by commas; a POST with the same fields when they do not fit a URL), and the answer
carries the numbers in `numbers` (`units`, `measured`, `median`, `mean`, `sd`, `referenceValues`,
`coverage`).

The public scenarios of `scenarios/` are in the [Public scenarios](#public-scenarios) section. The
database is a text file (`remoto.script`, with one `CREATE TABLE` per table and one `INSERT` per
row), and `LegacyDatabase` reads it directly, without HSQLDB.

**Calibration of a descending command.** A sweep varies one parameter; reaching a discharge rate or
a force usually takes several at once. `pyremoto.calibrate` (Python, in `python/`) searches the
properties of a descending tract with the Bayesian optimizer of Optuna: the number of axons
(`NEURON_TYPE.QUANTITY`), the probability of connection with the motoneurons
(`CONDUCTANCE_TYPE.CONNECTIVITY` of the synapses `TR <tract>-MN ...`), the mean rate of each axon
(`NEURON_TYPE.MEAN`, stored as the mean interval) and, when asked, the gamma order
(`settings.tractStd`), a continuous number since engine `gam1`. It searches one tract or several, each
with its own values, and the depth of two modulations of the rate common to every axon, a slow one
(below 5 Hz) and an oscillation from 15 to 30 Hz (section 26.3 of `MODEL-NOTES.md`). Each candidate is one
`remoto sweep` over the seeds given, the targets are measures of `--measure` with the value each
should have, and the cost is the sum of the relative errors against them, each with its weight (1
without one), the equation of the calibration published with MyoGen. The standard deviation of the rate is the one across units
(`rate_sd`), as in the script MyoGen publishes; its article cites eq. 9 of Watanabe et al. (2013),
the variability of one unit in time, which is not a measure here yet. It costs the number of trials
times the number of seeds in simulations, and the result says at which trial the cost stopped falling
and which commands came near the best one. The engine reads `NEURON_TYPE.MEAN` as a whole number of ms,
so a rate goes there only when its interval is one; any other goes into a constant signal of the tract
(`DESCENDING_COMMANDS.AMP`), which the engine adds to the mean interval and reads as it is (issue
#153). See `python/README.md`.

**Global sensitivity of the measures.** `pyremoto.sensitivity` (Python, numpy alone) makes the
designs of the screening of Morris and of the Sobol indices for a design of `remoto sweep`, and reads
the indices from the measures of the runs: which parameter moves which measure over the whole range
of all of them, and which parameter no measure sees. In the Sobol design the seed of each run is one
more factor, so the noise of the run has an index of its own. See `python/README.md` and section 16
of `MODEL-NOTES.md` (issue #131).

**Inferring the parameters from an exam.** `pyremoto.inference` (Python, numpy alone) estimates the
parameters of a scenario from the measures of one exam, with their uncertainty: a small neural network
trained on runs drawn from a uniform prior stands in for ReMoto, and the posterior of the measures of
one person, each with the coefficient of variation of repeated exams, comes from importance sampling
over draws of the prior, the error of the surrogate added to the noise of the exam. `recovery` is the
recovery test on runs of known parameters: the coverage of the intervals and the contraction of the
posterior. See `python/README.md` and section 18 of `MODEL-NOTES.md` (issue #112).

**The measures of an isometric experiment.** The measures of `remoto sweep` are taken on the series
as the engine wrote them. `pyremoto.analysis` (Python) measures a run as an experiment on force
variability does: `steady` filters the whole series with a zero-phase Butterworth low-pass filter
(25 Hz and 4th order by default), cuts the window and subtracts the regression line before the
standard deviation, and with the absolute value and 5 Hz gives the envelope of an EMG;
`discharge_statistics` gives the rate, the ISI CV and the CV₂ of each unit with the definitions of
the runner; `power_law` gives the slope of one measure against another in log-log, with its
interval; `emg_spectrum` gives the spectrum of an EMG by Welch's method and its mean and median
frequencies, with the processing of Cardoso de Oliveira et al. (2022) by default;
`emg_periodogram` gives it by one periodogram, with the processing of de Freitas and Kohn (2024); and
`population_synchrony` gives the population synchrony index of Yao et al. (2000); and
`cumulative_coherence` gives the coherence between the cumulative spike trains of two groups of
units, the measure of their common input, with the processing of Negro et al. (2016).
`python/examples/force_variability.py` is the study of Watanabe et al. (2013) on
`legacy-force-variability` with them: the MVC of the model, eight levels, ten seeds each, a
record per run and a report with the table and the figures.

`Scenario.scale_nerves` (issue #124) scales the two distances of each nerve in `NERVE`, from the
stimulus to the spinal entry and to the end plate, to the size of a person: they are multiplied by
`factor`, or by `size / reference`, the height or the length of the leg of the person over that of
the subject of the scenario, and the distances measured in the exam (`measured=`, per nerve) take
the place of the scaled ones. On the site, the field *Size of the person relative to the subject of
the scenario* of the *Nerve Stimulation* screen does the same with a factor, 1.0 when shown,
applied once on saving. Most public
scenarios keep the distances of the thesis of Cisi
(2007), 0.6 and 0.2 m for the tibial nerve stimulated at the popliteal fossa and 0.66 and 0.14 m
for the common fibular, values for the subject modeled whose size the thesis does not state.
ReMoto declares that subject 1.70 m tall (`Scenario.SUBJECT_HEIGHT_M`, issue #140), a convention
and not a value of the thesis: without `reference`, `size` is a height in m against it, from 0.5
to 2.5, and another measure needs its own reference. It writes only to the scenario it receives. On
`legacy-h-reflex-m-wave` with the distances 25% longer, every motor unit of the M wave reaches
the muscle later by its extra distance over its velocity, to the step of the run, and in the H
reflex by that of its motor axon plus that of the Ia volley (`test_engine.py`).

`Scenario.move_stimulus` (issue #126) moves the point of the stimulus of a nerve along it, to a
distance from the end plate, and keeps the length of the nerve, so two runs that differ only there
are the distal and the proximal stimulus of a study of conduction. `two_point_conduction` takes the
`evoked_response` to each point and the distance between them and gives a `TwoPointConduction`:
the ratios proximal over distal of the amplitude, of the area and of the duration, and the velocity
between the points, their distance over the difference of the latencies. They are measures, not a
diagnosis; the criteria of conduction block and of temporal dispersion, as reported, are in
`MODEL-NOTES.md`, section 27.

### Public scenarios

The public scenarios are the JSON files of `scenarios/`; the id of a scenario is the name of its
file. The name says the task, then the muscle or the level when there is more than one, then the
condition when it is not a healthy person. `legacy-` at the start marks the ones with the parameters of
the model as published; the others have calibrated parameters. Where each came from is the field
`origin` of its file, which is not part of the simulation: `name`, the id it had until release 4.9.0, if it is that old;
`title`, the title it had, when that changed too; `source`; `number`, its configuration in the original
database; and `from`, the scenario a calibrated one is written from. The names until 4.9.0 are in
`former-scenarios.json` (`remoto-storage`), and the API, the command line and pyremoto answer one with
the name to use now. What each one simulates, what to look at in its results and what to change in it are in the
[scenario guide](guide/scenarios/index.html), in English and in Portuguese. The list of the simulator
shows the same text: `ScenarioTextsTest` fails when a scenario has no entry, or when the two differ.
What was compared with data from people is in the validity matrix, at the top of
[MODEL-NOTES.md](../MODEL-NOTES.md).

This section is for whoever maintains the files: where they come from, what writes them and what was
changed on the way.

| Files | Where they come from | Written by |
|---|---|---|
| those with a `number` in `origin` | the configurations of the old database | [`export-legacy`](#exporting-configurations-from-the-old-database), then changed by hand (below) |
| those with the `source` projectFR | the examples of [projectFR](https://github.com/rnwatanabe/projectFR) | `ProjectFrExamples` |
| `legacy-force-task`, `legacy-position-task`, and each with `-demyelinated` and `-conduction-block` | the tasks of [ReMoto_AIDP](https://github.com/oliveiramarina/ReMoto_AIDP) | `AidpExamples` |
| `legacy-current-ramp-mg`, `legacy-h-reflex-conditioned` | a computational teaching assignment | `Ia880Examples` |
| `legacy-trapezoid-ta`, `legacy-trapezoid-triceps` | the contractions of issue #94 | `RecruitmentExamples` |
| `legacy-delta-f-ta` | the contraction of issue #96 | `DeltaFExamples` |
| those with a file in `scenarios/calibrated/` | a public scenario and that file, of its differences | `scripts/calibrated-scenarios.py` |
| the others | built for this version on top of one of the above; the guide says which | no generator: the file is edited directly |

The `…Examples` generators are in the tests of `remoto-cli`. The `…ExamplesTest` of each one checks
that the files are what it produces and runs them, and `-Dremoto.gerar.cenarios=<folder>` writes them
again. A file with a generator is not edited by hand.

**From the old database.** Numbers 17, 24 and 42 were the public ones of the old site (user `guest`);
the others belonged to other users and are published with a description written from what each one
turns on. The tables are those of the database, with two exceptions: the gamma tracts became Poisson
(below), and the *Position Task* ones (25 to 28) carry the ankle in position task in their
`settings`. The database did not store the joint model, and with the ankle isometric and the default
muscle the spindle is not integrated and the afferents do not fire. With the position one, the foot
moves against a load of 15% of the maximum voluntary torque and the spindle is integrated, but it does
not see the movement: the default muscle keeps its normalized length at 1, so the afferents fire
without responding to the angle of the ankle.

**Tracts with a gamma process.** The gamma process of the descending tracts uses as its order the
`std` of the `NeuronVO`, which the original `ConfigurationDAO` did not store: it wrote the `order`
field, which nothing reads, in the `STD` column, and read it back into the same field. So, in the
configurations of the database with a gamma tract, the tract only fires at t = 0, and the
motoneurons receive no command; on the old site, the Std had to be typed into the descending
commands screen in every session. In the configurations published with gamma tracts (24, 25 to 28,
32, 34 to 36, 38, 39, 41, 42 and 44), the tracts became Poisson, with the same mean interval. In 32
(A8), that erases the very difference it studied; for a gamma tract, choose
*Gamma* and the order in *Std* on the *Descending Commands* screen: the editor now stores the Std
(see [Scenario editor](#scenario-editor)). Left out were the tests (29, 33, 37 and 40), numbers 20
and 21 (with no descending command, the pulses on the nerve do not make the motoneurons fire) and
their variations (22 and 23), the variations close to 14 (30 and 31) and the 100 s one (43).

**From the teaching assignment.** The first task of the assignment started from a demonstration of the
applet site, a configuration of a server that went off the air and is not in the database that was
kept. The two scenarios rebuild its experiments on configuration 24, with the model parameters of
ReMoto in Java; they are not copies of the old demonstrations.

**From projectFR** (the Fortran version of ReMoto, by R. N. Watanabe). Each scenario has the design of
the example (what is simulated, for how long, with what command, stimulus, mechanics and fusimotor
drive) on top of configuration 24; the parameters of the models are those of ReMoto in Java, and a
connectivity, a conductance or the dynamics of a synapse changes when the example changes it. The
batches of the examples became one scenario and the `remoto sweep` command in its description, which
also says what has no equivalent. A rate that does not give a whole mean interval (the `MEAN` column
of the database is an integer) uses the interval 0 and a constant signal with the *rate* target.
projectFR is GPL-3: from the examples come the design of the experiments and some values, not code.

**From ReMoto_AIDP** (the Fortran version for demyelinating diseases, by M. C. de Oliveira,
R. N. Watanabe and A. F. Kohn, 2022). Each task has the three subjects of its files
`confForceTask_S*.rmto` and `confPositionTask_S*.rmto`, on top of configuration 24. Since issue #85
the six take the parameters of the program wherever a scenario has a place for them. Where the
article of 2022 and the program differ and the authors have not answered, the program decides; S2 of
the position task is the exception, with the 7.6 ms of the article, because with the 13.8 ms of the
program no spike reaches a muscle. The values, their sources and the reasons are in `AidpExamples`;
what the code does differently and no scenario can change is listed in issue #85. ReMoto_AIDP is
GPL-3 and comes from the same research group: the design of the experiments, the velocity ranges and
the formulas of the options of issue #85 come from its sources.

**The calibrated clones** (issue #139). A row of the validity matrix that reproduces only with keys
its original does not turn on gets a clone that turns them on, and the original stays as it is, with
its references. The script applies `scenarios/calibrated/<id>.diff.json` to the original; that file
names the original and holds each change with its source, and the script says what else it can hold.
`python/tests/test_calibrated_scenarios.py` builds every clone again and fails when the file in
`scenarios/` differs, so a clone is not edited by hand, and a correction of its original reaches it
when the script runs again. A clone is not made from a clone: it writes the keys again from the
original. Two keys of the diff matter to whoever reads the list:
- `"profile"` names a file of `scenarios/calibrated/profiles/` with the values that hold for a muscle
  or a nucleus in any task (issue #170). `ankle` is version 5 of the profile of the ankle (issue #269): version 3 with a pulse that lasts exactly its width, a wider spread of
  the thresholds of the axons with larger Ia synapses, smaller synapses of the descending tract on the soleus with more axons, and a slow potassium that closes faster along the pool of the triceps surae. Each version has a name with its number, whose values never change:
  `ankle-5` is the same as `ankle` today, and is the one to write in work that others will repeat. It was adopted and has not been through the gate, which tested `ankle-3`: version 2, chosen as a whole (issue #202) and kept as `ankle-2`, with more axons (issue #230). `ankle-4` was tried and not adopted (issue #237). `ankle-1` is version 1, which gathers the calibration of issue #152 and which E18 uses until it is made again (issue #194);
- `"compared": false` marks a clone not yet compared with people, which the list shows as *updated,
  not compared*.

What each clone reproduces, what it does not, and the seeds and steps it was measured with are in its
entry of the guide and in `MODEL-NOTES.md`: section 2.1 (the clones with the continuous membrane), 11
(force variability), 14 and 20 (H reflex, posterior roots and F wave), 15.3 and 23.8 (triceps surae),
17 and 23.7 (tibialis anterior), 21 (EMG), 35 (the ageing ankle), 37 (the profile of the ankle) and 38
(the command with the coherence of people).

### Performance

The original engine is heavy: one simulated second of scenarios 17, 24 and 42 took 17 to 30 s with 4
threads (the table below), and the scenarios with more neurons on take longer. The long scenarios (5 to 30 simulated seconds) take minutes; the progress appears live and
the CLI accepts `--duration-ms` for quick tests.

The result is the same, bit for bit, before and after what follows, except where it says otherwise.

Profiled with JFR, the time went to the synapses (`getValue`/`getCurrent`, 4 groups × 4 stages of
the Runge-Kutta per motoneuron at every step), to lookups in a `Hashtable` by a text key assembled
at every spike, and to the muscle force. It now goes like this:
- the key of each neuron and the conductance each spike turns on are resolved once, and not at
  every spike; a marker per conductance replaces the sweep of the list of active pulses; the value
  of the synapse is reused when the Runge-Kutta asks for the same instant twice with no event in
  between (k2 and k3); the motor units of each muscle are resolved once;
- **motoneurons side by side in memory** (`MotoneuronRow`, `NeuronLoop`): the potentials and the synapses of the
  motoneurons of pulse channels are in one array, in the order they are updated, and a motoneuron that has only
  its membrane to update does not go through its axon and its options (issue #254);
- **an exponential of the core** (`Exponential`): a table of 128 powers and a polynomial, 5 ns against 20 ns of
  `StrictMath.exp` on a notebook with an Intel Core i5-10210U (issue #253). It is the one part of this list that
  changes the last bit of the results, and has a suffix in the version of the engine;
- **parallel update of the neurons** (`NeuronUpdater`): motoneurons and interneurons go to several
  threads; tracts, afferents and whatever else draws random numbers stay on the simulation's
  thread, in the original order, so that the random sequence does not change; the spikes of each
  step are delivered at the end of the step, in the order of the sequential loop. This is
  equivalent to the original loop because every synaptic delay is longer than the step (checked
  during assembly; if it is not, the engine uses the sequential loop). A worker thread that tries
  to draw fails the simulation (`Rng.forbid`) instead of changing it silently.
  `ParallelUpdateTest` requires identical outputs with 1 and 4 threads, and the golden master did
  not change.

Total time (1 simulated second, a machine with 4 physical cores; the outputs match byte for byte),
measured on 2026-11-20, before `StrictMath`, which costs 11.8% more time (measured on scenario 17):

| Scenario | Before | 1 thread | 4 threads |
|---|---|---|---|
| 17, Soleus contraction | ~51 s | ~46 s | ~23 s |
| 24, ISB 2013 stretch reflex | 71 s | 65 s | 30 s |
| 42, Watanabe and Kohn (2015) | 32 s | 28 s | 17 s |

With 4 threads the simulation's thread becomes the bottleneck: it carries the tracts and afferents,
the muscle force, the spindle and the delivery of the spikes. Eight threads do not beat four on a
CPU with 4 physical cores. Threads: `--threads` in the CLI (by default: the CPU cores) and
`remoto.simulation.threads-per-run` on the server. The server's default is decided per run, from
how many simulations are under way when it starts, so that a lone simulation is not held to one
thread on an idle machine while simultaneous ones still do not compete for the CPU. Setting the
property to anything above zero overrides that for every run.

## Scenario editor

In "My scenarios", the **Edit** button opens the editor, built from the editor of the old site
(`WebContent/jsp` + `br.remoto.control.action`, today only in the parent repository): the same side
menu, the same screens, the same labels and units. Public scenarios belong to everyone and are
read-only: **Edit** on a public scenario creates a copy in "My scenarios" and opens the editor on
it (**Copy** only creates the copy).

**How it works (the `br.remoto.web.editor` package, in `remoto-web`):**

1. The scenario becomes the original `Configuration` (`LegacyConfigurations.load`).
2. Each screen lists the same objects the original Action put in the form (`NeuronVO`,
   `ConductanceVO`, `NerveVO`, `Current`, `MotorUnitVO`, `MiscellaneousVO`), through the same
   methods of the `Configuration`, and edits the same JavaBean properties as the JSPs.
3. On saving, the screen repeats the `setConfProperties` of the Action (limits such as at most 1000
   neurons per type, minimum ISI, minimum step, minimum refractory periods).
4. The `Configuration` is written back into the scenario's tables the way the **original
   `ConfigurationDAO.saveConfiguration`** wrote them (`ConfigurationTables`), with no database.

Tests guarantee that loading and saving without editing gives back the same tables and the same
simulation (`LegacyStoreTest`), and that editing every screen saves what the original DAO saved
(`LegacyEditorTest`). Two differences, both from the original code: `DT_CONFIGURATION` becomes the
date of the save, and the `NOTHING` table (which the DAO only writes and nobody reads) is kept as
it was.

**Screens (all of those of the old menu):**

| Group | Screens |
|---|---|
| Simulation | Scenario (name, description, seed), Duration and Time Step (on the old site, *Run → Simulation Start*; here the screen only keeps the duration and the step, and what runs it is the "Run this scenario" button) |
| Stimulation | Injected Current, Nerve Stimulation |
| Structure | Descending Commands, Neural Elements, Synapses - connections (the old *Synapses*) |
| Parameters | Conductances, Interneurons, Joint (with the joint model), Motoneurons, Muscles and EMG (the old *Muscle Units* and *Electromyogram* screens in one, with the muscle and MUAP models), Muscles and Tendons (the old *Musculotendon*), Proprioceptors (the old *Muscle Spindle* and *Golgi Tendon Organ* screens in one), Sensory Fibers, Synapses - dynamics (the old *Synaptic Dynamics*), Synapses - kinetics (the old *Kinetic Properties*) |

Inside each group the screens are in alphabetical order, as in the menu.

The old *Biomechanical Elements* screen, which only had the two model choices, is gone: the joint
model is chosen on *Joint* and the muscle model on *Muscles and EMG*, and the old links to it open
*Joint*. The neural and the biomechanical parameters are one group, *Parameters*.

**Fields without effect.** A scenario stores the parameters of every model it could choose, and
the engine reads those of the models it chose. A field the engine does not read under the saved
choices is dimmed on its screen, with a note above the table naming the choice that leaves it
without effect and the ones that make it count; it stays editable, and a save writes it as any
other (the view is the only thing that changes: `ScreenView.Cell.idle`). The dependency is declared
next to the field, `Field.onlyWith(choice, values...)`, with `or(...)` for an alternative, on a
`ModelChoice` built from the very field that edits the choice (the muscle, the joint and the
spindle model of the scenario, the threshold model of each nerve). Declared today: the twitch
parameters and the Hill mechanics by the muscle model; the spindle block, read with the Hill muscle
or with the inverted pendulum or the position task, and in it the γ rates, the gains and the
fusimotor drive, of the Mileusnic spindle; the load of the position task and the imposed angle by
the joint model; the pulse width and the time constants of the axons by the threshold model. The
mark follows the saved scenario: while a choice on the screen differs from the saved one, the page
says so next to it. `IdleFieldsTest` checks every declaration against the engine, in both
directions (`MODEL-NOTES.md`, section 9).

**Fields the original DAO did not store.** Some old screens edited properties of the
`Configuration` that `ConfigurationDAO` did not save (they held only for the session): joint,
muscle, spindle, GTO and MUAP models, distribution of the motor units, FES recruitment order, ankle
and knee angles, gamma frequencies and spindle gains. On the new platform they live in the
scenario's `legacy.settings` field (`LegacySettings`) and are applied after the loading by the DAO;
scenarios exported from the database have no `settings` and use the DAO's defaults.

The neurons that store signals (the *Additional configuration* section of the motoneuron and
interneuron screens: "Index of MNs that will have signals stored") also live in the `settings`,
under the `storedNeurons` key ("nucleus:type" → the two indices). With no choice, the original's
hold: the first and the middle one of each type of motoneuron, and the first of each type of
interneuron.

The *Std* of the descending tracts (the *Descending Commands* screen) also lives in the `settings`,
under the `tractStd` key ("DT:type" → value). In the gamma process it is the order (the
intervals have a coefficient of variation of 1/√order; since engine `gam1` it may be any positive
number, and before that only the whole part of it counted, with the rate off by order/⌊order⌋); in
the Gaussian one, the standard deviation of the interval. The original DAO wrote
another field in the `STD` column (`order`, which nothing reads), and the Std was lost on saving,
leaving the gamma tracts mute after t = 0. The tables are still the same as the DAO's; without
`tractStd`, the DAO's value holds (0).

The features the old site did not have (and the Fortran versions do; see *What the Fortran versions
have*, in the [record of the modernization](modernization.md#what-was-done)) also live in the `settings`, and without them everything is as in the
original:

- **Angle imposed on the ankle** (the *Joint* screen, with the *Imposed angle* joint model,
  `cdJointModel` = `"imposed"`): the isometric ankle following the initial
  angle plus a signal, in degrees (`jointAngleSignal`: the shape and the parameters of a modulating
  signal, like those of the tracts). The length of the muscles and the spindles follow; the spindle
  is only integrated with the Hill muscle.
- **Fusimotor drive over time** (the *Proprioceptors* screen): signals added to the constant
  dynamic and static γ firing (`gammaDynamicSignal`, `gammaStaticSignal`), never below zero.
- **The mass of the intrafusal fibers** of the Mileusnic spindle (the *Proprioceptors* screen;
  `spindleMass`, issue #154). Mileusnic et al. (2006) added a mass to each fiber after fitting the
  model, for numerical stability, and saw no effect of it on their ramps. With it (`"original"`, the
  default) a fiber has a natural frequency of 36 Hz, and on the fast stretches of a reflex the
  acceleration of the muscle raises the firing of the Ia afferents. `"none"` takes it out: the model
  as it was fitted, an equation of first order for the tension of each fiber. On fast dorsiflexions it
  brings the size of the M1 of the soleus from 33 to 9 times the background (people: 3.3 to 24.7), and
  the reflex gain of the ankle from 25.5 to 11.7 N·m·s/rad (people: 8.2 to 19.6), but M1 still starts
  later than in them. Measures in `MODEL-NOTES.md`, sections 6.2 and 25.5.
- **The chain fiber of the spindle** (the *Proprioceptors* screen; `spindleChain`, issue #197, engine
  `chn1`). The original program integrates the chain fiber of Mileusnic et al. (2006) and never sets the
  gains of its afferents, so `primaryBag2AndChainGain` and `secondaryBag2AndChainGain` reach bag2 only.
  `"original"`, the default, keeps it so. `"source"` gives the chain the same two gains, as in the
  article: it adds its own part to the Ia, together with bag2, and to the II. The II about doubles, and
  the Ia responds more to the length and to the static fusimotor drive. With the gains of the article
  the spindle then gives the curves of its figures, and with the chain silent the response to the static
  drive is about half of theirs. Measures in `MODEL-NOTES.md`, section 6.1.
- **A second pulse on the nerve** (`nerveStimulus.<nerve>.secondPulseInterval` and `secondPulsePeak`, issue #201,
  engine `scp1`; in the scenario only, with no field on the screens). Each pulse of the train is followed by another
  on the same nerve, after the interval in ms from start to start, with an intensity of its own in mA, or that of the first. The
  reflex of a first pulse can then be followed by a supramaximal one, as in the paired pulses that measure
  the recurrent inhibition in people. Without the interval there is one pulse, as in the original. Measures in
  `MODEL-NOTES.md`, section 45.
- **The force that resists the compression of the fibers of the Hill muscle** (`hillCompression`, issue #209,
  engine `cmp1`; in the scenario only, with no field on the screens). By muscle, `[strength, rate, length]`:
  under `length`, over the optimal one, the force of the muscle loses the activation times
  strength·(e^(rate·(length − l)) − 1) of the maximal force. With `[0.020, 21, 0.70]`, the values of Cheng, Brown
  and Loeb (2000) for people, it cancels the active force at 0.54 of the optimal length. Without the key, or with
  strength 0, there is none, as in the original. Measures in `MODEL-NOTES.md`, section 7.
- **A fast component of the depression of the synapses** (`fastDepressionTau` and
  `fastDepressionVariation`, issue #163; no field in the editor). A synapse with `"D"` in
  `SYNAPTIC_DYNAMICS` loses a share of its conductance at each spike and gets it back with one time
  constant, seconds in the calibrated clones of the H reflex. With the settings it also has a second
  factor, multiplied with the first, that each spike lowers by `fastDepressionVariation` percent and
  that recovers towards 1 with `fastDepressionTau` ms, as the two depressions of Varela et al.
  (1997). 0, the default, is none. No scenario uses it: a fall that brings the second reflex of a pair
  of pulses at 200 to 400 ms down to that of people depresses the trains at 5 Hz more than in people.
  Measures in `MODEL-NOTES.md`, section 14.5.
- **Pulse and threshold of the nerve stimulus** (the *Nerve Stimulation* screen, `nerveStimulus`:
  nerve → `pulseWidth`, `thresholdModel`, `tauMotor`, `tauSensory`). The original's pulse is 1 ms
  long, and the axon fires when the intensity passes its threshold (`"current"`). By leaky charge
  (`"charge"`), each axon integrates the stimulus with the time constant of its type (motor or
  sensory) and fires when the charge passes the threshold: a pulse of width *d* needs
  `rheobase / (1 − e^(−d/τ))` (Lapicque), and the chronaxie is τ ln 2. The thresholds of the tables
  are still the current of a 1 ms pulse. The defaults, 0.45 ms in the motor axons and 0.65 ms in
  the sensory ones, are of the order of those measured in human nerves, in which the constant of
  the sensory ones is the larger (which is why long pulses favor the H reflex); check the
  literature before using them in a piece of work.
- **The steps of each pulse of a train** (the *Steps of each pulse* column of the *Nerve Stimulation*
  screen; `nerveStimulus`: nerve → `pulseSteps`, issue #156). In the original (`"original"`, the
  default) a pulse is on while the time is within its width of its start, both ends included, so a 1
  ms pulse lasts 21 steps of 0.05 ms when it starts on a step and 20 when it starts between two. When
  the period is not a whole number of steps (0.3, 3, 30 or 60 Hz), the first pulse of the train
  carries more charge than most of the others. `"first"` gives every pulse the steps of the first
  one, which keeps the thresholds of the scenario, and `"width"` gives every pulse
  `round(pulseWidth / step)` steps. Under both, the pulses start at the steps of the original, and a
  pulse that starts by the end of the train lasts whole. The duration matters with the threshold by
  charge and with the node of Ranvier; by current, an axon fires at the first step above its
  threshold. Measures in `MODEL-NOTES.md`, section 14.3.
- **The threshold of each axon from one stimulus to the next** (the *Threshold fluctuation* column of
  the same screen; `nerveStimulus`: nerve → `thresholdFluctuation`, issue #127). In the original an axon
  keeps the threshold drawn for it for the whole run, so the same stimulus always fires the same
  axons. With a coefficient of variation above 0, each motor and sensory axon of the nerve draws its
  threshold again at each pulse, around its own, from a generator of its own derived from the seed of
  the run, and the units near the intensity of the stimulus alternate. 0.0165 is the mean of nine human
  motor axons (Hales, Lin and Bostock, 2004). Off by default.
- **The estimates of the number of motor units** (`cmap_scan`, `incremental_mune`, `staircase_mune` and
  `munix` of pyremoto, issue #127): the CMAP scan, and the incremental, the staircase and the MUNIX
  estimates, each against the number of units of the scenario (`MODEL-NOTES.md`, section 31).
- **The decomposition of high-density EMG** (`decompose`, `agreement` and `rate_of_agreement` of
  pyremoto, issue #116): the convolutive blind source separation of Negro et al. (2016) with the
  settings of MUedit, and its agreement with the edited discharges of Avrillon et al. (2024)
  (`MODEL-NOTES.md`, section 33). A tool of pyremoto: no scenario uses it.
- **High-density EMG of a run, by MyoGen** (`python/examples/myogen_hdemg.py`, issue #133): the
  discharges of a run of A11 and the twitch of each unit go to MyoGen 0.13.0, which simulates the surface
  EMG of a grid of 64 electrodes over a cylindrical tibialis anterior; the example decomposes that EMG and
  measures the decomposition against the true discharges (`MODEL-NOTES.md`, section 34). MyoGen is
  AGPL-3.0-or-later: it is not a dependency of pyremoto, and no file of it is in the repository. The
  equations of the continuous-kinetics membrane came from two of its mechanisms, whose use the NER
  Lab authorized (issue #11; `MODEL-NOTES.md`, section 43).
- **The EMG of a grid of electrodes from a run** (`grid_emg` and `GridEMG` of pyremoto, issue #165):
  the monopolar EMG of a grid of 13 × 5 electrodes over a muscle of a finished run, made from the
  discharges of its units and their places in the section of the muscle, through the planar volume
  conductor of Farina and Merletti (2001) with the values of Farina et al. (2008), with the true
  discharges of each unit and its MUAP on each electrode; `python/examples/grid_emg_decomposition.py`
  scores the decomposition against them (`MODEL-NOTES.md`, section 36). A tool of pyremoto: no
  scenario uses it, and the surface EMG of the engine does not change.
- **Node of Ranvier at the stimulus point** (the third threshold option, `thresholdModel` =
  `"node"`): each axon of the nerve, motor or afferent, has a node of Ranvier and the neighboring
  internode, linked by the Barrett-Barrett pathway, with the channels of Bostock's human axon model
  (transient and persistent sodium, fast and slow potassium, h current in the internode, leakage
  and pumps) and the motor and sensory parameters of Howells, Trevillion, Bostock and Burke (2012,
  *J Physiol* 590:1625–1640, tables 1 and 2 and the appendix). The stimulus enters the node with
  the scale of the configuration's threshold (the current of a 1 ms pulse is still the threshold),
  and the model gives the intensity-duration curve, the refractoriness, the supernormality and the
  accommodation; the time constants of the charge threshold are not used. Conduction from the
  stimulus point is still a delay, and the spikes that come from the soma or from the receptor do
  not pass through the node. The appendix published on PubMed Central has the equations cut off on
  the left: the voltages follow the circuit of figure 1, and the pumps are those that keep the
  resting potentials of table 1 (computed that way, they give −41 and −9.2 pA in the motor one,
  against −33 and −7.9 pA from the table; at 34 °C, the temperature of the recordings of the article,
  they give −35.4 and −7.5). `remoto threshold-tracking` (issue #128) runs on this node the four
  clinical protocols of the excitability of nerves; its measures against those of people are in
  `MODEL-NOTES.md`, section 29.
- **Temperature of the nodes of Ranvier** (the *Temperature of the nodes* column of the *Nerve
  Stimulation* screen; `nerveStimulus`: nerve → `temperature`, in °C, from 15 to 45, issue #124;
  only with `thresholdModel` = `"node"`, refused otherwise, and the screen does not keep it under
  another threshold; the column shows 36 °C when there is none). The parameters of
  the node are at 36 °C; at another temperature the rates of its gates and its maximal
  conductances are multiplied by `Q10^((T − 36)/10)`, with the Q10 of Howells, Czesnik, Trevillion
  and Burke (2013, *J Physiol* 591:3063–3080): 2.2 for the activation of the Na⁺ channels, 2.9 for
  their inactivation, 3 for the K⁺ and HCN channels and 1.4 for every conductance; RT/F follows the
  temperature and the capacitances do not change. The pumps still hold the resting potentials, and
  the thresholds of the tables stay those of 36 °C, so the same stimulus finds another threshold.
  The velocities do not follow the node: that is `skinTemperature`. At 36 °C the node is the one
  without a temperature, bit for bit. Details in `MODEL-NOTES.md`, section 13.
- **Gamma order of the afferents** (the sensory fibers screen, `afferentGammaOrder`: "muscle:type"
  → a whole order). Firing from the receptor is a gamma process; the original fixed the order in
  the code (Ia 25, Ib 30, II 400, and the II goes back to 25 after the first spike). A higher order
  makes the firing more regular; 0 keeps the original's.
- **Signals as a series of points** in the imposed angle and in the fusimotor drive: the *series*
  shape, with the points in `points` (pairs of [time in ms, value]) and, in the editor, in the
  *Series points* field; `legacy-ankle-impedance` uses a sum of 200 sinusoids sampled every
  0.5 ms.
- **Twitch of Raikova as the activation of the Hill muscle** (the *Activation* field of the
  *Muscles and Tendons* screen; `hillActivation`: "nucleus" → `"raikova"`, issue #88): the activation of `MuscularActivation.f90` and `MuscleHill.f90` of
  ReMoto_AIDP with `activationModel Raikova`, that of the six scenarios of the study. Each spike adds
  `p·d^m·e^(−k·d)`, d being the time since the spike, while d is under 10 half relaxations of the
  unit, with `k = ln 2/(−Tc·ln(Thr/Tc) + Thr − Tc)`, `m = k·Tc` and `p = exp(−k·Tc·(ln Tc − 1))`, so
  that the twitch peaks at 1 at the contraction time Tc. The sum goes through
  `2/(1 + e^(−b·sum)) − 1` with the b of Raikova, and the activation of each type, S on one side and
  FR and FF on the other, is the sum of the saturations times the peak and the twitch–tetanus ratio
  of Raikova, over the same sum of every unit; the force–length and force–velocity relations and the
  tendon stay those of the Hill muscle. In the Fortran the peak is that of the twitch of second
  order, which is also the default of the peak of Raikova here. The Raikova muscle of the original
  (`cdMuscleModel` `raikova`) has the same twitch, but its window is counted from the last spike
  read and its length stays at 1. The cost grows with the spikes inside the window: in a run of
  1500 ms of `legacy-force-task` on one machine it took 154 s, against 140 s without it.
- **Acceleration of the Hill muscle of ReMoto_AIDP** (the *Acceleration* field of the *Muscles and
  Tendons* screen; `hillAcceleration`: "nucleus" → `"fortran"`, issue #118): the acceleration of `computeAcceleration` in `MuscleHill.f90`,
  `(F_T − F·cos α)/(m·cos α)`, F_T being the force of the tendon, F that of the contractile element
  and α the pennation angle, in place of that of the original, `(F_T·cos α − F·cos² α)/m`, which is
  cos² α times it (about 0.82 in the soleus). Both vanish where `F_T = F·cos α`, so the plateau of
  an isometric contraction is the same; what changes is the effective inertia, `m·cos α` in the
  Fortran and `m/cos α` in the original, and with it the transients and the term M·L̈ that the
  spindle of Mileusnic receives. The Fortran gives it in m/ms²; here it stays in m/s², inside the
  same semi-implicit step of engine `hill1`. Outside the Hill muscle it has no effect, and without
  the key, or with `"remoto"`, the acceleration is the original's. Measured on ten seeds of the
  six ReMoto_AIDP scenarios, with the key in every Hill muscle (the soleus and the two
  gastrocnemii, and the tibialis anterior in the position task) and without it, it moves none of
  the measures it was meant to explain: the peak of the torque of the maximum voluntary
  contraction stays 13% above the plateau (93.24 against 93.25 N·m in S0), and the ratios of the
  SD of the angle in the position task, 1.64 against 1.58 for S1/S0 and 2.19 against 2.07 for
  S2/S0 with the command of the article, move within the noise of the seeds (a ratio of 1.04,
  95% CI 0.96 to 1.13, and 1.06, 0.99 to 1.14, paired by seed). Those scenarios leave it off.
- **Scale of the moment arm at the ankle** (the field of that name of the *Muscles and Tendons*
  screen; `momentArmScale`: "nucleus" → a factor more than 0 and up to 3, issue #176, engine `mas1`):
  the moment arm of the muscle times the factor, and the change of its musculotendon length from 0°
  times the same factor, since the arm is the derivative of the length by the angle; the length at 0°
  stays. It holds in every muscle and joint model. The arms of the original are fits to the leg model
  of Arnold et al. (2010), 41 to 44 mm at 0° in the triceps surae; 1.25 gives the triceps a mean of
  52.6 mm from −25° to 15°, against 52.8 ± 5.1 in Klein et al. (1996). No public scenario uses it: the
  forces of the scenarios and the short arm come from the same model and make up for each other
  (`MODEL-NOTES.md`, section 23.12). Without the key, or with 1, the arm of the original.
- **MUAP of the Fortran ReMoto** (the *Curves of the MUAP* field of the *Muscles and EMG* screen;
  `muapModel`: "nucleus" → `"fortran"`, issue #87): the MUAP of
  `MotorUnit.f90` of ReMoto_AIDP. The original normalizes both curves of Hermite-Rodriguez to the
  amplitude factor A; the Fortran multiplies them by 1.19 and 0.69, so the first,
  `1.19·A·t·exp(−(t/λ)²)/λ`, peaks at 0.51·A and the second, `0.69·A·(1 − 2(t/λ)²)·exp(−(t/λ)²)`, at
  0.69·A: with the same factors the original's MUAP is 1.96 and 1.45 times larger, and no factor per
  type corrects both curves at once. The curve of each unit is drawn (`int(u + 1.5)`), where the
  original takes it from the parity of the index, and the amplitude and the duration of each unit
  are multiplied by 1 + 0.05·N(0, 1), before the attenuation and the widening, in that order. The
  draws come from a generator derived from the seed of the scenario and not from its sequence, so
  the spikes and the forces stay those of the run without the key. The attenuation, the widening
  and the place of the unit in the section of the muscle are those of the original, which are the
  same there.
- **Share of the first-order curve of the MUAP** (the *Share of the first-order curve* field of the
  *Muscles and EMG* screen; `muapFirstOrderFraction`: "nucleus" → a fraction from 0 to 1, issue
  #158, engine `mfo1`): the fraction of the units of the muscle whose MUAP has the first-order
  curve of Hermite-Rodriguez, of two phases, and not the second-order one, of three. The original
  gives each curve to half of the units, by the parity of the index, and the Fortran draws it with
  probability 0.5; neither has a source for the half. With the curves of the original,
  floor(N · fraction) of the N units have the first order, spread evenly along the pool; with those
  of the Fortran (`muapModel`), each unit takes it with that probability, from the same draw as
  before, so the amplitude and the duration of every unit stay the same. In the surface MUAPs of
  people the first order fits 81 to 100% of them better (section 21.3 of `MODEL-NOTES.md`); with
  more of the first order the EMG has a lower median frequency, and the duration factors of the
  calibrated clones were chosen with the half. It changes the EMG and no spike or force; 0.5, or no
  key, is the original.
- **Order series of the tracts** (the *Order of the gamma process over time* field of the
  *Descending Commands* screen, written as "0 10; 2000 1"; `tractOrderSeries`: "DT:type" → a list
  of pairs of [time in ms, order], issue #89): the order of the gamma process over time, as the command of ReMoto_AIDP,
  whose `ForceTask.f90` and `PositionTask.f90` pass the tract order 10 for the first 2 s and 1 or 7
  afterwards. Each order holds from its time until the next, and the order of `tractStd` before the
  first. As in `PointProcessGenerator.f90`, the threshold of each spike is drawn with the order of
  the instant the fibre fires, so a threshold drawn before a change keeps its order; the threshold
  of the reset takes the order at time 0, where the Fortran draws its first one with order 1, which
  changes one interval per fibre. Outside the gamma process the series has no effect.
- **Spike trains given to a tract** (`tractSpikeTrains`: "DT:type" → one list of spike times in ms
  per axon, issue #106): trains made outside ReMoto (measured, decomposed from an EMG, or from
  another model) drive the synapses of the tract in place of its gamma process. There must be one
  train per axon, as many as the quantity of the tract, with times from 0 that only go forward.
  Each spike reaches the synapses at the step nearest its time, at exactly half a step the earlier
  one; two spikes of an axon nearer than a step reach them together, in the same step, which the
  generator never does. The generator of the tract still runs and takes its draws, so the rest of
  the run is the same realization of the seed as without the trains; its rate, order and series no
  longer reach the synapses, and its mean interval is no longer an output. They still set how many
  numbers the generator draws: with the trains of `legacy-imported-spike-trains`, the order of
  CM_ext at 2 instead of 10 leaves the spikes of the tract as they are and changes those of the
  soleus and its force in 300 ms, as another seed would. The output of the tract and its rows
  in the summary table count the spikes given, without the record of the reset at 0 ms (or at the
  start of the signal) that the trains of the generator carry, so the first interval of the table
  is the first between two spikes given, and not the one from the reset to the first spike. The spikes the generator fires,
  given back as trains, give the same run: every output of the motoneurons, the muscles and the
  joint is the same, character by character (`TractSpikeTrainsTest`). In Python,
  `Scenario.set_tract_trains` reads the trains from a CSV file of lines `axon,time_ms` and sets the
  quantity of the tract to their number. On the *Descending Commands* screen, the card of each tract
  says where its spikes come from: made by ReMoto, or imported from a file (issue #275). With imported
  trains it says how many, dims the fields that no longer drive the spikes, which keep their values
  when the screen is saved, and has a button that takes the trains out, after pointing to their
  download (`TractCardsHtmlTest`); in *All parameters*, the section *Imported spike trains* lists each
  tract that has them, with the number of trains and of spikes, and removes them. The number of axons
  of such a tract is refused unless it is that of its trains, since the
  engine would refuse the scenario (`TractSpikeTrainsEditorTest`). Below the cards, after *Save*, *Spike trains
  from a CSV file* reads the same file by the same rules (`TractTrainsCsv`, issue #138), gives the
  trains to the tract chosen and saves the scenario, and downloads the trains of each tract as such
  a file. The files of `python/tests/data/tract_trains`, read by the tests of both
  (`TractTrainsCsvTest`, `test_tract_trains_csv_as_the_editor_reads_it`,
  `TractTrainsImportIntegrationTest`), hold the editor and pyremoto to the same trains and axons.
- **Rate series of the tracts** (the *series* modulation and the new part of the *Descending
  Commands* screen, `tractSeries`: "DT:type" → a list of pairs of [time in ms, value]): the signal
  follows the points, interpolated, from the first to the last (two points at the same time make a
  step). With the *rate* target, the value adds to the rate of the mean interval; with the mean
  interval at 0, it is the rate of each axon itself, in spikes/s. In the editor, the points are
  written as "0 20; 1000 40".
- **Conduction block of the motor axons** (the *Conduction block* part of the motoneuron screen,
  `axonConductionBlock`: "nucleus" → the blocked fraction, from 0 to 1): the fraction of the
  nucleus, counting from the slowest axon, whose conduction is blocked. The motoneuron keeps firing
  at the soma, but the velocity becomes 0 and the delay to the end-plate becomes that of the
  minimum of 0.01 m/s (tens of seconds), so that no spike reaches the terminal and the motor unit
  produces no force; in the table of motoneuron properties, the velocity comes out as 0. It is the
  block of [ReMoto_AIDP](https://github.com/oliveiramarina/ReMoto_AIDP) (Oliveira, Watanabe and
  Kohn, 2022), which there sets the velocity of the blocked ones to zero. It holds for the motor
  nuclei only, and the order is that of the index in the nucleus, in which the S units come first.
- **A stretch of the motor axons** (`axonSegment`: "nucleus" → `from`, `to` and `velocityFactor`,
  issue #126): a stretch of the nerve, from `from` to `to` m from the end plate (the axis of
  `STIMULUS_END_PLATE`; the spinal entry is at `STIMULUS_END_PLATE + STIMULUS_SPINAL_ENTRY`), where
  the blocked axons of the pool are blocked and where every axon of the pool conducts at
  `velocityFactor` times its velocity (above 0 to 1, 1 without it). Outside it the blocked axons
  conduct at their own velocity, so a stimulus below the stretch gives the whole M wave and one
  above it does not, as a block proximal to the stimulus in the clinic; the spike of the soma does
  not get past it. The table of motoneuron properties shows the velocity outside the stretch. A
  stretch past the spinal entry is refused. Without the key the block holds along the whole axon,
  as above, and nothing changes, bit for bit; the engine version is the same. Details in
  `MODEL-NOTES.md`, section 27.
- **Loss of motoneurons** (the *Loss of motoneurons* part of the motoneuron screen,
  `motoneuronLoss`: "nucleus" → the lost fraction, from 0 to 1, issue #80): the fraction of the
  nucleus, counted from the largest motoneuron down (the highest index, the last FF first), that
  was lost. The lost motoneuron is built like the others, with the same random draws, so the units
  that stay are those of the pool without the loss, and it is not updated: it never fires, at the
  soma or at the axon, so it makes no twitch and no MUAP, excites no Renshaw cell, does not answer
  the stimulus of the nerve and drops out of the M wave; the signals it stores stay at rest, and the
  spikes that reach its synapses are discarded. It stays in the tables of properties, which describe
  the pool as built. It differs from the conduction block in the two things that matter: the block
  counts from the slowest axon and keeps the soma firing, with its recurrent inhibition, and the
  loss counts from the largest unit and silences the whole motoneuron.
- **Reinnervation after a loss** (the *Reinnervated fraction of the fibers of the lost motoneurons*
  field, in the same part, `reinnervation`: "nucleus" → the fraction, from 0 to 1, issue #91): the
  units that stay adopt that fraction of the fibers of the lost ones, every unit in the same
  proportion. The twitch and the MUAP of every unit that stays are multiplied by
  1 + fraction × (maximum force of the lost units) / (maximum force of the units that stay), where
  the maximum force of a unit is the one its muscle model sums: the peak of the twitch times the
  twitch–tetanus ratio, those of Raikova in the Raikova muscle and in the Hill muscle with that
  activation, and 1 for each unit in the muscle of distribution moments. With 1 the pool recovers
  the maximum force of the whole pool, and the M wave grows by the same factor. The contraction
  time, the half-relaxation time and the duration of the MUAP do not change, and the maximum by
  which the muscles normalize stays that of the whole muscle, whose fibers are the same. The table
  of the motor units shows the twitch and the MUAP with the factor. Without a loss it does nothing.
  It does not represent the grouping of fiber types, the change of type of the adopted fibers, a
  share that depends on the size of the unit, nor the time the sprouting takes.
- **Unequal reinnervation** (the *Rule of the reinnervation* field, in the same part,
  `reinnervationRule`: "nucleus" → `"uniform"`, the default, or `"neighbors"`, issue #122): with
  `"neighbors"` the fibers of each lost unit go to eight units that stay, drawn at random and
  ranked from the largest to the smallest maximum, which take 0.35, 0.35, 0.1, 0.1, 0.03, 0.03,
  0.02 and 0.02 of that unit's fraction, the rule of the model of motor unit loss and collateral
  reinnervation of Sleutjes et al. (2023, J Neural Eng 20:056039). Each unit that stays then has
  its own factor, 1 + (what it adopted) / (its maximum force), 1 where it adopted nothing. With
  fewer than eight units that stay, all of them take the first weights, scaled to sum to 1, so the
  fibers adopted in all are always those of the uniform rule. The draws come from a generator of
  their own, a property of the subject, so the units, their positions and every other draw are the
  same. Unlike that model, every unit that stays is a neighbor (ReMoto has no territories, and its
  cut-off of overlap, 40%, barely restricts the neighbors until few units remain), the lost units
  hand out their own fibers at once instead of one after the other, and no fiber is left
  unadopted for want of a neighbor. The sizes it gives are in section 19 of `MODEL-NOTES.md`.
- **The F wave** (the *Probability of the recurrent discharge* field, in the part *F wave* of the
  motoneurons, `recurrentDischarge`: "nucleus" → a probability from 0 to 1, issue #125, engine
  `fw1`): each antidromic invasion of a soma of the pool sends, with that probability, a discharge
  back down the axon, which leaves the soma 1 ms after the invasion (the turnaround of the F wave)
  and goes down as a spike of the soma does, with the same collisions: it collides with the next
  antidromic volley of a train faster than the way back, and a soma that the reflex fired before the
  volley arrived is not invaded, its discharge colliding with the volley, so it gives no F wave. The
  probability is the same in every motoneuron of the pool, and each invasion draws on its own, as
  about 1% of the motoneurons activated antidromically discharge again whatever their excitability
  or conduction (Kimura et al., 1984, Muscle Nerve 7:392). Each motoneuron draws from a generator of
  its own, derived from the seed of the run, so no other draw changes. It does not represent the
  motoneurons that back-fire more often than the others (the repeater F waves), a change of the
  probability with the excitability of the soma, nor the second impulse in the recurrent
  collaterals to the Renshaw cells. The F waves it gives in the soleus and in the tibialis anterior
  are in section 20 of `MODEL-NOTES.md`. Beside the field, the *Reference of the probability*
  (issue #139) writes the probability at which the persistence of the F wave is that of Fisher
  (1978), from 20 µV, or of Liu et al. (2020), from 0.1 mV, as measured in
  `h-reflex-m-wave-published-ia`: 0.023 in the soleus and 0.002 in the tibialis anterior for
  Fisher, 0.0085 in the tibialis anterior for Liu et al. The reference is not stored: the screen
  shows the one whose value the probability has.
- **Fasciculations** (the *Rate of the fasciculations of each motoneuron* and *Origin of the
  fasciculations* fields, in the part *Fasciculations* of the motoneurons; `fasciculationRate`:
  "nucleus" → a rate in Hz from 0 to 100, and `fasciculationOrigin`: "nucleus" → `"distal"` or
  `"proximal"`, issue #129, engine `fsc1`): each motoneuron of the pool discharges at random, a
  Poisson process at that mean rate, from a generator of its own, derived from the seed of the run,
  so no other draw changes. A discharge of the terminal of the axon (`"distal"`, the default, where
  80% or more of the fasciculations start: Roth, 1982, Ann Neurol 12:542, and 1984, J Neurol Sci
  63:299) reaches the muscle at once, unless a spike reached the terminal less than the refractory
  period of the axon before, and goes up the whole axon: it passes the point of the stimulus, where
  it leaves the axon refractory, and goes on to the soma as a spike of the stimulus does, with its
  collisions and, with the F wave, its recurrent discharge. A spike on its way down meets it and
  both stop; a discharge of the terminal while a spike comes down takes the place of that spike at
  the muscle. A discharge of the soma end (`"proximal"`, where 14 to 27% of them start in ALS: de
  Carvalho and Swash, 2013, JAMA Neurol 70:1562) fires the soma, unless the soma is refractory, and
  goes down as a spike of the soma does. Every motoneuron of the pool has the same rate, so the
  rate of the whole muscle is the rate times the motoneurons that stay. It does not represent the
  fraction of the units that fasciculate (no source gives it; the fasciculations that Kleine et al.,
  2008, Neurology 70:353, followed fired more than 100 times in 15 min, above 0.1 Hz each, so a pool
  at the rate of a whole muscle has each unit fire far less often), the doublets and the units that
  fire as a motoneuron does (Kleine et al., 2008), an origin in the middle of the axon or in the
  roots, several origins in one axon, a rate that changes with time, with the contraction or with
  the course of the disease, nor, with the node of Ranvier at the stimulus, the refractoriness that
  the passage of a discharge leaves at the node. The measures are in section 30 of `MODEL-NOTES.md`.
- **Crosstalk of the surface EMG** (the *Fraction at the electrode* field, in the part *Crosstalk at the
  electrode* of the Muscles and EMG screen, one row for each other muscle; `emgCrosstalk`:
  "source>electrode" of two muscles with motor units → a fraction from 0 to 1, issue #111, engine
  `xtk1`): the electrode over a muscle picks up that fraction of the EMG of the source muscle. A muscle
  with a fraction above 0 onto it gets `emg-eletrodo-bruto-<muscle>`, the sum of its MUAPs (with the
  attenuation, as `emg-bruto-<muscle>`) plus, sample by sample, each fraction times the sum of the MUAPs
  of its source, and `emg-eletrodo-<muscle>`, that sum with the noise of mean absolute value |EMG| × `noiseEMG`, from
  the generator of the noise of the muscle under the electrode, and the band-pass of 50 to 1000 Hz of
  `emg-<muscle>`. A muscle whose EMG is not written adds nothing. The EMG of each muscle and every other
  output do not change. The fraction is of the signal of the source at its own electrode, as De Luca and
  Merletti (1988, Electroencephalogr Clin Neurophysiol 69:568) give it, 3 to 8% of the M wave of the
  tibialis anterior, peak to peak, at the soleus; a share of the EMG of the muscle under the electrode,
  as most studies give it, is converted with the ratio of the amplitudes of the two muscles in the run.
  It leaves out the change of the waveform on the way to the electrode (the fraction is the same at
  every frequency), the muscles ReMoto does not have, a fraction that changes with the angle or the
  contraction, and the electrodes themselves. The values measured in people are in section 32 of
  `MODEL-NOTES.md`.
- **Weight of the tracts by the size of the motoneuron** (the *Exponent of the weight of the tracts
  by size* field, in the part *Weight of the tracts by the size of the motoneuron* of the
  motoneurons; `tractSizeWeight`: "nucleus" → an exponent from 0 to 4, issue #159, engine `tsw1`; `tsw2` since the weight goes through `StrictMath.pow`):
  each synapse of a descending tract on a motoneuron of the pool has its maximal conductance times
  max(1, (Rn0 / Rn)^k), with Rn the input resistance of the motoneuron, Rn0 that of the S unit of
  lowest input resistance and k the exponent. The S units keep the conductance of the original; the
  FR and FF units, of lower input resistance, get more, up to 4.36 times in the largest FF unit of
  the tibialis anterior with 1.75. In the original every synapse of a tract has the same
  conductance whatever the size of the motoneuron, and the command that recruits the whole pool of
  the tibialis anterior makes its S units fire at 65 to 78 Hz, two to three times the rates of
  people at the maximal contraction (section 23.6 of `MODEL-NOTES.md`). The same synapses are drawn;
  only their conductance changes. It does not represent where the synapses are on the dendrite, a
  weight that differs between tracts or among the S units, nor the synapses of the afferents and the
  interneurons, which keep their conductance. No measurement gives the exponent: the clone
  `maximal-contraction-ta` uses 1.75, the choice of the authors among the exponents
  measured in section 23.7 of `MODEL-NOTES.md`, and `trapezoid-triceps` the
  same in the three nuclei of the triceps surae (section 23.8).
- **Delays of the synapses of a tract drawn one by one** (the *Spread of the delays* field, in the
  part *Delays of the synapses on the motoneurons* of the *Descending Commands* screen;
  `tractSynapticDelay`: "DT:type" → a spread from 0 to 20 ms, issue #166, engine `tsd1`): each
  synapse of the tract on a motoneuron gets the delay of its type plus a number drawn once for it,
  uniform from 0 to the spread, from a generator of its own (derived from the seed of the subject
  when there is one), so the connections, the conductances and every other draw stay those of the
  run without the key; those groups take the spikes in the order of their arrival. In the original
  every synapse of a type has the delay of its row, so a spike of a fibre reaches every motoneuron
  it contacts at the same instant, and the units share their firing within ±1 ms, where the people
  share it over several ms (section 21.2 of `MODEL-NOTES.md`). With a spread of 5 or 10 ms the peak
  of the synchrony and the coherency of the pairs from 100 to 200 Hz come to those of people at 5%
  MVC, with the same units and torque (section 21.4). No measurement gives the spread: it stands for
  a dispersion of the arrival of the shared input, whatever its origin, and its value is chosen
  against the trains of people. 0, or no key, is the original.
- **Conduction velocities from a truncated Gaussian** (the *Axon velocities from a truncated
  Gaussian* field of the *Motoneurons* and *Sensory Fibers* screens, the four numbers written as
  "52 6 40 64"; `axonVelocityDistribution`: "nucleus" for a motoneuron pool, "nucleus:type" for an
  afferent → `mean`, `sd`, `min`, `max` in m/s, issue #86):
  the draw of ReMoto_AIDP (`Configuration.f90`, `parameterGauss`). Each value is
  `mean + sd·(u1 + … + u12 − 6)`; one outside the open interval (`min`, `max`) is drawn again; the
  values are sorted and go by the index, the slowest to the first S unit, so the conduction block
  still counts from the slowest axon. The generator has a fixed seed of its own, as there, where the
  seed 0, 1, …, n−1 is put before the draw and the main sequence is given back after it: the ten
  trials of a study have the same axons, and drawing them changes no other random number. The
  values are not those of gfortran, whose generator is another, but the distribution is the same.
  A window beyond six deviations of the mean, which the sum of twelve uniforms never reaches, is
  refused. In the afferents the draws of the original are still taken, and their values replaced.
- **Seed of the subject** (the *Seed of the subject* field of the *Scenario* screen, beside the
  seed; `subjectSeed`: a whole number, up to 2^53, issue #123): the draws that
  build the subject leave the sequence of the run and follow this seed. They are the thresholds and
  the velocities of the axons, the thresholds of the motoneurons and interneurons, the random
  positions of the motor units (`muDistribution` 2), the connections of the synapses, the MUAP of
  the Fortran (`muapModel`) and the velocities of the truncated Gaussian
  (`axonVelocityDistribution`), which then follow the subject in place of their fixed seed. The
  `seed` of the scenario keeps the rest: the descending command, the afferents, the disturbance of
  the joint and every draw during the run. With one seed of the subject and two seeds of the
  scenario, the tables of the neurons and of the motor units are the same and the spikes differ: two
  trials of one person. A lesion (`motoneuronLoss`, `afferentLoss`, `axonConductionBlock`) is taken
  after the draws and keeps them. The manifest of the run carries `subjectSeed` next to `seed`, and
  the exported provenance a line `subject seed`, so two runs of different subjects are told apart.
  A protocol can go through subjects with `settings.subjectSeed`. Without the key nothing changes,
  bit for bit: the manifest is written as before and the engine version is the same. The inventory
  of the draws is in `MODEL-NOTES.md`, section 12.
- **Skin temperature** (the *Skin temperature* field of the *Nerve Stimulation* screen, which shows
  32 °C when there is none; `skinTemperature`, in °C, from 15 to 45, issue #124): the conduction
  velocity of every motor axon changes by 1.1 m/s and that of every afferent by 1.7 m/s per degree
  from 32 °C, the tibial motor and the sural sensory of Halar, DeLisa and Brozovich (1980, *Arch
  Phys Med Rehabil* 61:199–203), who proposed correcting the lower limb to a skin of 32 °C. The
  velocities of the tables are taken as those of 32 °C. They change after every draw, so the
  subject is the same, and the latencies follow them; a blocked axon stays blocked, and a velocity
  that would cross zero becomes a block. Central neurons do not change. Without the key nothing
  changes, bit for bit, and the engine version is the same. Details in `MODEL-NOTES.md`, section 13.
- **Load of the position task** (the *Load of the position task* field of the *Joint* screen,
  `percentageOfMVC`): the fraction of the maximum voluntary torque (79 N·m) that the pedal opposes
  to the foot, in the *Position Task* joint model. The original `ConfigurationAssembler` fixed it
  at 0.15, and it is only stored when it leaves that value.
- **Decay with distance** (the *Distance decay* column of the *Synapses - connections* screen,
  `synapseDistanceDecay`: "preNucleus>nucleus:type" → dec, in mm²): each synapse of that type gets
  the weight `dec / (dec + d²)`, with *d* the distance between the two cells along the
  caudal-rostral column, and is not created below 1%, as the original's Renshaw ones are not.
  Motoneurons and interneurons sit where the original put them (the initial and final positions of
  each nucleus, in *Neural Elements*); the afferents of a muscle spread over its motor nucleus, and
  the descending axons over the whole column. Between Renshaw cells and motoneurons, 0 keeps the
  declining factors at the end of the same screen.
- **Presynaptic inhibition of the afferent terminals** (the part of that name on the *Synapses -
  connections* screen, `presynapticInhibition`: "type>pool" → `source`, `gain`, `latency`, `tau`,
  issue #92). The spikes of the source, a "nucleus:type" group of afferents, tract axons or
  interneurons, scale down the transmitter that the terminals of one type of afferent release on the
  motoneurons of one pool. Each spike arrives after the latency and adds gain / n, n being the number
  of neurons of the source, to an inhibition that decays with the time constant; the release of
  each pulse of transmitter is multiplied by max(0, 1 − inhibition) at the start of the pulse. It is
  a gain on the release, the first of the forms discussed in the issue: there is no depolarization
  of the afferent, no facilitation at the nodes and no separate GABA-B kinetics; the depression of
  the synapse, when on, counts the whole release, so the two act side by side. Only the terminals on
  motoneurons are inhibited. The default latency (5 ms) and time constant (100 ms) are not
  calibrated. Without a source, or with a gain of 0, the results are those without the key, bit for
  bit; with several threads, the same as with one.
- **Twitch of Raikova and Aladjov** (`motorUnitRaikova`: "nucleus:type" → [peak1, peak2,
  timeToPeak1, timeToPeak2, halfRelaxation1, halfRelaxation2], in N, ms and ms, from the first to
  the last unit of the type). The three fields of that model on *Muscles and Tendons* had nowhere to
  be saved, and a value typed there was lost. The key is written only for a type whose parameters
  were changed in the editor; without it the loader fills them as the original did (peak and
  time-to-peak from the second-order twitch, the rest from constants by muscle and type), so a
  scenario without the key gives the same result as before. Four more numbers may follow the six:
  [b1, b2, twitchTetanus1, twitchTetanus2], the factor of the saturation and the twitch–tetanus
  ratio of the same model, which otherwise come from constants of the code; they are written only
  for a type whose saturation was changed or had been stored.
- **Tetanus-to-twitch ratio and saturation factor of the motor units** (`motorUnitForce`:
  "nucleus:type" → [twTet1, twTet2, b1, b2], from the first to the last unit of the type). These
  are the parameters that set the force scale of a nucleus: both `CriticallyDampedMuscle` and
  `HillMuscle` compute the maximum force of the pool as the sum of `gpeak * twTet` over its units,
  and `b` is the factor of the saturation sigmoid. The original fixed them in the code of
  `ConfigurationAssembler`, per nucleus and type (triceps surae: S 2.97→4.08, FR 4.08→6.71,
  FF 6.71→8.73; tibialis anterior: S 2.16→2.49), and no screen showed them. Without the key, those
  are the values, so a scenario that does not carry it gives the same result as before, bit for
  bit.

  **The `TETANIC_TENSION` column of the database is not the force scale.** It is read from the
  database, written back to it and never enters any force computation. Its values match table 3 of
  Cisi and Kohn (2008) to the hundredth (0.392 / 0.491 / 1.177 / 1.962 N), while `TWITCH_TENSION`,
  which does feed the peak force of each unit, does not match that table: the peak twitch exceeds
  the tetanic tension of the same row by 1.8 to 5.1 times, in every row of every scenario. So
  **table 3 of the 2008 paper no longer describes the force parameterization**, and the force
  output cannot be validated against it.

  **The two muscle models disagree on the maximum force of the same muscle.** In the SOCDS model
  the force comes out in newtons from the units themselves, and the maximum of the muscle *is* the
  sum of `gpeak * twTet` (`CriticallyDampedMuscle`, which never reads the table's
  `MAXIMUM_MUSCLE_FORCE`). In the Hill model that same sum is only a denominator: the pool force is
  normalized by it and then scaled by `MAXIMUM_MUSCLE_FORCE` (`HillMuscle`). The two therefore give
  different maxima for the same muscle — 4526 N against 3586 N in the soleus, 4769 against 1306 in
  the medial gastrocnemius, 2067 against 606 in the lateral one and 986 against 674 in the
  tibialis anterior — and by a different factor in each, from 1.26 to 3.65. Changing the muscle
  model on the *Muscles and EMG* screen rescales the force axis by that factor, silently.
  Which of the two scales is the intended one is an open question for the authors.
- **Persistent sodium of the motoneurons** (the *Soma persistent sodium conductance* field of the
  *Motoneurons* screen, shown only with the continuous-kinetics membrane, `persistentSodium`:
  "nucleus:type" → `from` and `to`, in mS/cm², from the first to the last motoneuron of the type).
  It is the maximal conductance of the somatic persistent sodium current, the one the pulse
  membrane does not have, interpolated linearly over the type like the other per-unit parameters.
  The range is that of the parameter set that the MyoGen simulator calls NERLab, 0.00043 to
  0.00067 S/cm² (`MODEL-NOTES.md`, section 43), which grades it along the whole pool, and the engine had it fixed in the code.
  **Without the key it runs along the pool**, from 0.43 mS/cm² at the first motoneuron to 0.67 at
  the last, linear in the position (the S, then the FR, then the FF), and the screen shows the
  values of each type, those of where it starts and ends in the pool: in `legacy-bistability`
  (800 S, 50 FR, 50 FF), S 0.43 to 0.643, FR 0.644 to 0.657, FF 0.657 to 0.67. Up to 4.4 it ran
  over the whole range in each type, so the largest S had 0.67 and the smallest FR, with the same
  soma, 0.43 (engine `gnp1`, issue #79); 0.43 to 0.67 written for each type gives the results of
  before, bit for bit. The key is written only for a type whose values were changed, so a pool that
  changes size keeps the default along the new pool.
  Until 4.11.0 the values of this field had no effect: the current was 1e8 times smaller than they
  ask for (engine `nap1`, issue #221).
- **Activation potential of the slow potassium of the motoneurons** (the *Slow potassium activation
  potential* field of the *Motoneurons* screen, shown only with the continuous-kinetics membrane,
  `slowPotassiumActivation`: "nucleus:type" → `from` and `to`, in mV, from the first to the last
  motoneuron of the type). The slow potassium gate of that membrane opens at the rate
  3.5 / (exp((V½ − v) / 4) + 1), with v measured from rest, and this is V½: the potential at which
  the opening rate is half its maximum. The engine had it fixed in the code at 55 mV, the value of
  MyoGen, where the equations of the membrane come from, and that is the default in every type, so a scenario
  without the key gives the same result, bit for bit. A lower value makes the conductance behind
  the afterhyperpolarization open at lower potentials. The slope and the closing rate are not
  editable. The key is written only for a type whose values are not the default (issue #90).
- **Persistent calcium current of the pulse membrane** (the *Persistent calcium current* field of the
  *Motoneurons* screen, `persistentCalcium`: `"original"` or `"sustained"`, issue #186, engine `pca1`).
  In the original the current of the dendrite starts at the thresholds of the tables, 0.2 to 0.4 of
  the threshold of the spike, and above it the channel is inverted at every step or two. With
  `"sustained"` it follows Elias, Chaud and Kohn (2012): the threshold of each motoneuron, in every
  type and nucleus, is that of its spike less 5.2 to 4.4 mV in the S units, 4.4 to 4.2 in the FR and
  4.2 to 4.0 in the FF, with the spread of the calcium threshold as in the tables, and the current
  stays on while the soma is above it; the threshold of the table and the time-to-peak of gCaP are then
  not read. No draw changes. It holds in the pulse membrane, and with a neuromodulation level above 0:
  with 0, as in every public scenario with that membrane, it changes nothing. What it does to ΔF and to
  the rates is in `MODEL-NOTES.md`, section 17.2. A new scenario (a copy of a public one, made on the site, by the
  API or by `Scenario.new` of `pyremoto`) has `"sustained"`, and the editor writes the key on every save (issue #222).
  The files of the 80 public scenarios with that membrane have `"sustained"` too, with the results they had (issue #226).
  A file without the key means `"original"`, wherever it is read, so it gives the result it always gave; with
  `"original"` and the current on, the *Motoneurons* screen, the command line and `pyremoto` say that the result
  depends on the integration step.
- **Modulation of the persistent currents of a pool** (the *Modulation of the persistent currents*
  part of the *Motoneurons* screen, `persistentModulation`: "nucleus" → a factor, 0 or more, issue
  #108). One factor scales together the persistent currents of every motoneuron of the pool: the
  gain of the calcium current of the dendrite, which multiplies the neuromodulation level of all the
  pools, and, in the continuous kinetics, the maximal conductance of the persistent sodium of the
  soma. It stands for the serotonin and the noradrenaline of the brainstem, which act on both
  (Heckman et al., 2009) and which the model does not have as such. With the pulse membrane it
  scales only the calcium, so with a neuromodulation level of 0, as in the scenarios of the original
  database, it changes nothing. The default is 1, and multiplying by 1 gives the same doubles, so a
  scenario without the key gives the same result, bit for bit; the key is written only for a pool
  whose factor is not 1. It is constant in time: a factor that follows a series is not there.
- **Loss of afferent fibers** (the *Loss of fibers* part of the *Sensory Fibers* screen,
  `afferentLoss`: "nucleus:type" of an afferent → the lost fraction, from 0 to 1, issue #107): the
  fraction of the fibers of the type, counted from the largest down (the highest index, which in the
  gradients of the original is the fastest and the one of lowest threshold to the stimulus of the
  nerve). The lost fiber is built and updated like the others, so the fibers that stay draw the same
  random numbers as without the loss, but its spikes are dropped: it excites no synapse and is left
  out of the spikes at the stimulus site and at the terminal, so it fires neither from its receptor
  nor from the stimulus. A slower conduction needs no new key: it is the axon conduction velocity of
  the same screen. The key is written only for a type whose loss is above 0, and without it the
  results are the same, bit for bit. The public scenario `legacy-h-reflex-ia-loss` (B9) uses it.

**Still left out:** the choice of joint (the converted scenarios only have ankle data), the muscle
boxes of the old *Biomechanical Elements* screen (the original Action did not save them; use *Neural Elements*),
and the neuromodulation level and the CV of the Ca⁺⁺ threshold (the original Action did not save
those either).

## Results screen

When a run of the original engine is opened, the page shows the results screen of the old site
(`results.jsp` + `ResultsAction` + `ResultDisplay`), with the same menus, names and axes:

| Menu | Options |
|---|---|
| Type | *Biomechanical Elements*, *Neural Elements*, *Properties*, *Summary* and the ready-made layouts (*Spikes MNs*, *Spikes Ias*, *Forces*, *Lengths*, *General*, *generalForSoleus*/*MG*/*LG*/*TA*) |
| Biomechanical | the 37 charts from there: muscle, tendon, musculotendon, motor units (twitch peak, contraction time, half relaxation, MUAP, position in the cross-section), EMG, joint and the curves of one quantity against another |
| Neural | motoneurons (18 charts: raster at the soma or at the terminal, instantaneous frequency, ISI, histogram, soma and dendrite potentials, conductances, injected current, properties, Vs × dVs/dt, stimulus rate), afferents, tracts and interneurons; for all of them, one type or one stored neuron |
| EMG | filter (1st/2nd or 3rd/3rd order, or none), cut-offs, noise, attenuation, sampling, and the EMG of a stored unit |
| Analysis | statistics (points, mean, variance, standard deviation, CV, minimum, maximum, with the lines of the mean ± SD) and FFT (points, periodic signal, axes) |
| Advanced Graphic Settings | up to 8 subplots, overlay (*Hold On*), axis limits, title, labels, legend, color, height and font |

Every chart downloads as CSV (like the "file" option from there) and as PNG. The calculations are on
the server (`br.remoto.web.results`): `ResultMenu` builds the menus from the run's `catalogo`, and
`ResultViews` does what `processGraphic` did, from the recorded data. The EMG with the default
options is the engine's `emg-<muscle>`; with other options it is redone from the raw EMG, with the
noise of the same generator. Runs older than this screen only have force, spikes, torque and EMG.

Where the old code had plain mistakes, what the screen announced is what holds: the histogram of
tracts, afferents and interneurons and the frequency of the tracts could not find the neurons; the
"gInhi" conductance did not exist (it is "gInib"); the names of the tracts (*ExcINs*, *InhINs*)
pointed at the noises; the stimulus rate × force paired up lists that were out of order; and the
"Vs x Vdot" showed the injected current of each stage of the Runge-Kutta, a leftover of debugging —
here it is the phase plane of the soma, Vs against dVs/dt. The input resistance of the motoneurons
always uses both compartments (there, only in "All MNs").

## The record of the modernization

What was done, what stays open and what waits for a decision is in [modernization.md](modernization.md).
