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

import jakarta.inject.Inject;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.silverpeas.core.admin.service.AdminException;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.jcr.JCRSession;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.util.file.FileRepositoryManager;

import javax.jcr.RepositoryException;
import javax.jcr.nodetype.NodeType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests on the management of the data by {@link TestDataExtension}. The tests are
 * ordered: a test modifying the data (database, JCR, files) is followed by a test checking the
 * common data set is restored and the content repositories emptied.
 *
 * @author mmoquillon
 */
@IntegrationTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TestDataIT {

  /**
   * The administrator 0 of the reference data and the users 1 to 7 of the common data set.
   */
  private static final long USERS_IN_COMMON_DATA_SET = 8;
  /**
   * The user added by the dedicated data set, whose identifier is in the range of the dedicated
   * data.
   */
  private static final int LISA = 1000;
  private static final int HOMER = 4;
  private static final String HOMER_LAST_NAME = "Homer";
  /**
   * A user of the common data set renamed by the dedicated data set.
   */
  private static final int BART = 5;
  private static final String BART_LAST_NAME = "Bart";
  /**
   * The default domain, whose server URL is changed by the dedicated data set.
   */
  private static final String DEFAULT_DOMAIN = "0";
  private static final String SERVER_URL = "http://localhost:8000";
  private static final String OTHER_SERVER_URL = "https://www.silverpeas.org";
  private static final String SIMPSON = "Simpson";
  /**
   * The administrator 1 of the common data set, renamed by the data set replacing all the data.
   */
  private static final int ADMINISTRATOR = 1;
  private static final String ADMINISTRATOR_LAST_NAME = "Administrateur";
  private static final String FLANDERS = "Flanders";
  /**
   * The access levels of the reference data: user, administrator, guest, knowledge manager and
   * domain manager.
   */
  private static final long ACCESS_LEVELS_IN_REFERENCE_DATA = 5;
  private static final String INSTANCE = "kmelia42";
  /**
   * A table out of the production schema, created by the dedicated data set.
   */
  private static final String OWN_TABLE = "SB_TEST_OWN_TABLE";

  @Inject
  private Administration admin;

  @Test
  @Order(1)
  void theCommonDataSetIsLoadedAndTheCachesAreUpToDate() throws SQLException, AdminException {
    assertThat(countUsers(), is(USERS_IN_COMMON_DATA_SET));
    assertThat(admin.getUserDetail(String.valueOf(HOMER)).getLastName(), is(HOMER_LAST_NAME));
    assertThat(admin.getUserDetail(String.valueOf(BART)).getLastName(), is(BART_LAST_NAME));
    assertThat(admin.getDomain(DEFAULT_DOMAIN).getSilverpeasServerURL(), is(SERVER_URL));
  }

  @Test
  @Order(2)
  @ModifiesData("test-data-set.sql")
  void aDedicatedDataSetIsLoadedOnTopOfTheCommonOne() throws SQLException, RepositoryException,
      IOException, AdminException {
    assertThat(countUsers(), is(USERS_IN_COMMON_DATA_SET + 1));
    assertThat(lastNameOfUser(LISA), is(SIMPSON));
    assertThat(admin.getUserDetail(String.valueOf(BART)).getLastName(), is(SIMPSON));
    assertThat(admin.getDomain(DEFAULT_DOMAIN).getSilverpeasServerURL(), is(OTHER_SERVER_URL));
    assertThat(tableExists(OWN_TABLE), is(true));

    Transaction.performInOne(() ->
        JdbcSqlQuery.update("st_user").withUpdateParam("lastName", SIMPSON).where("id = ?", HOMER)
            .execute());
    assertThat(lastNameOfUser(HOMER), is(SIMPSON));

    addJcrFolderOf(INSTANCE);
    assertThat(jcrFolderExistsFor(INSTANCE), is(true));
    Path file = uploadDirectoryOf(INSTANCE).resolve("file.txt");
    Files.createDirectories(file.getParent());
    Files.writeString(file, "content");
    assertThat(Files.exists(file), is(true));
  }

  @Test
  @Order(3)
  void theCommonDataSetIsRestoredAfterATestModifyingTheData()
      throws SQLException, AdminException, RepositoryException {
    assertThat(countUsers(), is(USERS_IN_COMMON_DATA_SET));
    assertThat(lastNameOfUser(HOMER), is(HOMER_LAST_NAME));
    assertThat(admin.getUserDetail(String.valueOf(HOMER)).getLastName(), is(HOMER_LAST_NAME));
    assertThat(jcrFolderExistsFor(INSTANCE), is(false));
    assertThat(Files.exists(uploadDirectoryOf(INSTANCE)), is(false));
    assertThat(tableExists(OWN_TABLE), is(false));
  }

  @Test
  @Order(4)
  @ModifiesData(value = "test-own-database.sql", emptyDatabase = true)
  void aDedicatedDataSetCanReplaceAllTheDataOfTheDatabase() throws SQLException, AdminException {
    assertThat(countUsers(), is(1L));
    assertThat(countAccessLevels(), is(1L));
    assertThat(lastNameOfUser(ADMINISTRATOR), is(FLANDERS));
    assertThat(admin.getUserDetail(String.valueOf(ADMINISTRATOR)).getLastName(), is(FLANDERS));
  }

  @Test
  @Order(5)
  void theCommonDataSetIsRestoredAfterATestReplacingAllTheData()
      throws SQLException, AdminException {
    assertThat(countUsers(), is(USERS_IN_COMMON_DATA_SET));
    assertThat(countAccessLevels(), is(ACCESS_LEVELS_IN_REFERENCE_DATA));
    assertThat(admin.getUserDetail(String.valueOf(ADMINISTRATOR)).getLastName(),
        is(ADMINISTRATOR_LAST_NAME));
  }

  private static void addJcrFolderOf(String instanceId) throws RepositoryException {
    try (JCRSession session = JCRSession.openSystemSession()) {
      session.getRootNode().addNode(instanceId, NodeType.NT_FOLDER);
      session.save();
    }
  }

  private static boolean jcrFolderExistsFor(String instanceId) throws RepositoryException {
    try (JCRSession session = JCRSession.openSystemSession()) {
      return session.getRootNode().hasNode(instanceId);
    }
  }

  private static Path uploadDirectoryOf(String instanceId) {
    return Path.of(FileRepositoryManager.getAbsolutePath(instanceId));
  }

  private static long countUsers() throws SQLException {
    return JdbcSqlQuery.countAll().from("st_user").execute();
  }

  private static long countAccessLevels() throws SQLException {
    return JdbcSqlQuery.countAll().from("st_accesslevel").execute();
  }

  private static boolean tableExists(String table) throws SQLException {
    return JdbcSqlQuery.countAll().from("information_schema.tables")
        .where("table_name = ?", table).execute() > 0;
  }

  private static String lastNameOfUser(int id) throws SQLException {
    return JdbcSqlQuery.select("lastName").from("st_user").where("id = ?", id)
        .executeUnique(row -> row.getString(1));
  }
}
