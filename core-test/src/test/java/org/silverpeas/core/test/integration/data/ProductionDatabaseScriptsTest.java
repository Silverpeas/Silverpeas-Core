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
import org.silverpeas.core.test.integration.MavenBuild;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests on the reading of the scripts creating the database of Silverpeas, from a set of
 * migration descriptors of three modules: zeta, with the lowest order, then alpha and beta, of
 * the same order.
 *
 * @author mmoquillon
 */
class ProductionDatabaseScriptsTest {

  private static final Map<String, String> VARIABLES = Map.of("ADMIN_NAME", "Administrateur");

  @Test
  void theSchemaScriptsAreOrderedByModuleOrderThenByModuleName() {
    ProductionDatabaseScripts scripts = ProductionDatabaseScripts.from(migrations(), VARIABLES);

    assertThat(paths(scripts.getSchemaScripts()), contains(
        "zeta/002/create_table.sql",
        "alpha/001/create_table.sql",
        "alpha/001/create_constraint.sql",
        "beta/003/create_table.sql",
        "delta/001/create_table.sql"));
  }

  @Test
  void aModuleWithoutOrderComesAfterTheOrderedOnes() {
    // as at the installation of Silverpeas, which runs them last: the modules of the components
    // have no order
    ProductionDatabaseScripts scripts = ProductionDatabaseScripts.from(migrations(), VARIABLES);

    assertThat(paths(scripts.getSchemaScripts()).getLast(), is("delta/001/create_table.sql"));
  }

  @Test
  void theModuleDescriptorsAreReadWhateverTheirName() {
    // as the notation module of Silverpeas, the beta module has a descriptor not suffixed by
    // -migration.xml
    ProductionDatabaseScripts scripts = ProductionDatabaseScripts.from(migrations(), VARIABLES);

    assertThat(paths(scripts.getSchemaScripts()), hasItem("beta/003/create_table.sql"));
  }

  @Test
  void theSchemaScriptsAreTheOnesOfTheCurrentVersionOnly() {
    ProductionDatabaseScripts scripts = ProductionDatabaseScripts.from(migrations(), VARIABLES);

    assertThat(scripts.getSchemaScripts().getFirst().statements(),
        contains("CREATE TABLE zeta (id INT NOT NULL, name VARCHAR(20))"));
  }

  @Test
  void theInitializationScriptsGiveTheReferenceDataWithTheVariablesReplaced() {
    ProductionDatabaseScripts scripts = ProductionDatabaseScripts.from(migrations(), VARIABLES);

    List<SqlScript> referenceData = scripts.getReferenceDataScripts();
    assertThat(paths(referenceData), contains("zeta/002/init.sql"));
    assertThat(referenceData.getFirst().statements(),
        contains("INSERT INTO zeta (id, name) VALUES (0, 'Administrateur')"));
  }

  @Test
  void aVariableWithoutValueIsRejected() {
    Path migrations = migrations();
    Map<String, String> noVariables = Map.of();
    assertThrows(IllegalStateException.class,
        () -> ProductionDatabaseScripts.from(migrations, noVariables));
  }

  @Test
  void aScriptOtherThanSqlIsRejected() {
    Path migrations = fixture("migrations-with-java");
    assertThrows(IllegalStateException.class,
        () -> ProductionDatabaseScripts.from(migrations, VARIABLES));
  }

  private static Path migrations() {
    return fixture("migrations");
  }

  private static Path fixture(String name) {
    return MavenBuild.getTestResourcesDirectory()
        .resolve("org/silverpeas/core/test/integration/data")
        .resolve(name);
  }

  private static List<String> paths(List<SqlScript> scripts) {
    return scripts.stream().map(SqlScript::path).toList();
  }
}
