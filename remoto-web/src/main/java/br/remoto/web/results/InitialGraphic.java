package br.remoto.web.results;

import br.remoto.storage.run.ResultFiles;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The graphic the results screen opens on: the observable the scenario is about.
 *
 * <p>The screen used to open on the first entry of each menu, which for every scenario with a
 * muscle was "Muscle Velocity" of the soleus: a flat line at zero in an isometric run, with the
 * finding of the scenario three clicks away (Phase 5, "the first 60 seconds"). The choice is now
 * read from what the scenario declares, in this order:
 * <ol>
 *   <li>an active nerve stimulus: the EMG of the muscles that nerve reaches (H reflex, M wave);</li>
 *   <li>a joint free to move (position task, pendulum): the joint angle;</li>
 *   <li>otherwise the force of each muscle, then its EMG.</li>
 * </ol>
 * A candidate whose series is constant is skipped, so the screen never opens on a flat line when
 * another graphic has something to show. Without a muscle (a run of neurons only) there is no
 * choice to make, and the screen keeps its first entry.
 */
public final class InitialGraphic {

    private InitialGraphic() {
    }

    public static ResultMenu.Initial choose(ResultMenu.Menu menu, Map<String, Object> legacy, Path resultsDir) {
        if (menu.muscles().isEmpty()) {
            return null;
        }
        List<String> muscles = menu.muscles().stream().map(ResultMenu.Option::value).toList();
        List<ResultMenu.Initial> candidates = new ArrayList<>();
        for (String m : stimulatedMuscles(legacy)) {
            if (muscles.contains(m)) {
                candidates.add(new ResultMenu.Initial("biomechanical", m, "EMG"));
            }
        }
        String joint = jointModel(legacy);
        if ("position".equals(joint) || "pendulum".equals(joint)) {
            candidates.add(new ResultMenu.Initial("biomechanical", muscles.get(0), "jointAngle"));
        }
        for (String m : muscles) {
            candidates.add(new ResultMenu.Initial("biomechanical", m, "muscleForce"));
        }
        for (String m : muscles) {
            candidates.add(new ResultMenu.Initial("biomechanical", m, "EMG"));
        }
        for (ResultMenu.Initial c : candidates) {
            if (offered(menu, c) && !flat(resultsDir, c)) {
                return c;
            }
        }
        return null;
    }

    /** The muscles whose motoneurons belong to a nerve with an active stimulus (NEURON_TYPE.CD_NERVE). */
    static Set<String> stimulatedMuscles(Map<String, Object> legacy) {
        Set<String> nerves = new LinkedHashSet<>();
        for (Map<String, Object> r : rows(legacy, "NERVE")) {
            if (active(r.get("ACTIVE"))) {
                nerves.add(String.valueOf(r.get("CD_NERVE")));
            }
        }
        Set<String> muscles = new LinkedHashSet<>();
        if (nerves.isEmpty()) {
            return muscles;
        }
        for (String m : ResultMenu.MUSCLES) {
            for (Map<String, Object> r : rows(legacy, "NEURON_TYPE")) {
                if (m.equals(r.get("CD_NUCLEUS")) && "MN".equals(r.get("CD_CATEGORY"))
                        && nerves.contains(String.valueOf(r.get("CD_NERVE")))) {
                    muscles.add(m);
                }
            }
        }
        return muscles;
    }

    @SuppressWarnings("unchecked")
    private static String jointModel(Map<String, Object> legacy) {
        Object settings = legacy == null ? null : legacy.get("settings");
        return settings instanceof Map<?, ?> s ? Objects.toString(((Map<String, Object>) s).get("cdJointModel"), null)
                : null;
    }

    private static boolean offered(ResultMenu.Menu menu, ResultMenu.Initial c) {
        return menu.biomechanical().getOrDefault(c.nucleus(), List.of()).stream()
                .anyMatch(g -> g.value().equals(c.graphic()));
    }

    /** True when the file behind the candidate has a single value; an unreadable file is not flat. */
    private static boolean flat(Path dir, ResultMenu.Initial c) {
        for (String file : ResultViews.biomechanicalFiles(c.graphic())) {
            for (String alternative : file.split("\\|")) {
                String name = alternative.replace("{m}", c.nucleus());
                try {
                    double[] y = ResultFiles.read(dir, name, Integer.MAX_VALUE).y();
                    double min = Double.POSITIVE_INFINITY;
                    double max = Double.NEGATIVE_INFINITY;
                    for (double v : y) {
                        min = Math.min(min, v);
                        max = Math.max(max, v);
                    }
                    return y.length == 0 || max - min == 0;
                } catch (RuntimeException e) {
                    // this alternative is not in the run; try the next one
                }
            }
        }
        return false;
    }

    private static boolean active(Object v) {
        return v instanceof Number n ? n.intValue() != 0 : Boolean.TRUE.equals(v) || "1".equals(v);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(Map<String, Object> legacy, String table) {
        List<Map<String, Object>> out = new ArrayList<>();
        Object tables = legacy == null ? null : legacy.get("tables");
        if (!(tables instanceof Map<?, ?> t) || !(t.get(table) instanceof Map<?, ?> tab)) {
            return out;
        }
        List<String> columns = (List<String>) tab.get("columns");
        List<List<Object>> rows = (List<List<Object>>) tab.get("rows");
        if (columns == null || rows == null) {
            return out;
        }
        for (List<Object> r : rows) {
            Map<String, Object> m = new java.util.HashMap<>();
            for (int i = 0; i < columns.size() && i < r.size(); i++) {
                m.put(columns.get(i), r.get(i));
            }
            out.add(m);
        }
        return out;
    }
}
