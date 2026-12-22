/*
 * Copyright (C) 2000 - 2026 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package org.silverpeas.core.test.integration.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A SQL script read from the classpath, as the list of its statements. The statements are
 * delimited by a semicolon. A semicolon or a comment delimiter within a string literal isn't
 * supported.
 *
 * @param path the path of the script in the classpath.
 * @param statements the SQL statements of the script, in their order in the script.
 * @author mmoquillon
 */
public record SqlScript(String path, List<String> statements) {

  private static final Pattern COMMENTS = Pattern.compile("/\\*.*?\\*/|--[^\\n]*", Pattern.DOTALL);

  /**
   * Reads the specified SQL script.
   *
   * @param base the class against the package of which a relative path is resolved.
   * @param path the path of the script, either relative to the package of the base class or
   * absolute (starting with a slash).
   * @return the SQL script.
   * @throws IllegalArgumentException if no such script exists.
   */
  public static SqlScript read(Class<?> base, String path) {
    try (InputStream input = base.getResourceAsStream(path)) {
      if (input == null) {
        throw new IllegalArgumentException("SQL script not found: " + path + " (from " +
            base.getName() + ")");
      }
      return parse(path, new String(input.readAllBytes(), StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Parses the specified SQL content: the comments are removed, each statement is stripped of
   * its leading and trailing blanks, and the empty ones are skipped.
   *
   * @param path the path of the script, used to identify it.
   * @param content the SQL content of the script.
   * @return the SQL script.
   */
  static SqlScript parse(String path, String content) {
    List<String> statements = Stream.of(COMMENTS.matcher(content).replaceAll("").split(";"))
        .map(String::strip)
        .filter(s -> !s.isEmpty())
        .toList();
    return new SqlScript(path, statements);
  }

  /**
   * Gets this script without the statements matching the given predicate.
   *
   * @param exclusion a predicate on the statements to exclude.
   * @return a SQL script with the statements of this one not matching the predicate.
   */
  public SqlScript without(Predicate<String> exclusion) {
    return new SqlScript(path, statements.stream().filter(exclusion.negate()).toList());
  }
}
