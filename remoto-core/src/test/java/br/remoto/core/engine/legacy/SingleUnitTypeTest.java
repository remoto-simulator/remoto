package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A type with one motor unit has the middle of each of its ranges, as in Cisi (2007), and not the
 * first value (issue #242, engine {@code one1}). The two public scenarios with such a type are those
 * of the identification of the soleus: one unit S in the lateral gastrocnemius.
 */
class SingleUnitTypeTest {

    @ParameterizedTest
    @ValueSource(strings = {"legacy-identification-soleus", "legacy-identification-soleus-renshaw"})
    void theOnlyUnitOfATypeHasTheMiddleOfEachRange(String id) throws Exception {
        Path file = Path.of(System.getProperty("remoto.legacy.db")).getParent().getParent().resolve("scenarios").resolve(id + ".json");
        Scenario scenario = LegacyEngineTest.MAPPER.readValue(Files.readAllBytes(file), Scenario.class);
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario.withDuration(5), r);

        // the ranges of the type S of the lateral gastrocnemius in the scenario; that of the contraction time ends
        // halfway to the first FR (73.5 ms), as the engine joins the types of a pool
        assertThat(ofTheOnlyS(r, "tabela-unidades-motoras-LG", "pico_abalo[N]")).isCloseTo((0.015 + 1.7) / 2, within(1e-9));
        assertThat(ofTheOnlyS(r, "tabela-unidades-motoras-LG", "tempo_contracao[ms]")).isCloseTo((110 + (100 + 73.5) / 2) / 2, within(1e-9));
        assertThat(ofTheOnlyS(r, "tabela-unidades-motoras-LG", "amplitude_muap[mV]")).isCloseTo((0.0015 + 0.17) / 2, within(1e-9));
        assertThat(ofTheOnlyS(r, "tabela-motoneuronios-LG", "velocidade_axonio[m/s]")).isCloseTo((44 + 51) / 2.0, within(1e-9));
    }

    private static double ofTheOnlyS(Recorder r, String table, String column) {
        List<String[]> lines = r.outputs.get(table).lines().map(l -> l.split(",")).toList();
        List<String> header = List.of(lines.getFirst());
        List<String[]> units = lines.stream().skip(1).filter(l -> l[header.indexOf("tipo")].equals("S")).toList();
        assertThat(units).as("units S in %s", table).hasSize(1);
        return Double.parseDouble(units.getFirst()[header.indexOf(column)]);
    }
}
