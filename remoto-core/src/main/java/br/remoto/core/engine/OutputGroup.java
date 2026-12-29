package br.remoto.core.engine;

import br.remoto.core.text.Texts;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A group of outputs that a run may leave out (issue #255). The spikes, the tables of the neurons and
 * of the motor units, the summary, the parameters and the mean interval of the tracts belong to no
 * group: every run saves them.
 *
 * <p>Leaving a group out changes what is written, never what is computed: the engine does the same
 * operations and the same draws, so each output that is saved has the bits of the complete run
 * ({@code LeftOutOutputsTest}). The choice belongs to the run ({@link RunContext#leftOut()}) and goes to
 * its manifest; the scenario and its hash do not change with it.
 *
 * <p>{@link #key()} is the name in the command line, in the manifest and in the REST API: a promise of
 * the public interface.
 */
public enum OutputGroup {

    /**
     * The force, the muscle, the tendon, the receptors (spindle and tendon organ) and the joint: the
     * torque and every series of the mechanics, with the force of the marked motor units.
     */
    FORCE("force"),

    /** The surface EMG, raw and filtered, at the electrode and of the marked motor units. */
    EMG("emg"),

    /** The potentials and the conductances of the membrane, and the injected current, of the marked neurons. */
    MEMBRANE("membrane");

    private final String key;

    OutputGroup(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    /** The group an output belongs to, by the name of its file; null for one that every run saves. */
    public static OutputGroup of(String output) {
        if (output.startsWith("emg-")) {
            return EMG;
        }
        if (output.startsWith("sinais-")) {
            return MEMBRANE;
        }
        for (String start : MECHANICS) {
            if (output.startsWith(start)) {
                return FORCE;
            }
        }
        return null;
    }

    private static final List<String> MECHANICS =
            List.of("forca-", "torque", "musculo-", "tendao-", "mt-", "fuso-", "otg-", "articulacao-");

    /**
     * The groups named in {@code keys}; an unknown name is an error that lists the known ones, so that a
     * misspelled one does not run as if nothing had been asked.
     */
    public static Set<OutputGroup> parse(Collection<String> keys) {
        Set<OutputGroup> groups = EnumSet.noneOf(OutputGroup.class);
        for (String key : keys) {
            String name = String.valueOf(key).strip();
            groups.add(Arrays.stream(values()).filter(g -> g.key.equals(name)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(Texts.text("outputs.unknownGroup",
                            "no group of outputs \"{0}\": there are {1}; the spikes are always saved", name,
                            Arrays.stream(values()).map(OutputGroup::key).collect(Collectors.joining(", "))))));
        }
        return groups;
    }

    /** The names of the groups, in the order of the enum, as the manifest has them. */
    public static List<String> keys(Set<OutputGroup> groups) {
        return Arrays.stream(values()).filter(groups::contains).map(OutputGroup::key).toList();
    }
}
