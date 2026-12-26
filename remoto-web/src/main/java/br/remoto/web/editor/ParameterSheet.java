package br.remoto.web.editor;

import br.remoto.web.i18n.Messages;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Every parameter of a scenario out of the editor (issue #227): the sheet to be printed and the CSV file.
 * Both have the blocks, the tables and the names of the page of {@link AllParameters}, with the values as
 * text, in the decimal mark of the language.
 *
 * @param topics     the blocks to print, only with what counts unless {@code everything}
 * @param counting   how many fields the engine reads in this scenario
 * @param idle       how many it does not read
 * @param everything the sheet also has the fields without effect, dimmed and with the reason
 */
public record ParameterSheet(List<AllParameters.Topic> topics, int counting, int idle, boolean everything) {

    /** What stands for a field without effect in a row where another one counts. */
    private static final String LEFT_OUT = "—";
    /** The name, the description and the two seeds, which the sheet has at its top: they are fields of the page. */
    private static final int OF_SCENARIO = 4;
    /** From how many columns a list with fewer items than that goes {@link #upright}. */
    private static final int WIDE = 7;

    public static ParameterSheet of(AllParameters all, boolean everything) {
        // with those that only the file has, which the page shows and does not count: no one edits them there
        List<ScreenView.Cell> cells = all.topics().stream().flatMap(t -> t.places().stream())
                .flatMap(p -> p.groups().stream()).flatMap(g -> AllParameters.shown(g.section()).stream()).toList();
        int counting = (int) cells.stream().filter(c -> c.idle() == null).count();
        int idle = cells.size() - counting;
        return new ParameterSheet(all.topics().stream().map(t -> topic(t, everything))
                .filter(t -> !t.places().isEmpty()).toList(), counting + OF_SCENARIO, idle, everything);
    }

    private static AllParameters.Topic topic(AllParameters.Topic topic, boolean everything) {
        return new AllParameters.Topic(topic.id(), topic.title(), topic.places().stream()
                .map(p -> new AllParameters.Place(p.id(), p.title(), p.groups().stream()
                        .map(g -> new AllParameters.Group(g.title(), upright(everything ? g.section() : counting(g.section())),
                                g.screen(), g.screenTitle(), g.chosen(), g.fixed(), g.note()))
                        .filter(g -> !g.section().rows().isEmpty()).toList()))
                .filter(p -> !p.groups().isEmpty()).toList());
    }

    /**
     * A list with many columns and few items, such as the fifteen fields of the six descending tracts, with
     * its fields in the rows and its items in the columns: it is wider than the paper the other way round.
     */
    private static ScreenView.Section upright(ScreenView.Section section) {
        if (section.layout() != ScreenView.Layout.LIST || section.order().size() < WIDE
                || section.rows().size() >= section.order().size() || section.rows().stream().anyMatch(ScreenView.Row::header)) {
            return section;
        }
        return new ScreenView.Section(section.title(), ScreenView.Layout.MATRIX,
                section.rows().stream().map(ScreenView.Row::label).toList(), false,
                section.order().stream().map(i -> new ScreenView.Row(section.headers().get(i), false,
                        section.rows().stream().map(r -> r.cells().get(i)).toList())).toList(), List.of(), null, null);
    }

    /** The section with the rows, and the columns of a list, that have a field that counts. */
    private static ScreenView.Section counting(ScreenView.Section section) {
        List<ScreenView.Row> rows = new ArrayList<>();
        ScreenView.Row heading = null;
        for (ScreenView.Row row : section.rows()) {
            if (row.header()) {
                heading = row;
            } else if (row.cells().stream().anyMatch(c -> c.idle() == null)) {
                if (heading != null) {
                    rows.add(heading);
                    heading = null;
                }
                rows.add(row);
            }
        }
        List<Integer> order = section.order().stream().filter(i -> rows.stream()
                .anyMatch(r -> !r.header() && r.cells().get(i).idle() == null)).toList();
        return new ScreenView.Section(section.title(), section.layout(), section.headers(), section.paired(),
                // a list whose only field that counts is in a column with nothing to choose has nothing to show
                section.layout() == ScreenView.Layout.LIST && order.isEmpty() ? List.of() : rows, order,
                section.groupProperty(), section.rowHeader());
    }

    /** Why fields of a table have no effect, one line for each reason, as the page says it. */
    public List<String> notes(AllParameters.Group group) {
        if (!everything) {
            return List.of();
        }
        List<String> reasons = group.section().idleNotes();
        if (reasons.size() == 1) {
            return List.of(Messages.msg(group.section().idle() != null ? "editor.idle.block" : "editor.idle.fields",
                    reasons.get(0)));
        }
        return java.util.stream.IntStream.range(0, reasons.size())
                .mapToObj(i -> Messages.msg("editor.idle.marked", i + 1, reasons.get(i))).toList();
    }

    /** The cells of a row, as HTML: the values of a pair in one cell, from the first to the last of the type. */
    public String cells(ScreenView.Section section, ScreenView.Row row) {
        StringBuilder html = new StringBuilder();
        for (Pair pair : pairs(section, row)) {
            boolean off = pair.from().idle() != null && pair.to().idle() != null;
            if (off && !everything) {
                html.append("<td>").append(LEFT_OUT).append("</td>");
                continue;
            }
            String from = printed(pair.from());
            String to = printed(pair.to());
            html.append(off ? "<td class=\"sem-efeito\">" : "<td>").append(HtmlUtils.htmlEscape(
                    from.equals(to) ? from : from + " – " + to, StandardCharsets.UTF_8.name()));
            String mark = off ? section.idleMark(pair.from()) : "";
            html.append(mark.isEmpty() ? "" : "<sup>" + mark + "</sup>").append("</td>");
        }
        return html.toString();
    }

    /** The two values of a type in a row, or one value twice. */
    private record Pair(ScreenView.Cell from, ScreenView.Cell to) {
    }

    private static List<Pair> pairs(ScreenView.Section section, ScreenView.Row row) {
        List<ScreenView.Cell> cells = row.cells();
        if (section.layout() == ScreenView.Layout.LIST) {
            return section.order().stream().map(i -> new Pair(cells.get(i), cells.get(i))).toList();
        }
        List<Pair> pairs = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            boolean two = section.paired() && cells.get(i).span() == 1;
            pairs.add(new Pair(cells.get(i), cells.get(two ? i + 1 : i)));
            i += two ? 1 : 0;
        }
        return pairs;
    }

    /** A value on paper: with the minus sign, and "empty" for a field with nothing in it. */
    private static String printed(ScreenView.Cell cell) {
        String text = text(cell);
        return text.isEmpty() ? Messages.msg("editor.all.empty") : number(cell) ? text.replace('-', '−') : text;
    }

    private static String text(ScreenView.Cell cell) {
        String text = Objects.toString(ScenarioParameters.text(cell), "");
        return number(cell) ? text.replace('.', decimalMark()) : text;
    }

    private static boolean number(ScreenView.Cell cell) {
        return cell.kind() == Field.Kind.NUMBER || cell.kind() == Field.Kind.INTEGER;
    }

    private static char decimalMark() {
        return DecimalFormatSymbols.getInstance(LocaleContextHolder.getLocale()).getDecimalSeparator();
    }

    /** What the CSV says of the scenario itself, before its parameters. */
    public record Fact(String name, String value) {
    }

    /**
     * Every field in CSV, one per line, those without effect too, with the reason in the last column. The
     * scenario comes first, in lines of the same columns. Commas, or semicolons where the comma is the
     * decimal mark: as the spreadsheets of each language open it, and as the guide saves its table (issue
     * #225).
     */
    public static String csv(List<Fact> scenario, AllParameters all) {
        List<List<String>> lines = new ArrayList<>();
        lines.add(List.of(Messages.msg("editor.sheet.csv.columns").split(",")));
        String about = Messages.msg("editor.sheet.scenario");
        scenario.forEach(f -> lines.add(List.of(about, "", "", "", f.name(), "", f.value(), "")));
        all.topics().forEach(t -> t.places().forEach(p -> p.groups().forEach(g -> lines(g).forEach(line -> {
            List<String> whole = new ArrayList<>(List.of(t.title(), Objects.toString(p.title(), ""), g.title()));
            whole.addAll(line);
            lines.add(whole);
        }))));
        String separator = decimalMark() == ',' ? ";" : ",";
        return "\ufeff" + lines.stream().map(l -> l.stream().map(field -> csv(field, separator))
                .collect(Collectors.joining(separator))).collect(Collectors.joining("\r\n", "", "\r\n"));
    }

    /** The lines of a table: what the value is of, the parameter, its unit, the value and why it has no effect. */
    private static List<List<String>> lines(AllParameters.Group group) {
        ScreenView.Section section = group.section();
        String only = EditorTexts.t("Value");
        List<List<String>> lines = new ArrayList<>();
        String heading = "";
        for (ScreenView.Row row : section.rows()) {
            if (row.header()) {
                heading = row.label();
            } else if (section.layout() == ScreenView.Layout.MATRIX) {
                List<Pair> pairs = pairs(section, row);
                for (int i = 0; i < pairs.size(); i++) {
                    String type = section.headers().get(i).equals(only) ? "" : section.headers().get(i);
                    Pair pair = pairs.get(i);
                    if (pair.from() == pair.to()) {
                        lines.add(line(group, type, row.label(), pair.from()));
                    } else {
                        lines.add(line(group, type + ", " + Messages.msg("editor.matrix.from"), row.label(), pair.from()));
                        lines.add(line(group, type + ", " + Messages.msg("editor.matrix.to"), row.label(), pair.to()));
                    }
                }
            } else {
                String item = heading.isEmpty() || section.groupProperty() != null ? row.label()
                        : heading + ": " + row.label();
                for (int c : section.order()) {
                    ScreenView.Cell cell = row.cells().get(c);
                    // a list with the single column "Value" has the name of the parameter in the row
                    boolean named = row.cells().size() == 1 && section.headers().get(c).equals(only);
                    lines.add(named ? line(group, heading, row.label(), cell)
                            : line(group, item, section.headers().get(c), cell));
                }
            }
        }
        return lines;
    }

    private static List<String> line(AllParameters.Group group, String item, String label, ScreenView.Cell cell) {
        ScenarioParameters.Parameter p = ScenarioParameters.parameter("", item, label, text(cell), cell.idle(), null);
        String note = (group.fixed() ? Messages.msg("editor.all.fixed") + " " : "") + Objects.toString(p.idle(), "");
        return List.of(p.item(), p.name(), p.unit(), p.value(), note.strip());
    }

    private static String csv(String field, String separator) {
        // a spreadsheet would take it for a formula; a number, or a series of them, may start with a minus
        String text = field.matches("(?s)([=+@\\t\\r]|-(?![-\\d.,;\\seE]+$)).*") ? "'" + field : field;
        return text.contains(separator) || text.matches("(?s).*[\"\\n\\r].*") ? '"' + text.replace("\"", "\"\"") + '"' : text;
    }
}
