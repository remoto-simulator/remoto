package br.remoto.web.api;

import br.remoto.storage.JsonCodec;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import br.remoto.web.editor.ScenarioParameters;
import br.remoto.web.i18n.RemotoLocaleResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** What a public scenario is made of, for the table of the guide that shows and compares them (issue #225). */
@Tag(name = "Scenarios")
@RestController
class ScenarioParametersController {

    private final PublicScenarioCatalog catalog;
    private final JsonCodec json;

    ScenarioParametersController(PublicScenarioCatalog catalog, JsonCodec json) {
        this.catalog = catalog;
        this.json = json;
    }

    @Operation(summary = "Every parameter of a public scenario, with its name, unit and value",
            description = "The parameters as the screens of the editor show them, in the language of the request, and"
                    + " a summary with the symbols of the articles. Two scenarios are compared by the key of each"
                    + " parameter. To run or change a scenario, use the scenario itself: this is for reading.")
    @GetMapping("/api/scenarios/public/{id}/parameters")
    ResponseEntity<ScenarioParameters> parameters(@PathVariable String id) {
        ScenarioParameters parameters = catalog.find(id).map(s -> ScenarioParameters.of(s, json))
                .orElseThrow(() -> ScenarioSources.noPublicScenario(id));
        // they change only with the version, and the page asks again for a scenario it goes back to
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate())
                .varyBy(RemotoLocaleResolver.PAGE_HEADER, HttpHeaders.ACCEPT_LANGUAGE, HttpHeaders.COOKIE)
                .body(parameters);
    }
}
