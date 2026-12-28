package br.remoto.web.api;

import br.remoto.core.model.emg.LayeredEmgNoise.Profile;
import br.remoto.web.results.ResultViews;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The layered noise of the EMG as the screen and the API ask for it (issue #21): the white noise
 * stays the default, a field left out takes the default of the screen, a field out of range is
 * refused with the name the screen gives it, and the CSV says which noise made its numbers.
 */
class LayeredNoiseParamsTest {

    private static ResultsController.ViewParams params(String model, Double floor, Double slope, Double mainsHz) {
        return params(model, floor, slope, mainsHz, null);
    }

    private static ResultsController.ViewParams params(String model, Double floor, Double slope, Double mainsHz,
                                                       String snr) {
        return new ResultsController.ViewParams("biomechanical", "", "SOL", "todos", "EMG", "", null, null, null,
                true, true, null, null, null, null, null, null, null, null, null, null, null, null, null,
                model, floor, slope, null, null, null, mainsHz, null, snr, null, null, null, null);
    }

    @Test
    void theWhiteNoiseStaysTheDefault() {
        assertThat(params(null, null, null, null).options().emgLayers()).isNull();
        assertThat(params("", null, null, null).options().emgLayers()).isNull();
        assertThat(params("white", 7.0, null, null).options().emgLayers())
                .as("the fields of the layers do nothing without the layered model").isNull();
    }

    @Test
    void aFieldLeftOutTakesTheDefaultOfTheScreen() {
        Profile p = params("layered", 8.0, null, 50.0).options().emgLayers();
        Profile d = Profile.DEFAULT;
        assertThat(p).isEqualTo(new Profile(8, d.slope(), d.acCouplingHz(), d.floorUpToHz(), d.mainsUv(), 50,
                d.driftUv(), d.snrDb()));
        assertThat(p.relative()).as("by default the levels follow the EMG").isTrue();
    }

    @Test
    void noneKeepsTheLevelsAbsolute() {
        Profile p = params("layered", 8.0, null, null, "none").options().emgLayers();
        assertThat(p.relative()).isFalse();
        assertThat(p.atSignal(1000).floorUv()).isEqualTo(8);
        assertThat(params("layered", null, null, null, "30").options().emgLayers().snrDb()).isEqualTo(30);
        assertThat(params("layered", null, null, null, "12,5").options().emgLayers().snrDb()).isEqualTo(12.5);
    }

    @Test
    void aFieldOutOfRangeIsRefusedWithItsNameOnTheScreen() {
        Locale before = LocaleContextHolder.getLocale();
        try {
            LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
            assertThatThrownBy(() -> params("layered", -1.0, null, null).options())
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Piso (µV RMS)");
            assertThatThrownBy(() -> params("layered", null, 5.0, null).options())
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Inclinação do espectro");
            LocaleContextHolder.setLocale(Locale.ENGLISH);
            assertThatThrownBy(() -> params("layered", null, null, 0.0).options())
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Mains frequency");
            assertThatThrownBy(() -> params("pink", null, null, null).options())
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("pink");
            assertThatThrownBy(() -> params("layered", null, null, null, "loud").options())
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("SNR (dB)");
            assertThatThrownBy(() -> params("layered", 0.0, null, null, "20").options())
                    .as("a ratio with no floor to scale").isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Floor (µV RMS)");
        } finally {
            LocaleContextHolder.setLocale(before);
        }
    }

    @Test
    void theCsvSaysWhichNoiseMadeItsNumbers() {
        ResultViews.Options white = params(null, null, null, null).options();
        ResultViews.Options layered = params("layered", 8.0, null, null).options();
        assertThat(ResultsController.emgNoise(white, null)).startsWith("white");
        assertThat(ResultsController.emgNoise(white, "a-hfv1")).contains("from 0 to mean |EMG|");
        assertThat(ResultsController.emgNoise(layered, null)).startsWith("layered").contains("floor 8.0 uV RMS")
                .contains("at 60.0 Hz").contains("20.0 dB below the RMS of the simulated EMG");
        assertThat(ResultsController.emgNoise(params("layered", 8.0, null, null, "none").options(), null))
                .endsWith("levels as given");
        ResultViews.Options off = new ResultsController.ViewParams("biomechanical", "", "SOL", "todos", "EMG", "",
                null, null, null, false, true, null, null, null, null, null, null, null, null, null, null, null,
                null, null, "layered", null, null, null, null, null, null, null, null, null, null, null, null).options();
        assertThat(ResultsController.emgNoise(off, null)).isEqualTo("off");
    }

    /**
     * The screen fills the fields with its own copy of the defaults; a failure means the two copies
     * differ, and the screen shows values the server does not use when a field is left empty.
     */
    @Test
    void theScreenShowsTheDefaultsOfTheServer() throws Exception {
        String js = Files.readString(Path.of("src/main/resources/static/js/results.js"));
        Profile d = Profile.DEFAULT;
        assertThat(jsDefault(js, "emgSnrDb")).isEqualTo(d.snrDb());
        assertThat(jsDefault(js, "emgFloorUv")).isEqualTo(d.floorUv());
        assertThat(jsDefault(js, "emgSlope")).isEqualTo(d.slope());
        assertThat(jsDefault(js, "emgAcHz")).isEqualTo(d.acCouplingHz());
        assertThat(jsDefault(js, "emgFloorUpToHz")).isEqualTo(d.floorUpToHz());
        assertThat(jsDefault(js, "emgMainsUv")).isEqualTo(d.mainsUv());
        assertThat(jsDefault(js, "emgDriftUv")).isEqualTo(d.driftUv());
        Matcher mains = Pattern.compile("const MAINS_HZ = '([^']+)'").matcher(js);
        assertThat(mains.find()).isTrue();
        assertThat(Double.parseDouble(mains.group(1))).isEqualTo(d.mainsHz());
    }

    private static double jsDefault(String js, String field) {
        Matcher m = Pattern.compile("\\['" + field + "', '[^']+', '([^']+)'\\]").matcher(js);
        assertThat(m.find()).as("the default of %s in results.js", field).isTrue();
        return Double.parseDouble(m.group(1));
    }
}
