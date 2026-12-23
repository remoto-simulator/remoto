package br.remoto.core.model.config;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link LegacyTablesReader#knownColumns()} is what the scenario validator accepts as table and
 * column names. These tests tie it to the two places that decide what a name means: the reader,
 * which runs the scenario, and the schema of the original database, which the editor writes back.
 * If either changes alone, a name valid for one would be refused, or silently ignored, by the other.
 */
class KnownColumnsTest {

    @Test
    void theKnownTablesAndColumnsAreThoseOfTheOriginalSchema() {
        Map<String, List<String>> known = LegacyTablesReader.knownColumns();

        assertThat(known.keySet()).containsExactlyInAnyOrderElementsOf(
                LegacySchema.tables().stream().map(LegacySchema.Table::name).toList());
        for (LegacySchema.Table table : LegacySchema.tables()) {
            assertThat(new HashSet<>(known.get(table.name())))
                    .as("columns of %s", table.name())
                    .isEqualTo(new HashSet<>(table.columnNames()));
        }
    }

    /** Every known column is one the reader reads without complaint, with nulls out of the primary key. */
    @Test
    void theReaderAcceptsEveryKnownColumn() {
        LegacyTablesReader.knownColumns().forEach((name, columns) -> {
            List<String> key = LegacySchema.table(name).orElseThrow().primaryKey();
            List<Object> row = new ArrayList<>();
            columns.forEach(column -> row.add(key.contains(column) ? 1 : null));
            LegacyTablesReader.read(1, Map.of(name, new TableData(columns, List.of(row))));
        });
    }

    /**
     * And a column outside the list is one the reader refuses, except in the two tables it accepts
     * without reading; there the validator still refuses it, because the editor writes them back
     * through the schema, which would refuse it on save.
     */
    @Test
    void theReaderRefusesAnyOtherColumnExceptInTheTablesItDoesNotRead() {
        Set<String> accepted = new TreeSet<>();
        LegacyTablesReader.knownColumns().forEach((name, columns) -> {
            List<String> withExtra = new ArrayList<>(columns);
            withExtra.add("EXTRA");
            try {
                LegacyTablesReader.read(1, Map.of(name, withOneRow(withExtra)));
                accepted.add(name);
            } catch (IllegalArgumentException e) {
                assertThat(e).hasMessage("unknown column in " + name + ": EXTRA");
            }
        });

        assertThat(accepted).containsExactly("NOTHING", "SCENARIO_MODELS");
    }

    @Test
    void theReaderRefusesATableOutsideTheList() {
        assertThatThrownBy(() -> LegacyTablesReader.read(1, Map.of("NEURON_TYP", withOneRow(List.of("X")))))
                .hasMessage("unknown table: NEURON_TYP");
    }

    private static TableData withOneRow(List<String> columns) {
        return new TableData(columns, List.of(Arrays.asList(new Object[columns.size()])));
    }
}
