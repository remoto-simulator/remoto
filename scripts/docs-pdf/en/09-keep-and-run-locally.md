# Keeping, moving and running on your machine

The simulator in the browser has no account: what you do stays in an area tied to the browser and is
deleted after some time without use. This chapter shows how to keep your work in files, how to move it from
one place to another (another browser, another computer, the command line) and how to run the whole
simulator on your own machine.

## The files of ReMoto

Everything ReMoto keeps fits in three kinds of file:

| File | What it holds | Where it comes from | Where it goes in |
|---|---|---|---|
| **Scenario** (`.json`) | The whole configuration of a simulation: structure, parameters, duration, step and seed | *⋯ → Export* on the card of the scenario; *Configuration (JSON)* on the results screen | *Import…* in *My scenarios*; `remoto run` on the command line; `Scenario.load` in Python |
| **Several scenarios** (`.zip`) | One `.json` per scenario | *Export all*, in *My scenarios* | *Import…* in *My scenarios* |
| **Simulation** (`.zip`) | The manifest (seed, engine version, dates), the configuration used and all the results in CSV | *Export* in the list of simulations; *Export (ZIP)* on the results screen | *Import…* in *My simulations*; `Run("arquivo.zip")` in Python |

**My data → Export all** gathers in one `.zip` every scenario and every simulation of the area.

## Keeping your work

- **A scenario that took work to set up:** export the `.json`. It is a small text file, which can go to a
  repository, to the supplementary material of a paper or to a colleague.
- **A simulation whose result matters:** mark the **Keep** pin, which protects it from the automatic
  cleanup of 30 days, and export the `.zip`. The `.zip` is complete: with it, the simulation can be
  reopened on any ReMoto server, even after it was deleted from the original one.
- **Before changing browsers or clearing the cookies:** *My data → Export all*.

## Moving from one place to another

### From one browser to another, or to someone else's server

Export in the first and import in the second. The *Import…* of *My scenarios* takes `.json` and `.zip` with
several scenarios (up to 100 at a time, 5 MB each); each scenario is checked as the editor would check it,
and the refused ones are listed with the reason. The *Import…* of *My simulations* takes the `.zip` of a
finished simulation (up to 5,000 files and 2 GB uncompressed); it comes in with a new code and is marked as
imported.

### From the browser to the command line

The exported scenario is the file the command line runs:

```
remoto run my-scenario.json -o results/my-scenario
```

The numbers are the same as in the browser: the same scenario, the same seed and the same engine version
give identical results, bit for bit.

### From the command line to the browser

The folder `remoto run` writes keeps the results compressed (`results/*.csv.gz`); the `.zip` the browser
imports wants them uncompressed (`results/*.csv`). This small Python program does the conversion:

```python
import gzip, os, zipfile

folder = "results/my-scenario"            # the folder of remoto run
with zipfile.ZipFile("my-scenario.zip", "w", zipfile.ZIP_DEFLATED) as z:
    z.write(f"{folder}/manifest.json", "manifest.json")
    z.write(f"{folder}/config.json", "config.json")
    for name in os.listdir(f"{folder}/results"):
        data = gzip.open(f"{folder}/results/{name}").read()
        z.writestr("results/" + name.removesuffix(".gz"), data)
```

Import `my-scenario.zip` in *My simulations* and the simulation opens on the results screen, with all the
charts and the analysis tools. It is a good way to look at a long simulation made on a cluster.

## Running the simulator on your machine

The same simulator as the public server runs on any computer with Java. It is worth it when the
simulations are long, when there are many of them, or when you do not want to depend on the network.

### What you need

- **Java 25** (JDK). `java -version` in a terminal says which one is installed.
- **The code of ReMoto**, from the repository <https://github.com/remoto-simulator/remoto>: with
  `git clone`, or with the button *Code → Download ZIP* of the page.

Nothing else needs to be installed: Maven, which builds the program, is downloaded the first time.

### Starting it

In the ReMoto folder, use the script for your terminal:

| Terminal | Command |
|---|---|
| Windows (PowerShell) | `.\scripts\start.ps1` |
| Windows (cmd) | `scripts\start.cmd` |
| Linux, macOS, Git Bash | `scripts/start.sh` |

The script finds Java 25, builds the first time (a few minutes) and starts the simulator. When the message
that the application has started appears, open <http://localhost:8081/simulator/>. To use another port:
`.\scripts\start.ps1 -Port 9090`, or `scripts/start.sh 9090`. If PowerShell refuses the script, use
`powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1`, or the `.cmd` version.

To stop it, close the terminal or press Ctrl+C in it.

### What changes from the public server

- **The machine is yours.** The simulations use all the cores; two run at the same time and the others wait
  in your queue.
- **There is no space limit.** The data stay in the folder `data`, inside the ReMoto folder. Deleting that
  folder deletes everything.
- **The same time rules:** the browser area and the simulations without a pin last 30 days.
- **Export (NWB)** appears only if there is a Python with the `pyremoto` package configured for the server;
  without it, the screen shows *Use in Python*, with the commands.
- **The addresses are the same**, replacing the domain with `localhost:8081`: the simulator at
  `/simulator/`, the documentation of the API at `/simulator/swagger-ui.html`.

To install ReMoto on a server for a laboratory or a class, see the file `README.md` of the repository
(*Installing on a server*).

### Browser or command line?

On your machine, both are available, and they complement each other:

| Use the browser to | Use the command line or Python to |
|---|---|
| Set up and change scenarios | Run the same thing many times |
| Look at the charts and explore | Sweep a parameter (`remoto sweep`) |
| Batches of up to 20 seeds | Batches of any size, with a statistical summary |
| Show it to someone | Leave it running on a server or a cluster, with no screen |
| | Analyze the results with your own tools |
