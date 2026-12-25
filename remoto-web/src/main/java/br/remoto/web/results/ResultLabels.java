package br.remoto.web.results;

import org.springframework.context.i18n.LocaleContextHolder;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The labels of the results screen in the language of the page.
 *
 * <p>The menu of the results screen, and the title and axes of each graphic, are built on the
 * server with the English names of the original screen ("Biomechanical Elements", "Soleus",
 * "Muscle Velocity", "Time [ms]"); a page in Portuguese showed them in English (Phase 5,
 * "bilingualism"). The translations live in {@code result-labels_<language>.properties}, keyed by
 * the English label; a key with {@code {0}}, {@code {1}} is a pattern whose varying parts are
 * translated in their turn ("All MUs {0}" with "S"; "General for {0}" with "Soleus"). A label that
 * is neither listed nor matched, and a title made of listed parts joined by " - ", is translated
 * part by part; anything else stays in English. English, which has no file, is left untouched.
 *
 * <p>Only what is shown changes: the values the page sends back (codes such as {@code SOL} or
 * {@code muscleForce}), the series names and the CSV downloads stay as they are.
 */
public final class ResultLabels {

    private static final Map<String, Labels> BY_LANGUAGE = new ConcurrentHashMap<>();

    private ResultLabels() {
    }

    /** The menu with every label in the language of this request. */
    public static ResultMenu.Menu localize(ResultMenu.Menu menu) {
        Labels l = labels(LocaleContextHolder.getLocale());
        if (l.isEmpty()) {
            return menu;
        }
        UnaryOperator<String> t = l::translate;
        return new ResultMenu.Menu(options(menu.types(), t), options(menu.muscles(), t),
                graphicsByKey(menu.biomechanical(), t), optionsByKey(menu.motorUnits(), t),
                menu.neural().stream().map(e -> new ResultMenu.Element(e.value(), t.apply(e.label()),
                        options(e.nuclei(), t), optionsByKey(e.neurons(), t), graphicsByKey(e.graphics(), t))).toList(),
                options(menu.properties(), t),
                menu.presets().stream().map(p -> new ResultMenu.Preset(p.value(), t.apply(p.label()),
                        p.subplots().stream().map(s -> new ResultMenu.Subplot(s.type(), s.element(), s.nucleus(),
                                s.neuron(), s.graphic(), s.spec(), t.apply(s.label()))).toList())).toList(),
                menu.complete(), menu.initial());
    }

    /**
     * The title, axes and series names of a graphic in the language of this request. The statistics
     * lines ("Mean", "Mean - SD", "Mean + SD") keep their names: the page draws them by those names,
     * and shows them in its own language. A table has its title and the heads of its columns
     * translated, in {@link ResultViews.Table#labels}; its columns keep the names of the CSV
     * (issue #73, G64).
     */
    public static ResultViews.View localize(ResultViews.View v) {
        Labels l = labels(LocaleContextHolder.getLocale());
        if (l.isEmpty()) {
            return v;
        }
        if (v.table() != null) {
            ResultViews.Table t = v.table();
            return new ResultViews.View(l.translate(v.title()), v.xLabel(), v.yLabel(), v.kind(), v.series(),
                    v.stats(), new ResultViews.Table(t.columns(), t.rows(), t.columns().stream().map(l::column).toList()),
                    v.totalPoints(), v.message(), v.numbers());
        }
        List<ResultViews.Series> series = v.series() == null ? null : v.series().stream()
                .map(s -> s.label() == null || s.label().startsWith("Mean") ? s
                        : new ResultViews.Series(seriesName(l, s.label()), s.x(), s.y()))
                .toList();
        return new ResultViews.View(l.translate(v.title()), l.translate(v.xLabel()), l.translate(v.yLabel()),
                v.kind(), series, v.stats(), v.table(), v.totalPoints(), v.message(), v.numbers());
    }

    /**
     * The name of a series: "All MNs (SOL) at Terminal" has the point of the spikes after the neurons,
     * without the dash of the title, and was left in English in the legend. The CSV keeps the name.
     */
    private static String seriesName(Labels l, String english) {
        for (String point : List.of("at Terminal", "at Soma", "at Stimulus Point")) {
            if (english.endsWith(" " + point)) {
                String who = english.substring(0, english.length() - point.length() - 1);
                return l.translate(who) + " " + l.translate(point);
            }
        }
        return l.translate(english);
    }

    /** One label in the language of this request (tests, and anything outside the two records). */
    public static String translate(String english) {
        return labels(LocaleContextHolder.getLocale()).translate(english);
    }

    static Labels labels(Locale locale) {
        return BY_LANGUAGE.computeIfAbsent(locale.getLanguage(), Labels::load);
    }

    private static List<ResultMenu.Option> options(List<ResultMenu.Option> list, UnaryOperator<String> t) {
        return list.stream().map(o -> new ResultMenu.Option(o.value(), t.apply(o.label()))).toList();
    }

    private static Map<String, List<ResultMenu.Option>> optionsByKey(Map<String, List<ResultMenu.Option>> map,
                                                                     UnaryOperator<String> t) {
        Map<String, List<ResultMenu.Option>> out = new LinkedHashMap<>();
        map.forEach((k, v) -> out.put(k, options(v, t)));
        return out;
    }

    private static Map<String, List<ResultMenu.GraphicOption>> graphicsByKey(
            Map<String, List<ResultMenu.GraphicOption>> map, UnaryOperator<String> t) {
        Map<String, List<ResultMenu.GraphicOption>> out = new LinkedHashMap<>();
        map.forEach((k, v) -> out.put(k, v.stream().map(g -> new ResultMenu.GraphicOption(g.value(),
                t.apply(g.label()), g.stored(), options(g.specs(), t), g.uniform())).toList()));
        return out;
    }

    /** The translations of one language: exact labels, and patterns tried from the most specific. */
    static final class Labels {

        private final Map<String, String> exact = new LinkedHashMap<>();
        private final List<Map.Entry<Pattern, String>> patterns = new ArrayList<>();

        static Labels load(String language) {
            Labels l = new Labels();
            Properties p = new Properties();
            try (InputStream in = ResultLabels.class.getResourceAsStream("/result-labels_" + language + ".properties")) {
                if (in != null) {
                    p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            List<String> withParts = new ArrayList<>();
            for (String key : p.stringPropertyNames()) {
                if (key.contains("{0}")) {
                    withParts.add(key);
                } else {
                    l.exact.put(key, p.getProperty(key));
                }
            }
            // the longest fixed text first: "All MUs {0}" before "{0} ({1})"
            withParts.sort(Comparator.comparingInt((String k) -> k.replaceAll("\\{\\d}", "").length()).reversed());
            for (String key : withParts) {
                l.patterns.add(Map.entry(compile(key), p.getProperty(key)));
            }
            return l;
        }

        boolean isEmpty() {
            return exact.isEmpty() && patterns.isEmpty();
        }

        /**
         * The head of a column of a results table ({@code axon_threshold[mA]}), from the entry
         * {@code column.<name>} without the unit, which is kept; a column without an entry stays
         * as it is.
         */
        String column(String english) {
            if (english == null || english.isBlank() || isEmpty()) {
                return english;
            }
            int bracket = english.indexOf('[');
            String name = bracket < 0 ? english : english.substring(0, bracket);
            String key = "column." + name;
            String translated = translate(key);
            return translated.equals(key) ? english : bracket < 0 ? translated
                    : translated + " " + english.substring(bracket);
        }

        String translate(String english) {
            if (english == null || english.isBlank() || isEmpty()) {
                return english;
            }
            String hit = exact.get(english);
            if (hit != null) {
                return hit;
            }
            for (Map.Entry<Pattern, String> e : patterns) {
                Matcher m = e.getKey().matcher(english);
                if (m.matches()) {
                    String out = e.getValue();
                    for (int i = 1; i <= m.groupCount(); i++) {
                        out = out.replace("{" + (i - 1) + "}", translate(m.group(i)));
                    }
                    return out;
                }
            }
            if (english.contains(" - ")) {
                String[] parts = english.split(" - ", -1);
                StringBuilder out = new StringBuilder();
                for (int i = 0; i < parts.length; i++) {
                    out.append(i == 0 ? "" : " - ").append(translate(parts[i]));
                }
                return out.toString();
            }
            return english;
        }

        private static Pattern compile(String key) {
            StringBuilder regex = new StringBuilder();
            Matcher part = Pattern.compile("\\{\\d}").matcher(key);
            int at = 0;
            while (part.find()) {
                regex.append(Pattern.quote(key.substring(at, part.start()))).append("(.+?)");
                at = part.end();
            }
            regex.append(Pattern.quote(key.substring(at)));
            return Pattern.compile(regex.toString());
        }
    }
}
