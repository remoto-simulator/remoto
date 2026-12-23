package br.remoto.cli;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * As tarefas de força e de posição do ReMoto_AIDP (a versão em Fortran do ReMoto adaptada para
 * doenças desmielinizantes, de M. C. de Oliveira, R. N. Watanabe e A. F. Kohn,
 * github.com/oliveiramarina/ReMoto_AIDP, pastas ForceTask e PositionTask) convertidas em cenários.
 * Cada tarefa tem os três cenários de lá: S0, o sujeito saudável, e S1 e S2, com a desmielinização
 * crescente, que nos arquivos {@code confForceTask_S*.rmto} e {@code confPositionTask_S*.rmto} é
 * feita pelas velocidades de condução dos axônios motores e, no S2, por um bloqueio de condução.
 *
 * <p>Since issue #85 the scenarios carry the parameters of those files wherever a scenario has a
 * place for them, on top of configuration 24 of the original database, and the four mechanisms of
 * ReMoto_AIDP that ReMoto 4 has as options: the conduction velocities drawn from a truncated
 * Gaussian (#86), the MUAP of the Fortran (#87), the twitch of Raikova as the activation of the
 * Hill muscle (#88) and the order of the command changing after the rest (#89). Where the authors'
 * answers are missing, the program and not the article decides: the force task is the maximum
 * voluntary contraction of {@code ForceTask.f90}, and the position task has the command of 13.8 ms
 * that {@code PositionTask.f90} gives the three subjects. S2 of the position task is the one
 * exception: with 13.8 ms every unit the command recruits is among the blocked ones, no spike
 * reaches a muscle and the foot rests on its passive stiffness, so S2 has the 7.6 ms the article
 * reports. What the code here does differently, and no scenario can change, is listed in the
 * comparison of issue #85. The acceleration of the Hill muscle of the Fortran became an option
 * (#118) that these scenarios leave off: on ten seeds it moved neither the peak of the torque of
 * the force task nor the ratios of the SD of the angle of the position task.
 *
 * <p>Os arquivos ficam em scenarios/, legacy-force-task*.json e legacy-position-task*.json; {@code AidpExamplesTest} confere que eles são o
 * que este gerador produz, e os grava com {@code -Dremoto.gerar.cenarios=<pasta>}.
 */
final class AidpExamples {

    private static final String SOURCE = "Converted from the %s task of ReMoto_AIDP, the Fortran version of ReMoto"
            + " for demyelinating diseases (M. C. de Oliveira, R. N. Watanabe and A. F. Kohn,"
            + " github.com/oliveiramarina/ReMoto_AIDP), from %s: the design of the experiment, the conduction"
            + " velocities, the Ia gains, the twitches, the MUAPs and the musculotendon parameters are those of"
            + " the program there, on top of configuration 24 of the original database, with the activation of"
            + " Raikova, the MUAP of the Fortran and the order of the command switching after the rest.";

    /**
     * What the {@code conf*_S<n>.rmto} files change from one subject to another: the conduction
     * velocities of the motor axons, drawn from a Gaussian of the given mean and SD (the SD of S2
     * is 7.6 m/s in the force task and 7.5 in the position one) and truncated to the range from the
     * lower bound of the S units to the upper bound of the FF ones, and the conduction block.
     */
    private record Subject(String file, String name, String conf, double[] slow, double[] fast,
            double[] fastFatigable, double meanVelocity, double sdForce, double sdPosition, double blocked,
            String text) {
    }

    /** Os três sujeitos, com as faixas de velocidade de condução (m/s) de cada tipo de unidade. */
    private static final List<Subject> SUBJECTS = List.of(
            new Subject("", "S0, healthy", "confForceTask_S0.rmto and confPositionTask_S0.rmto",
                    new double[] {44, 51}, new double[] {51, 52}, new double[] {52, 53}, 48.5, 3.3, 3.3, 0,
                    "The healthy subject (S0): the conduction velocities of the motor axons are drawn from a"
                            + " Gaussian of mean 48.5 m/s and SD 3.3 m/s truncated to 44 to 53 m/s, and given in order"
                            + " of size, the slowest to the smallest unit."),
            new Subject("-demyelinated", "S1, demyelinated", "confForceTask_S1.rmto and confPositionTask_S1.rmto",
                    new double[] {5, 51}, new double[] {51, 52}, new double[] {52, 40}, 18, 7.4, 7.4, 0,
                    "Moderate demyelination (S1): the conduction velocities of the motor axons are drawn from a"
                            + " Gaussian of mean 18 m/s and SD 7.4 m/s truncated to 5 to 40 m/s, and given in order of"
                            + " size, the slowest to the smallest unit. The sensory axons stay as in S0."),
            new Subject("-conduction-block", "S2, demyelinated with conduction block",
                    "confForceTask_S2.rmto and confPositionTask_S2.rmto",
                    new double[] {5, 51}, new double[] {51, 52}, new double[] {52, 40}, 13, 7.6, 7.5, 0.65,
                    "Severe demyelination (S2): the conduction velocities of the motor axons are drawn from a"
                            + " Gaussian of mean 13 m/s and SD 7.6 m/s (7.5 in the position task) truncated to 5 to 40"
                            + " m/s, and, on top of that, 65% of the axons of each motor nucleus, counting from the"
                            + " slowest, have their conduction blocked and carry no spike at all to the end-plate."));

    /**
     * The parameters of each type of motor unit in the six {@code .rmto} files, the same in all
     * of them, from the first to the last unit of the type: the peak (N) and the time to peak (ms)
     * of the second-order twitch; the time to peak, the half relaxation (ms), the b of the
     * saturation and the twitch–tetanus ratio of Raikova; and the amplitude and the duration
     * factors of the MUAP, those of Table 6 of the dissertation of Cardoso de Oliveira (2021), which
     * the program gives to the four muscles. The peak of the twitch of Raikova is that of the
     * second-order one, as in {@code MotorUnit.f90}.
     */
    private record UnitType(String nucleus, String type, double[] v) {

        double[] twitchPeak() {
            return new double[] {v[0], v[1]};
        }

        double[] twitchTimePeak() {
            return new double[] {v[2], v[3]};
        }

        List<Double> raikova() {
            return List.of(v[0], v[1], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11]);
        }

        double[] emgAmplitude() {
            return new double[] {v[12], v[13]};
        }

        double[] emgDuration() {
            return new double[] {v[14], v[15]};
        }
    }

    private static final List<UnitType> UNIT_TYPES = List.of(
            new UnitType("SOL", "S", new double[] {0.03, 1.9, 170, 140, 170, 140, 310, 260, 1.5, 1, 1.5746, 2.164, 0.01, 0.61, 1.2, 1.1}),
            new UnitType("SOL", "FR", new double[] {1.9, 2.5, 125, 105, 125, 105, 245, 180, 1, 0.7, 2.164, 2.973, 0.61, 0.81, 1.1, 1}),
            new UnitType("SOL", "FF", new double[] {2.5, 3, 96, 84, 96, 84, 170, 125, 0.7, 0.69, 2.973, 3.013, 0.81, 1, 1, 0.9}),
            new UnitType("MG", "S", new double[] {0.02, 1.7, 110, 100, 110, 100, 202, 182, 1.3, 1.25, 1.75, 1.8, 0.01, 0.61, 1.2, 1.1}),
            new UnitType("MG", "FR", new double[] {1.7, 1.9, 73.5, 55.5, 73.5, 55.5, 133.5, 95.5, 1.25, 0.5, 1.8, 4.08, 0.61, 0.81, 1.1, 1}),
            new UnitType("MG", "FF", new double[] {1.9, 2.15, 55, 25, 55, 25, 115, 65, 0.25, 0.25, 8.0386, 8.0386, 0.81, 1, 1, 0.9}),
            new UnitType("LG", "S", new double[] {0.02, 1.7, 110, 100, 110, 100, 202, 182, 1.3, 1.25, 1.75, 1.8, 0.01, 0.61, 1.2, 1.1}),
            new UnitType("LG", "FR", new double[] {1.7, 1.9, 73.5, 55.5, 73.5, 55.5, 133.5, 95.5, 1.25, 0.5, 1.8, 4.08, 0.61, 0.81, 1.1, 1}),
            new UnitType("LG", "FF", new double[] {1.9, 2.15, 55, 25, 55, 25, 115, 65, 0.25, 0.25, 8.0386, 8.0386, 0.81, 1, 1, 0.9}),
            new UnitType("TA", "S", new double[] {0.02, 1.7, 110, 86.5, 110, 100, 202, 182, 1.3, 1.25, 1.75, 1.8, 0.01, 0.61, 1.2, 1.1}),
            new UnitType("TA", "FR", new double[] {1.7, 1.9, 86.5, 55.25, 73.5, 55.5, 133.5, 95.5, 1.25, 0.5, 1.8, 4.08, 0.61, 0.81, 1.1, 1}),
            new UnitType("TA", "FF", new double[] {1.9, 2.15, 55.25, 25, 55, 25, 115, 65, 0.25, 0.25, 8.0386, 8.0386, 0.81, 1, 1, 0.9}));

    /**
     * The musculotendon parameters of the {@code .rmto} files that differ from those of
     * configuration 24: the slack length of the tendon (m), the mass of the muscle (kg), the
     * curvature and the onset of the linear region of the tendon, and the thickness of the muscle
     * for the EMG (mm), that of the soleus in the four. The viscosity differs only in unit (5 there
     * with the velocity per ms, 0.005 here with the velocity per s) and stays.
     */
    private record Muscle(String nucleus, double slackTendonLength, double mass, double tendonCurvature,
            double tendonLinearOnset, double thickness) {
    }

    private static final List<Muscle> MUSCLES = List.of(
            new Muscle("SOL", 0.289, 1.5, 0.005, 0.96, 18.4),
            new Muscle("MG", 0.422, 0.22, 0.005, 0.96, 18.4),
            new Muscle("LG", 0.413, 0.12, 0.005, 0.96, 18.4),
            new Muscle("TA", 0.249, 0.15, 0.05, 0.96, 18.4));

    /** Os músculos de cada tarefa e os seus aferentes Ia, com as quantidades do exemplo. */
    private static final String[] TRICEPS = {
            "SOL:S=800", "SOL:FR=50", "SOL:FF=50", "MG:S=300", "MG:FR=150", "MG:FF=150",
            "LG:S=130", "LG:FR=65", "LG:FF=65", "SOL:Ia=400", "MG:Ia=160", "LG:Ia=160"};

    /** The Ia→MN gain of the program: 0.1 µS in the force task (dissertation, p. 61), 0.3 in the position one. */
    private static final double IA_GAIN_FORCE_NS = 100;
    private static final double IA_GAIN_POSITION_NS = 300;

    /**
     * The load of the position task: 10% of the maximum voluntary torque of 12 N·m of
     * {@code jointAnklePositionTask.f90}, given as the fraction of the 79 N·m fixed in the code
     * here.
     */
    private static final double POSITION_LOAD = 0.1 * 12 / 79;

    private static final double DURATION_MS = 12000;
    private static final double STEP_MS = 0.05;

    private AidpExamples() {
    }

    static List<ScenarioEdit.Example> build(Path scenariosDir) {
        Scenario base = new JsonCodec().read(scenariosDir.resolve("legacy-isometric-contraction-four-muscles.json"),
                Scenario.class);
        List<ScenarioEdit.Example> examples = new ArrayList<>();
        for (Subject s : SUBJECTS) {
            examples.add(forceTask(base, s));
        }
        for (Subject s : SUBJECTS) {
            examples.add(positionTask(base, s));
        }
        return examples;
    }

    // ------------------------------------------------------------------ as duas tarefas

    /**
     * A tarefa de força: o tríceps sural isométrico, com o comando descendente subindo de 40 para
     * 250 disparos/s em 2 s (ForceTask.f90).
     */
    private static ScenarioEdit.Example forceTask(Scenario base, Subject s) {
        ScenarioEdit c = new ScenarioEdit(base);
        List<String> active = new ArrayList<>(List.of(TRICEPS));
        active.add("DT:CM_ext=400");
        c.active(active.toArray(String[]::new));
        velocities(c, s, "SOL", "MG", "LG", "TA");
        c.seriesTract("CM_ext", 1, new double[] {0, 40, 2000, 40, 2000, 250, DURATION_MS, 250}, DURATION_MS);
        c.settings.put("cdMuscleModel", "hill");
        c.settings.put("cdJointModel", "isometric");
        c.settings.put("jointAngle", 0.0);
        c.settings.put("gammaDynamic", 25.0);
        c.settings.put("gammaStatic", 25.0);
        block(c, s, "SOL", "MG", "LG");
        program(c, s, s.sdForce(), IA_GAIN_FORCE_NS, 1, "SOL", "MG", "LG");
        return example(c, "legacy-force-task" + s.file(), "force", s,
                "Force task (" + s.name() + ")",
                "Force task: the soleus and the two gastrocnemii, with Hill muscles and the ankle isometric at 0°,"
                        + " are driven by 400 descending axons with 40 spikes/s in a gamma process of order 10 in the"
                        + " first 2 s and 250 spikes/s in one of order 1 afterwards, the maximum voluntary"
                        + " contraction of the program, and the Ia afferents of the three muscles respond to the"
                        + " spindle, with the dynamic and static fusimotor drives at 25 spikes/s and a gain of 0.1 µS"
                        + " on the motoneurons. The force of the triceps surae and the ankle torque over the 10 s of"
                        + " contraction are what the example measures. " + s.text());
    }

    /**
     * The position task: the foot against the free pedal, with the descending command going from 40
     * to 72.5 spikes/s at 2 s ({@code PositionTask.f90}), or to 131.6 spikes/s in S2.
     */
    private static ScenarioEdit.Example positionTask(Scenario base, Subject s) {
        ScenarioEdit c = new ScenarioEdit(base);
        List<String> active = new ArrayList<>(List.of(TRICEPS));
        active.addAll(List.of("TA:S=250", "TA:FR=50", "TA:FF=50", "TA:Ia=280", "DT:CM_ext=400"));
        c.active(active.toArray(String[]::new));
        velocities(c, s, "SOL", "MG", "LG", "TA");
        // PositionTask.f90 gives the three subjects an interval of 13.8 ms. In S2 every unit that
        // command recruits is among the 65% blocked (232 somas of the soleus fire, the highest index
        // 343 of the 585 blocked, seed 1), so the muscles get no spike and the angle stays put; the
        // article of 2022 gives S2 7.6 ms, and S2 has it here (issue #85)
        boolean blocked = s.blocked() > 0;
        double rate = 1000 / (blocked ? 7.6 : 13.8);
        c.seriesTract("CM_ext", 7, new double[] {0, 40, 2000, 40, 2000, rate, DURATION_MS, rate}, DURATION_MS);
        c.settings.put("cdMuscleModel", "hill");
        c.settings.put("cdJointModel", "position");
        c.settings.put("jointAngle", 5.0);
        c.settings.put("percentageOfMVC", POSITION_LOAD);
        c.settings.put("gammaDynamic", 50.0);
        c.settings.put("gammaStatic", 48.0);
        block(c, s, "SOL", "MG", "LG", "TA");
        program(c, s, s.sdPosition(), IA_GAIN_POSITION_NS, 7, "SOL", "MG", "LG", "TA");
        // The Ia of the tibialis anterior reaches no motoneuron of its own in the program: its
        // connectivity is 0 in the three confPositionTask files
        for (String type : List.of("S", "FR", "FF")) {
            c.synapse("TA", "TA", "AF Ia-MN " + type, "GMAX", IA_GAIN_POSITION_NS);
            c.synapse("TA", "TA", "AF Ia-MN " + type, "CONNECTIVITY", 0);
            c.synapse("TA", "TA", "AF Ia-MN " + type, "ACTIVE", 0);
        }
        return example(c, "legacy-position-task" + s.file(), "position", s,
                "Position task (" + s.name() + ")",
                "Position task: the foot, free to rotate about the ankle from 5° on and loaded with 1.2 N·m (10% of"
                        + " the maximum voluntary torque of 12 N·m of the program), is controlled by the soleus, the"
                        + " gastrocnemii and the tibialis anterior, with Hill muscles and the Ia afferents of all"
                        + " four; the Ia of the triceps reach its motoneurons with a gain of 0.3 µS, and those of the"
                        + " tibialis anterior none, as in the program. The 400 descending axons have 40 spikes/s in a"
                        + " gamma process of order 10 in the first 2 s and "
                        + (blocked
                                ? "131.6 spikes/s (an interval of 7.6 ms, the command of the article for S2; with the 13.8"
                                        + " ms of the program every unit the command recruits is blocked, and no spike"
                                        + " reaches a muscle)"
                                : "72.5 spikes/s (an interval of 13.8 ms)")
                        + " in one of order 7 afterwards, and the dynamic fusimotor drive stays at 50 and the static one"
                        + " at 48 spikes/s. The ankle angle and its variability are what the example measures. "
                        + s.text());
    }

    // ------------------------------------------------------------------ o que muda de um sujeito para outro

    /** As faixas de velocidade de condução dos axônios motores de cada núcleo. */
    private static void velocities(ScenarioEdit c, Subject s, String... nuclei) {
        for (String nucleus : nuclei) {
            c.axonVelocity(nucleus, "S", s.slow()[0], s.slow()[1]);
            c.axonVelocity(nucleus, "FR", s.fast()[0], s.fast()[1]);
            c.axonVelocity(nucleus, "FF", s.fastFatigable()[0], s.fastFatigable()[1]);
        }
    }

    /** O bloqueio de condução dos núcleos motores da tarefa, quando o sujeito tem bloqueio. */
    private static void block(ScenarioEdit c, Subject s, String... nuclei) {
        if (s.blocked() == 0) {
            return;
        }
        Map<String, Object> blocks = new LinkedHashMap<>();
        for (String nucleus : nuclei) {
            blocks.put(nucleus, s.blocked());
        }
        c.settings.put("axonConductionBlock", blocks);
    }

    // ------------------------------------------------------------------ the parameters of the program

    /**
     * What the six {@code .rmto} files give to the muscles of the task, on top of configuration 24:
     * the Ia→MN gain, the connectivities of the Ia of the gastrocnemii, the twitches, the MUAPs, the
     * musculotendon parameters, and the four mechanisms of ReMoto_AIDP.
     *
     * @param sd    the SD of the conduction velocities of the motor axons (m/s)
     * @param order the order of the gamma process of the command after the rest
     */
    private static void program(ScenarioEdit c, Subject s, double sd, double iaGain, int order, String... nuclei) {
        String[] triceps = {"SOL", "MG", "LG"};
        for (String pre : triceps) {
            for (String nucleus : triceps) {
                for (String type : List.of("S", "FR", "FF")) {
                    c.synapse(pre, nucleus, "AF Ia-MN " + type, "GMAX", iaGain);
                }
            }
        }
        // Configuration 24 has the two swapped in the FR units of the medial gastrocnemius: 80% of
        // its own Ia and 15% of those of the lateral one reach the S and the FF units, and the
        // program has the same in the FR ones
        c.synapse("MG", "MG", "AF Ia-MN FR", "CONNECTIVITY", 80);
        c.synapse("LG", "MG", "AF Ia-MN FR", "CONNECTIVITY", 15);

        Map<String, Object> velocities = new LinkedHashMap<>();
        Map<String, Object> raikova = new LinkedHashMap<>();
        Map<String, Object> activation = new LinkedHashMap<>();
        Map<String, Object> muap = new LinkedHashMap<>();
        for (String nucleus : nuclei) {
            velocities.put(nucleus, gaussian(s.meanVelocity(), sd, s.slow()[0], s.fastFatigable()[1]));
            activation.put(nucleus, "raikova");
            muap.put(nucleus, "fortran");
            for (UnitType u : UNIT_TYPES) {
                if (!u.nucleus().equals(nucleus)) {
                    continue;
                }
                Map<String, Object> key = Map.of("CD_NUCLEUS", nucleus, "CD_MOTORUNIT_TYPE", u.type());
                c.table("MOTORUNIT_TYPE", key, "TWITCH_TENSION1", u.twitchPeak()[0]);
                c.table("MOTORUNIT_TYPE", key, "TWITCH_TENSION2", u.twitchPeak()[1]);
                c.table("MOTORUNIT_TYPE", key, "TAU_FORCE1", u.twitchTimePeak()[0]);
                c.table("MOTORUNIT_TYPE", key, "TAU_FORCE2", u.twitchTimePeak()[1]);
                c.table("MOTORUNIT_TYPE", key, "AMP_EMG1", u.emgAmplitude()[0]);
                c.table("MOTORUNIT_TYPE", key, "AMP_EMG2", u.emgAmplitude()[1]);
                c.table("MOTORUNIT_TYPE", key, "DUR_EMG1", u.emgDuration()[0]);
                c.table("MOTORUNIT_TYPE", key, "DUR_EMG2", u.emgDuration()[1]);
                raikova.put(nucleus + ":" + u.type(), u.raikova());
            }
            for (Muscle m : MUSCLES) {
                if (!m.nucleus().equals(nucleus)) {
                    continue;
                }
                Map<String, Object> key = Map.of("CD_MUSCLE", nucleus);
                c.table("HILL_TYPE_MUSCULOTENDON_PARAMETERS", key, "SLACK_TENDON_LENGTH", m.slackTendonLength());
                c.table("HILL_TYPE_MUSCULOTENDON_PARAMETERS", key, "MUSCLE_MASS", m.mass());
                c.table("HILL_TYPE_MUSCULOTENDON_PARAMETERS", key, "K_T", m.tendonCurvature());
                c.table("HILL_TYPE_MUSCULOTENDON_PARAMETERS", key, "LR_T", m.tendonLinearOnset());
                c.table("MISCELLANEOUS", Map.of("PROPERTY", "thickness" + nucleus), "VALUE", m.thickness());
            }
        }
        // The Ia afferents: a Gaussian centred in the range of 62 to 67 m/s, with SD 3.3, in the
        // three subjects
        for (String nucleus : nuclei) {
            velocities.put(nucleus + ":Ia", gaussian(64.5, 3.3, 62, 67));
        }
        c.settings.put("axonVelocityDistribution", velocities);
        c.settings.put("motorUnitRaikova", raikova);
        c.settings.put("hillActivation", activation);
        c.settings.put("muapModel", muap);
        // The units at random positions in the cross-section of each muscle, as MUSpatialDistribution
        // "random" of the .rmto files does. The default places them at the positions of the database
        // (MU_POSITION), which ignore the thickness of the muscle given above.
        c.settings.put("muDistribution", 2);
        c.settings.put("tractOrderSeries", Map.of("DT:CM_ext", List.of(List.of(0.0, 10.0), List.of(2000.0,
                (double) order))));
    }

    private static Map<String, Object> gaussian(double mean, double sd, double min, double max) {
        Map<String, Object> g = new LinkedHashMap<>();
        g.put("mean", mean);
        g.put("sd", sd);
        g.put("min", min);
        g.put("max", max);
        return g;
    }

    /** O cenário da tarefa, com a fonte somada à descrição. */
    private static ScenarioEdit.Example example(ScenarioEdit c, String file, String task, Subject s, String name,
            String text) {
        return c.example(file, name, DURATION_MS, STEP_MS, text + " " + String.format(SOURCE, task, s.conf()));
    }
}
