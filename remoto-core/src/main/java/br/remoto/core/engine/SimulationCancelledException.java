package br.remoto.core.engine;

/** Thrown by the engine when the run is cancelled, by the user or by the server. */
public class SimulationCancelledException extends RuntimeException {

    public SimulationCancelledException() {
        super("simulation cancelled");
    }
}
