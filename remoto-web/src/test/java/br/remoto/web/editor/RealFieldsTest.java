package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A field that takes a real number says so on the screen: a whole value keeps a decimal place,
 * "0.0", and so do its limits, "valid: 0.0 to 1.0". A field that takes an integer shows neither,
 * also when it is declared a number but stored as an integer, since the form rounds what it gets.
 */
class RealFieldsTest {

    private static final Path H_REFLEX = Path.of("..", "scenarios", "projectfr-h-reflex-m-wave.json");

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void aRealFieldShowsADecimalPlaceInItsValueAndItsLimits() throws Exception {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        ScreenView mn = open(H_REFLEX).view("motoneuron", Map.of("pool", "SOL"));

        ScreenView.Cell fWave = cell(mn, "Probability of the recurrent discharge");
        assertThat(fWave.value()).isEqualTo("0.0");
        assertThat(fWave.range().text()).isEqualTo("valid: 0.0 to 1.0");
    }

    @Test
    void soItDoesInPortuguese() throws Exception {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
        ScreenView mn = open(H_REFLEX).view("motoneuron", Map.of("pool", "SOL"));

        ScreenView.Cell fWave = cell(mn, "Probabilidade da descarga recorrente");
        assertThat(fWave.value()).isEqualTo("0.0");
        assertThat(fWave.range().text()).isEqualTo("válido: de 0.0 a 1.0");
    }

    @Test
    void anIntegerFieldShowsNoDecimalPlace() throws Exception {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        ScreenView network = open(H_REFLEX).view("network", Map.of());

        ScreenView.Cell quantity = cell(network, "Quantity");
        assertThat(quantity.value()).matches("\\d+");
        assertThat(quantity.range().text()).matches("valid: 0 to \\d+");
    }

    @Test
    void aNumberStoredAsAnIntegerTakesOnlyIntegers() {
        Bean bean = new Bean();
        Field count = Field.number("Count", null, "count");
        Field rate = Field.number("Rate", null, "rate");
        Field order = Field.integer("Order", null, "rate");

        assertThat(count.real(count.accessors().get(0), bean)).isFalse();
        assertThat(rate.real(rate.accessors().get(0), bean)).isTrue();
        assertThat(order.real(order.accessors().get(0), bean)).isFalse();
    }

    @Test
    void aWholeRealKeepsOneDecimalPlaceAndAnyOtherIsWrittenAsBefore() {
        assertThat(Field.formatReal(0.0)).isEqualTo("0.0");
        assertThat(Field.formatReal(1000.0)).isEqualTo("1000.0");
        assertThat(Field.formatReal(-2.0)).isEqualTo("-2.0");
        assertThat(Field.formatReal(0.25)).isEqualTo("0.25");
        assertThat(Field.formatReal(5.729577951308233)).isEqualTo(Field.format(5.729577951308233));
        assertThat(Field.formatReal(3)).isEqualTo("3");
        assertThat(Field.formatReal(null)).isEmpty();
    }

    /** A bean with a number stored as an integer and another as a real. */
    public static final class Bean {
        private int count = 3;
        private double rate = 2.0;

        public int getCount() {
            return count;
        }

        public void setCount(int count) {
            this.count = count;
        }

        public double getRate() {
            return rate;
        }

        public void setRate(double rate) {
            this.rate = rate;
        }
    }

    private static LegacyEditor open(Path scenario) throws Exception {
        Scenario s = new JsonCodec().fromBytes(Files.readAllBytes(scenario), Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(s.legacy());
        return LegacyEditor.open(config, 1000, 0.05);
    }

    /** The first cell of the screen whose field has that label, in the language of the request. */
    private static ScreenView.Cell cell(ScreenView view, String field) {
        return view.sections().stream()
                .flatMap(s -> s.rows().stream())
                .flatMap(r -> r.cells().stream())
                .filter(c -> c.label().endsWith(" — " + field) || c.label().equals(field))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no field " + field + " on " + view.id()));
    }
}
