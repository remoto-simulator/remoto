package br.remoto.core.model.config;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The reader of the tables of the original database. The equivalence with the real HSQLDB was checked
 * while it was a dependency; today the golden masters of the original engine
 * ({@code br.remoto.core.engine.legacy}) cover the 30 configurations of the database.
 */
class LegacyTablesReaderTest {

    /** The half of the last place goes down, as in the database; an INTEGER column truncates. */
    @Test
    void numericRoundsWithTheHalfGoingDownAndIntegerTruncates() {
        ModelConfig c = LegacyTablesReader.read(1, Map.of("MISCELLANEOUS", table(
                List.of("PROPERTY", "ID_CONFIGURATION", "VALUE", "INDEX", "DIVISION"),
                row("a", 1, new BigDecimal("0.12345678905"), new BigDecimal("2.7"), 1),
                row("b", 1, new BigDecimal("0.12345678907"), 3, 0),
                row("c", 1, null, null, null))));

        assertThat(c.miscellaneous()).extracting(MiscellaneousParam::property).containsExactly("c", "a", "b");
        assertThat(c.miscellaneous().get(1).value()).isEqualTo(0.1234567890);
        assertThat(c.miscellaneous().get(1).index()).isEqualTo(2);
        assertThat(c.miscellaneous().get(1).division()).isTrue();
        assertThat(c.miscellaneous().get(2).value()).isEqualTo(0.1234567891);
        // null becomes 0 and false, and comes first in the ORDER BY
        assertThat(c.miscellaneous().get(0)).isEqualTo(new MiscellaneousParam("c", null, 0, 0, false));
    }

    /**
     * The decimals somebody wrote are the ones the engine gets: with the 4 of the database, 0.06667 Hz ran at 0.0667 and
     * 0.00005 was 0 (issue #264). It also pins that the remainder of an account in {@code double}, as a sweep writes it,
     * does not come in, so that such a value goes on giving the result of the round number.
     */
    @Test
    void aValueWithMoreThanFourDecimalsIsNotChanged() {
        double[] written = {0.06667, 0.00005, 0.1 + 0.2, 0.1 + 0.2 - 0.3, 12345.6789, -70.12345};
        double[] read = {0.06667, 0.00005, 0.3, 0, 12345.6789, -70.12345};
        for (int i = 0; i < written.length; i++) {
            ModelConfig c = LegacyTablesReader.read(1, Map.of("MISCELLANEOUS", table(
                    List.of("PROPERTY", "ID_CONFIGURATION", "VALUE"), row("a", 1, written[i]))));
            assertThat(c.miscellaneous().get(0).value()).as("what the engine gets of %s", written[i]).isEqualTo(read[i]);
        }
    }

    @Test
    void onlyTheRowsOfTheConfigurationComeIn() {
        ModelConfig c = LegacyTablesReader.read(2, Map.of("MISCELLANEOUS", table(
                List.of("PROPERTY", "ID_CONFIGURATION", "VALUE"),
                row("x", 1, 1), row("y", 2, 2))));

        assertThat(c.id()).isEqualTo(2);
        assertThat(c.miscellaneous()).extracting(MiscellaneousParam::property).containsExactly("y");
    }

    @Test
    void whatTheInsertRefusedIsRefused() {
        assertThatThrownBy(() -> LegacyTablesReader.read(1, Map.of("MISCELLANEOUS", table(
                List.of("PROPERTY", "ID_CONFIGURATION", "NAO_EXISTE"), row("a", 1, 1)))))
                .hasMessageContaining("unknown column");
        assertThatThrownBy(() -> LegacyTablesReader.read(1, Map.of("MISCELLANEOUS", table(
                List.of("PROPERTY", "ID_CONFIGURATION"), row("a", 1), row("a", 1)))))
                .hasMessageContaining("repeated primary key");
        assertThatThrownBy(() -> LegacyTablesReader.read(1, Map.of("TABELA_NOVA", table(
                List.of("X"), row(1)))))
                .hasMessageContaining("unknown table");
        assertThatThrownBy(() -> LegacyTablesReader.read(1, Map.of("MISCELLANEOUS", table(
                List.of("PROPERTY", "ID_CONFIGURATION"), row("a", 1), row(null, 1)))))
                .hasMessage("MISCELLANEOUS.PROPERTY cannot be empty");
        // a column of the primary key that is not there is empty in every row
        assertThatThrownBy(() -> LegacyTablesReader.read(1, Map.of("MISCELLANEOUS", table(
                List.of("PROPERTY"), row("a")))))
                .hasMessage("MISCELLANEOUS.ID_CONFIGURATION cannot be empty");
        assertThatThrownBy(() -> LegacyTablesReader.read(1, Map.of("MISCELLANEOUS", table(
                List.of("PROPERTY", "ID_CONFIGURATION", "INDEX"), row("a", 1, 3_000_000_000L)))))
                .hasMessage("invalid value in MISCELLANEOUS.INDEX: 3000000000");

        // an unknown table that is empty and the tables that the DAO does not read are accepted
        assertThat(LegacyTablesReader.read(1, Map.of(
                "TABELA_NOVA", table(List.of("X")),
                "SCENARIO_MODELS", table(List.of("ID_CONFIGURATION"), row(1)))).neuronTypes()).isEmpty();
    }

    @Test
    void theSortOfHsqldbIsNotStableAbove16Rows() {
        // 40 rows with the same sort key: a stable algorithm would not change the order
        List<Integer> rows = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            rows.add(i);
        }
        LegacyTablesReader.hsqldbSort(rows, Comparator.comparingInt(i -> 0));

        assertThat(rows).containsExactlyInAnyOrderElementsOf(range(40)).isNotEqualTo(range(40));

        // and it does sort
        List<Integer> shuffled = new ArrayList<>(List.of(5, 3, 9, 1, 7, 2, 8, 0, 6, 4, 15, 12, 19, 11, 17, 13, 18,
                10, 16, 14, 25, 22, 29, 21, 27, 23, 28, 20, 26, 24));
        LegacyTablesReader.hsqldbSort(shuffled, Comparator.naturalOrder());
        assertThat(shuffled).isEqualTo(range(30));
    }

    private static List<Integer> range(int n) {
        List<Integer> r = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            r.add(i);
        }
        return r;
    }

    @SafeVarargs
    private static TableData table(List<String> columns, List<Object>... rows) {
        return new TableData(columns, Arrays.asList(rows));
    }

    private static List<Object> row(Object... values) {
        return new ArrayList<>(Arrays.asList(values));
    }
}
