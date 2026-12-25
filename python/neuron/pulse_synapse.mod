TITLE Synapse of ReMoto: a pulse of transmitter opens the receptors

COMMENT
The kinetic synapse of Destexhe, Mainen and Sejnowski (1994, doi:10.1162/neco.1994.6.1.14), without depression: each
spike that arrives gives a pulse of transmitter, and one that arrives during the pulse only extends it.

    r' = alphaT (1 - r) - beta r  in the pulse,   r' = -beta r  outside it,   i = g r (v - e)

One process per axon. Written for ReMoto (issue #218). MIT license, as ReMoto.
ENDCOMMENT

NEURON {
    POINT_PROCESS PulseSynapse
    RANGE g, e, width, alphaT, beta, i
    NONSPECIFIC_CURRENT i
}

UNITS {
    (nA) = (nanoamp)
    (mV) = (millivolt)
    (uS) = (microsiemens)
}

PARAMETER {
    g = 0 (uS)
    e = 70 (mV)
    width = 0.2 (ms)
    alphaT = 0.5 (/ms)
    beta = 2.5 (/ms)
}

ASSIGNED {
    v (mV)
    i (nA)
    on
    finish (ms)
}

STATE { r }

INITIAL {
    r = 0
    on = 0
    finish = -1
}

BREAKPOINT {
    SOLVE receptors METHOD cnexp
    i = g*r*(v - e)
}

DERIVATIVE receptors {
    r' = on*alphaT*(1 - r) - beta*r
}

NET_RECEIVE (w) {
    if (flag == 0) {
        on = 1
        finish = t + width
        net_send(width, 1)
    } else if (t > finish - 1e-9) {
        on = 0
    }
}
