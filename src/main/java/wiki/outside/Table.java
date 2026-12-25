package wiki.outside;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.*;

/** The plugin's lookup tables, plain text beside its pictures in the resources: a row a line, its columns between " | ",
 *  # for a comment. Read once, as the class that uses one loads. */
final class Table
{
	private Table()
	{
	}

	/** Each row's columns, trimmed. */
	static Stream<String[]> rows(String file)
	{
		try (BufferedReader in = new BufferedReader(new InputStreamReader(Table.class.getResourceAsStream(file), StandardCharsets.UTF_8)))
		{
			return in.lines().filter(l -> !l.isBlank() && !l.startsWith("#"))
				.map(l -> Arrays.stream(l.split("\\|", -1)).map(String::trim).toArray(String[]::new))
				.collect(Collectors.toList()).stream();
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	/** Whole numbers with spaces between. */
	static int[] ints(String s)
	{
		return s.isEmpty() ? new int[0] : Arrays.stream(s.split(" +")).mapToInt(Integer::parseInt).toArray();
	}
}
