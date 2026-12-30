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
package org.silverpeas.core.node.service;

import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.component.ComponentInstanceDeletion;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * @author Yohann Chastagnier
 */
@IntegrationTest
@ModifiesData("node-component-instance-deletion-dataset.sql")
class ComponentInstanceNodeDeletionIT {

  @Inject
  private NodeService nodeServiceByInjection;

  private ComponentInstanceDeletion nodeService;

  @BeforeEach
  void setup() {
    nodeService = ServiceProvider.getService(DefaultNodeService.class);
    assertThat(nodeService, sameInstance(nodeServiceByInjection));
  }

  @Test
  void verifyingSqlTestData() throws Exception {
    assertThat("Nodes", getNodes(),
        contains("kmelia382 | 0 | -1 | /", "kmelia382 | 1 | 0 | /0/", "kmelia382 | 2 | 0 | /0/",
            "kmelia382 | 11306 | 0 | /0/", "kmelia383 | 0 | -1 | /", "kmelia383 | 1 | 0 | /0/",
            "kmelia383 | 2 | 0 | /0/", "kmelia383 | 11308 | 0 | /0/",
            "kmelia383 | 11309 | 11308 | /0/11308/", "kmelia384 | 0 | -1 | /",
            "kmelia384 | 1 | 0 | /0/", "kmelia384 | 2 | 0 | /0/"));

    assertThat("Node translations", getNodeTranslations(),
        contains("11 | 11306 | en", "12 | 11306 | de", "13 | 11308 | en", "14 | 11309 | en"));
  }

  @Test
  void deleteKmelia382() throws Exception {
    nodeService.delete("kmelia382");

    assertThat("Nodes", getNodes(),
        contains("kmelia383 | 0 | -1 | /", "kmelia383 | 1 | 0 | /0/", "kmelia383 | 2 | 0 | /0/",
            "kmelia383 | 11308 | 0 | /0/", "kmelia383 | 11309 | 11308 | /0/11308/",
            "kmelia384 | 0 | -1 | /", "kmelia384 | 1 | 0 | /0/", "kmelia384 | 2 | 0 | /0/"));

    assertThat("Node translations", getNodeTranslations(),
        contains("13 | 11308 | en", "14 | 11309 | en"));
  }

  @Test
  void deleteKmelia382ButSimulatingRollback() throws Exception {
    boolean rollback = false;
    try {
      Transaction.performInOne(() -> {
        nodeService.delete("kmelia382");
        throw new NullPointerException("Rollback simulation");
      });
    } catch (Exception e) {
      if (e.getCause().getMessage().equals("Rollback simulation")) {
        rollback = true;
      }
    }
    assertThat(rollback, is(true));
    verifyingSqlTestData();
  }

  @Test
  void deleteKmelia383() throws Exception {
    nodeService.delete("kmelia383");

    assertThat("Nodes", getNodes(),
        contains("kmelia382 | 0 | -1 | /", "kmelia382 | 1 | 0 | /0/", "kmelia382 | 2 | 0 | /0/",
            "kmelia382 | 11306 | 0 | /0/", "kmelia384 | 0 | -1 | /", "kmelia384 | 1 | 0 | /0/",
            "kmelia384 | 2 | 0 | /0/"));

    assertThat("Node translations", getNodeTranslations(),
        contains("11 | 11306 | en", "12 | 11306 | de"));
  }

  @Test
  void deleteKmelia384() throws Exception {
    nodeService.delete("kmelia384");

    assertThat("Nodes", getNodes(),
        contains("kmelia382 | 0 | -1 | /", "kmelia382 | 1 | 0 | /0/", "kmelia382 | 2 | 0 | /0/",
            "kmelia382 | 11306 | 0 | /0/", "kmelia383 | 0 | -1 | /", "kmelia383 | 1 | 0 | /0/",
            "kmelia383 | 2 | 0 | /0/", "kmelia383 | 11308 | 0 | /0/",
            "kmelia383 | 11309 | 11308 | /0/11308/"));

    assertThat("Node translations", getNodeTranslations(),
        contains("11 | 11306 | en", "12 | 11306 | de", "13 | 11308 | en", "14 | 11309 | en"));
  }

  /**
   * Returns the list of nodes (sb_node_node table).
   * @return list of strings which the schema is:
   * [instanceid]-[nodeid]-[nodefatherid]-[nodepath]
   * @throws Exception if an error occurs
   */
  private List<String> getNodes() throws Exception {
    return JdbcSqlQuery.select("instanceid,nodeid,nodefatherid,nodepath from sb_node_node")
        .addSqlPart("order by instanceid, nodeid")
        .execute(row -> row.getString(1) + " | " + row.getInt(2) + " | " + row.getInt(3) + " | " +
            row.getString(4));
  }

  /**
   * Returns the list of node translations (sb_node_nodei18n table).
   * @return list of strings which the schema is: [id]-[pubid]-[lang]
   * @throws Exception if an error occurs
   */
  private List<String> getNodeTranslations() throws Exception {
    return JdbcSqlQuery.select("id, nodeid, lang from sb_node_nodei18n")
        .addSqlPart("order by nodeid, id")
        .execute(row -> row.getInt(1) + " | " + row.getInt(2) + " | " + row.getString(3));
  }
}