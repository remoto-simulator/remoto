# The first simulation, in three minutes

This chapter goes from an open browser to a result on the screen, without explaining everything: the aim
is to see the whole path once. The chapters that follow come back to each screen at leisure.

## Open the simulator

Open {{site}}simulator/ in a browser (or `http://localhost:8081/simulator/`, if ReMoto is running on your
machine). There is no sign-up and no password: what you do is kept in an area tied to this browser. The
**EN · PT** switch, at the top of the page, changes the language of the screens.

<figure>
<img src="../../../docs/assets/guia/inicio-en.jpg" alt="The home screen of the simulator">
<figcaption><b>Figure 1.</b> The home screen. On the left, the scenarios, the simulations and <i>My
data</i>; on the right, while no simulation is open, the place to start.</figcaption>
</figure>

## Step 1: open a ready-made result

Click **Open an example**. The server shows, with no wait, a finished simulation of the scenario *H-reflex
and M-wave curve, Ia afferents (calibrated)*: an electrical pulse of 1 ms on the posterior tibial nerve and, in the electromyogram of
the soleus, the two classic responses. The **M wave** appears a few milliseconds after the pulse (about
13 ms on the plot): it is the direct response, through the motor axons the pulse excited. The **H reflex**,
the larger of the two at this current, comes about 23 ms later (near 36 ms): it is the way round through the spinal cord, by the Ia sensory
fibers that the same pulse excited and that excite the motoneurons.

<figure>
<img src="../../../docs/assets/guia/resultados-en.jpg" alt="The results screen with the EMG of the soleus">
<figcaption><b>Figure 2.</b> The results screen, with the EMG of the soleus in the H-reflex scenario: the
M wave, just after the pulse, and the H reflex, larger, about 23 ms later.</figcaption>
</figure>

## Step 2: switch to another graphic

On the **Results** bar, right above the plot, are the menus that choose what is shown:

1. Under **Graphic**, change *EMG* to *Muscle Force* and click **Plot**: it is the twitch that the M wave
   and the H reflex produce in the soleus.
2. Under **Type**, change *Biomechanical Elements* to *Neural Elements*; under **Neural element**, choose
   *Motoneurons*; under **Graphic**, *Spike Times*. Each dot is the spike of one motoneuron: those the
   pulse excited directly at the axon and, later, those the reflex recruited.
3. **Download CSV** and **Download PNG** take the numbers and the picture of the graphic on the screen.

## Step 3: change a parameter and run

1. Right above the results, click **Edit a copy**. The public scenarios are read-only; the button makes a
   copy of your own and opens the editor on it.
2. In the menu on the left of the editor, open **Stimulation → Nerve Stimulation**.
3. In the row of the **PTN** (posterior tibial nerve), change the **Intensity** from 12 to 20 mA and click
   **Save**.
4. Click **Run this scenario**. The page goes back to the simulator with the new simulation open and its
   progress live; this scenario simulates 50 ms and ends in a few seconds.
5. Look at the EMG again: with 20 mA the M wave is much larger and the H reflex nearly disappears. The
   stronger pulse excites almost every motor axon, and the spikes that travel up them toward the spinal
   cord collide with those of the reflex, which travel down. It is the recruitment curve of the H reflex
   and of the M wave, which the chapter *How to set up each kind of simulation* teaches how to trace in
   full.

## What happened

You used the three screens of the simulator: the **list** (scenarios and simulations, on the left), the
**results** (on the right) and the **editor**. Every simulation stays under **My simulations**, with the
exact scenario that ran, the seed of the random draws and the engine version, so that it can be opened
again, exported to a file and repeated with the same numbers.

Three good ways in to keep exploring:

- **A1 · Soleus contraction:** one motor nucleus driven by a descending command, the default scenario of
  ReMoto. It shows force, EMG and the firing of 900 motoneurons.
- **B12 · H-reflex and M-wave curve, Ia afferents (calibrated):** the one you have just run, 50 ms.
- **H1 · Full model:** every element switched on at the same time. It is not an experiment, but it has
  data in every graphic, and it is good for walking around the results screen.
