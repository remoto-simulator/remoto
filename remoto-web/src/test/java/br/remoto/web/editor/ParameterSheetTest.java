package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The sheet and the CSV file of the page with every parameter (issue #227) have the fields of the page and
 * no other. No value of a public scenario is written here: they change with the calibration.
 */
class ParameterSheetTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final Pattern CELL = Pattern.compile("<td[^>]*>");
    private final JsonCodec json = new JsonCodec();

    @BeforeEach
    void english() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
    }

    @AfterEach
    void noLanguage() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void theFileHasOneLineForEachFieldOfThePage() {
        for (String scenario : List.of("legacy-full-model", "h-reflex-m-wave", "legacy-clonus")) {
            AllParameters all = parameters(scenario);
            long fields = cells(all.topics()).count();
            List<String> lines = ParameterSheet.csv(List.of(), all).lines().toList();
            assertThat(lines).as(scenario).hasSize((int) fields + 1).allMatch(l -> l.replaceAll("\"[^\"]*\"", "").chars()
                    .filter(c -> c == ',').count() == 7);
            List<String> reasons = cells(all.topics()).map(ScreenView.Cell::idle).filter(Objects::nonNull).toList();
            assertThat(lines.stream().map(l -> l.replace("\"\"", "\"")).filter(l -> reasons.stream().distinct().anyMatch(l::contains)))
                    .as("%s: those without effect say why", scenario).hasSameSizeAs(reasons);
        }
    }

    /** With the mark and the separator that a spreadsheet of each language opens in columns. */
    @Test
    void theFileFollowsTheLanguage() {
        assertThat(ParameterSheet.csv(List.of(), parameters("legacy-full-model"))).startsWith("\ufeffblock,where,table,item,")
                .contains(",mV,").containsPattern(",\\d+\\.\\d+,");
        LocaleContextHolder.setLocale(Locale.of("pt"));
        assertThat(ParameterSheet.csv(List.of(), parameters("legacy-full-model"))).startsWith("\ufeffbloco;onde;tabela;item;")
                .contains(";mV;").containsPattern(";\\d+,\\d+;").doesNotContainPattern(";mV;-?\\d+\\.\\d+;");
    }

    @Test
    void theFileOpensWithTheScenarioAndNoTextOfItIsAFormula() {
        String csv = ParameterSheet.csv(List.of(new ParameterSheet.Fact("Name", "=1+1"),
                new ParameterSheet.Fact("Description", "with \"quotes\", a comma\nand two lines"),
                new ParameterSheet.Fact("Seed", "-7"), new ParameterSheet.Fact("Points", "-5 0; 10 -2.5"),
                new ParameterSheet.Fact("Note", "-2+3+cmd|' /C calc'!A0")), parameters("h-reflex-m-wave"));
        assertThat(csv).contains("\r\nScenario,,,,Name,,'=1+1,\r\n",
                "\r\nScenario,,,,Description,,\"with \"\"quotes\"\", a comma\nand two lines\",\r\n", "\r\nScenario,,,,Seed,,-7,\r\n",
                "\r\nScenario,,,,Points,,-5 0; 10 -2.5,\r\n", "\r\nScenario,,,,Note,,'-2+3+cmd|' /C calc'!A0,\r\n");
    }

    @Test
    void theSheetHasWhatCountsAndTheRestWhenAsked() {
        for (String scenario : List.of("legacy-full-model", "h-reflex-m-wave", "legacy-clonus")) {
            AllParameters all = parameters(scenario);
            ParameterSheet sheet = ParameterSheet.of(all, false);
            long counting = cells(all.topics()).filter(c -> c.idle() == null).count();
            assertThat(sheet.counting()).as(scenario).isEqualTo((int) counting + 4);
            assertThat(cells(sheet.topics()).filter(c -> c.idle() == null).count()).as(scenario).isEqualTo(counting);
            groups(sheet.topics()).forEach(g -> {
                assertThat(sheet.notes(g)).isEmpty();
                assertThat(g.section().rows()).as("%s: a title with nothing under it", g.title()).isNotEmpty()
                        .last().matches(r -> !r.header());
                g.section().rows().stream().filter(r -> !r.header()).forEach(r -> assertThat(sheet.cells(g.section(), r))
                        .doesNotContain("sem-efeito"));
            });

            ParameterSheet everything = ParameterSheet.of(all, true);
            assertThat(cells(everything.topics())).containsExactlyInAnyOrderElementsOf(cells(all.topics()).toList());
            assertThat(everything.counting()).isEqualTo(sheet.counting());
            assertThat(everything.idle()).isEqualTo(sheet.idle()).isPositive();
            assertThat(groups(everything.topics()).filter(g -> !g.section().idleNotes().isEmpty()))
                    .allMatch(g -> everything.notes(g).size() == g.section().idleNotes().size());
        }
    }

    /** One cell for each column of the table, whatever the pairs and the columns left out. */
    @Test
    void everyRowOfTheSheetFillsItsTable() {
        AllParameters all = parameters("legacy-full-model");
        for (ParameterSheet sheet : List.of(ParameterSheet.of(all, false), ParameterSheet.of(all, true))) {
            groups(sheet.topics()).forEach(g -> g.section().rows().stream().filter(r -> !r.header()).forEach(r -> assertThat(
                    CELL.matcher(sheet.cells(g.section(), r)).results().count()).as("%s, %s", g.title(), r.label())
                    .isEqualTo(g.section().layout() == ScreenView.Layout.LIST ? g.section().order().size()
                            : g.section().headers().size())));
        }
    }

    /** The fields of the descending tracts are more than the paper is wide. */
    @Test
    void aListWithManyFieldsAndFewItemsHasItsFieldsInTheRows() {
        for (boolean everything : List.of(false, true)) {
            assertThat(groups(ParameterSheet.of(parameters("legacy-full-model"), everything).topics()))
                    .allMatch(g -> g.section().layout() != ScreenView.Layout.LIST || g.section().order().size() < 7)
                    .anyMatch(g -> g.screen().equals("input") && g.section().layout() == ScreenView.Layout.MATRIX
                            && g.section().headers().stream().anyMatch(h -> h.contains("CM_ext")));
        }
    }

    /** The clonus has the foot and the external torque of the position task, which no screen edits and the engine reads. */
    @Test
    void theSheetHasWhatOnlyTheFileHasWhenItCounts() {
        assertThat(groups(ParameterSheet.of(parameters("legacy-clonus"), false).topics()).filter(AllParameters.Group::fixed)
                .map(AllParameters.Group::screen)).contains("joint");
        assertThat(groups(ParameterSheet.of(parameters("h-reflex-m-wave"), false).topics()))
                .noneMatch(AllParameters.Group::fixed);
    }

    private static Stream<AllParameters.Group> groups(List<AllParameters.Topic> topics) {
        return topics.stream().flatMap(t -> t.places().stream()).flatMap(p -> p.groups().stream());
    }

    private static Stream<ScreenView.Cell> cells(List<AllParameters.Topic> topics) {
        return groups(topics).flatMap(g -> AllParameters.shown(g.section()).stream());
    }

    private AllParameters parameters(String id) {
        Scenario scenario = json.read(SCENARIOS.resolve(id + ".json"), Scenario.class);
        return AllParameters.of(LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(), scenario.stepMs()));
    }
}
