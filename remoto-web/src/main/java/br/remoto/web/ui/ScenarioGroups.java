package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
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
 * <p>Inside a theme, the calibrated scenarios come first, and the others go in "Legacy", closed
 * (issue #169, 21/12/2026). A scenario is calibrated when it has its list of changes in
 * {@code scenarios/calibrated/}, written from a public scenario with the source of each change; a
 * new one written that way goes up by itself, however it starts. The others keep the values of the
 * model as published, which the recalibration of issue #152 found not to reproduce people in several
 * rows of the validity matrix: they are there to validate the published work that used them, and a
 * new study starts from the calibrated ones. The codes do not change; only the order on the page.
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
    private static final List<String> TEACHING_IDS = List.of(
            "demo-2-ramp-mg",
            "remoto-17-default-soleus-contraction",
            "projectfr-h-reflex-m-wave-ia-calibrated",
            "ia880-h-reflex-conditioning",
            "m-wave-supramaximal",
            "m-wave-motoneuron-loss",
            "ankle-clonus-healthy",
            "ankle-clonus",
            "h-reflex-spasticity",
            "aidp-force-task-s0",
            "aidp-force-task-s1",
            "aidp-force-task-s2");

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
     * is renumbered (request of 06/12/2026).
     */
    private static final Map<String, String> CODE = new LinkedHashMap<>();

    static {
        // o núcleo motor movido por um comando descendente, com o tornozelo parado
        group("contraction",
                "remoto-17-default-soleus-contraction",
                "remoto-14-isometric-contraction",
                "remoto-16-recruitment",
                "demo-2-ramp-mg",
                "projectfr-descending-command",
                "projectfr-motor-unit-pool-emg",
                "projectfr-force-variability",
                "remoto-32-variability-gamma",
                "remoto-39-isometrictaskam",
                "bistability-spasticity",
                "recruitment-ta-trapezoid",
                "recruitment-triceps-trapezoid",
                "delta-f-ta-triangle",
                // the calibrated clones (issue #139) take the next codes: no scenario is renumbered
                "projectfr-force-variability-10-calibrated",
                "projectfr-force-variability-30-calibrated",
                "recruitment-triceps-constant-5-calibrated",
                "recruitment-triceps-constant-10-calibrated",
                "recruitment-triceps-constant-20-calibrated",
                "recruitment-ta-maximal-calibrated",
                "delta-f-ta-triangle-calibrated",
                "recruitment-triceps-maximal-calibrated",
                "recruitment-triceps-trapezoid-calibrated",
                "projectfr-force-variability-ageing-calibrated",
                "delta-f-ta-triangle-ageing-calibrated",
                // the clones of A16 to A18 with the continuous membrane (issue #143)
                "recruitment-triceps-constant-5-continuous-calibrated",
                "recruitment-triceps-constant-10-continuous-calibrated",
                "recruitment-triceps-constant-20-continuous-calibrated",
                // the descending command that gives the coherence of people (issue #167)
                "recruitment-triceps-coherence-30-calibrated",
                "recruitment-ta-coherence-20-calibrated",
                // the clones with the calibrated profile of the ankle (issue #170), not yet compared
                "remoto-17-default-soleus-contraction-calibrated",
                "remoto-14-isometric-contraction-calibrated",
                "remoto-16-recruitment-calibrated",
                "demo-2-ramp-mg-calibrated",
                "projectfr-descending-command-calibrated",
                "projectfr-motor-unit-pool-emg-calibrated",
                "projectfr-force-variability-calibrated",
                "remoto-32-variability-gamma-calibrated",
                "remoto-39-isometrictaskam-calibrated",
                "bistability-spasticity-calibrated",
                "recruitment-ta-trapezoid-calibrated",
                // the maximal contraction of A21 at the torque of people (issue #176)
                "recruitment-triceps-maximal-torque-calibrated",
                // A28 with a noise of each motoneuron and a slow input three quarters common (issue #179)
                "recruitment-triceps-coherence-noise-30-calibrated");

        // o que um estímulo no nervo, ou um estiramento, provoca de volta
        group("reflexes",
                "projectfr-h-reflex-m-wave",
                "remoto-18-neuroscience-meeting-2012",
                "remoto-19-biceps-brachii-stim-ia",
                "remoto-24-isb-2013-stretch-reflex",
                "estiramento-tornozelo",
                "projectfr-reciprocal-inhibition",
                "ia880-h-reflex-conditioning",
                "projectfr-node-axons",
                "h-reflex-afferent-loss",
                "fatigue-mg-stimulation",
                "projectfr-h-reflex-m-wave-calibrated",
                "projectfr-h-reflex-m-wave-ia-calibrated",
                "projectfr-h-reflex-m-wave-depression-calibrated",
                "projectfr-h-reflex-m-wave-root-calibrated",
                // the healthy and the diseased scenarios of the teaching tasks of issue #113
                "m-wave-supramaximal",
                "m-wave-motoneuron-loss",
                "h-reflex-spasticity",
                // the clones with the calibrated profile of the ankle (issue #170), not yet compared
                "remoto-18-neuroscience-meeting-2012-calibrated",
                "remoto-24-isb-2013-stretch-reflex-calibrated",
                "estiramento-tornozelo-calibrated",
                "projectfr-reciprocal-inhibition-calibrated",
                "ia880-h-reflex-conditioning-calibrated",
                "h-reflex-afferent-loss-calibrated",
                "m-wave-supramaximal-calibrated",
                "m-wave-motoneuron-loss-calibrated",
                "h-reflex-spasticity-calibrated");

        // motoneurônios e células de Renshaw
        group("recurrent",
                "projectfr-mn-pool-renshaw",
                "projectfr-antidromic-stimulation",
                "projectfr-renshaw-injected-current",
                "remoto-44-identsolrenshaw",
                // the clones with the calibrated profile of the ankle (issue #170), not yet compared
                "projectfr-mn-pool-renshaw-calibrated",
                "projectfr-antidromic-stimulation-calibrated",
                "projectfr-renshaw-injected-current-calibrated",
                "remoto-44-identsolrenshaw-calibrated");

        // fuso, OTG e a realimentação aferente, com o pé livre para girar
        group("proprioception",
                "projectfr-muscle-spindle",
                "projectfr-isometric-closed-loop",
                "remoto-25-position-task",
                "remoto-26-position-task-iia",
                "remoto-27-position-task-iia-no-ia",
                "remoto-28-position-task-ib",
                "spindle-passive-stretch",
                "ankle-position-perturbations",
                "ankle-clonus",
                "ankle-clonus-healthy",
                // the clones with the calibrated profile of the ankle (issue #170), not yet compared
                "projectfr-muscle-spindle-calibrated",
                "projectfr-isometric-closed-loop-calibrated",
                "remoto-25-position-task-calibrated",
                "remoto-26-position-task-iia-calibrated",
                "remoto-27-position-task-iia-no-ia-calibrated",
                "remoto-28-position-task-ib-calibrated",
                "spindle-passive-stretch-calibrated",
                "ankle-position-perturbations-calibrated",
                "ankle-clonus-calibrated",
                "ankle-clonus-healthy-calibrated");

        // a estatística do comando e a resposta do núcleo a ele
        group("command",
                "remoto-42-jn-watanabe-and-kohn-2015",
                "projectfr-neural-tract",
                "projectfr-neural-tract-unit",
                "remoto-34-identification-sol-mg",
                "remoto-36-identification-sol-mg",
                "remoto-35-identification-lg",
                "remoto-38-identsol",
                "remoto-41-ammodrenshaw",
                "descending-command-common-input");

        // o corpo e a articulação, com o músculo de Hill
        group("posture",
                "projectfr-postural-control",
                "projectfr-ankle-impedance",
                "projectfr-hill-muscle",
                // the clones with the calibrated profile of the ankle (issue #170), not yet compared
                "projectfr-postural-control-calibrated",
                "projectfr-ankle-impedance-calibrated",
                "projectfr-hill-muscle-calibrated");

        // as tarefas do ReMoto_AIDP, com os três sujeitos
        group("demyelination",
                "aidp-force-task-s0",
                "aidp-force-task-s1",
                "aidp-force-task-s2",
                "aidp-position-task-s0",
                "aidp-position-task-s1",
                "aidp-position-task-s2",
                "aidp-position-task-s0-continuous",
                "aidp-position-task-s1-continuous",
                "aidp-position-task-s2-continuous",
                "aidp-force-task-s0-continuous",
                "aidp-force-task-s1-continuous",
                "aidp-force-task-s2-continuous",
                "aidp-position-task-s0-ageing-calibrated");

        group("complete",
                "modelo-completo");
    }

    private ScenarioGroups() {
    }

    private static void group(String key, String... ids) {
        for (int i = 0; i < ids.length; i++) {
            THEME.put(ids[i], key);
            CODE.put(ids[i], letterOf(key) + (i + 1));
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
     * tema, e ela diz o que os cenários dele deixam estudar.
     */
    record Group(String key, String label, String purpose, List<Scenario> scenarios, List<Scenario> legacy) {

        /** A group with no subdivision: all its scenarios in view. */
        Group(String key, String label, String purpose, List<Scenario> scenarios) {
            this(key, label, purpose, scenarios, List.of());
        }

        /** All the scenarios of the group, in the order of the page: those in view, then the legacy ones. */
        List<Scenario> all() {
            List<Scenario> all = new ArrayList<>(scenarios);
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

    /**
     * O grupo em que se pediu algo de um cenário (o "Editar" diz de onde veio): {@code asked}, se
     * o cenário está nele, senão o tema dele.
     */
    static String groupOf(String id, String asked) {
        return TEACHING.equals(asked) && TEACHING_IDS.contains(id) ? TEACHING : themeOf(id);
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
     * calibrated scenarios ({@code calibratedFrom}, by the id of each clone) are in view and the
     * others in {@link Group#legacy()}, each part in the order of the codes (A1, A2...), the same in
     * every language. The teaching group keeps the order of the tasks, with no subdivision: each card
     * says which it is. A scenario not classified goes to the last group, in alphabetical order of
     * the title the page shows ({@code title}, in its language).
     */
    static List<Group> of(List<Scenario> scenarios, Map<String, String> calibratedFrom,
                          Function<Scenario, String> title) {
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
                        list.stream().filter(s -> calibratedFrom.containsKey(s.id())).toList(),
                        list.stream().filter(s -> !calibratedFrom.containsKey(s.id())).toList()));
                continue;
            }
            sorted.add(new Group(g.key(), g.label(), g.purpose(), List.copyOf(list)));
        }
        return sorted;
    }

    /**
     * The calibrated versions of each public scenario that has them, in the order of their codes:
     * "Calibrated versions: A14, A15, A23" on the card of A7 (issue #169).
     */
    static Map<String, List<String>> calibratedVersions(Map<String, String> calibratedFrom) {
        List<String> declared = List.copyOf(CODE.keySet());
        Map<String, List<String>> versions = new java.util.HashMap<>();
        calibratedFrom.forEach((clone, original) -> versions.computeIfAbsent(original, k -> new ArrayList<>()).add(clone));
        versions.values().forEach(list -> list.sort(Comparator.comparingInt(declared::indexOf)));
        return java.util.Collections.unmodifiableMap(versions);
    }

    /**
     * The groups in the order of {@link #ORDER}, with the scenarios in the order they arrive (the
     * teaching ones in the order of the tasks); the page uses {@link #of(List, Map, Function)}, which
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
