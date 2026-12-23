package br.remoto.core.engine.legacy;

import br.remoto.core.model.config.LegacySchema;
import br.remoto.core.model.config.ModelConfig;
import br.remoto.core.model.config.MotorUnitTypeParams;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.ConfigurationAssembler;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * An error in the assembly of the network stops it (issue #208). The original wrote the error to the
 * terminal and went on with the rows read before it: with one empty cell, a public scenario kept 0 of
 * its 40 types of neuron, and the run ended as if nothing had happened.
 */
class AssemblyErrorsTest {

    /**
     * Each cell of the first rows of every table, one at a time, becomes null. In a primary key it is
     * refused with the names of the table and of the column; anywhere else every row is still there.
     */
    @ParameterizedTest
    @ValueSource(strings = {"legacy-stretch-reflex", "legacy-full-model"})
    void anEmptyCellIsRefusedOrLeavesNoRowOut(String id) throws IOException {
        LegacyConfig base = publicScenario(id);
        int refused = 0;
        for (Map.Entry<String, LegacyConfig.Table> e : base.tables().entrySet()) {
            LegacySchema.Table schema = LegacySchema.table(e.getKey()).orElseThrow();
            LegacyConfig.Table table = e.getValue();
            if (e.getKey().equals("NOTHING") || e.getKey().equals("SCENARIO_MODELS")) {
                continue;   // the engine does not read them
            }
            for (int row = 0; row < Math.min(3, table.rows().size()); row++) {
                for (int column = 0; column < table.columns().size(); column++) {
                    String name = table.columns().get(column);
                    LegacyConfig changed = withNull(base, e.getKey(), row, column);
                    if (schema.primaryKey().contains(name)) {
                        assertThatThrownBy(() -> LegacyConfigurations.load(changed)).as(e.getKey() + "." + name)
                                .hasMessage(e.getKey() + "." + name + " cannot be empty");
                        refused++;
                    } else {
                        assertThat(rowsAssembled(changed)).as("%s.%s, row %d", e.getKey(), name, row)
                                .isEqualTo(rowsRead(changed));
                    }
                }
            }
        }
        assertThat(refused).isPositive();
    }

    /** The assembly itself, with parameters that did not come through the reader of the tables. */
    @Test
    void aRowThatCannotBeReadStopsTheAssemblyWithItsTable() throws IOException {
        ModelConfig good = LegacyConfigurations.modelConfig(publicScenario("legacy-stretch-reflex"));
        List<MotorUnitTypeParams> types = new ArrayList<>(good.motorUnitTypes());
        types.set(1, new MotorUnitTypeParams(null, "SOL", 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0));
        ModelConfig bad = new ModelConfig(good.id(), good.simulation(), good.joints(), good.nuclei(),
                good.categories(), good.nerves(), good.descendingCommands(), good.injectedCurrents(),
                good.synapses(), good.ionicChannels(), good.synapticDynamics(), good.neuronTypes(), types,
                good.miscellaneous(), good.motorUnitPositions(), good.muscles(), good.interfaces());

        assertThatThrownBy(() -> ConfigurationAssembler.assemble(bad)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("could not read a row of MOTORUNIT_TYPE: [null, SOL, 1.0")
                .hasCauseInstanceOf(NullPointerException.class);
    }

    private static List<Integer> rowsRead(LegacyConfig config) {
        ModelConfig m = LegacyConfigurations.modelConfig(config);
        return List.of(m.joints().size(), m.nuclei().size(), m.categories().size(), m.nerves().size(),
                m.descendingCommands().size(), m.injectedCurrents().size(), m.injectedCurrents().size(),
                m.synapticDynamics().size(), m.neuronTypes().size(), m.motorUnitTypes().size(),
                m.miscellaneous().size(), m.motorUnitPositions().size(), m.muscles().size());
    }

    private static List<Integer> rowsAssembled(LegacyConfig config) {
        Configuration c = LegacyConfigurations.load(config);
        return List.of(c.getJoints().size(), c.getNuclei().size(), c.getCategories().size(), c.getAllNerves().size(),
                c.getDescendingCommands().size(), c.getInjectedCurrents().size(), c.getBiomechanicalInputs().size(),
                c.getDynamicTypes().size(), c.getNeuronTypes().size(), c.getMotorunitsTypes().size(),
                c.getMiscellaneous().size(), c.getMuPresetPosition().size(), c.getMuscles().size());
    }

    private static LegacyConfig withNull(LegacyConfig base, String name, int row, int column) {
        LegacyConfig.Table table = base.tables().get(name);
        List<List<Object>> rows = new ArrayList<>(table.rows());
        List<Object> cells = new ArrayList<>(rows.get(row));
        cells.set(column, null);
        rows.set(row, cells);
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(base.tables());
        tables.put(name, new LegacyConfig.Table(table.columns(), rows));
        return new LegacyConfig(base.format(), base.idConfiguration(), tables, base.settings());
    }

    private static LegacyConfig publicScenario(String id) throws IOException {
        return LegacyJson.toConfig(new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class).legacy());
    }
}
