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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.node.dao.NodeDAO;
import org.silverpeas.core.node.model.NodeDetail;
import org.silverpeas.core.node.model.NodePK;
import org.silverpeas.core.persistence.jdbc.DBUtil;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.DateUtil;
import org.silverpeas.core.util.ServiceProvider;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests on the nodes of the component instances (the folders, the themes, ...), from
 * the service down to their persistence.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("node-service-dataset.sql")
class NodeServiceIT {

  private static final String INSTANCE_ID = "kmelia1000";
  private static final String OTHER_INSTANCE_ID = "kmelia1001";
  private static final String THEME_ID = "1003";
  private static final String SUB_THEME_ID = "1004";

  private NodeService service;

  @BeforeEach
  void getTheService() throws SQLException {
    service = NodeService.get();
    // the DAO keeps in memory the tree of the nodes of each component instance: the tree of a
    // previous test would survive the restoration of the data, done behind the back of Silverpeas
    NodeDAO dao = ServiceProvider.getService(NodeDAO.class);
    try (Connection connection = DBUtil.openConnection()) {
      dao.unvalidateTree(connection, node("0"));
      dao.unvalidateTree(connection, new NodePK("0", OTHER_INSTANCE_ID));
    }
  }

  @Test
  void getTheTreeOfTheNodesOfAComponentInstance() {
    List<NodeDetail> tree = service.getTree(node(THEME_ID));

    assertThat(idsOf(tree), contains("0", "2", "1", THEME_ID, SUB_THEME_ID));
    NodeDetail root = tree.get(0);
    assertThat(root.getName(), is("Accueil"));
    assertThat(root.getDescription(), is("La Racine"));
    assertThat(DateUtil.date2SQLDate(root.getCreationDate()), is("2008/04/23"));
    assertThat(root.getCreatorId(), is("0"));
    assertThat(root.getStatus(), is("Visible"));
    assertThat(root.getLevel(), is(1));
    assertThat(root.getFatherPK().getId(), is("-1"));
    assertThat(root.getPath(), is("/"));
    assertThat(root.getNodeType(), is(NodeDetail.DEFAULT_NODE_TYPE));
    assertThat(root.haveRights(), is(false));
    NodeDetail subTheme = tree.get(4);
    assertThat(subTheme.getName(), is("Sous Theme de Test"));
    assertThat(subTheme.getLevel(), is(3));
    assertThat(subTheme.getFatherPK().getId(), is(THEME_ID));
    assertThat(subTheme.getPath(), is("/0/1003/"));
    assertThat(subTheme.getOrder(), is(1));
  }

  @Test
  void getAHeader() {
    NodeDetail header = service.getHeader(node("2"));

    assertThat(header.getNodePK(), is(node("2")));
    assertThat(header.getName(), is("Déclassées"));
    assertThat(header.getStatus(), is("Invisible"));
    assertThat(header.getOrder(), is(1));
    assertThat(header.getChildrenDetails(), nullValue());
  }

  @Test
  void getTheDetailOfANodeWithItsChildrenAndItsTranslations() {
    NodeDetail detail = service.getDetail(node(THEME_ID));

    assertThat(detail.getName(), is("Theme de Test"));
    assertThat(idsOf(detail.getChildrenDetails()), contains(SUB_THEME_ID));
    assertThat(detail.getTranslation("en").getName(), is("Test theme"));
    assertThat(detail.getTranslation("fr").getName(), is("Theme de Test"));
  }

  @Test
  void getTheChildrenOfANode() {
    assertThat(idsOf(service.getChildrenDetails(node("0"))),
        containsInAnyOrder("1", "2", THEME_ID));
    assertThat(service.getChildrenPKs(node("0")),
        containsInAnyOrder(node("1"), node("2"), node(THEME_ID)));
    assertThat(service.getChildrenPKs(node(THEME_ID)), contains(node(SUB_THEME_ID)));
    assertThat(service.getChildrenPKs(node(SUB_THEME_ID)), empty());
  }

  @Test
  void getTheDescendantsOfANode() {
    assertThat(service.getDescendantPKs(node("0")),
        contains(node("1"), node("2"), node(THEME_ID), node(SUB_THEME_ID)));
    assertThat(service.getDescendantPKs(node(THEME_ID)), contains(node(SUB_THEME_ID)));
    assertThat(idsOf(service.getDescendantDetails(node("0"))),
        containsInAnyOrder("1", "2", THEME_ID, SUB_THEME_ID));
    assertThat(idsOf(service.getDescendantDetails(service.getHeader(node(THEME_ID)))),
        contains(SUB_THEME_ID));
  }

  @Test
  void getTheNodesOfALevel() {
    assertThat(idsOf(service.getHeadersByLevel(node("0"), 1)), contains("0"));
    assertThat(idsOf(service.getHeadersByLevel(node("0"), 2)),
        containsInAnyOrder("1", "2", THEME_ID));
    assertThat(idsOf(service.getHeadersByLevel(node("0"), 3)), contains(SUB_THEME_ID));
  }

  @Test
  void getThePathOfANodeFromItUpToTheRoot() {
    assertThat(idsOf(service.getPath(node(THEME_ID))), contains(THEME_ID, "0"));
    assertThat(idsOf(service.getPath(node(SUB_THEME_ID))), contains(SUB_THEME_ID, THEME_ID, "0"));
  }

  @Test
  void aNameIsAlreadyTakenOnlyAtTheSameLevelOfTheSameComponentInstance() {
    assertThat(service.isSameNameSameLevelOnCreation(newNode(INSTANCE_ID, "Corbeille", 2)),
        is(true));
    assertThat(service.isSameNameSameLevelOnCreation(newNode(INSTANCE_ID, "Corbeille", 3)),
        is(false));
    assertThat(service.isSameNameSameLevelOnCreation(newNode(INSTANCE_ID, "Poubelle", 2)),
        is(false));
    assertThat(service.isSameNameSameLevelOnCreation(newNode("kmelia1002", "Corbeille", 2)),
        is(false));
  }

  @Test
  void aNodeKeepsItsOwnNameOnUpdate() {
    NodeDetail bin = service.getHeader(node("1"));
    assertThat(service.isSameNameSameLevelOnUpdate(bin), is(false));

    NodeDetail unclassified = service.getHeader(node("2"));
    unclassified.setName("Corbeille");
    assertThat(service.isSameNameSameLevelOnUpdate(unclassified), is(true));
  }

  @Test
  void createANodeAtTheEndOfItsBrothers() throws SQLException {
    NodeDetail theme = newNode(INSTANCE_ID, "Nouveau theme", 0);
    theme.setDescription("Un nouveau theme");
    theme.setCreatorId("2");
    theme.setFatherPK(node("0"));

    NodeDetail created = service.createNode(theme, service.getHeader(node("0")));

    assertThat(Integer.parseInt(created.getId()), greaterThan(1004));
    assertThat(created.getPath(), is("/0/"));
    assertThat(created.getLevel(), is(2));
    assertThat(created.getOrder(), is(4));
    assertThat(storedNameOf(created.getNodePK()), is("Nouveau theme"));
    assertThat(idsOf(service.getTree(node("0"))), hasItem(created.getId()));
  }

  @Test
  void updateANode() throws SQLException {
    NodeDetail theme = service.getHeader(node(THEME_ID));
    theme.setName("Theme renommé");
    theme.setDescription("Une autre description");

    service.setDetail(theme);

    assertThat(storedNameOf(node(THEME_ID)), is("Theme renommé"));
    NodeDetail updated = service.getHeader(node(THEME_ID));
    assertThat(updated.getDescription(), is("Une autre description"));
    assertThat(service.getTree(node("0")).get(3).getName(), is("Theme renommé"));
  }

  @Test
  void moveANodeUnderAnother() {
    service.moveNode(node(SUB_THEME_ID), node("0"));

    NodeDetail moved = service.getHeader(node(SUB_THEME_ID));
    assertThat(moved.getFatherPK().getId(), is("0"));
    assertThat(moved.getPath(), is("/0/"));
    assertThat(moved.getLevel(), is(2));
    assertThat(service.getChildrenPKs(node(THEME_ID)), empty());
    assertThat(service.getTree(node("0")).get(4).getPath(), is("/0/"));
  }

  @Test
  void deleteANodeWithItsDescendants() throws SQLException {
    service.deleteNode(node(THEME_ID));

    assertThat(storedNodesOf(INSTANCE_ID), contains("0", "1", "2"));
    assertThat(storedNodesOf(OTHER_INSTANCE_ID), contains("0", "1", "2"));
  }

  @Test
  void sortingTheNodesOfAComponentInstanceOrdersThem() throws SQLException {
    service.sortNodes(nodes(INSTANCE_ID, "2", "1"));

    assertThat(orderNumbersOf(INSTANCE_ID, "2", "1"), contains(0, 1));
  }

  @Test
  void sortingTheNodesOfAComponentInstanceLeavesTheOtherInstancesUntouched()
      throws SQLException {
    service.sortNodes(nodes(INSTANCE_ID, "2", "1"));

    assertThat(orderNumbersOf(OTHER_INSTANCE_ID, "1", "2"), contains(7, 8));
  }

  @Test
  void sortingTheNodesOfAnotherComponentInstanceChangesNothing() throws SQLException {
    service.sortNodes(nodes(OTHER_INSTANCE_ID, "2", "1"));

    assertThat(orderNumbersOf(INSTANCE_ID, "1", "2"), contains(2, 1));
  }

  @Test
  void theTreeOfTheNodesFollowsTheirSorting() {
    assertThat(idsOf(service.getTree(node("0"))), contains("0", "2", "1", THEME_ID,
        SUB_THEME_ID));

    service.sortNodes(nodes(INSTANCE_ID, THEME_ID, "1", "2"));

    assertThat(idsOf(service.getTree(node("0"))), contains("0", THEME_ID, "1", "2",
        SUB_THEME_ID));
  }

  private static NodePK node(String id) {
    return new NodePK(id, INSTANCE_ID);
  }

  private static List<NodePK> nodes(String instanceId, String... ids) {
    return Arrays.stream(ids).map(id -> new NodePK(id, instanceId)).toList();
  }

  private static NodeDetail newNode(String instanceId, String name, int level) {
    NodeDetail node = new NodeDetail();
    node.setNodePK(new NodePK(null, instanceId));
    node.setName(name);
    node.setLevel(level);
    return node;
  }

  private static List<String> idsOf(Collection<NodeDetail> nodes) {
    return nodes.stream().map(NodeDetail::getId).toList();
  }

  private static String storedNameOf(NodePK pk) throws SQLException {
    return JdbcSqlQuery.select("nodeName")
        .from("sb_node_node")
        .where("nodeId = ?", Integer.parseInt(pk.getId()))
        .and("instanceId = ?", pk.getInstanceId())
        .executeUnique(r -> r.getString(1));
  }

  private static List<String> storedNodesOf(String instanceId) throws SQLException {
    return JdbcSqlQuery.select("nodeId")
        .from("sb_node_node")
        .where("instanceId = ?", instanceId)
        .orderBy("nodeId")
        .execute(r -> r.getString(1));
  }

  private static List<Integer> orderNumbersOf(String instanceId, String... ids)
      throws SQLException {
    List<Integer> orders = new ArrayList<>();
    for (String id : ids) {
      orders.add(JdbcSqlQuery.select("orderNumber")
          .from("sb_node_node")
          .where("nodeId = ?", Integer.parseInt(id))
          .and("instanceId = ?", instanceId)
          .executeUnique(r -> r.getInt(1)));
    }
    return orders;
  }
}
