package br.remoto.web.api;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.Versioned;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import br.remoto.storage.scenario.ScenarioRepository;
import br.remoto.web.i18n.Messages;
import br.remoto.web.security.Caller;
import org.springframework.stereotype.Component;

import java.util.NoSuchElementException;

/** De onde vem o cenário de uma execução: enviado inline, salvo na sessão ou público. */
@Component
public class ScenarioSources {

    /** Exatamente um dos campos deve ser preenchido. */
    public record RunRequest(Scenario scenario, String scenarioId, String publicScenarioId) {
    }

    private final ScenarioRepository scenarios;
    private final PublicScenarioCatalog catalog;
    ScenarioSources(ScenarioRepository scenarios, PublicScenarioCatalog catalog) {
        this.scenarios = scenarios;
        this.catalog = catalog;
    }

    /**
     * Where the scenario of a run can be found now: "public" (a public scenario with this id),
     * "mine" (a scenario of the caller's area) or {@code null} (deleted, or never stored: a run
     * submitted with the scenario inline). The results panel links to it from the run.
     */
    public String origin(Caller caller, String scenarioId) {
        if (scenarioId == null) {
            return null;
        }
        if (scenarios.find(caller.id(), scenarioId).isPresent()) {
            return "mine";
        }
        return catalog.exists(scenarioId) ? "public" : null;
    }

    /**
     * As {@link #origin(Caller, String)} for the scenario of a run, with "imported" for a run
     * brought back from a .zip whose scenario is neither one's own nor public: it may be of another
     * area, and was not necessarily deleted (issue #72, S37).
     */
    public String origin(Caller caller, RunManifest run) {
        String origin = origin(caller, run.scenarioId());
        return origin == null && run.wasImported() ? "imported" : origin;
    }

    public Scenario resolve(Caller caller, RunRequest request) {
        if (request.scenario() != null) {
            return request.scenario();
        }
        if (request.scenarioId() != null) {
            return scenarios.find(caller.id(), request.scenarioId()).map(Versioned::value)
                    .orElseThrow(() -> new NoSuchElementException(Messages.msg("scenario.notFound")));
        }
        if (request.publicScenarioId() != null) {
            return catalog.find(request.publicScenarioId())
                    .orElseThrow(() -> new NoSuchElementException(Messages.msg("scenario.public.notFound")));
        }
        throw new IllegalArgumentException("informe scenario, scenarioId ou publicScenarioId");
    }
}
