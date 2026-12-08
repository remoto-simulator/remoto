package br.remoto.web.results;

import br.remoto.storage.run.CsvGzResultSink;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.i18n.LocaleContextHolder;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The discharge statistics of each unit on the results screen (issue #22), on a spike train whose
 * answer is known: motoneuron 1 at 10 Hz, 2 at 20 Hz, 3 at 40 Hz, and 4 with three spikes only.
 */
class UnitStatisticsViewTest {

    @TempDir
    static Path dir;

    private static ResultViews views;

    @BeforeAll
    static void write() {
        int[] units = new int[29];
        double[] times = new double[29];
        int k = 0;
        for (int i = 1; i <= 6; i++, k++) {
            units[k] = 1;
            times[k] = 100.0 * i;
        }
        for (int i = 1; i <= 8; i++, k++) {
            units[k] = 2;
            times[k] = 50.0 * i;
        }
        for (int i = 1; i <= 12; i++, k++) {
            units[k] = 3;
            times[k] = 25.0 * i;
        }
        for (int i = 1; i <= 3; i++, k++) {
            units[k] = 4;
            times[k] = 200.0 * i;
        }
        new CsvGzResultSink(dir).spikes("disparos-SOL", units, times);
        views = new ResultViews(dir, ResultCatalog.read(dir, List.of("disparos-SOL")), 1);
    }

    @AfterEach
    void english() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
    }

    private static ResultViews.Options options(String graphic, ResultViews.UnitWindow window) {
        return new ResultViews.Options("neural", "mns", "SOL", "todos", graphic, "", null,
                ResultViews.DEFAULT_FC_LOW, ResultViews.DEFAULT_FC_HIGH, true, true, 1, null, 0, false,
                null, null, null, null, null, null, null, null, 0, null, window);
    }

    private static ResultViews.UnitWindow reference(Double... values) {
        return new ResultViews.UnitWindow(null, null, null, List.of(values));
    }

    @Test
    void theThreeGraphicsAreOfferedWhereverThereAreSpikes() {
        for (String element : List.of("mns", "afs", "dts", "ins")) {
            for (String code : Graphics.UNIT_STATISTICS) {
                assertThat(Graphics.neural(element, code)).as("%s of %s", code, element).isPresent();
                assertThat(Graphics.neural(element, code).get().uniform()).as("a value per unit is not a series in"
                        + " time: no FFT of it").isFalse();
            }
        }
    }

    @Test
    void onePointForEachMeasuredUnitAndTheSummaryInNumbers() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        ResultViews.View v = views.view(options("unitRate", null));

        assertThat(v.kind()).isEqualTo("pontos");
        assertThat(v.title()).isEqualTo("Mean discharge rate per unit - All MNs (SOL)");
        assertThat(v.xLabel()).isEqualTo("Index");
        assertThat(v.yLabel()).isEqualTo("Mean rate [Hz]");
        assertThat(v.series()).hasSize(1);
        assertThat(v.series().get(0).x()).as("the unit with two intervals is not a point").containsExactly(1, 2, 3);
        assertThat(v.series().get(0).y()).containsExactly(new double[] {10, 20, 40}, within(1e-9));
        assertThat(v.numbers()).containsEntry("units", 4.0).containsEntry("measured", 3.0)
                .containsEntry("median", 20.0);
        assertThat(v.numbers().get("mean")).isCloseTo(70.0 / 3, within(1e-9));
        assertThat(v.numbers().get("sd")).as("across units, n − 1").isCloseTo(Math.sqrt(700.0 / 3), within(1e-9));
        assertThat(v.message()).as("the screen says how many units are behind the points")
                .contains("3 of 4 units").contains("median 20.00").contains("mean 23.33").contains("SD 15.28");
        assertThat(v.numbers()).doesNotContainKeys("coverage", "referenceValues");
    }

    @Test
    void regularTrainsHaveNoVariability() {
        assertThat(views.view(options("unitIsiCv", null)).series().get(0).y())
                .containsExactly(new double[] {0, 0, 0}, within(1e-9));
        ResultViews.View cv2 = views.view(options("unitCv2", null));
        assertThat(cv2.series().get(0).y()).containsExactly(new double[] {0, 0, 0}, within(1e-9));
        assertThat(cv2.yLabel()).isEqualTo("ISI CV₂");
    }

    @Test
    void theWindowAndTheLongestIntervalChooseTheUnits() {
        ResultViews.View v = views.view(options("unitRate", new ResultViews.UnitWindow(0.0, 320.0, 60.0, null)));

        assertThat(v.series().get(0).x()).as("up to 320 ms with intervals of at most 60 ms: the unit at 10 Hz has"
                + " only pauses").containsExactly(2, 3);
        assertThat(v.numbers()).containsEntry("measured", 2.0).containsEntry("median", 30.0);
        assertThat(views.view(options("unitRate", new ResultViews.UnitWindow(0.0, 320.0, null, null))).series().get(0).x())
                .as("without the limit the unit at 10 Hz still has two intervals only in this window")
                .containsExactly(2, 3);
    }

    @Test
    void noUnitMeasuredIsSaidAndNotDrawnAsZero() {
        ResultViews.View v = views.view(options("unitCv2", new ResultViews.UnitWindow(0.0, 90.0, null, null)));

        assertThat(v.series()).isEmpty();
        assertThat(v.message()).contains("nothing to measure");
        assertThat(v.numbers()).containsEntry("measured", 0.0).doesNotContainKeys("median", "mean", "sd");
    }

    @Test
    void withAReferenceTheGraphicIsTheTwoDistributionsAndTheirCoverage() {
        ResultViews.View same = views.view(options("unitRate", reference(10.0, 20.0, 40.0)));

        assertThat(same.kind()).isEqualTo("linha");
        assertThat(same.title()).isEqualTo("Mean discharge rate per unit - All MNs (SOL) - Geometric coverage");
        assertThat(same.xLabel()).as("the quantity goes to the x axis").isEqualTo("Mean rate [Hz]");
        assertThat(same.yLabel()).isEqualTo("Density (peak = 1)");
        assertThat(same.series()).extracting(ResultViews.Series::label)
                .containsExactly("Reference (n=3)", "Simulated (n=3)");
        assertThat(java.util.Arrays.stream(same.series().get(0).y()).max().orElseThrow())
                .as("each density has its peak at 1").isCloseTo(1, within(1e-12));
        assertThat(same.numbers().get("coverage")).as("the reference is the three simulated rates")
                .isCloseTo(100, within(1e-9));
        assertThat(same.numbers()).containsEntry("referenceValues", 3.0).containsEntry("median", 20.0);
        assertThat(same.message()).contains("Geometric coverage: 100.0 %").contains("3 of 4 units");

        ResultViews.View far = views.view(options("unitRate", reference(110.0, 120.0, 140.0)));
        assertThat(far.numbers().get("coverage")).as("a reference far from the simulated rates").isLessThan(1);
    }

    @Test
    void aSimulationWithoutADistributionHasNoCoverageAndStillShowsTheReference() {
        ResultViews.View v = views.view(options("unitRate",
                new ResultViews.UnitWindow(0.0, 150.0, 60.0, List.of(10.0, 20.0, 40.0))));

        assertThat(v.numbers()).as("one unit measured: no coverage, and not 0 %").containsEntry("measured", 1.0)
                .doesNotContainKey("coverage");
        assertThat(v.series()).extracting(ResultViews.Series::label).containsExactly("Reference (n=3)");
        assertThat(v.message()).contains("undefined");
    }

    @Test
    void aReferenceWithoutADistributionIsRefused() {
        assertThatThrownBy(() -> views.view(options("unitRate", reference(5.0, 5.0))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("two different values");
    }

    @Test
    void theLabelsFollowTheLanguageOfThePage() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
        ResultViews.View v = ResultLabels.localize(views.view(options("unitCv2", reference(0.1, 0.2, 0.3))));

        assertThat(v.title()).isEqualTo("CV₂ do ISI por unidade - Todos os MNs (SOL) - Cobertura geométrica");
        assertThat(v.xLabel()).isEqualTo("CV₂ do ISI");
        assertThat(v.yLabel()).isEqualTo("Densidade (pico = 1)");
        assertThat(v.series()).extracting(ResultViews.Series::label).contains("Referência (n=3)");
        assertThat(v.message()).contains("Cobertura geométrica")
                .as("the numbers of the message in the decimal mark of the page")
                .containsPattern("[0-9],[0-9]").doesNotContainPattern("[0-9][.][0-9]");
        assertThat(v.numbers()).as("the numbers survive the translation of the labels").containsKey("referenceValues");
        assertThat(ResultLabels.translate("Mean Discharge Rate per Unit")).isEqualTo("Taxa média de disparo por unidade");
        assertThat(ResultLabels.translate("ISI CV per Unit")).isEqualTo("CV do ISI por unidade");
    }
}
