package br.remoto.web.editor;

import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.NeuronVO;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Where each field of the editor is on the page of the guide with the equations of the models and
 * their parameters (guide/equations/, issue #228): the id of its row, which the screens link to.
 *
 * <p>A parameter is on the page once, however many fields edit it: the threshold of the first and of the
 * last motoneuron of a type, the same field of every pool, the twitch that two screens show, the shape
 * of a modulating signal, which is the same whatever it modulates. The id is made from the screen and
 * the property, so a new field gets one by itself, and {@code EquationsPageTest} fails until the page
 * has its row.
 */
final class ParameterEquations {

    /** The properties of a modulating signal, on every screen that has one. */
    private static final Map<String, String> SIGNAL = Map.ofEntries(
            Map.entry("cdSignal", "shape"), Map.entry("amp", "peak"), Map.entry("modulating_amp", "peak"),
            Map.entry("ini", "start"), Map.entry("tini", "start"), Map.entry("modulating_tini", "start"),
            Map.entry("fin", "stop"), Map.entry("tfin", "stop"), Map.entry("modulating_tfin", "stop"),
            Map.entry("freq", "frequency"), Map.entry("modulating_freq", "frequency"),
            Map.entry("width", "width"), Map.entry("delay", "delay"),
            Map.entry("modFreq", "modulating-frequency"), Map.entry("modFactor", "modulating-factor"),
            Map.entry("rateSeries", "points"), Map.entry("seriesText", "points"));

    private static final Set<String> WITH_A_SIGNAL = Set.of("input", "injectedCurrent", "joint", "proprioceptors");

    /** Of the stimulus of a nerve these are the train of pulses, and not the signal that modulates it. */
    private static final Set<String> TRAIN = Set.of("amp", "tini", "tfin", "freq");

    /** The ids already made: a page with every parameter of a scenario asks for the same ones thousands of times. */
    private static final Map<String, String> IDS = new HashMap<>();

    private ParameterEquations() {
    }

    /**
     * The id of the row of a field.
     *
     * @param item what the field edits, which tells the constants of the scenario from one another and
     *             the synaptic noise from the descending tracts
     */
    static String id(String screen, Object item, String property) {
        if (item instanceof ConfAdapters.MiscValue constant) {
            // the thickness is a constant for each muscle
            return "constant-" + kebab(constant.property().startsWith(ReMoto.thickness) ? ReMoto.thickness
                    : constant.property().replace("RCtoMN", "RcToMn").replace("MNtoRC", "MnToRc"));
        }
        boolean noise = screen.equals("input") && item instanceof NeuronVO n && ReMoto.Noise.equals(n.getCategory());
        String key = (noise ? "noise" : screen) + " " + property;
        synchronized (IDS) {
            return IDS.computeIfAbsent(key, k -> make(noise ? "noise" : screen, property));
        }
    }

    private static String make(String screen, String property) {
        boolean signal = WITH_A_SIGNAL.contains(screen) || screen.equals("stimulation") && !TRAIN.contains(property);
        if (signal && SIGNAL.containsKey(property)) {
            return "signal-" + SIGNAL.get(property);
        }
        // the second-order twitch is on Muscles and EMG and again on Muscles and Tendons
        String of = screen.equals("musculotendon") && property.matches("(twitchTension|contractionTime)[12]")
                ? "motorunit" : screen;
        // from the first to the last cell of a type; the two neurons recorded are two choices
        String one = property.startsWith("indexStoreVm") ? property : property.replaceFirst("[12](?=(Raikova)?$)", "");
        return kebab(of + "-" + one);
    }

    private static String kebab(String text) {
        return text.replaceAll("([a-z0-9])([A-Z])", "$1-$2").replaceAll("([A-Z])([A-Z][a-z])", "$1-$2").replace('_', '-')
                .toLowerCase(Locale.ROOT);
    }
}
