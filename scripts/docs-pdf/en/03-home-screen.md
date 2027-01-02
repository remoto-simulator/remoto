# The home screen: scenarios and simulations

The page of the simulator has three tabs, each with the whole width: **Scenarios**, where the work starts,
**My simulations**, with what you have already run, and **Results**, with the simulation that is open. At
the foot of the page, **My data** exports or erases everything this browser has kept.

## The Scenarios tab

A **scenario** is the whole configuration of a simulation: which cells exist, how they connect, what
stimulates them, the parameters of each model, the duration, the integration step and the seed of the
random draws. The list is on the left and the text of the scenario you choose, on the right; until you
choose one, the page shows *Open an example*, the four steps and your recent simulations (*Pick up where you
left off*). The list has two parts.

**My scenarios** comes first: your copies of public scenarios and the scenarios you imported. They are the
only ones that can be edited. **Import…**, at the top of the list, brings in scenarios exported before (a
`.json`, or several in a `.zip`); **Export all**, at the foot of the group, downloads all of yours in a
`.zip`.

**The public scenarios** come next, grouped by theme and identified by a letter and a number:

| Letter | Theme | What it gathers |
|---|---|---|
| A | Contraction and recruitment | The motor nucleus driven by a descending command or by current, with the ankle still |
| B | Reflexes and nerve stimulation | H reflex, M wave, stretch reflex, reciprocal inhibition |
| C | Descending command and identification | The statistics of the command and how much of it reaches the force and the EMG |
| D | Recurrent inhibition | Motoneurons and Renshaw cells |
| E | Proprioceptors and the position task | Spindles, tendon organs and the afferent feedback |
| F | Posture and biomechanics | Inverted pendulum, ankle impedance, Hill muscle |
| G | Demyelinating diseases | Force and position tasks in a reference subject and in two patients |
| H | The whole model | Everything switched on at the same time |
| I | Teaching scenarios | Scenarios of the themes above, by the tasks of a course |

Before the themes comes **Start here**, with the scenarios from which a new study starts: experiments in a
healthy person, on the current version of the ankle model. The model is under test, and the text of each one says
what it does not reproduce. In each theme the scenarios are in layers: those to start from; the **variants**,
which change something in the person, as in ageing or in a disease; the **other experiments** on the same
model, whose main measure does not reproduce people; and the **legacy** ones, with the values of the model
as published. The **search** box, at the top, filters the whole list by name, code, id or description, in
both languages. The buttons under it show all the scenarios, only the legacy ones, or only the calibrated
ones, which are those of the first three layers.

### The text of a scenario

A click on a scenario shows its text: what it simulates, **what to look at** in the results and **what to
change** in the editor. The numbers and where they came from are under *Details and sources*. Beside the text
are the id (the name of the scenario file) and the origin; the scenarios recovered from the database of the
original ReMoto also show *original database no. N*, the number by which the papers cite that configuration.

| Button | What it does |
|---|---|
| **Run** | Runs the scenario and opens the simulation in the *Results* tab |
| **Edit** | On a public scenario, creates a copy under *My scenarios* and opens the editor on it. If you already have copies of it, it asks whether you want to open one of them, with the changes you made, or to create a new one (its name carries the date and the time). On a scenario of yours, it opens the editor directly |
| **Guide** | Opens, in another tab, the explanation of that scenario (the same as in the chapter *The public scenarios*) |
| **Copy** | Only creates the copy under *My scenarios* |
| **Export** | Downloads the scenario as JSON, to keep, import later or run on the command line |
| **Delete** | Only on your scenarios |

A copy of a public scenario shows that scenario's name and the label *copy of B1* until you rename it (on
the *Scenario* screen of the editor). After you run a scenario, your last six simulations of it are beside its
text, each with its time, seed and state (✓ done, … running or queued, ✕ failed, – canceled); a click opens
the results, and *+n* shows them all.

## Running and following

**Run** opens the simulation in the *Results* tab, with a progress bar and, as soon as the run gets going,
the estimate of the time left. The tab shows the code of the scenario and how far the simulation is, so you
can go back to *Scenarios* meanwhile. **Cancel**, beside the bar, stops it.

A simulation goes through these states:

| State | Meaning |
|---|---|
| **queued** | Waiting for a free slot. The panel says how many slots are in use and how many simulations wait before yours |
| **running** | Being run, with the progress live |
| **done** | It ended; the results are available |
| **failed** | It stopped with an error; opening the simulation shows why |
| **canceled** | You stopped it |

You can close the browser: the simulation goes on in the server, and appears under *My simulations* when
you come back.

### How long it takes

The models are detailed and, therefore, slow. The run time grows with the simulated duration and with the
number of neurons; the duration of each scenario is in the list, and goes from 50 ms to 60 s of simulated
time.

| Scenario | 1 thread | 4 threads |
|---|---|---|
| Soleus contraction | 14 s | 12 s |
| Isometric contraction with the four ankle muscles | 35 s | 27 s |
| 20 Hz command modulated at 1 Hz | 16 s | 12 s |

*Wall-clock time for one simulated second, from the command line, including the start of Java and the
writing of the results: median of three measurements on a laptop with an Intel Core i3-8130U (2 cores, 4
threads), with the engine of release 4.15.0. On a shared server it takes longer.*

Start with short durations. To try out a parameter, shorten the duration under *Simulation → Duration and
Time Step* in the editor; for the final simulation, go back to the whole duration.

### The limits of the public server

On a shared server, the simulations of everyone go into a round-robin queue, and there are limits so that
nobody takes the machine alone. When one of them is reached, the page says which and what to do:

- **Queue:** there is a maximum number of simulations of yours waiting at the same time. Wait for some to
  finish.
- **Memory:** a simulation that would need more memory than the server offers is stopped, and the message
  says how much it asked for and what the limit is. Shorten the simulated duration, or run the scenario on
  your machine.
- **Space:** your area has a maximum size. Delete simulations you no longer need, or export them and erase
  the area.
- **Batches:** a batch of repetitions has at most 20 simulations.

With the simulator running on your machine, the queue is yours alone, there is no limit on space, and the
memory is that of the machine itself (chapter *Keeping, moving and running on your machine*).

## The My simulations tab

It lists everything you have run, from the most recent to the oldest: the scenario, the seed, the state,
when it was created and how long it took to run. A click on a row opens the results.

| Action | What it does |
|---|---|
| **View results / Follow / See why** | Opens the simulation, according to its state |
| **Keep** (pin) | Protects the simulation from the automatic cleanup (see below) |
| **Export** | Downloads the simulation in a `.zip`: the configuration used and every result in CSV |
| **×** | Cancels the simulation that is running, or deletes the one that has ended |
| **Import…** | Brings back a simulation exported before (`.zip`), or the folder of `remoto run` zipped, to look at the results again. It comes in as a new simulation of your area |

The **batches of repetitions** (chapter *Repetitions with several seeds*) have an entry of their own at the
top of the list, *Batch of N repetitions*, which opens the page of the batch. When the list is opened from
a scenario (*Runs of this scenario*), it shows only the runs of that scenario; *Show all* undoes the
filter. *Only the kept ones* leaves in the list the simulations with the pin.

## No login: how long things last

There is no account. Each browser gets an area of its own, identified by a cookie, and no personal data is
stored. The rules are:

- **Scenarios of yours and simulations kept with the pin** last while this browser comes back to the
  simulator at least once every 30 days.
- **Finished simulations without the pin** are deleted 30 days after they end.
- Another browser, or the same browser in private mode, is another area: it does not see your simulations.
  To take the work from one to the other, export and import.

To keep things for good, use the **Export** buttons (of a scenario, of a simulation) or **My data → Export
all**, which downloads a `.zip` with every scenario and simulation of the area. **My data → Erase all**
erases the area at once, without waiting for the automatic cleanup; it cannot be undone. To clear only one
kind, use **Delete the simulations** (the finished ones, even with the pin) or **Delete my scenarios**.
