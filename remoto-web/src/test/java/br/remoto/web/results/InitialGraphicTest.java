package br.remoto.web.results;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The graphic a run opens on (Phase 5, "the first 60 seconds"): the screen used to open every run
 * on the first entry of each menu, "Muscle Velocity" of the soleus, a flat line at zero in an
 * isometric run, with the finding of the scenario three clicks away. These tests build a menu and
 * result files by hand, so each rule of {@link InitialGraphic} is seen on its own.
 */
class InitialGraphicTest {

    @TempDir
    Path dir;

    /** A run with a nerve stimulus (H reflex, M wave): the EMG of a muscle that nerve reaches. */
    @Test
    void anActiveNerveOpensOnTheEmgOfTheMuscleItReaches() {
        series("emg-bruto-SOL", 0, 0.4, -0.3, 0);
        series("forca-SOL", 0, 1, 2, 3);
        Map<String, Object> legacy = legacy(null, List.of(List.of("PTN", 1), List.of("CPN", 0)),
                List.of(List.of("SOL", "MN", "PTN"), List.of("TA", "MN", "CPN")));

        ResultMenu.Initial chosen = InitialGraphic.choose(menu("SOL", "TA"), legacy, dir);

        assertThat(chosen).as("PTN is active and reaches the soleus: the screen opens on its EMG, the finding of a"
                + " reflex scenario, not on the force").isEqualTo(new ResultMenu.Initial("biomechanical", "SOL", "EMG"));
    }

    /** CD_NERVE of the motoneurons ties a muscle to a nerve; a nerve that is not active reaches no muscle. */
    @Test
    void onlyTheMotoneuronsOfAnActiveNerveCount() {
        Map<String, Object> legacy = legacy(null, List.of(List.of("PTN", 0), List.of("CPN", 1)),
                List.of(List.of("SOL", "MN", "PTN"), List.of("TA", "MN", "CPN"), List.of("TA", "IaIN", "CPN")));

        assertThat(InitialGraphic.stimulatedMuscles(legacy))
                .as("CPN is the only active nerve, and it reaches the tibialis anterior; PTN is off")
                .containsExactly("TA");
    }

    /** A position task or a pendulum moves the joint: the angle is what the scenario is about. */
    @Test
    void aJointFreeToMoveOpensOnTheJointAngle() {
        series("articulacao-angulo", 0, 2, 5, 3);
        series("forca-SOL", 0, 1, 2, 3);

        ResultMenu.Initial chosen = InitialGraphic.choose(menu("SOL"), legacy("position", List.of(), List.of()), dir);

        assertThat(chosen).as("a position task opens on the joint angle")
                .isEqualTo(new ResultMenu.Initial("biomechanical", "SOL", "jointAngle"));
    }

    /**
     * The rule the whole change is for: never open on a flat line when another graphic has
     * something to show. Here the joint angle does not move and the soleus makes no force, so
     * the screen opens on the force of the gastrocnemius.
     */
    @Test
    void aFlatSeriesIsSkippedForTheNextCandidate() {
        series("articulacao-angulo", 0, 0, 0, 0);
        series("forca-SOL", 0, 0, 0, 0);
        series("forca-MG", 0, 3, 4, 4);

        ResultMenu.Initial chosen = InitialGraphic.choose(menu("SOL", "MG"), legacy("pendulum", List.of(), List.of()), dir);

        assertThat(chosen).as("the angle and the soleus force are flat: the first graphic with a change is chosen")
                .isEqualTo(new ResultMenu.Initial("biomechanical", "MG", "muscleForce"));
    }

    /** An isometric run without a stimulus: the force of the first muscle that makes one. */
    @Test
    void anIsometricRunOpensOnTheMuscleForce() {
        series("articulacao-angulo", 0, 2, 5, 3);
        series("forca-SOL", 0, 1, 2, 3);

        ResultMenu.Initial chosen = InitialGraphic.choose(menu("SOL"), legacy("isometric", List.of(), List.of()), dir);

        assertThat(chosen).as("an isometric joint does not move: the angle is not a candidate, the force is")
                .isEqualTo(new ResultMenu.Initial("biomechanical", "SOL", "muscleForce"));
    }

    /** A run of neurons only has no muscle: there is no choice to make, the menu keeps its first entry. */
    @Test
    void aRunWithoutMusclesLeavesTheMenuAsItIs() {
        ResultMenu.Menu menu = new ResultMenu.Menu(List.of(new ResultMenu.Option("neural", "Neural")), List.of(),
                Map.of(), Map.of(), List.of(), List.of(), List.of(), true, null);

        assertThat(InitialGraphic.choose(menu, legacy(null, List.of(), List.of()), dir))
                .as("no muscle, no initial graphic").isNull();
    }

    /** Every candidate flat: nothing better to offer, the menu keeps its first entry. */
    @Test
    void everythingFlatLeavesTheMenuAsItIs() {
        series("forca-SOL", 0, 0, 0);
        series("emg-bruto-SOL", 0, 0, 0);

        assertThat(InitialGraphic.choose(menu("SOL"), legacy(null, List.of(), List.of()), dir))
                .as("no graphic has anything to show").isNull();
    }

    private static ResultMenu.Menu menu(String... muscles) {
        List<ResultMenu.Option> options = new ArrayList<>();
        Map<String, List<ResultMenu.GraphicOption>> biomechanical = new LinkedHashMap<>();
        for (String m : muscles) {
            options.add(new ResultMenu.Option(m, m));
            biomechanical.put(m, List.of(graphic("muscleVelocity"), graphic("muscleForce"), graphic("EMG"),
                    graphic("jointAngle")));
        }
        return new ResultMenu.Menu(List.of(new ResultMenu.Option("biomechanical", "Biomechanical")), options,
                biomechanical, Map.of(), List.of(), List.of(), List.of(), true, null);
    }

    private static ResultMenu.GraphicOption graphic(String code) {
        return new ResultMenu.GraphicOption(code, code, false, List.of(), true);
    }

    private static Map<String, Object> legacy(String jointModel, List<List<Object>> nerves, List<List<Object>> neuronTypes) {
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("cdJointModel", jointModel);
        return Map.of("settings", settings, "tables", Map.of(
                "NERVE", Map.of("columns", List.of("CD_NERVE", "ACTIVE"), "rows", nerves),
                "NEURON_TYPE", Map.of("columns", List.of("CD_NUCLEUS", "CD_CATEGORY", "CD_NERVE"), "rows", neuronTypes)));
    }

    private void series(String name, double... y) {
        StringBuilder csv = new StringBuilder("t_ms,valor\n");
        for (int i = 0; i < y.length; i++) {
            csv.append(i).append(',').append(y[i]).append('\n');
        }
        try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(dir.resolve(name + ".csv.gz")))) {
            out.write(csv.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
