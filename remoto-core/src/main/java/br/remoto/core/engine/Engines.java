package br.remoto.core.engine;

import br.remoto.core.scenario.Scenario;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The engines available, chosen by the {@code engine} field of each scenario. */
public final class Engines {

    private final Map<String, SimulationEngine> byId = new LinkedHashMap<>();

    public Engines(List<SimulationEngine> engines) {
        for (SimulationEngine engine : engines) {
            if (byId.putIfAbsent(engine.id(), engine) != null) {
                throw new IllegalArgumentException("motor repetido: " + engine.id());
            }
        }
    }

    /** @throws IllegalArgumentException if the scenario asks for an engine that does not exist here */
    public SimulationEngine forScenario(Scenario scenario) {
        SimulationEngine engine = byId.get(scenario.engineOrDefault());
        if (engine == null) {
            throw new IllegalArgumentException("unknown engine: " + scenario.engineOrDefault()
                    + " (available: " + String.join(", ", byId.keySet()) + ")");
        }
        return engine;
    }

    public Collection<SimulationEngine> all() {
        return byId.values();
    }
}
