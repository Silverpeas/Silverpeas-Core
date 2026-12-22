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

import org.junit.jupiter.api.Test;
import org.silverpeas.core.test.integration.IntegrationTest;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests on the reading of the SQL scripts of the data sets.
 *
 * @author mmoquillon
 */
class SqlScriptTest {

  private static final String SCRIPT = "script.sql";
  private static final String INSERTION = "INSERT INTO a (id) VALUES (1)";

  @Test
  void theStatementsAreDelimitedBySemicolons() {
    SqlScript script = SqlScript.parse(SCRIPT, """
        CREATE TABLE a (id INT);
        INSERT INTO a (id) VALUES (1);
        INSERT INTO a (id) VALUES (2)
        """);
    assertThat(script.statements(), contains("CREATE TABLE a (id INT)", INSERTION,
        "INSERT INTO a (id) VALUES (2)"));
  }

  @Test
  void theCommentsAndTheBlankStatementsAreSkipped() {
    SqlScript script = SqlScript.parse(SCRIPT, """
        /**
         * The data; with a semicolon in a comment
         */
        -- a line comment
        INSERT INTO a (id, name) VALUES (1, 'a-b');
        ;
        /* nothing but a comment */;
        """);
    assertThat(script.statements(), contains("INSERT INTO a (id, name) VALUES (1, 'a-b')"));
  }

  @Test
  void anEmptyScriptHasNoStatements() {
    assertThat(SqlScript.parse(SCRIPT, "  \n").statements(), is(empty()));
  }

  @Test
  void someStatementsCanBeExcluded() {
    SqlScript script = new SqlScript(SCRIPT,
        List.of("CREATE TABLE QRTZ_A (id INT)", "ALTER TABLE QRTZ_A ADD PRIMARY KEY (id)"));
    assertThat(script.without(s -> s.startsWith("ALTER")).statements(),
        contains("CREATE TABLE QRTZ_A (id INT)"));
  }

  @Test
  void aScriptIsReadRelativelyToThePackageOfAClass() {
    SqlScript script = SqlScript.read(SqlScriptTest.class, "sql-script-test.sql");
    assertThat(script.path(), is("sql-script-test.sql"));
    assertThat(script.statements(), contains(INSERTION));
  }

  @Test
  void aScriptIsReadFromTheRootOfTheClasspathWithAnAbsolutePath() {
    SqlScript script = SqlScript.read(IntegrationTest.class,
        "/org/silverpeas/core/test/integration/data/sql-script-test.sql");
    assertThat(script.statements(), contains(INSERTION));
  }

  @Test
  void readingAnUnknownScriptFails() {
    assertThrows(IllegalArgumentException.class,
        () -> SqlScript.read(SqlScriptTest.class, "unknown.sql"));
  }
}
