package br.remoto.web.editor;

import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;

/**
 * The controls of the page with every parameter ({@link AllParameters}), as HTML.
 *
 * <p>They are written here, and not in the template as those of the screens (editor-campo.html), for
 * speed alone: a scenario has over three thousand fields, and the template engine evaluated some ten
 * expressions for each, which took seconds. Each control says only what the script of the page cannot
 * know. {@code data-parado} is the place of the reason why the field has no effect, and
 * {@code data-decide} says that what counts in the scenario may change with it. The value stored is the
 * default value of the control, from which the script tells what changed.
 */
final class FieldHtml {

    private final StringBuilder out = new StringBuilder(256);

    /**
     * The control of a field.
     *
     * @param reason the place of why it has no effect, or {@code null} when it counts
     * @param fixed  shown and not edited: only the file of the scenario has it
     */
    static String of(ScreenView.Cell c, Integer reason, boolean fixed) {
        FieldHtml html = new FieldHtml();
        switch (c.kind()) {
            case BOOLEAN -> html.start("input", c, reason, fixed).attribute("type", "checkbox").label(c)
                    .flag("checked", c.checked()).end();
            case CHOICE -> {
                if (c.radios()) {
                    html.radios(c, reason, fixed);
                } else {
                    html.select(c, reason, fixed);
                }
            }
            case NUMBER, INTEGER -> html.start("input", c, reason, fixed).attribute("type", "text")
                    .attribute("inputmode", "decimal").attribute("class", "numero").attribute("value", c.value())
                    .label(c).range(c.range()).end();
            case TEXT -> html.start("input", c, reason, fixed).attribute("type", "text").attribute("class", "texto")
                    .attribute("value", c.value()).label(c).end();
        }
        return html.out.toString();
    }

    private void select(ScreenView.Cell c, Integer reason, boolean fixed) {
        start("select", c, reason, fixed).label(c).end();
        for (Field.Option option : c.options()) {
            out.append("<option");
            attribute("value", option.value()).flag("selected", option.value().equals(c.selected())).end();
            out.append(escape(option.label())).append("</option>");
        }
        out.append("</select>");
    }

    private void radios(ScreenView.Cell c, Integer reason, boolean fixed) {
        out.append("<span class=\"opcoes-campo\" role=\"radiogroup\"");
        label(c).end();
        for (Field.Option option : c.options()) {
            out.append("<label class=\"opcao-campo\">");
            start("input", c, reason, fixed || option.unavailable() != null).attribute("type", "radio")
                    .attribute("value", option.value()).flag("checked", option.value().equals(c.selected()));
            if (option.fill() != null) {
                attribute("data-campo", option.fill().property()).attribute("data-valor", option.fill().value());
            }
            end();
            out.append(' ').append(escape(option.label()));
            if (option.unavailable() != null) {
                out.append(" <small class=\"motivo-opcao\">").append(escape(option.unavailable())).append("</small>");
            }
            out.append("</label>");
        }
        out.append("</span>");
    }

    private FieldHtml start(String tag, ScreenView.Cell c, Integer reason, boolean fixed) {
        out.append('<').append(tag);
        return attribute("name", c.name()).attribute("data-parado", reason).flag("disabled", fixed)
                .attribute("data-decide", c.decides() ? "sim" : null).attribute("autocomplete", "off");
    }

    private FieldHtml label(ScreenView.Cell c) {
        // what the parameter is, in the list at the end of the page (ParameterHelp)
        return attribute("aria-label", c.label())
                .attribute("aria-describedby", c.equation() == null ? null : "dica-" + c.equation());
    }

    private FieldHtml range(Field.Range range) {
        return range == null ? this : attribute("data-min", range.min()).attribute("data-max", range.max())
                .attribute("data-min-exclusiva", range.minExclusive() ? "sim" : null);
    }

    private FieldHtml attribute(String name, Object value) {
        if (value != null) {
            out.append(' ').append(name).append("=\"").append(escape(value.toString())).append('"');
        }
        return this;
    }

    private FieldHtml flag(String name, boolean on) {
        if (on) {
            out.append(' ').append(name);
        }
        return this;
    }

    private void end() {
        out.append('>');
    }

    private static String escape(String text) {
        return HtmlUtils.htmlEscape(text, StandardCharsets.UTF_8.name());
    }
}
