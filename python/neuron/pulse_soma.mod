TITLE Spike of the motoneuron of ReMoto: sodium and potassium conductances in pulses

COMMENT
The somatic conductances of the motoneuron of Cisi and Kohn (2008, doi:10.1007/s10827-008-0092-8), in the
pulse form of Destexhe (1997, doi:10.1162/neco.1997.9.3.503): the crossing of the threshold opens a pulse of
fixed duration, in which m, n and q go to 1 and h to 0; outside it they go back. The gates do not depend on
the potential.

    ina = gna m^3 h (v - ena)    ikf = gkf n^4 (v - ek)    iks = gks q^2 (v - ek)

A spike is the potential above the threshold with the refractory period over, as in ReMoto: at the crossing, or
at the end of the refractory period if the potential is still above.

Written for ReMoto (issue #218), from the articles and from the Java code. MIT license, as ReMoto.
ENDCOMMENT

NEURON {
    POINT_PROCESS PulseSoma
    RANGE thr, refractory, width, gna, ena, gkf, ekf, gks, eks
    RANGE alpham, betam, alphah, betah, alphan, betan, alphaq, betaq
    RANGE i, spikes
    NONSPECIFIC_CURRENT i
}

UNITS {
    (nA) = (nanoamp)
    (mV) = (millivolt)
    (uS) = (microsiemens)
}

PARAMETER {
    thr = 12 (mV)
    refractory = 5 (ms)
    width = 0.6 (ms)
    gna = 0 (uS)  ena = 120 (mV)
    gkf = 0 (uS)  ekf = -10 (mV)
    gks = 0 (uS)  eks = -10 (mV)
    alpham = 22 (/ms)  betam = 13 (/ms)
    alphah = 0.5 (/ms) betah = 4 (/ms)
    alphan = 1.5 (/ms) betan = 0.1 (/ms)
    alphaq = 1.5 (/ms) betaq = 0.05 (/ms)
}

ASSIGNED {
    v (mV)
    i (nA)
    on
    armed
    spikes
}

STATE { m h n q }

INITIAL {
    : every gate starts at 0, h included, as in ReMoto: the sodium is only ready some milliseconds later
    m = 0  h = 0  n = 0  q = 0
    on = 0
    armed = 0
    spikes = 0
    net_send(0, 1)
}

BREAKPOINT {
    SOLVE gates METHOD cnexp
    i = gna*m*m*m*h*(v - ena) + gkf*n*n*n*n*(v - ekf) + gks*q*q*(v - eks)
}

DERIVATIVE gates {
    m' = on*alpham*(1 - m) - (1 - on)*betam*m
    h' = (1 - on)*alphah*(1 - h) - on*betah*h
    n' = on*alphan*(1 - n) - (1 - on)*betan*n
    q' = on*alphaq*(1 - q) - (1 - on)*betaq*q
}

NET_RECEIVE (w) {
    if (flag == 1) {            : the refractory period is over
        armed = 1
        WATCH (v > thr) 2
        if (v > thr) {
            net_send(0, 2)
        }
    } else if (flag == 2) {     : above the threshold
        if (armed == 1) {
            armed = 0
            spikes = spikes + 1
            on = 1
            net_event(t)
            net_send(width, 3)
            net_send(refractory, 1)
        }
    } else if (flag == 3) {     : the end of the pulse
        on = 0
    }
}
