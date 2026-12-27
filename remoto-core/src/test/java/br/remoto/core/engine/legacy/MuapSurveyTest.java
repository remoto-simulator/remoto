package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.MotorUnit;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.musculotendon.ExtrafusalMuscleSuperClass;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * The measurement of issue #217 ({@code MODEL-NOTES.md}, section 21.6): the surface MUAP of every motor
 * unit of a scenario, which a run stores only for two units of each type. The units are built as
 * {@link LegacyEngine} builds them, with the seed of the run, and each one is written with what
 * {@code MotorUnit.emg} takes: the amplitude, the time constant, the curve, and the attenuation and
 * the widening of its place in the muscle.
 *
 * <p>It asserts nothing: it writes one row per unit to the file named by
 * {@code -Dremoto.muap.survey=FILE} and is skipped without it. {@code -Dremoto.muap.scenarios} holds
 * the scenario files, separated by {@code ;}, {@code -Dremoto.muap.muscles} the muscles (SOL, MG and
 * LG by default) and {@code -Dremoto.muap.seeds} the seeds (1 to 5 by default).
 */
@EnabledIfSystemProperty(named = "remoto.muap.survey", matches = ".+")
class MuapSurveyTest {

    @Test
    void theSurfaceMuapOfEveryUnit() throws Exception {
        String[] files = System.getProperty("remoto.muap.scenarios").split(";");
        String[] muscles = System.getProperty("remoto.muap.muscles", "SOL,MG,LG").split(",");
        String[] seeds = System.getProperty("remoto.muap.seeds", "1,2,3,4,5").split(",");
        StringBuilder out = new StringBuilder("scenario,seed,muscle,unit,type,amplitude_mv,lambda_ms,order,fortran,"
                + "attenuation,widening,y_mm,z_mm\n");
        for (String file : files) {
            Path path = Path.of(file.trim());
            String name = path.getFileName().toString().replaceFirst("\\.json$", "");
            Scenario scenario = new JsonCodec().fromBytes(Files.readAllBytes(path), Scenario.class);
            for (String seed : seeds) {
                Simulation sim = build(scenario, Long.parseLong(seed.trim()));
                for (String muscle : muscles) {
                    ExtrafusalMuscleSuperClass m = sim.getMuscle(muscle.trim());
                    if (m == null) {
                        continue;
                    }
                    for (MotorUnit u : m.getMotorunits()) {
                        out.append(String.format(Locale.ROOT, "%s,%s,%s,%d,%s,%.9g,%.9g,%d,%d,%.9g,%.9g,%.6f,%.6f%n",
                                name, seed.trim(), muscle.trim(), u.getIndex(), u.getType(),
                                u.getAmpEMG() * u.getReinnervation(), u.getLambdaEMG(), u.unit().hrType(),
                                u.unit().fortranMuap() ? 1 : 0, u.getAttenuationToSkin(), u.getTimeWidening(),
                                u.getPosY(), u.getPosZ()));
                    }
                }
            }
        }
        Files.writeString(Path.of(System.getProperty("remoto.muap.survey")), out);
    }

    /** The network and the joint of the scenario, with the draws of {@code seed}, as a run makes them. */
    private static Simulation build(Scenario scenario, long seed) {
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        conf.setTFin(scenario.durationMs());
        conf.setStep(scenario.stepMs());
        conf.setStoreResults(false);
        conf.setStoreSignals(true);
        conf.setChangedConfiguration(true);
        conf.setKeepProperties(false);
        Simulation sim = new Simulation(conf, "muap-survey");
        Rng.seed(seed);
        if (conf.getSubjectSeed() != null) {
            Rng.subjectSeed(conf.getSubjectSeed());
        }
        try {
            sim.createNetwork();
            sim.createJoint();
        } finally {
            Rng.reset();
        }
        return sim;
    }
}
