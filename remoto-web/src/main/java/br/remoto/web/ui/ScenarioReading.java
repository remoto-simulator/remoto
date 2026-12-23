package br.remoto.web.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The description of a scenario in the parts the page shows it in: what it is, what to look at in the
 * results, what to change and see again, and the rest, with the numbers and the sources.
 *
 * <p>The descriptions follow the rule of the scenario guide: the first paragraph says in a sentence
 * what the scenario is and, in the sentence that starts with "Look at" ("Olhe"), what to look at; the
 * sentences that start with "Change" ("Mude") say what to try. As one block of text, in a column of
 * 400 px, those were hard to find among the numbers. No word is dropped: a description of one's own,
 * which follows no rule, has its first sentence as the summary and the rest in the details.
 *
 * @param summary what the scenario is
 * @param look    what to look at in the results, or null
 * @param change  what to change in the editor, or null
 * @param details the rest, in paragraphs of a few sentences
 */
public record ScenarioReading(String summary, String look, String change, List<String> details) {

    /** How many sentences a paragraph of the details has. */
    private static final int SENTENCES = 3;

    /** The end of a sentence: a full stop and the like, then a space, then a capital or a digit. */
    private static final Pattern END = Pattern.compile("[.!?][)\"”]?\\s+(?=[\\p{Lu}\\d(\"“])");

    /** What ends with a full stop and is no end of a sentence. */
    private static final Pattern ABBREVIATION = Pattern.compile(
            "(?:^|[\\s(])(?:al|cf|vs|ca|approx|aprox|Fig|Figs|Eq|Eqs|Sec|No|Dr|Prof|p|pp|e\\.g|i\\.e|p\\. ?ex)\\.$"
                    // the initial of a person, "(R. N. Watanabe", and not "the M wave" or "350 N"
                    + "|(?:^|\\(|, |\\band |\\be |\\b\\p{Lu}\\. )\\p{Lu}\\.$");

    static ScenarioReading of(String description) {
        List<String> rest = sentences(description);
        if (rest.isEmpty()) {
            return new ScenarioReading("", null, null, List.of());
        }
        int look = -1;
        for (int i = 0; i < rest.size() && look < 0; i++) {
            if (rest.get(i).matches("(?s)(?:Olhe|Look at|Look)\\b.*")) {
                look = i;
            }
        }
        // the summary is what comes before "Look at", or the first sentence
        int first = look > 0 ? look : 1;
        String summary = String.join(" ", rest.subList(0, first));
        String what = look > 0 ? rest.get(look) : null;
        List<String> change = new ArrayList<>();
        List<String> others = new ArrayList<>();
        for (String s : rest.subList(look > 0 ? look + 1 : first, rest.size())) {
            (s.matches("(?s)(?:Mude|Change)\\b.*") ? change : others).add(s);
        }
        List<String> details = new ArrayList<>();
        for (int i = 0; i < others.size(); i += SENTENCES) {
            details.add(String.join(" ", others.subList(i, Math.min(others.size(), i + SENTENCES))));
        }
        return new ScenarioReading(summary, what, change.isEmpty() ? null : String.join(" ", change),
                List.copyOf(details));
    }

    /** The sentences of a text, in order. Joined again with a space they are the text. */
    static List<String> sentences(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return out;
        }
        String s = text.strip();
        Matcher m = END.matcher(s);
        int from = 0;
        while (m.find()) {
            String sentence = s.substring(from, m.end()).strip();
            if (!ABBREVIATION.matcher(sentence).find()) {
                out.add(sentence);
                from = m.end();
            }
        }
        out.add(s.substring(from));
        return out;
    }
}
