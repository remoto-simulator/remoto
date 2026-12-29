package br.remoto.web.api;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.Versioned;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.scenario.FormerScenarios;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import br.remoto.storage.scenario.ScenarioRepository;
import br.remoto.web.i18n.Messages;
import br.remoto.web.security.Caller;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

/** De onde vem o cenário de uma execução: enviado inline, salvo na sessão ou público. */
@Component
public class ScenarioSources {

    /**
     * What a run asks for: the scenario, by exactly one of the first three fields, and the groups of
     * outputs it does not save, {@code force}, {@code emg} and {@code membrane} (issue #255); null, or
     * empty, for a complete run.
     */
    public record RunRequest(Scenario scenario, String scenarioId, String publicScenarioId, List<String> without) {

        public RunRequest(Scenario scenario, String scenarioId, String publicScenarioId) {
            this(scenario, scenarioId, publicScenarioId, null);
        }

        /** @throws IllegalArgumentException for a name that is not of a group */
        Set<OutputGroup> leftOut() {
            return without == null ? Set.of() : OutputGroup.parse(without);
        }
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
     * area, and was not necessarily deleted (issue #72, S37). And "former" for a run of a public
     * scenario that is not in this version any more: nobody deleted it (issue #195). A run made under
     * the former name of a scenario is of that scenario, "public" (issue #193).
     */
    public String origin(Caller caller, RunManifest run) {
        String origin = origin(caller, FormerScenarios.current(run.scenarioId()));
        if (origin == null && FormerScenarios.find(run.scenarioId()).isPresent()) {
            return "former";
        }
        return origin == null && run.wasImported() ? "imported" : origin;
    }

    /** No public scenario has this id: what to use instead, if it is one that left (issue #195). */
    static NoSuchElementException noPublicScenario(String id) {
        return FormerScenarios.find(id).<NoSuchElementException>map(FormerScenarioException::new)
                .orElseGet(() -> new NoSuchElementException(Messages.msg("scenario.public.notFound")));
    }

    /** Refuses the id of a public scenario that left, with what to use instead; any other passes. */
    public static void refuseFormer(String id) {
        FormerScenarios.find(id).ifPresent(former -> {
            throw new FormerScenarioException(former);
        });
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
                    .orElseThrow(() -> noPublicScenario(request.publicScenarioId()));
        }
        throw new IllegalArgumentException("informe scenario, scenarioId ou publicScenarioId");
    }
}
