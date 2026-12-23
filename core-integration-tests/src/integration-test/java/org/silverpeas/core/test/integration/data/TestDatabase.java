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

import org.silverpeas.core.test.integration.MavenBuild;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The database of the integration tests: an in-memory H2 database of WildFly, shared by all the
 * tests of the deployment.
 * <p>
 * The common schema and the common data set are loaded once, before the first test of the
 * deployment. A test modifying the data loads its own data set on top of the common one, and the
 * common data set is restored after it.
 * </p>
 * <p>
 * The tables of the persistent scheduler (Quartz) are never dropped, as the scheduler is started
 * with the deployment: they are only emptied.
 * </p>
 *
 * @author mmoquillon
 */
public final class TestDatabase {

  private static final String DATA_SOURCE = "java:/datasources/silverpeas";
  private static final String QUARTZ_TABLE_PREFIX = "QRTZ_";
  /**
   * The tables of Quartz to empty, ordered so that their emptying doesn't violate any of their
   * foreign keys. QRTZ_LOCKS isn't listed: it is the row-based semaphore of the scheduler, whose
   * rows are managed by Quartz itself.
   */
  private static final List<String> QUARTZ_TABLES =
      List.of("QRTZ_FIRED_TRIGGERS", "QRTZ_SIMPLE_TRIGGERS", "QRTZ_SIMPROP_TRIGGERS",
          "QRTZ_CRON_TRIGGERS", "QRTZ_BLOB_TRIGGERS", "QRTZ_TRIGGERS", "QRTZ_JOB_DETAILS",
          "QRTZ_CALENDARS", "QRTZ_PAUSED_TRIGGER_GRPS", "QRTZ_SCHEDULER_STATE");
  private static final List<String> COMMON_DATA_SET = List.of("/common-data/data-set/admin.sql");
  /**
   * The values of the variables of the production scripts, set at the installation of Silverpeas.
   */
  private static final Map<String, String> INSTALLATION_VARIABLES = Map.of(
      "SILVERPEAS_ADMIN_NAME", "Administrateur",
      "SILVERPEAS_ADMIN_LOGIN", "admin",
      "SILVERPEAS_ADMIN_PASSWORD", "admin",
      "SILVERPEAS_ADMIN_EMAIL", "admin@localhost",
      "SERVER_URL", "http://localhost:8000");

  private static boolean commonDataSetLoaded = false;
  /**
   * The tables of the production schema, in upper case. The other ones are created by the data
   * sets dedicated to some tests.
   */
  private static Set<String> productionTables = Set.of();
  private static ProductionDatabaseScripts productionScripts;

  private TestDatabase() {
  }

  /**
   * Loads the schema of Silverpeas and the common data set if it isn't yet done in this
   * deployment. The schema is created by the scripts run at the installation of Silverpeas, and
   * the common data set is made of the reference data inserted by these scripts and of the data
   * shared by all the tests. The database objects left by a previous deployment are dropped
   * first.
   *
   * @return true if the common data set was loaded, false if it was already loaded.
   */
  public static synchronized boolean loadCommonDataSetIfNeeded() {
    if (commonDataSetLoaded) {
      return false;
    }
    ProductionDatabaseScripts production = getProductionScripts();
    execute(connection -> {
      try (Statement statement = connection.createStatement()) {
        statement.execute("DROP ALL OBJECTS");
      }
      for (SqlScript script : production.getSchemaScripts()) {
        run(connection, script);
      }
      productionTables = getTables(connection).stream()
          .map(t -> t.toUpperCase(Locale.ROOT))
          .collect(Collectors.toUnmodifiableSet());
      loadCommonDataSet(connection);
    });
    commonDataSetLoaded = true;
    return true;
  }

  /**
   * Loads the specified data sets on top of the common one.
   *
   * @param testClass the class of the test against the package of which the relative paths of
   * the scripts are resolved.
   * @param scripts the paths of the SQL scripts of the data sets.
   */
  public static void load(Class<?> testClass, String... scripts) {
    execute(connection -> {
      for (String script : scripts) {
        run(connection, SqlScript.read(testClass, script));
      }
    });
  }

  /**
   * Empties the database: the data of the tables of the production schema, the reference data
   * included, are removed. The tables of the schedulers are left as they are, the schedulers
   * running in the background.
   */
  public static void empty() {
    execute(connection -> emptyTables(connection, getTables(connection)));
  }

  /**
   * Restores the common data set: the tables created by the data sets dedicated to some tests are
   * dropped, the tables of the production schema are emptied and the common data set, with the
   * reference data, is loaded again.
   */
  public static void restoreCommonDataSet() {
    execute(connection -> {
      List<String> tables = getTables(connection);
      emptyTables(connection, tables);
      emptyQuartzTables(connection, tables);
      loadCommonDataSet(connection);
    });
  }

  private static void emptyTables(Connection connection, List<String> tables)
      throws SQLException {
    try (Statement statement = connection.createStatement()) {
      statement.execute("SET REFERENTIAL_INTEGRITY FALSE");
      try {
        for (String table : tables) {
          if (!isProductionTable(table)) {
            statement.execute("DROP TABLE " + table + " CASCADE");
          } else if (!isQuartzTable(table)) {
            statement.execute("TRUNCATE TABLE " + table + " RESTART IDENTITY");
          }
        }
      } finally {
        statement.execute("SET REFERENTIAL_INTEGRITY TRUE");
      }
    }
  }

  private static void loadCommonDataSet(Connection connection) throws SQLException {
    for (SqlScript script : getProductionScripts().getReferenceDataScripts()) {
      run(connection, script);
    }
    for (String script : COMMON_DATA_SET) {
      run(connection, SqlScript.read(TestDatabase.class, script));
    }
  }

  private static synchronized ProductionDatabaseScripts getProductionScripts() {
    if (productionScripts == null) {
      productionScripts = ProductionDatabaseScripts.from(
          MavenBuild.getBuildDirectory().resolve("migrations"), INSTALLATION_VARIABLES);
    }
    return productionScripts;
  }

  private static void run(Connection connection, SqlScript script) throws SQLException {
    try (Statement statement = connection.createStatement()) {
      for (String sql : script.statements()) {
        try {
          statement.execute(sql);
        } catch (SQLException e) {
          throw new SQLException("Error in " + script.path() + " with: " + sql, e);
        }
      }
    }
  }

  private static List<String> getTables(Connection connection) throws SQLException {
    List<String> tables = new ArrayList<>();
    try (ResultSet rs = connection.getMetaData()
        .getTables(connection.getCatalog(), connection.getSchema(), "%", new String[]{"TABLE"})) {
      while (rs.next()) {
        tables.add(rs.getString("TABLE_NAME"));
      }
    }
    return tables;
  }

  private static void emptyQuartzTables(Connection connection, List<String> tables)
      throws SQLException {
    try (Statement statement = connection.createStatement()) {
      for (String table : QUARTZ_TABLES) {
        if (tables.stream().anyMatch(table::equalsIgnoreCase)) {
          statement.execute("DELETE FROM " + table);
        }
      }
    }
  }

  private static boolean isProductionTable(String table) {
    return productionTables.contains(table.toUpperCase(Locale.ROOT));
  }

  private static boolean isQuartzTable(String table) {
    return table.toUpperCase(Locale.ROOT).startsWith(QUARTZ_TABLE_PREFIX);
  }

  private static void execute(SqlOperation operation) {
    try (Connection connection = getDataSource().getConnection()) {
      operation.execute(connection);
    } catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }

  static DataSource getDataSource() {
    try {
      return InitialContext.doLookup(DATA_SOURCE);
    } catch (NamingException e) {
      throw new IllegalStateException(e);
    }
  }

  @FunctionalInterface
  private interface SqlOperation {
    void execute(Connection connection) throws SQLException;
  }
}
