package br.remoto.web.editor;

import java.util.List;

/**
 * O que a camada web precisa para desenhar uma tela do editor, já com os valores atuais.
 *
 * <p>Duas disposições, como nos JSPs originais:
 * <ul>
 *   <li>{@link Layout#MATRIX}: parâmetros nas linhas, itens (tipos S, FR, FF...) nas colunas, com
 *       subcolunas "from"/"to" para os parâmetros em pares;</li>
 *   <li>{@link Layout#LIST}: um item por linha, parâmetros nas colunas.</li>
 * </ul>
 */
public record ScreenView(String id, String title, String intro, List<Selector> selectors,
                         List<Section> sections, List<String> notes) {

    public enum Layout { MATRIX, LIST }

    /**
     * @param marked the values of the options that have something on in this scenario (a pool that
     *               exists, a pool with a current), shown with {@code mark} beside the name
     * @param mark   the key of the message of the mark, {@code null} when nothing is marked
     */
    public record Selector(String name, String label, List<Field.Option> options, String selected,
                           java.util.Set<String> marked, String mark) {

        public Selector(String name, String label, List<Field.Option> options, String selected) {
            this(name, label, options, selected, java.util.Set.of(), null);
        }

        /** Few options are radio buttons, all in sight; many stay a list that opens. */
        public boolean radios() {
            return options.size() <= 7;
        }
    }

    /**
     * @param headers       MATRIX: um por item; LIST: um por campo
     * @param paired        MATRIX com algum parâmetro em par ("from"/"to")
     * @param order         LIST: em que ordem as colunas aparecem, como índices de {@code headers}
     *                      e das células de cada linha. A ordem dos campos, que é a do Action
     *                      original, fica como está: é por ela que o formulário é percorrido.
     *                      Vazia (e ignorada) no MATRIX.
     * @param groupProperty LIST agrupada: a propriedade que decide o grupo da linha, para a tela
     *                      marcar a linha que vai mudar de grupo quando for salva; {@code null}
     *                      quando a lista não tem grupos
     * @param rowHeader     LIST: o título da coluna dos nomes das linhas, que normalmente não tem
     *                      nenhum. É o título do grupo quando a lista inteira é um grupo só e o
     *                      campo que agrupa não tem o que escolher: a coluna dele sai, e o que ela
     *                      diria fica aqui
     */
    public record Section(String title, Layout layout, List<String> headers, boolean paired, List<Row> rows,
                          List<Integer> order, String groupProperty, String rowHeader) {

        /**
         * The equation of a column of a list ({@link Cell#equation}), or {@code null} when the parameter is
         * not one for the whole column but one for each row ({@link #equation(Row)}).
         */
        public String equation(int column) {
            List<String> of = rows.stream().filter(r -> !r.header()).map(r -> r.cells().get(column).equation())
                    .distinct().limit(2).toList();
            return of.size() == 1 ? of.get(0) : null;
        }

        /** The equation of the parameter that a row is, or {@code null} when the row is an item of a list. */
        public String equation(Row row) {
            if (row.header() || row.cells().isEmpty() || layout == Layout.LIST && (headers.size() > 1 || equation(0) != null)) {
                return null;
            }
            return row.cells().get(0).equation();
        }

        /** The key of what the parameter of a column is ({@link ParameterHelp}), or {@code null}. */
        public String help(int column) {
            return equation(column);
        }

        /** The key of what the parameter of a row is, or of what its code means, or {@code null}. */
        public String help(Row row) {
            String equation = equation(row);
            return equation != null ? equation : code(row.label());
        }

        /** The key of what a name that is a code means (gKQ-S, FR), or {@code null}. */
        public String code(String name) {
            return ParameterHelp.code(name);
        }

        /**
         * The note of a section whose fields are all without effect for the same reason, shown once
         * under its title instead of on every row; {@code null} otherwise.
         */
        public String idle() {
            return shared(rows.stream().filter(r -> !r.header()).flatMap(r -> r.cells().stream()).toList());
        }

        /** The different notes of the fields without effect of this section, in the order they appear. */
        public List<String> idleNotes() {
            return rows.stream().flatMap(r -> r.cells().stream()).map(Cell::idle)
                    .filter(java.util.Objects::nonNull).distinct().toList();
        }

        /**
         * The mark that ties a field without effect to its note, when the section has more than one
         * note: the number of the note. Empty when the field counts or there is one note only.
         */
        public String idleMark(Cell cell) {
            List<String> notes = idleNotes();
            return cell.idle() == null || notes.size() < 2 ? "" : Integer.toString(notes.indexOf(cell.idle()) + 1);
        }
    }

    /** The note that every one of these cells has, or {@code null}. */
    private static String shared(List<Cell> cells) {
        String note = cells.isEmpty() ? null : cells.get(0).idle();
        return note != null && cells.stream().allMatch(c -> note.equals(c.idle())) ? note : null;
    }

    /**
     * @param header    linha de título dentro da seção, sem campos
     * @param endsGroup última linha de um grupo: a tela desenha a separação <b>depois</b> dela.
     *                  Não é título — a linha é um parâmetro como qualquer outro e tem os campos
     *                  dele. É o que a coluna {@code DIVISION} de {@code MISCELLANEOUS} marca no
     *                  modelo original, e lê-la como "esta linha é um título" escondia o valor.
     */
    public record Row(String label, boolean header, boolean endsGroup, List<Cell> cells) {

        public Row(String label, boolean header, List<Cell> cells) {
            this(label, header, false, cells);
        }

    }

    /**
     * @param value    o valor guardado na configuração
     * @param selected CHOICE: a opção que o combo mostra. É {@code value} quando ele é uma das
     *                 opções; quando não é, é a opção declarada em {@link Field#missing()} ou,
     *                 na falta dela, {@link Field#KEEP} — que o combo mostra como "—" e que o
     *                 editor entende, ao salvar, como "não mexeram neste campo". Sem isso o
     *                 navegador mostraria a primeira opção como se fosse o valor atual.
     * @param span     quantas subcolunas ocupa (2 = parâmetro simples numa seção com pares)
     * @param label    the item and the field, as a person reads them ("S — Soma threshold [mV]"), for
     *                 messages about this one value
     * @param range    the values the field accepts, shown next to it; {@code null} when undeclared
     * @param idle     why the engine does not read this field in the scenario as it is saved: the
     *                 model choice that leaves it without effect and the one that makes it count
     *                 ({@link Field#onlyWith}); {@code null} for a field that counts. Display only:
     *                 the field is edited and saved as any other
     * @param decides  a model choice that fields of this screen depend on: when it changes, the page
     *                 dims again the fields of the screen that depend on it ({@code live})
     * @param live     the conditions of {@code idle} as the page evaluates them again when a choice
     *                 of the screen changes (JSON, {@link LegacyScreen#live}): the field is dimmed or
     *                 back to normal as the combo changes, before the save. {@code null} for a field
     *                 that counts under any choice
     * @param radios   CHOICE: the options as radio buttons instead of a list ({@link Field#asRadios})
     * @param equation the id of the row of the parameter on the page of the equations of the guide
     *                 ({@link ParameterEquations})
     */
    public record Cell(String name, String value, String selected, Field.Kind kind, List<Field.Option> options,
                       int span, String label, Field.Range range, String idle, boolean decides, String live,
                       boolean radios, String equation) {

        /** This cell under another name, label and reason of having no effect, outside its screen. */
        Cell elsewhere(String name, String label, String idle) {
            return new Cell(name, value, selected, kind, options, span, label, range, idle, decides, null, radios, equation);
        }

        /** This cell, as a choice that fields of its screen depend on. */
        Cell deciding() {
            return new Cell(name, value, selected, kind, options, span, label, range, idle, true, live, radios, equation);
        }

        /** How a screen reader announces the field: its label, and why it has no effect when it has none. */
        public String spoken() {
            return idle == null ? label : label + " (" + idle + ")";
        }

        public boolean checked() {
            return "true".equals(value);
        }
    }
}
