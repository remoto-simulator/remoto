package br.remoto.web.editor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A screen of the editor under one choice of its selectors. The screens with selectors show one muscle
 * or one type of cell at a time; who needs all of a scenario, to read it ({@link ScenarioParameters}) or
 * to edit it in one page ({@link AllParameters}), goes through every choice here.
 *
 * @param chosen the choice of each selector, in their order
 * @param place  what the selectors choose, in the language of the request ("Soleus", or "Soleus" and
 *               "S"); empty for a screen without selectors
 * @param off    the scenario has no cells, or no current, in this place
 * @param first  the first place of the screen, the one that a block of every pool is taken from
 */
record ScreenVisit(String screen, Map<String, String> chosen, ScreenView view, List<String> place, boolean off,
                   boolean first) {

    /** "active" and "all" are two readings of the same list: only the whole one is read. */
    private static final String ALL = "all";

    /** The screen in each of its places, in the order of the selectors. */
    static List<ScreenVisit> of(LegacyEditor editor, String screen) {
        List<ScreenVisit> visits = new ArrayList<>();
        visit(editor, screen, 0, new LinkedHashMap<>(), visits);
        return visits;
    }

    private static void visit(LegacyEditor editor, String screen, int depth, Map<String, String> chosen,
                              List<ScreenVisit> visits) {
        ScreenView view = editor.view(screen, chosen);
        if (depth < view.selectors().size()) {
            ScreenView.Selector selector = view.selectors().get(depth);
            boolean whole = selector.options().stream().anyMatch(o -> o.value().equals(ALL));
            for (Field.Option option : selector.options()) {
                if (!whole || option.value().equals(ALL)) {
                    Map<String, String> next = new LinkedHashMap<>(chosen);
                    next.put(selector.name(), option.value());
                    visit(editor, screen, depth + 1, next, visits);
                }
            }
            return;
        }
        boolean off = false;
        boolean first = true;
        for (ScreenView.Selector selector : view.selectors()) {
            if (!selector.selected().equals(ALL)) {
                off |= selector.mark() != null && !selector.marked().contains(selector.selected());
                first &= selector.options().get(0).value().equals(selector.selected());
            }
        }
        visits.add(new ScreenVisit(screen, chosen, view, place(view), off, first));
    }

    /** The names of what the selectors of a screen choose. */
    static List<String> place(ScreenView view) {
        List<String> place = new ArrayList<>();
        for (ScreenView.Selector selector : view.selectors()) {
            if (!selector.selected().equals(ALL)) {
                place.add(selector.options().stream().filter(o -> o.value().equals(selector.selected()))
                        .map(Field.Option::label).findFirst().orElse(selector.selected()));
            }
        }
        return place;
    }

    /** Whether a block is of the whole scenario, on the screen of every pool ({@link LegacyScreen#shared}). */
    boolean shared(int part) {
        return LegacyScreens.find(screen).orElseThrow().shared(part);
    }
}
