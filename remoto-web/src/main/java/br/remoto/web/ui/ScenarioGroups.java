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
 * Os cenários públicos reunidos por tema, para a lista da página inicial. Quarenta e cinco
 * cenários numa lista corrida são difíceis de percorrer, e quem procura um fenômeno quer ver
 * juntos os que tratam dele, mesmo vindos de origens diferentes: o reflexo H do banco antigo
 * fica ao lado do convertido do projectFR.
 *
 * <p>O tema é só apresentação, e por isso mora aqui, e não no cenário, que é o que se exporta,
 * importa e roda na linha de comando. Cenário sem tema cai no último grupo, e o
 * {@code ScenarioGroupsTest} falha se algum cenário público ficar lá: acrescentar um cenário é
 * também classificá-lo.
 *
 * <p>Antes dos temas vem o grupo dos cenários de ensino (issue #23): os de uma disciplina, para a
 * turma achá-los juntos. Eles continuam também no seu tema, que é onde quem procura um fenômeno os
 * procura; um cenário pode estar, assim, em dois grupos. Na página, cada grupo vem em ordem
 * alfabética do título, no idioma dela.
 */
final class ScenarioGroups {

    /** O grupo de quem não foi classificado; é o último da lista. */
    static final String UNCLASSIFIED = "other";

    /** O grupo dos cenários de ensino; é o primeiro da lista. */
    static final String TEACHING = "teaching";

    /**
     * Os cenários do trabalho computacional da IA880 (Estudo Quantitativo do Sistema Neuromuscular,
     * FEEC-UNICAMP), na ordem das quatro tarefas: a rampa de corrente no gastrocnêmio medial, a
     * variabilidade da força, a curva de recrutamento do reflexo H e da onda M, e o reflexo H
     * condicionado pela via Ia recíproca.
     */
    private static final List<String> TEACHING_IDS = List.of(
            "demo-2-ramp-mg",
            "remoto-17-default-soleus-contraction",
            "projectfr-h-reflex-m-wave",
            "ia880-h-reflex-conditioning");

    /** A ordem em que os grupos aparecem na tela. */
    private static final List<String> ORDER = List.of("contraction", "reflexes", "recurrent",
            "proprioception", "command", "posture", "demyelination", "complete", UNCLASSIFIED);

    private static final Map<String, String> THEME = new LinkedHashMap<>();

    static {
        // o núcleo motor movido por um comando descendente, com o tornozelo parado
        group("contraction",
                "remoto-17-default-soleus-contraction",
                "remoto-14-isometric-contraction",
                "remoto-16-recruitment",
                "demo-2-ramp-mg",
                "bistability-spasticity",
                "remoto-32-variability-gamma",
                "remoto-39-isometrictaskam",
                "projectfr-descending-command",
                "projectfr-motor-unit-pool-emg",
                "projectfr-force-variability");

        // o que um estímulo no nervo, ou um estiramento, provoca de volta
        group("reflexes",
                "ia880-h-reflex-conditioning",
                "remoto-18-neuroscience-meeting-2012",
                "remoto-19-biceps-brachii-stim-ia",
                "remoto-24-isb-2013-stretch-reflex",
                "estiramento-tornozelo",
                "projectfr-h-reflex-m-wave",
                "projectfr-reciprocal-inhibition",
                "projectfr-node-axons");

        // motoneurônios e células de Renshaw
        group("recurrent",
                "remoto-44-identsolrenshaw",
                "projectfr-mn-pool-renshaw",
                "projectfr-renshaw-injected-current",
                "projectfr-antidromic-stimulation");

        // fuso, OTG e a realimentação aferente, com o pé livre para girar
        group("proprioception",
                "remoto-25-position-task",
                "remoto-26-position-task-iia",
                "remoto-27-position-task-iia-no-ia",
                "remoto-28-position-task-ib",
                "projectfr-muscle-spindle",
                "projectfr-isometric-closed-loop");

        // a estatística do comando e a resposta do núcleo a ele
        group("command",
                "remoto-34-identification-sol-mg",
                "remoto-36-identification-sol-mg",
                "remoto-35-identification-lg",
                "remoto-38-identsol",
                "remoto-41-ammodrenshaw",
                "remoto-42-jn-watanabe-and-kohn-2015",
                "projectfr-neural-tract",
                "projectfr-neural-tract-unit");

        // o corpo e a articulação, com o músculo de Hill
        group("posture",
                "projectfr-postural-control",
                "projectfr-ankle-impedance",
                "projectfr-hill-muscle");

        // as tarefas do ReMoto_AIDP, com os três sujeitos
        group("demyelination",
                "aidp-force-task-s0",
                "aidp-force-task-s1",
                "aidp-force-task-s2",
                "aidp-position-task-s0",
                "aidp-position-task-s1",
                "aidp-position-task-s2");

        group("complete", "modelo-completo");
    }

    private ScenarioGroups() {
    }

    private static void group(String key, String... ids) {
        for (String id : ids) {
            THEME.put(id, key);
        }
    }

    /**
     * Um grupo com o seu rótulo e o seu propósito, no idioma da página, e os cenários dele. O
     * propósito é a dica que aparece acima do nome do grupo (pedido de 01/12/2026): o rótulo diz o
     * tema, e ela diz o que os cenários dele deixam estudar.
     */
    record Group(String key, String label, String purpose, List<Scenario> scenarios) {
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
     * Os grupos em ordem alfabética do nome que a página mostra, os de ensino entre eles (pedido de
     * 03/12/2026); grupo sem cenário não aparece. Cada cenário está em exatamente um tema. Dentro
     * de cada grupo, os cenários vão em ordem alfabética do título que a página mostra
     * ({@code title}, no idioma dela). As duas ordens são a desse idioma: maiúsculas e minúsculas
     * juntas, e um acento não manda a palavra para o fim.
     */
    static List<Group> of(List<Scenario> scenarios, Function<Scenario, String> title) {
        Collator collator = Collator.getInstance(LocaleContextHolder.getLocale());
        collator.setStrength(Collator.SECONDARY);
        List<Group> groups = of(scenarios);
        List<Group> sorted = new ArrayList<>();
        for (Group g : groups) {
            List<Scenario> list = new ArrayList<>(g.scenarios());
            list.sort(Comparator.comparing(title, collator));
            sorted.add(new Group(g.key(), g.label(), g.purpose(), List.copyOf(list)));
        }
        sorted.sort(Comparator.comparing(Group::label, collator));
        return sorted;
    }

    /**
     * Os grupos, com os cenários na ordem em que chegam (os de ensino na ordem das tarefas); a
     * página usa {@link #of(List, Function)}, que os põe em ordem alfabética.
     */
    static List<Group> of(List<Scenario> scenarios) {
        Map<String, List<Scenario>> byKey = new LinkedHashMap<>();
        byKey.put(TEACHING, new ArrayList<>());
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
                groups.add(new Group(key, Messages.msg("scenarios.group." + key),
                        Messages.msg("scenarios.group." + key + ".purpose"), list));
            }
        });
        return groups;
    }
}
