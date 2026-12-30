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
package org.silverpeas.core.admin.domain.driver.sqldriver;

import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.domain.model.Domain;
import org.silverpeas.core.admin.domain.repository.SQLDomainRepository;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.file.FileRepositoryManager;
import org.silverpeas.kernel.bundle.ResourceLocator;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery.insertInto;
import static org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery.select;

/**
 * Integration tests of the {@link SQLDriver} on the storage of a SQL domain created by
 * Silverpeas, that is to say with integrity constraints between its tables. The tables of the
 * domain are dropped with the restoration of the common data set.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData
class SQLDriverIT {

  private static final String DOMAIN_NAME = "4TestDrv";
  private static final String USER_TABLE = "Domain" + DOMAIN_NAME + "_User";
  private static final String GROUP_TABLE = "Domain" + DOMAIN_NAME + "_Group";
  private static final String GROUP_USER_TABLE = "Domain" + DOMAIN_NAME + "_Group_User_Rel";

  @Inject
  private SQLDomainRepository repository;

  private Path domainProperties;
  private SQLDriver driver;

  @BeforeEach
  void createDomainStorage() throws Exception {
    domainProperties = Path.of(FileRepositoryManager.getDomainPropertiesPath(DOMAIN_NAME));
    Files.createDirectories(domainProperties.getParent());
    Files.writeString(domainProperties, String.join("\n",
        "property.Number = 0",
        "database.SQLUserTableName = " + USER_TABLE,
        "database.SQLGroupTableName = " + GROUP_TABLE,
        "database.SQLUserGroupTableName = " + GROUP_USER_TABLE, ""));

    Domain domain = new Domain();
    domain.setName(DOMAIN_NAME);
    Transaction.performInOne(() -> {
      repository.createDomainStorage(domain);
      return null;
    });

    driver = new SQLDriver();
    driver.initFromProperties(
        ResourceLocator.getSettingBundle("org.silverpeas.domains.domain" + DOMAIN_NAME));
  }

  @AfterEach
  void deleteDomainProperties() throws Exception {
    Files.deleteIfExists(domainProperties);
  }

  @Test
  void deleteAGroupDeletesAlsoItsSubgroupsAndTheirMemberships() throws Exception {
    execute(insertInto(USER_TABLE).withInsertParam("id", 1).withInsertParam("login", "fnaudin"));
    execute(insertInto(GROUP_TABLE).withInsertParam("id", 1).withInsertParam("name", "Tontons"));
    execute(insertInto(GROUP_TABLE).withInsertParam("id", 2).withInsertParam("superGroupId", 1)
        .withInsertParam("name", "Flingueurs"));
    execute(insertInto(GROUP_TABLE).withInsertParam("id", 3).withInsertParam("superGroupId", 2)
        .withInsertParam("name", "Volfoni"));
    execute(insertInto(GROUP_TABLE).withInsertParam("id", 4).withInsertParam("name", "Barbouzes"));
    execute(insertInto(GROUP_USER_TABLE).withInsertParam("groupId", 1)
        .withInsertParam("userId", 1));
    execute(insertInto(GROUP_USER_TABLE).withInsertParam("groupId", 3)
        .withInsertParam("userId", 1));
    execute(insertInto(GROUP_USER_TABLE).withInsertParam("groupId", 4)
        .withInsertParam("userId", 1));

    Transaction.performInOne(() -> {
      driver.deleteGroup("1");
      return null;
    });

    assertThat(idsIn(GROUP_TABLE, "id"), contains(4));
    assertThat(idsIn(GROUP_USER_TABLE, "groupId"), contains(4));
    assertThat(idsIn(USER_TABLE, "id"), contains(1));
  }

  @Test
  void deleteAUserDeletesAlsoItsMemberships() throws Exception {
    execute(insertInto(USER_TABLE).withInsertParam("id", 1).withInsertParam("login", "fnaudin"));
    execute(insertInto(GROUP_TABLE).withInsertParam("id", 1).withInsertParam("name", "Tontons"));
    execute(insertInto(GROUP_USER_TABLE).withInsertParam("groupId", 1)
        .withInsertParam("userId", 1));

    Transaction.performInOne(() -> {
      driver.deleteUser("1");
      return null;
    });

    assertThat(idsIn(USER_TABLE, "id"), empty());
    assertThat(idsIn(GROUP_USER_TABLE, "userId"), empty());
    assertThat(idsIn(GROUP_TABLE, "id"), contains(1));
  }

  private static List<Integer> idsIn(final String table, final String column)
      throws SQLException {
    return select(column).from(table).orderBy(column).execute(r -> r.getInt(1));
  }

  private static void execute(final JdbcSqlQuery modification) {
    Transaction.performInOne(modification::execute);
  }
}
