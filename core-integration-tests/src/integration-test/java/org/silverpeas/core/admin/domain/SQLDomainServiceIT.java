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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.domain.exception.*;
import org.silverpeas.core.admin.domain.model.Domain;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.MavenBuild;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.file.FileRepositoryManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery.countAll;

/**
 * @author lbertin
 */
@IntegrationTest
@ModifiesData(value = "sql-domain-service-dataset.sql", emptyDatabase = true)
class SQLDomainServiceIT {

  private static final String CREATED_DOMAIN = "3TestCrea";
  private static final String CONFLICTING_DOMAIN = "3TestFail";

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
