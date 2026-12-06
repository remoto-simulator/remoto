package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads and changes one property of the table MISCELLANEOUS of a scenario, for tests. */
final class MiscellaneousTable {

    private MiscellaneousTable() {
    }

    static double value(Scenario scenario, String property) {
        List<String> columns = columns(scenario);
        for (List<Object> row : rows(scenario)) {
            if (property.equals(row.get(columns.indexOf("PROPERTY")))) {
                return ((Number) row.get(columns.indexOf("VALUE"))).doubleValue();
            }
        }
        throw new IllegalStateException("no " + property + " in MISCELLANEOUS");
    }

    /** The same scenario with one property of MISCELLANEOUS changed. */
    @SuppressWarnings("unchecked")
    static Scenario with(Scenario base, String property, double value) {
        List<String> columns = columns(base);
        List<List<Object>> changed = new ArrayList<>();
        boolean found = false;
        for (List<Object> row : rows(base)) {
            List<Object> copy = new ArrayList<>(row);
            if (property.equals(copy.get(columns.indexOf("PROPERTY")))) {
                copy.set(columns.indexOf("VALUE"), value);
                found = true;
            }
            changed.add(copy);
        }
        if (!found) {
            throw new IllegalStateException("no " + property + " in MISCELLANEOUS");
        }
        Map<String, Object> legacy = new LinkedHashMap<>(base.legacy());
        Map<String, Object> tables = new LinkedHashMap<>((Map<String, Object>) legacy.get("tables"));
        Map<String, Object> misc = new LinkedHashMap<>((Map<String, Object>) tables.get("MISCELLANEOUS"));
        misc.put("rows", changed);
        tables.put("MISCELLANEOUS", misc);
        legacy.put("tables", tables);
        return new Scenario(base.id(), base.name(), base.description(), base.schemaVersion(),
                base.seed(), base.durationMs(), base.stepMs(), base.engine(), legacy);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> table(Scenario scenario) {
        Map<String, Object> tables = (Map<String, Object>) scenario.legacy().get("tables");
        return (Map<String, Object>) tables.get("MISCELLANEOUS");
    }

    @SuppressWarnings("unchecked")
    private static List<String> columns(Scenario scenario) {
        return (List<String>) table(scenario).get("columns");
    }

    @SuppressWarnings("unchecked")
    private static List<List<Object>> rows(Scenario scenario) {
        return (List<List<Object>>) table(scenario).get("rows");
    }
}
