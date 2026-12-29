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
package org.silverpeas.core.admin.domain;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.domain.exception.*;
import org.silverpeas.core.admin.domain.model.Domain;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.MavenBuild;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.core.util.file.FileRepositoryManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery.countAll;
import static org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery.insertInto;

/**
 * @author lbertin
 */
@IntegrationTest
@ModifiesData(value = "sql-domain-service-dataset.sql", emptyDatabase = true)
class SQLDomainServiceIT {

  private static final String CREATED_DOMAIN = "3TestCrea";
  private static final String CONFLICTING_DOMAIN = "3TestFail";
  private static final String CREATED_DOMAIN_TABLE = "Domain" + CREATED_DOMAIN;
  /**
   * The technical name of a SQL domain is at most 9 characters long (see
   * SQLDomainService#getTechnicalDomainName), so that the names of its tables and of their
   * constraints don't exceed the 30 characters allowed by some databases like Oracle.
   */
  private static final int MAX_IDENTIFIER_LENGTH = 30;

  @Inject
  @Named("sqlDomainService")
  private DomainService service;

  private Path expectedDomainPropertiesFile;
  private Path expectedDomainAuthenticationPropertiesFile;

  private Domain createDomain(String id, String name) {
    Domain newDomain = new Domain();
    newDomain.setId(id);
    newDomain.setName(name);
    newDomain.setDescription(null);
    newDomain.setAuthenticationServer(null);
    newDomain.setDriverClassName(null);
    newDomain.setPropFileName(null);
    newDomain.setSilverpeasServerURL("http://localhost:8000/silverpeas");
    return newDomain;
  }

  @BeforeEach
  void initTest() {
    Path expectedFiles = MavenBuild.getTestResourcesDirectory()
        .resolve(Path.of("org", "silverpeas", "core", "admin", "domain"));
    expectedDomainPropertiesFile = expectedFiles.resolve("expectedDomainPropertiesFile.properties");
    expectedDomainAuthenticationPropertiesFile =
        expectedFiles.resolve("expectedDomainAuthenticationPropertiesFile.properties");
  }

  /**
   * The descriptors of the domains are written in the configuration of the Silverpeas home shared
   * by all the tests: they are removed after each test.
   */
  @AfterEach
  void deleteDomainDescriptors() throws Exception {
    for (String domain : new String[]{CREATED_DOMAIN, CONFLICTING_DOMAIN}) {
      Files.deleteIfExists(Path.of(FileRepositoryManager.getDomainPropertiesPath(domain)));
      Files.deleteIfExists(
          Path.of(FileRepositoryManager.getDomainAuthenticationPropertiesPath(domain)));
    }
  }

  @Test
  void checkTechnicalDomainName() {
    SQLDomainService sqlDomainService = (SQLDomainService) service;
    for (int i = 0; i < 1001; i += 100) {
      String domainId = String.valueOf(i);
      Domain domain = createDomain(domainId, "éèëêöôõòïîìñüûùçàäãâ°");
      String technicalDomainName = sqlDomainService.getTechnicalDomainName(domain);
      assertTechnicalDomainName(technicalDomainName, domainId);
    }
    Domain domain = createDomain("0", "ïîìñüûùçàäãâ°éèëêöôõò");
    String technicalDomainName = sqlDomainService.getTechnicalDomainName(domain);
    assertThat(technicalDomainName, is("0iiinuuuc"));

    domain = createDomain("0", "àäãâ°éèëêöôõòïîìñüûùç");
    technicalDomainName = sqlDomainService.getTechnicalDomainName(domain);
    assertThat(technicalDomainName, is("0aaaaeeee"));

    domain =
        createDomain("0", " &~#\"'{([-|`_\\^@°)]}+=¨£$¤%*µ<>?,.;/:§!€");
    technicalDomainName = sqlDomainService.getTechnicalDomainName(domain);
    assertThat(technicalDomainName, is("0"));

    domain = createDomain("0", "x²");
    technicalDomainName = sqlDomainService.getTechnicalDomainName(domain);
    assertThat(technicalDomainName, is("0x2"));

    domain = createDomain("0", "X²AbCd");
    technicalDomainName = sqlDomainService.getTechnicalDomainName(domain);
    assertThat(technicalDomainName, is("0X2AbCd"));
  }

  /**
   * Common assertion method.
   */
  private void assertTechnicalDomainName(final String technicalDomainName, String domainId) {
    String expectedTechnicalDomainName = left(domainId + "eeeeooooiiinuuucaaaa"
    );
    assertThat(technicalDomainName, is(expectedTechnicalDomainName));
  }

  private static String left(final String str) {
    if (str == null) {
      return null;
    }
    if (str.length() <= 9) {
      return str;
    }
    return str.substring(0, 9);
  }

  @Test
  void createDomain() throws Exception {
    Domain domain = new Domain();
    domain.setName("TestCreation");

    // create domain
    String domainId = service.createDomain(domain);

    // Performs checks on id returned
    assertThat("domainId returned is NULL", domainId, is(notNullValue()));
    assertThat("domainId returned = -1", domainId, is(not("-1")));
    assertThat("domainId returned is empty", domainId, is(not("")));

    // Performs checks on generated properties files
    final String domainNameKey = CREATED_DOMAIN;
    String domainDescriptor = FileRepositoryManager.getDomainPropertiesPath(domainNameKey);
    Path domainPath = Path.of(domainDescriptor);
    assertThat(Files.exists(domainPath), is(true));
    assertThat(FileUtils.contentEquals(domainPath.toFile(), expectedDomainPropertiesFile.toFile()),
        is(true));

    String authDomainDescriptor =
        FileRepositoryManager.getDomainAuthenticationPropertiesPath(domainNameKey);
    Path authDomainPath = Path.of(authDomainDescriptor);
    assertThat(Files.exists(authDomainPath), is(true));
    assertThat(FileUtils
            .contentEquals(authDomainPath.toFile(),
                expectedDomainAuthenticationPropertiesFile.toFile()),
        is(true));

    // Performs checks on generated tables
    assertTables3TestCreaExists();
  }

  @Test
  void createDomainAlreadyInDB() {
    Domain domain = new Domain();
    domain.setName("Customers");
    assertThrows(NameAlreadyExistsInDatabaseException.class, () -> service.createDomain(domain));
  }

  @Test
  void createDomainWithPropertiesNameConflictsOnDomainProperties() throws Exception {
    Domain domain = new Domain();
    domain.setName("TestFail");

    Path domainPath = Path.of(FileRepositoryManager.getDomainPropertiesPath(CONFLICTING_DOMAIN));
    FileUtils.touch(domainPath.toFile());
    assertThrows(DomainPropertiesAlreadyExistsException.class,
        () -> service.createDomain(domain));
  }

  @Test
  void createDomainWithPropertiesNameConflictsOnAutDomainProperties() throws Exception {
    Domain domain = new Domain();
    domain.setName("TestFail");

    Path domainPath = Path.of(FileRepositoryManager.getDomainAuthenticationPropertiesPath(
        CONFLICTING_DOMAIN));
    FileUtils.touch(domainPath.toFile());
    assertThrows(DomainAuthenticationPropertiesAlreadyExistsException.class,
        () -> service.createDomain(domain));
  }

  @Test
  void createdDomainStorageHasSameIntegrityConstraintsAsTheDefaultDomain() throws Exception {
    createTestDomain();

    assertThat(constraintsOf(CREATED_DOMAIN_TABLE + "_User"), containsInAnyOrder(
        constraint("PK_" + CREATED_DOMAIN_TABLE + "_User", "PRIMARY KEY"),
        constraint("UN_" + CREATED_DOMAIN_TABLE + "_User_1", "UNIQUE")));
    assertThat(constraintsOf(CREATED_DOMAIN_TABLE + "_Group"), containsInAnyOrder(
        constraint("PK_" + CREATED_DOMAIN_TABLE + "_Group", "PRIMARY KEY"),
        constraint("UN_" + CREATED_DOMAIN_TABLE + "_Group_1", "UNIQUE"),
        constraint("FK_" + CREATED_DOMAIN_TABLE + "_Group_1", "FOREIGN KEY")));
    assertThat(constraintsOf(CREATED_DOMAIN_TABLE + "_Group_User_Rel"), containsInAnyOrder(
        constraint("PK_" + CREATED_DOMAIN_TABLE + "_GroupUser", "PRIMARY KEY"),
        constraint("FK_" + CREATED_DOMAIN_TABLE + "_GroupUser_1", "FOREIGN KEY"),
        constraint("FK_" + CREATED_DOMAIN_TABLE + "_GroupUser_2", "FOREIGN KEY")));
  }

  @Test
  void constraintNamesDoNotExceedTheMaxLengthOfIdentifiersInOracle() throws Exception {
    createTestDomain();

    List<String> constraints = new ArrayList<>();
    constraints.addAll(constraintsOf(CREATED_DOMAIN_TABLE + "_User"));
    constraints.addAll(constraintsOf(CREATED_DOMAIN_TABLE + "_Group"));
    constraints.addAll(constraintsOf(CREATED_DOMAIN_TABLE + "_Group_User_Rel"));
    assertThat(constraints, hasSize(8));
    constraints.forEach(c -> assertThat(c, c.substring(0, c.indexOf(' ')).length(),
        lessThanOrEqualTo(MAX_IDENTIFIER_LENGTH)));
  }

  @Test
  void createdDomainStorageRejectsInconsistentData() throws Exception {
    createTestDomain();
    String userTable = CREATED_DOMAIN_TABLE + "_User";
    String groupTable = CREATED_DOMAIN_TABLE + "_Group";
    String relTable = CREATED_DOMAIN_TABLE + "_Group_User_Rel";
    execute(insertInto(userTable).withInsertParam("id", 1).withInsertParam("login", "fnaudin"));
    execute(insertInto(groupTable).withInsertParam("id", 1).withInsertParam("name", "Tontons"));
    execute(insertInto(relTable).withInsertParam("groupId", 1).withInsertParam("userId", 1));

    // same id
    assertRejected(insertInto(userTable).withInsertParam("id", 1)
        .withInsertParam("login", "mvolfoni"));
    // same login
    assertRejected(insertInto(userTable).withInsertParam("id", 2)
        .withInsertParam("login", "fnaudin"));
    // same id
    assertRejected(insertInto(groupTable).withInsertParam("id", 1)
        .withInsertParam("name", "Flingueurs"));
    // unknown parent group
    assertRejected(insertInto(groupTable).withInsertParam("id", 2)
        .withInsertParam("superGroupId", 3).withInsertParam("name", "Flingueurs"));
    // same name in the same parent group
    execute(insertInto(groupTable).withInsertParam("id", 2).withInsertParam("superGroupId", 1)
        .withInsertParam("name", "Flingueurs"));
    assertRejected(insertInto(groupTable).withInsertParam("id", 3)
        .withInsertParam("superGroupId", 1).withInsertParam("name", "Flingueurs"));
    // same membership
    assertRejected(insertInto(relTable).withInsertParam("groupId", 1)
        .withInsertParam("userId", 1));
    // unknown group
    assertRejected(insertInto(relTable).withInsertParam("groupId", 5)
        .withInsertParam("userId", 1));
    // unknown user
    assertRejected(insertInto(relTable).withInsertParam("groupId", 1)
        .withInsertParam("userId", 5));
  }

  @Test
  void deleteDomain() throws Exception {
    // the synchronization of the domains is initialized at the start of Silverpeas (see
    // AdminInitialize), not run by the tests as it schedules jobs: the restoration of the data
    // after the test removes them
    ServiceProvider.getService(Administration.class).initSynchronization();
    Domain domain = createTestDomain();

    String domainId = service.deleteDomain(domain);

    assertThat(domainId, is("3"));
    assertThat(countAll().from("st_domain").where("id = ?", 3).execute(), is(0L));
    assertThat(countAll().from("INFORMATION_SCHEMA.TABLES")
        .where("lower(TABLE_NAME) like lower(?)", CREATED_DOMAIN_TABLE + "%").execute(), is(0L));
    assertThat(Files.exists(Path.of(FileRepositoryManager.getDomainPropertiesPath(CREATED_DOMAIN))),
        is(false));
    assertThat(Files.exists(
            Path.of(FileRepositoryManager.getDomainAuthenticationPropertiesPath(CREATED_DOMAIN))),
        is(false));
  }

  private Domain createTestDomain() throws Exception {
    Domain domain = new Domain();
    domain.setName("TestCreation");
    service.createDomain(domain);
    return domain;
  }

  private static String constraint(final String name, final String type) {
    return name.toUpperCase() + " " + type;
  }

  private static List<String> constraintsOf(final String tableName) throws SQLException {
    return JdbcSqlQuery.select("CONSTRAINT_NAME, CONSTRAINT_TYPE")
        .from("INFORMATION_SCHEMA.TABLE_CONSTRAINTS")
        .where("lower(TABLE_NAME) = lower(?)", tableName)
        .execute(r -> r.getString(1).toUpperCase() + " " + r.getString(2));
  }

  private static void assertRejected(final JdbcSqlQuery insertion) {
    Exception e = assertThrows(Exception.class, () -> execute(insertion),
        "The insertion should be rejected by an integrity constraint");
    assertThat(ExceptionUtils.indexOfType(e, SQLException.class), greaterThanOrEqualTo(0));
  }

  private static void execute(final JdbcSqlQuery modification) {
    Transaction.performInOne(modification::execute);
  }

  private void assertTables3TestCreaExists() throws SQLException {
    boolean userTableFound = countAll().from("INFORMATION_SCHEMA.TABLES")
        .where("lower(TABLE_NAME) = lower(?)", "domain" + CREATED_DOMAIN + "_User").execute() == 1;
    boolean groupTableFound = countAll().from("INFORMATION_SCHEMA.TABLES")
        .where("lower(TABLE_NAME) = lower(?)", "domain" + CREATED_DOMAIN + "_Group").execute() == 1;
    boolean groupUserRelTableFound = countAll().from("INFORMATION_SCHEMA.TABLES")
        .where("lower(TABLE_NAME) = lower(?)", "domain" + CREATED_DOMAIN + "_Group_User_Rel")
        .execute() == 1;

    // Performs checks
    assertThat("User table has not been created", userTableFound, is(true));
    assertThat("Group table has not been created", groupTableFound, is(true));
    assertThat("Group_User_Rel table has not been created", groupUserRelTableFound, is(true));
  }
}
