package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.UserId;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunRepository;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How much time a run simulates, for "My simulations": the duration of the configuration it ran
 * with ({@code config.json}), the same one the card of its scenario shows.
 *
 * <p>The manifest does not carry it, and the list is asked again every 4 s while the page is open:
 * reading the configuration of every run each time would parse up to 440 KB of JSON per run (the
 * largest public scenario). A configuration never changes after the run is created, and the
 * manifest has its SHA-256 (checked again when a run is imported), so the duration is kept by that
 * hash: read once per configuration, shared by every run of the same scenario.
 */
@Component
class SimulatedDurations {

    /** Distinct configurations kept; each entry is a hash and a number. */
    private static final int MAX = 2048;

    private final RunRepository runs;
    private final Map<String, Double> byConfig = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Double> eldest) {
            return size() > MAX;
        }
    };

    SimulatedDurations(RunRepository runs) {
        this.runs = runs;
    }

    /** In ms; {@code null} when the configuration of the run cannot be read (the list then omits it). */
    Double of(UserId owner, RunManifest run) {
        String key = run.scenarioSha256() != null ? run.scenarioSha256() : "run:" + owner.value() + "/" + run.runId();
        synchronized (byConfig) {
            Double known = byConfig.get(key);
            if (known != null) {
                return known;
            }
        }
        Double ms;
        try {
            ms = runs.config(owner, run.runId()).map(Scenario::durationMs).orElse(null);
        } catch (RuntimeException e) {
            return null; // an unreadable config.json leaves the list as it was, without the duration
        }
        if (ms != null) {
            synchronized (byConfig) {
                byConfig.put(key, ms);
            }
        }
        return ms;
    }
}
