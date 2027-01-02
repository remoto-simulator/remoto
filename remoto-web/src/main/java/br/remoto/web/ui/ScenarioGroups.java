package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.scenario.FormerScenarios;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import br.remoto.web.i18n.Messages;

import org.springframework.context.i18n.LocaleContextHolder;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The public scenarios grouped by theme, for the list of the home page. All of them in one long list
 * are hard to go through, and whoever looks for a phenomenon wants to see together the ones that deal
 * with it, even when they come from different origins: the H reflex of the old database is next to the
 * one converted from projectFR.
 *
 * <p>The theme is presentation only, and so it lives here and not in the scenario, which is what is
 * exported, imported and run on the command line. A scenario without a theme falls into the last
 * group, and {@code ScenarioGroupsTest} fails if a public scenario is left there: to add a scenario is
 * also to classify it.
 *
 * <p>After the themes comes the group of the teaching scenarios (issue #23): those of a course, for the
 * class to find them together. They stay in their theme too, which is where whoever looks for a
 * phenomenon looks for them; so a scenario can be in two groups.
 *
 * <p>The groups follow {@link #ORDER}, by scientific relevance, and each carries a fixed letter
 * from that order (request of 06/12/2026, replacing the alphabetical order of 03/12/2026): the
 * letter stays the same when a group is empty, so a text can refer to "group C". Inside a theme,
 * each scenario has a fixed code, the letter and its place in the theme (A1, A2...), and the
 * scenarios follow it.
 *
 * <p>Inside a theme, the calibrated scenarios come first and the legacy ones after them, under a
 * heading of their own (issue #169, 21/12/2026). A scenario is legacy when its id says so
 * ({@link PublicScenarioCatalog#LEGACY}, issue #193). The legacy ones keep the values of the
 * model as published, which the recalibration of issue #152 found not to reproduce people in several
 * rows of the validity matrix: they are there to validate the published work that used them, and a
 * new study starts from the calibrated ones. The codes do not change; only the order on the page.
 *
 * <p>The calibrated ones are in three parts since issue #189, by the layer that
 * {@link PublicScenarioCatalog#layers()} gives: the main ones, which also open the list in a group of their own
 * ({@link #main}), the variants, which change something in the person, and the other experiments on the model.
 *
 * <p>The code of a scenario that left ({@link FormerScenarios}, issue #195) stays reserved: the
 * numbering passes over it, so A41 is still A41 with A30 to A40 withdrawn.
 */
final class ScenarioGroups {

    /** O grupo de quem não foi classificado; é o último da lista. */
    static final String UNCLASSIFIED = "other";

    /** O grupo dos cenários de ensino; vem depois dos temas. */
    static final String TEACHING = "teaching";

    /**
     * Os cenários do trabalho computacional da IA880 (Estudo Quantitativo do Sistema Neuromuscular,
     * FEEC-UNICAMP), na ordem das quatro tarefas: a rampa de corrente no gastrocnêmio medial, a
     * variabilidade da força, a curva de recrutamento do reflexo H e da onda M, e o reflexo H
     * condicionado pela via Ia recíproca. A curva é a do cenário calibrado, em que o reflexo H aparece
     * a uma corrente menor que a da onda M (issue #185); ele serve também à tarefa 6. Depois deles, os
     * das três tarefas da issue #113, cada uma com o cenário saudável ao lado do doente: a onda M antes
     * e depois da perda de motoneurônios, o clônus e o reflexo H com o ganho Ia saudável e o dobrado, e
     * a tarefa de força dos três sujeitos do ReMoto_AIDP.
     */
    private static final List<List<String>> TASKS = List.of(
            List.of("legacy-current-ramp-mg"),
            List.of("legacy-soleus-contraction"),
            List.of("h-reflex-m-wave"),
            List.of("legacy-h-reflex-conditioned"),
            List.of("m-wave-supramaximal", "m-wave-motoneuron-loss"),
            List.of("legacy-clonus-healthy-gain", "legacy-clonus", "h-reflex-m-wave", "h-reflex-spasticity"),
            List.of("legacy-force-task", "legacy-force-task-demyelinated", "legacy-force-task-conduction-block"));

    /** The scenarios of the tasks, each once, in the order of the tasks. */
    static final List<String> TEACHING_IDS = TASKS.stream().flatMap(List::stream).distinct().toList();

    /**
     * The order of the groups on the page, by scientific relevance, and the source of their
     * letters (A for the first). The motoneuron pool and the force it produces, the reflexes and the
     * descending command are the phenomena most of the published work of ReMoto is about; then the
     * spinal circuits and the feedback that shape them, the mechanics, the clinical application and
     * the scenario with everything on. Teaching comes after the themes: its scenarios are also in
     * them.
     */
    private static final List<String> ORDER = List.of("contraction", "reflexes", "command",
            "recurrent", "proprioception", "posture", "demyelination", "complete", TEACHING,
            UNCLASSIFIED);

    private static final Map<String, String> THEME = new LinkedHashMap<>();

    /**
     * The short code of each public scenario: the letter of its theme and its place in the theme,
     * as declared below (A1, A2...). The code is fixed: it is how a paper, a report or a class
     * refers to a scenario, so a new scenario takes the next number of its theme, and no scenario
     * is renumbered (request of 06/12/2026). A number that a scenario left with is not given again
     * (issue #195).
     */
    private static final Map<String, String> CODE = new LinkedHashMap<>();

    static {
        // o núcleo motor movido por um comando descendente, com o tornozelo parado
        group("contraction",
                "legacy-soleus-contraction",
                "legacy-isometric-contraction",
                "legacy-recruitment-ramp",
                "legacy-current-ramp-mg",
                "legacy-motor-unit-pool",
                "legacy-motor-unit-pool-emg",
                "legacy-force-variability",
                "legacy-isometric-contraction-3-ms",
                "legacy-isometric-contraction-noise",
                "legacy-bistability",
                "legacy-trapezoid-ta",
                "legacy-trapezoid-triceps",
                "legacy-delta-f-ta",
                // the calibrated clones (issue #139) take the next codes: no scenario is renumbered
                // A14, A15, A21 and A25 to A28 were withdrawn (issue #194)
                "constant-command-triceps-5-mvc",
                "constant-command-triceps-10-mvc",
                "constant-command-triceps-20-mvc",
                "maximal-contraction-ta",
                "delta-f-ta",
                "trapezoid-triceps",
                "force-variability-triceps-5-mvc-ageing",
                "delta-f-ta-ageing",
                // the descending command that gives the coherence of people (issue #167)
                "coherence-ta-20-mvc",
                // A30 to A40 were withdrawn (issue #195)
                // the maximal contraction at the torque of people (issue #176)
                "maximal-contraction-triceps",
                // a noise of each motoneuron and a slow input three quarters common (issue #179)
                "coherence-triceps-30-mvc-noise");

        // o que um estímulo no nervo, ou um estiramento, provoca de volta
        group("reflexes",
                "legacy-h-reflex-m-wave",
                "legacy-h-reflex",
                "legacy-ia-stimulation",
                "legacy-isometric-contraction-four-muscles",
                "legacy-stretch-reflex",
                "legacy-reciprocal-inhibition",
                "legacy-h-reflex-conditioned",
                "legacy-node-axons",
                "legacy-h-reflex-ia-loss",
                "legacy-fatigue-mg",
                "h-reflex-m-wave-published-ia",
                "h-reflex-m-wave",
                "h-reflex-depression",
                "posterior-root-reflexes",
                // the healthy and the diseased scenarios of the teaching tasks of issue #113
                "m-wave-supramaximal",
                "m-wave-motoneuron-loss",
                // B18 to B26 were withdrawn (issue #195): a new scenario takes the number after them
                "h-reflex-spasticity");

        // motoneurônios e células de Renshaw
        group("recurrent",
                "legacy-recurrent-inhibition",
                "legacy-antidromic-stimulation",
                "legacy-renshaw-current",
                // D5 to D8 were withdrawn (issue #195): a new scenario takes the number after them
                "legacy-identification-soleus-renshaw");

        // fuso, OTG e a realimentação aferente, com o pé livre para girar
        group("proprioception",
                "legacy-spindle-sinusoidal-stretch",
                "legacy-ia-feedback",
                "legacy-position-task-ia",
                "legacy-position-task-ia-ii",
                "legacy-position-task-ii",
                "legacy-position-task-ia-ib",
                "legacy-spindle-ramp-stretch",
                "legacy-ankle-perturbations",
                "legacy-clonus",
                "legacy-clonus-healthy-gain",
                // a clone with the calibrated profile of the ankle (issue #170), measured in issue #188. E11 to E17 and
                // E20 were withdrawn (issue #195), and E19 too (issue #194)
                "ankle-perturbations");

        // a estatística do comando e a resposta do núcleo a ele
        group("command",
                "legacy-command-20-hz-modulated",
                "legacy-descending-tract",
                "legacy-descending-axon",
                "legacy-identification-triceps-20-hz",
                "legacy-identification-triceps",
                "legacy-identification-gastrocnemii",
                "legacy-identification-soleus",
                "legacy-command-20-hz",
                "legacy-imported-spike-trains");

        // o corpo e a articulação, com o músculo de Hill
        group("posture",
                "legacy-postural-control",
                "legacy-ankle-impedance",
                // F4 to F6 were withdrawn (issue #195): a new scenario takes the number after them
                "legacy-hill-muscle");

        // as tarefas do ReMoto_AIDP, com os três sujeitos
        group("demyelination",
                "legacy-force-task",
                "legacy-force-task-demyelinated",
                "legacy-force-task-conduction-block",
                "legacy-position-task",
                "legacy-position-task-demyelinated",
                "legacy-position-task-conduction-block",
                "legacy-position-task-continuous",
                "legacy-position-task-demyelinated-continuous",
                "legacy-position-task-conduction-block-continuous",
                "legacy-force-task-continuous",
                "legacy-force-task-demyelinated-continuous",
                "legacy-force-task-conduction-block-continuous",
                "position-task-ageing");

        group("complete",
                "legacy-full-model");
    }

    private ScenarioGroups() {
    }

    private static void group(String key, String... ids) {
        Set<String> reserved = FormerScenarios.codes();
        int number = 0;
        for (String id : ids) {
            do {
                number++;
            } while (reserved.contains(letterOf(key) + number));
            THEME.put(id, key);
            CODE.put(id, letterOf(key) + number);
        }
    }

    /** The code of a public scenario (A1, B3...), or the empty string for one not classified. */
    static String codeOf(String id) {
        return CODE.getOrDefault(id, "");
    }

    /** The codes of all classified scenarios, for the page. */
    static Map<String, String> codes() {
        return java.util.Collections.unmodifiableMap(CODE);
    }

    /**
     * Um grupo com o seu rótulo e o seu propósito, no idioma da página, e os cenários dele. O
     * propósito é a dica que aparece acima do nome do grupo (pedido de 01/12/2026): o rótulo diz o
     * tema, e ela diz o que os cenários dele deixam estudar. {@code scenarios} has the main ones,
     * {@code variants} those that change something in the person, {@code others} the other experiments on the model, and
     * {@code legacy} the rest.
     */
    record Group(String key, String label, String purpose, List<Scenario> scenarios, List<Scenario> variants,
                 List<Scenario> others, List<Scenario> legacy) {

        /** A group with no subdivision: all its scenarios in view. */
        Group(String key, String label, String purpose, List<Scenario> scenarios) {
            this(key, label, purpose, scenarios, List.of(), List.of(), List.of());
        }

        /** With none of its scenarios on the current model. Public, as what a record gives: the template reads it. */
        public boolean onlyLegacy() {
            return scenarios.isEmpty() && variants.isEmpty() && others.isEmpty();
        }

        /** All the scenarios of the group, in the order of the page: main, variants, others, legacy. */
        List<Scenario> all() {
            List<Scenario> all = new ArrayList<>(scenarios);
            all.addAll(variants);
            all.addAll(others);
            all.addAll(legacy);
            return List.copyOf(all);
        }
    }

    /** The letter of a group, from its place in {@link #ORDER}: A, B, C... */
    static String letterOf(String key) {
        int i = ORDER.indexOf(key);
        if (i < 0) {
            throw new IllegalArgumentException("group not in ORDER: " + key);
        }
        return String.valueOf((char) ('A' + i));
    }

    /**
     * The label of the theme of a public scenario as its group shows it ("B. Reflexes and nerve
     * stimulation"), for the results of a run; {@code null} for a scenario not classified.
     */
    static String themeLabel(String id) {
        String key = THEME.get(id);
        return key == null ? null : letterOf(key) + ". " + Messages.msg("scenarios.group." + key);
    }

    /** O tema de um cenário, ou {@value #UNCLASSIFIED} se ele não foi classificado. */
    static String themeOf(String id) {
        return THEME.getOrDefault(id, UNCLASSIFIED);
    }

    /** A task of the teaching guide: what it is about, and the scenarios it runs and compares. */
    record Task(String label, List<Scenario> scenarios) {
    }

    /**
     * The teaching scenarios by task, in the order of the teaching guide. A scenario that two tasks
     * use (the H reflex) is in both.
     */
    static List<Task> tasks(List<Scenario> scenarios) {
        List<Task> tasks = new ArrayList<>();
        for (int i = 0; i < TASKS.size(); i++) {
            List<Scenario> list = TASKS.get(i).stream()
                    .flatMap(id -> scenarios.stream().filter(s -> id.equals(s.id()))).toList();
            if (!list.isEmpty()) {
                tasks.add(new Task(Messages.msg("scenarios.task." + (i + 1)), list));
            }
        }
        return tasks;
    }

    /** The label of the theme of each public scenario ({@link #themeLabel}), by id. */
    static Map<String, String> themeLabels() {
        Map<String, String> labels = new java.util.HashMap<>();
        THEME.keySet().forEach(id -> labels.put(id, themeLabel(id)));
        return labels;
    }

    /** Os ids classificados aqui, para o teste conferir que todos existem em scenarios/. */
    static Set<String> classified() {
        Set<String> ids = new java.util.HashSet<>(THEME.keySet());
        ids.addAll(TEACHING_IDS);
        return Set.copyOf(ids);
    }

    /**
     * The groups in the order of {@link #ORDER}, each label preceded by its letter; a group with no
     * scenario does not appear. Each scenario is in exactly one theme. Inside a theme, the
     * calibrated scenarios ({@link PublicScenarioCatalog#isCalibrated}) are in view and the others in
     * {@link Group#legacy()}, each part in the order of the codes (A1, A2...), the same in
     * every language. The teaching group keeps the order of the tasks ({@link #tasks}). A scenario not classified goes to the last group, in alphabetical order of
     * the title the page shows ({@code title}, in its language). Each calibrated one is in the part of its
     * layer, and one in no layer with the main ones, where a test finds it.
     */
    static List<Group> of(List<Scenario> scenarios, Function<Scenario, String> title, PublicScenarioCatalog.Layers layers) {
        Collator collator = Collator.getInstance(LocaleContextHolder.getLocale());
        collator.setStrength(Collator.SECONDARY);
        List<String> declared = List.copyOf(CODE.keySet());
        List<Group> sorted = new ArrayList<>();
        for (Group g : of(scenarios)) {
            List<Scenario> list = new ArrayList<>(g.scenarios());
            if (UNCLASSIFIED.equals(g.key())) {
                list.sort(Comparator.comparing(title, collator));
            } else if (!TEACHING.equals(g.key())) {
                list.sort(Comparator.comparingInt(s -> declared.indexOf(s.id())));
                sorted.add(new Group(g.key(), g.label(), g.purpose(),
                        list.stream().filter(s -> PublicScenarioCatalog.isCalibrated(s.id())
                                && !layers.variants().containsKey(s.id()) && !layers.others().containsKey(s.id())).toList(),
                        list.stream().filter(s -> layers.variants().containsKey(s.id())).toList(),
                        list.stream().filter(s -> layers.others().containsKey(s.id())).toList(),
                        list.stream().filter(s -> !PublicScenarioCatalog.isCalibrated(s.id())).toList()));
                continue;
            }
            sorted.add(new Group(g.key(), g.label(), g.purpose(), List.copyOf(list)));
        }
        return sorted;
    }

    /** The main scenarios, in the order of their list (issue #189). They are in their themes too. */
    static List<Scenario> main(List<Scenario> scenarios, PublicScenarioCatalog.Layers layers) {
        return layers.main().stream().flatMap(id -> scenarios.stream().filter(s -> id.equals(s.id()))).toList();
    }

    /**
     * The calibrated versions of each public scenario that has them, in the order of their codes:
     * "Calibrated versions: B12, B13, B14" on the card of B1 (issue #169).
     */
    static Map<String, List<String>> calibratedVersions(Map<String, String> calibratedFrom) {
        List<String> declared = List.copyOf(CODE.keySet());
        Map<String, List<String>> versions = new java.util.HashMap<>();
        calibratedFrom.forEach((clone, original) -> {
            if (PublicScenarioCatalog.isCalibrated(clone)) {
                versions.computeIfAbsent(original, k -> new ArrayList<>()).add(clone);
            }
        });
        versions.values().forEach(list -> list.sort(Comparator.comparingInt(declared::indexOf)));
        return java.util.Collections.unmodifiableMap(versions);
    }

    /**
     * The groups in the order of {@link #ORDER}, with the scenarios in the order they arrive (the
     * teaching ones in the order of the tasks); the page uses {@link #of(List, Function, PublicScenarioCatalog.Layers)}, which
     * puts the scenarios of each group in the order of the codes, the calibrated ones first.
     */
    static List<Group> of(List<Scenario> scenarios) {
        Map<String, List<Scenario>> byKey = new LinkedHashMap<>();
        for (String key : ORDER) {
            byKey.put(key, new ArrayList<>());
        }
        Map<String, Scenario> byId = new LinkedHashMap<>();
        for (Scenario s : scenarios) {
            byKey.get(themeOf(s.id())).add(s);
            byId.put(s.id(), s);
        }
        for (String id : TEACHING_IDS) {
            if (byId.containsKey(id)) {
                byKey.get(TEACHING).add(byId.get(id));
            }
        }
        List<Group> groups = new ArrayList<>();
        byKey.forEach((key, list) -> {
            if (!list.isEmpty()) {
                groups.add(new Group(key, letterOf(key) + ". " + Messages.msg("scenarios.group." + key),
                        Messages.msg("scenarios.group." + key + ".purpose"), list));
            }
        });
        return groups;
    }
}
