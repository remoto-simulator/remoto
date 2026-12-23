package br.remoto.core.engine.legacy;

import br.remoto.core.model.config.LegacyTablesReader;
import br.remoto.core.model.config.ModelConfig;
import br.remoto.core.model.config.TableData;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.ConfigurationAssembler;
import br.remoto.core.simulation.setup.ConfigurationTables;
import br.remoto.core.simulation.setup.NeuronVO;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converts between the tables of a scenario and the {@code Configuration} of the original ReMoto,
 * without a database.
 *
 * <p>To run or to edit, the tables become typed parameters ({@link ModelConfig}, read by the
 * {@link LegacyTablesReader} with the semantics of HSQLDB), and the {@link ConfigurationAssembler}
 * builds the {@code Configuration} with the same mapping as the original {@code ConfigurationDAO}. To
 * store, {@link ConfigurationTables} makes the rows that the original {@code saveConfiguration}
 * would write.
 */
public final class LegacyConfigurations {

    private LegacyConfigurations() {
    }

    /** From the exported rows (JSON scenario). */
    public static Configuration load(LegacyConfig config) {
        Configuration conf = ConfigurationAssembler.assemble(modelConfig(config));
        LegacySettings.apply(conf, config.settings());
        LegacySettings.persistentSodiumAlongThePool(conf);
        return conf;
    }

    /** The tables of the scenario as typed parameters, in the order in which the original DAO read them. */
    public static ModelConfig modelConfig(LegacyConfig config) {
        return LegacyTablesReader.read(config.idConfiguration(), tables(config));
    }

    /**
     * Writes an edited {@code Configuration} back in the format of the scenario, as the old site did on
     * saving. The tables that the original DAO did not write (the global ones, SCENARIO_MODELS...) stay
     * as they were.
     *
     * @throws IllegalStateException if the original database would refuse to store it
     */
    public static LegacyConfig store(Configuration conf, LegacyConfig original) {
        conf.setId(original.idConfiguration());
        // a tract with spike trains has one axon per train, and load refuses another number: the
        // configuration that breaks it is not written (issue #106)
        for (Object o : conf.getNeuronTypes(ReMoto.DT, ReMoto.TR)) {
            NeuronVO tract = (NeuronVO) o;
            if (tract.hasSpikeTrains() && tract.getQuantity() != tract.getSpikeTrainCount()) {
                throw new IllegalStateException("could not store the configuration: "
                        + LegacySettings.trainCountMessage(tract.getCdNucleus() + ":" + tract.getType(),
                                tract.getQuantity(), tract.getSpikeTrainCount()));
            }
        }
        Map<String, TableData> written;
        try {
            written = ConfigurationTables.write(conf, owner(original), LocalDateTime.now(), tables(original));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("could not store the configuration: " + e.getMessage(), e);
        }
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>();
        written.forEach((name, t) -> tables.put(name, new LegacyConfig.Table(t.columns(), t.rows())));
        // NOTHING: the original saveConfiguration inserts rows on every save and never deletes them, and
        // no code reads that table. The original content is kept, so that it does not grow at each edit.
        if (original.tables().containsKey("NOTHING")) {
            tables.put("NOTHING", original.tables().get("NOTHING"));
        }
        return new LegacyConfig(LegacyConfig.FORMAT, original.idConfiguration(), tables,
                LegacySettings.capture(conf, load(original), original.settings()));
    }

    private static Map<String, TableData> tables(LegacyConfig config) {
        Map<String, TableData> tables = new LinkedHashMap<>();
        config.tables().forEach((name, table) -> tables.put(name, new TableData(table.columns(), table.rows())));
        return tables;
    }

    /** CD_USER of the CONFIGURATION row (the DAO stores the configuration in the name of a user). */
    private static String owner(LegacyConfig config) {
        LegacyConfig.Table table = config.tables().get("CONFIGURATION");
        if (table != null && !table.rows().isEmpty()) {
            int column = table.columns().indexOf("CD_USER");
            if (column >= 0 && table.rows().get(0).get(column) != null) {
                return table.rows().get(0).get(column).toString();
            }
        }
        return "guest";
    }
}
