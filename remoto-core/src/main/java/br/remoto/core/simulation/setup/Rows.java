package br.remoto.core.simulation.setup;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import br.remoto.core.text.Texts;

/**
 * A row that a {@code load*} method of the {@link ConfigurationAssembler} reads: the typed parameters
 * of one record of a table, in the columns of the original SELECT and in the same order.
 *
 * <p>The getters follow JDBC: a null is read as 0, false or null.
 */
final class Rows
{
	private final Object[] values;

	private Rows(Object[] values)
	{
		this.values = values;
	}

	/**
	 * Gives each record to {@code body} as a row.
	 *
	 * @param table the name of the table in the scenario, for the message of an error
	 * @param columns the values of a record, in the order of the columns of the SELECT
	 * @throws IllegalArgumentException a row that {@code body} cannot read, with the table, the row and
	 *         the cause: the rest of the table is not left out in silence (issue #208)
	 */
	static <T> void read(String table, List<T> records, Function<T, Object[]> columns, Consumer<Rows> body)
	{
		for( T r : records )
		{
			Object[] values = columns.apply(r);
			try
			{
				body.accept(new Rows(values));
			}
			catch(RuntimeException e)
			{
				throw new IllegalArgumentException(Texts.text("tables.row", "could not read a row of {0}: {1} ({2})",
						table, Arrays.toString(values), String.valueOf(e.getMessage())), e);
			}
		}
	}

	String getString(int c) { return (String)value(c); }
	double getDouble(int c) { Object v = value(c); return v == null ? 0 : ((Number)v).doubleValue(); }
	int getInt(int c) { Object v = value(c); return v == null ? 0 : ((Number)v).intValue(); }
	boolean getBoolean(int c)
	{
		Object v = value(c);
		if( v instanceof Boolean b ) return b;
		return v != null && ((Number)v).intValue() != 0;
	}

	private Object value(int c) { return values[c - 1]; }
}
