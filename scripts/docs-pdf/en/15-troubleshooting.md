# Common problems

What to check when something does not come out as expected. The first part deals with the result of a
simulation; the second, with the simulator in the browser; the third, with the command line and Python.

## The result is not what I expected

| What happens | What to check |
|---|---|
| **No neuron fires; the force is zero** | Almost everything in a scenario can be switched off. Check, in this order: in *Neural Elements*, that the cells exist (ticked and with a quantity above zero); in *Descending Commands*, *Injected Current* or *Nerve Stimulation*, that something active is driving the system; in *Synapses - connections*, that the pathway linking the input to the cells is **active**, with conductance and connectivity above zero. The *Summary* table of the results shows who fired and how many spikes each cell received |
| **I changed a field and nothing changed** | Each screen of the editor saves separately: without **Save**, the change does not go in. Check also that the field is not dimmed, that is, without effect with the model chosen |
| **The afferents exist, but do not fire** | The spindle only sees the movement with the **Hill-type muscle model** (*Muscles and EMG*). With the twitch models and the isometric ankle or the imposed angle, the spindle is not integrated, and the Ia and II fibers stay silent. With electrical stimulation, check that the intensity is above the axon threshold of the fibers |
| **The afferents fire, but the motoneurons do not respond** | The pathway *AF Ia → MN* in *Synapses - connections* is inactive or has zero connectivity. The same holds for the interneurons: a pathway with two links (afferent → interneuron → motoneuron) needs both active |
| **The muscle force is always zero, but there are spikes** | The *Distributed-Moments Model* (*Muscles and EMG*) computes the activation, but not the force. Choose another model. With conduction block, check the *Blocked fraction of the pool* |
| **The chart I want is not in the menu** | Only what the simulation has appears. Tendon, activation and pennation need the Hill muscle; center of mass and of pressure, the inverted pendulum; the charts of an afferent, that it exists in the scenario |
| **There is no Soma potential and no Conductance** | These signals are recorded only for the stored neurons. Choose a stored neuron in the menu (*MN S 1*), or change which ones they are in *Motoneurons* and *Interneurons*, field *Index of MNs that will have signals stored* |
| **The length or the torque of MG and LG is zero** | The geometry of the gastrocnemii is defined only for the knee at 0° (and at 90°, in the position task and the inverted pendulum): *Joint → Knee angle* |
| **The torque is negative** | It is the convention: at the ankle, negative is plantar flexion (soleus and gastrocnemii) and positive is dorsiflexion (tibialis anterior) |
| **The angle shoots off to absurd values** | A triangle or a trapezoid whose window is longer than the shape. The editor refuses this case; in a file changed by hand, `remoto validate` points it out. In the position task and the inverted pendulum, the command may be too weak or too strong for the load |
| **The H reflex does not appear** | The intensity is below the threshold of the Ia fibers, or so high that the antidromic collision cancels it; the pathway *AF Ia → MN* is inactive; or the simulation is too short for the latency (about 30 ms after the pulse) |
| **The ramp of the command made the force fall instead of rise** | With the target *ISI*, the Peak is added to the interval: a positive Peak **increases** the interval and lowers the rate. Use a negative Peak, or the target *rate* |
| **The EMG looks like noise even at rest** | The default EMG has noise added. Turn off *EMG noise* on the results screen, or look at `emg-bruto` |
| **The statistics per unit say "0 of N units measured"** | Only a unit with three intervals or more in the window enters. In a reflex, each motoneuron fires once: use the count of spikes (`count`, `units`), not the rate |
| **I ran it again and the numbers changed** | With the same scenario, the same seed and the same engine version, they do not change. Check the seed (*Next seed* and the batches use other ones), whether the scenario was changed, and the engine version in the provenance |
| **Two conditions gave different results: is it an effect or is it chance?** | One simulation of each does not answer. Run each condition with several seeds and compare the means with the confidence intervals |

## In the browser

| What happens | What to do |
|---|---|
| **The simulation has been "queued" for a long time** | On a shared server, everyone's simulations take turns. The panel says how many wait before yours. Long simulations can be made on your machine |
| **"Limit of N simulations waiting in the queue"** | There is a maximum of simulations of yours waiting. Wait for some to finish, or cancel the ones that do not matter |
| **"Your area has reached its limit"** | The area has a maximum size. Delete simulations and scenarios you no longer need, or export them first |
| **"This simulation needs more memory than this server offers"** | The message says how much it would need and what the limit is. Shorten the simulated duration (*Simulation → Duration and Time Step*), or run it on your machine, with the command line |
| **"failed"** | Open the simulation: the screen shows the reason. Usually it is a configuration the model refuses; the text says which |
| **My simulations and my scenarios are gone** | The area is tied to the browser by a cookie. Another browser, private mode, clearing the cookies or 30 days without use give an empty area. Finished simulations without a pin are deleted after 30 days. So as not to lose them: the pin, *Export* and *My data → Export all* |
| **Error 404 when opening a saved address** | The address of a simulation or of a batch is valid only in the area where it was made. To show it to someone else, export the `.zip` |
| **The chart shows fewer points than the simulation has** | It is the preview, which preserves the peaks. *Download CSV* has every point |
| **The import refused a file** | The list of refused files gives the reason for each one. A scenario goes through the same check as in the editor; a simulation has to be the `.zip` of a finished simulation, be it the one *Export* writes or the folder of `remoto run` zipped, with one simulation only. On the folder of the command line, see *Keeping, moving and running on your machine* |
| **There is no Export (NWB) button** | That server does not have the converter installed. *Use in Python* shows the commands to make the file on your computer |
| **The FFT does not appear in Analysis** | It exists only for series sampled at a constant step (force, EMG, potential, angle), and not for spikes, rates and intervals |

## On the command line and in Python

| What appears | Cause and fix |
|---|---|
| `java` is not recognized as a command | Java is not installed or not on the `PATH`. Install the JDK 25 and open a new terminal |
| `UnsupportedClassVersionError` | The Java found is older than 25. Check `java -version` and fix `JAVA_HOME` and the `PATH` |
| `mvnw` is not recognized (PowerShell) | Type `.\mvnw`, with the dot and the backslash |
| `Unable to access jarfile` | The path of the JAR is wrong, or the build did not finish. Check that `remoto-cli/target/remoto-cli.jar` exists |
| `the output folder already exists and is not empty` | Use another folder in `-o`, or delete the old one |
| `--values 5,15,30` becomes three arguments (PowerShell) | Quote the value: `--values "5,15,30"` |
| The simulation stops saying how much memory it would need (exit code 3) | Give Java more memory with `-Xmx`, before `-jar`, with the value the message suggests: `java -Xmx6g -jar ...` |
| `the simulation stopped: model: the Hill muscle SOL has no pennation angle at ...` (exit code 4) | The fibers of that muscle shortened past the last length at which the Hill model has a value. Use a shorter duration, a weaker command to that muscle, or the key `hillCompression`, which keeps the fibers from getting there |
| A measure of the sweep comes out empty (`nan`, in Python) | The output does not exist in that simulation, the window is outside the duration, no unit has three intervals, or the model stopped that simulation: the end of the output of `sweep` (a `RuntimeWarning`, in Python) says which ones and why |
| `FileNotFoundError: remoto-cli.jar not found` (Python) | The package was installed from a clone, which has no JAR inside. Install it with `pip install pyremoto`, or build the JAR and set the variable `REMOTO_JAR` to its path |
| `ModuleNotFoundError: No module named 'pyremoto'` | The virtual environment is not active, or the package was installed in another Python. Activate the environment and run `pip install` again |
| Wrong accents in the Windows console | Only the display: the files are written correctly. `chcp 65001` switches the console to UTF-8 |

## Where to ask for help

Questions, defects and suggestions go to the *issues* of the repository of the project, at
<https://github.com/remoto-simulator/remoto/issues>. When reporting a problem, attach the scenario file
(`.json`), give the seed and the engine version, and describe what you expected and what you got: with
that, whoever answers can redo exactly your simulation.
