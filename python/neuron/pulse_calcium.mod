TITLE Persistent calcium current of the dendrite of the motoneuron of ReMoto, with the sustained rule

COMMENT
The dendritic conductance of Cisi and Kohn (2008), with the rule that ReMoto calls persistentCalcium "sustained":
the gate goes to 1 while the soma is above the calcium threshold, and to 0 while it is below.

    i = gamma g p (v - e)

The other rule, "original", inverts the gate at each step or two of the integration while the soma is above the
threshold. It depends on the step, and has no equation to be written here.

vsoma has to point to the potential of the soma. Written for ReMoto (issue #218). MIT license, as ReMoto.
ENDCOMMENT

NEURON {
    POINT_PROCESS PulseCalcium
    RANGE thr, g, e, gamma, alpha, beta, i
    NONSPECIFIC_CURRENT i
    POINTER vsoma
}

UNITS {
    (nA) = (nanoamp)
    (mV) = (millivolt)
    (uS) = (microsiemens)
}

PARAMETER {
    thr = 7 (mV)
    g = 0 (uS)
    e = 140 (mV)
    gamma = 0.3
    alpha = 0.008 (/ms)
    beta = 0.014 (/ms)
}

ASSIGNED {
    v (mV)
    vsoma (mV)
    i (nA)
    on
}

STATE { p }

INITIAL {
    p = 0
    on = 0
    net_send(0, 1)
}

BREAKPOINT {
    SOLVE gate METHOD cnexp
    i = gamma*g*p*(v - e)
}

DERIVATIVE gate {
    p' = on*alpha*(1 - p) - (1 - on)*beta*p
}

NET_RECEIVE (w) {
    : one WATCH at a time, set again at each crossing: with the two of them active from the start, NEURON missed
    : the ends of openings shorter than about 1 ms (issue #219)
    if (flag == 1) {
        if (vsoma > thr) {
            net_send(0, 2)
        } else {
            WATCH (vsoma > thr) 2
        }
    } else if (flag == 2) {
        on = 1
        WATCH (vsoma < thr) 3
    } else if (flag == 3) {
        on = 0
        WATCH (vsoma > thr) 2
    }
}
