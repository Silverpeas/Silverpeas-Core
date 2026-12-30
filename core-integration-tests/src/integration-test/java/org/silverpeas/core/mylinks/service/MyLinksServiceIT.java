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
package org.silverpeas.core.mylinks.service;

import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.mylinks.MyLinksRuntimeException;
import org.silverpeas.core.mylinks.model.CategoryDetail;
import org.silverpeas.core.mylinks.model.LinkDetail;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests on the management of the links of the users and of their categories by the
 * {@link MyLinksService}, down to their persistence.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("mylinks-dataset.sql")
class MyLinksServiceIT {

  private static final String HETFIELD = "2";
  private static final String HAMMETT = "3";
  private static final String HOMER = "4";
  private static final List<String> INITIAL_COUPLES =
      List.of("1001/1002", "1001/1004", "1003/1012", "1003/1015", "1004/1014", "1010/1021",
          "1013/1022", "1025/1023", "1025/1024");

  @Inject
  private MyLinksService service;

  @Test
  void getTheCategoriesOfAUserSortedByTheirPositionThenByTheirCreation() {
    assertEquals(List.of(1013, 1010, 1025), categoryIdsOf(service.getAllCategoriesByUser(HOMER)));
    assertEquals(List.of(1004, 1003), categoryIdsOf(service.getAllCategoriesByUser(HAMMETT)));
    assertEquals(List.of(1001), categoryIdsOf(service.getAllCategoriesByUser(HETFIELD)));
    assertTrue(service.getAllCategoriesByUser("1000").isEmpty());
  }

  @Test
  void getACategory() {
    CategoryDetail category = service.getCategory("1025");
    assertEquals(1025, category.getId());
    assertEquals("catName5", category.getName());
    assertEquals("catDesc25", category.getDescription());
    assertEquals(HOMER, category.getUserId());
    assertTrue(category.hasPosition());
    assertEquals(2, category.getPosition());

    category = service.getCategory("1001");
    assertNull(category.getDescription());
    assertFalse(category.hasPosition());
    assertEquals(0, category.getPosition());
  }

  @Test
  void createACategoryAlwaysWithoutPosition() {
    CategoryDetail category = new CategoryDetail();
    category.setName("new name");
    category.setDescription("new description");
    category.setUserId(HOMER);
    category.setPosition(56);
    category.setHasPosition(true);

    CategoryDetail created = service.createCategory(category);
    assertEquals(1026, created.getId());
    assertFalse(created.hasPosition());

    CategoryDetail actual = service.getCategory("1026");
    assertEquals("new name", actual.getName());
    assertEquals("new description", actual.getDescription());
    assertEquals(HOMER, actual.getUserId());
    assertFalse(actual.hasPosition());
    assertEquals(0, actual.getPosition());
    assertEquals(List.of(1026, 1013, 1010, 1025),
        categoryIdsOf(service.getAllCategoriesByUser(HOMER)));
  }

  @Test
  void updateThePositionOfACategory() {
    CategoryDetail category = service.getCategory("1025");
    category.setPosition(26);
    service.updateCategory(category);

    CategoryDetail actual = service.getCategory("1025");
    assertTrue(actual.hasPosition());
    assertEquals(26, actual.getPosition());
    assertEquals(HOMER, actual.getUserId());
  }

  @Test
  void positionACategoryWithoutPosition() {
    CategoryDetail category = service.getCategory("1001");
    category.setHasPosition(true);
    category.setPosition(26);
    service.updateCategory(category);

    CategoryDetail actual = service.getCategory("1001");
    assertTrue(actual.hasPosition());
    assertEquals(26, actual.getPosition());
    assertEquals(HETFIELD, actual.getUserId());
  }

  @Test
  void deleteCategoriesKeepsTheirLinks() throws SQLException {
    service.deleteCategories(new String[]{"1010", "1013"});

    assertEquals(List.of(1025), categoryIdsOf(service.getAllCategoriesByUser(HOMER)));
    assertEquals(List.of("1001/1002", "1001/1004", "1003/1012", "1003/1015", "1004/1014",
        "1025/1023", "1025/1024"), couples());
    assertNull(service.getLink("1021").getCategory());
    assertNull(service.getLink("1022").getCategory());
  }

  @Test
  void getThePersonalLinksOfAUserSortedByTheirCategoryThenByTheirPosition() {
    assertEquals(List.of(1001, 1005, 1003, 1004, 1002),
        linkIdsOf(service.getAllLinksByUser(HETFIELD)));
    assertEquals(List.of(1013, 1011, 1014, 1015, 1012),
        linkIdsOf(service.getAllLinksByUser(HAMMETT)));
    assertEquals(List.of(1025, 1022, 1021, 1024, 1023),
        linkIdsOf(service.getAllLinksByUser(HOMER)));
    assertTrue(service.getAllLinksByUser("1000").isEmpty());
  }

  @Test
  void thePersonalLinksOfAUserComeWithTheirCategory() {
    List<LinkDetail> links = service.getAllLinksByUser(HETFIELD);
    links.forEach(l -> {
      if (l.getLinkId() == 1002 || l.getLinkId() == 1004) {
        assertEquals(1001, l.getCategory().getId());
      } else {
        assertNull(l.getCategory());
      }
    });
  }

  @Test
  void getTheLinksAboutAComponentInstance() {
    assertEquals(List.of(1031, 1030), linkIdsOf(service.getAllLinksByInstance("kmelia1000")));
    assertEquals(List.of(1032), linkIdsOf(service.getAllLinksByInstance("kmelia1001")));
    assertTrue(service.getAllLinksByInstance("kmelia1002").isEmpty());
  }

  @Test
  void getTheLinksAboutAnObjectOfAComponentInstance() {
    assertEquals(List.of(1031), linkIdsOf(service.getAllLinksByObject("kmelia1000", "100")));
    assertEquals(List.of(1032), linkIdsOf(service.getAllLinksByObject("kmelia1001", "100")));
    assertTrue(service.getAllLinksByObject("kmelia1000", "101").isEmpty());
  }

  @Test
  void getALink() {
    LinkDetail link = service.getLink("1002");
    assertEquals(1002, link.getLinkId());
    assertEquals("name2", link.getName());
    assertEquals("name2Url", link.getUrl());
    assertEquals(HETFIELD, link.getUserId());
    assertFalse(link.isVisible());
    assertFalse(link.isPopup());
    assertTrue(link.hasPosition());
    assertEquals(3, link.getPosition());
    assertEquals(1001, link.getCategory().getId());

    link = service.getLink("1031");
    assertEquals("kmelia1000", link.getInstanceId());
    assertEquals("100", link.getObjectId());
    assertFalse(link.hasPosition());
    assertNull(link.getCategory());
  }

  @Test
  void createALinkAlwaysWithoutPosition() {
    LinkDetail created = service.createLink(newLink(HAMMETT));
    assertEquals(1033, created.getLinkId());
    assertFalse(created.hasPosition());

    LinkDetail actual = service.getLink("1033");
    assertEquals("new name", actual.getName());
    assertEquals("new description", actual.getDescription());
    assertEquals("new url", actual.getUrl());
    assertEquals(HAMMETT, actual.getUserId());
    assertTrue(actual.isVisible());
    assertTrue(actual.isPopup());
    assertFalse(actual.hasPosition());
    assertEquals(0, actual.getPosition());
    assertNull(actual.getCategory());
    assertTrue(linkIdsOf(service.getAllLinksByUser(HAMMETT)).contains(1033));
  }

  @Test
  void createALinkInACategory() throws SQLException {
    LinkDetail link = newLink(HAMMETT);
    link.setCategory(service.getCategory("1003"));
    service.createLink(link);

    assertEquals(1003, service.getLink("1033").getCategory().getId());
    assertTrue(couples().contains("1003/1033"));
  }

  @Test
  void createALinkInACategoryOfAnotherUserIsRolledBack() throws SQLException {
    LinkDetail link = newLink(HAMMETT);
    link.setCategory(service.getCategory("1010"));
    assertThrows(MyLinksRuntimeException.class, () -> service.createLink(link));

    assertNull(service.getLink("1033"));
    assertEquals(INITIAL_COUPLES, couples());
  }

  @Test
  void updateThePositionOfALink() {
    LinkDetail link = service.getLink("1004");
    link.setPosition(26);
    service.updateLink(link);

    LinkDetail actual = service.getLink("1004");
    assertTrue(actual.hasPosition());
    assertEquals(26, actual.getPosition());
    assertEquals(1001, actual.getCategory().getId());
  }

  @Test
  void positionALinkWithoutPosition() {
    LinkDetail link = service.getLink("1014");
    assertFalse(link.hasPosition());
    link.setHasPosition(true);
    link.setPosition(26);
    service.updateLink(link);

    LinkDetail actual = service.getLink("1014");
    assertTrue(actual.hasPosition());
    assertEquals(26, actual.getPosition());
  }

  @Test
  void moveALinkToAnotherCategory() throws SQLException {
    LinkDetail link = service.getLink("1012");
    link.setCategory(service.getCategory("1004"));
    service.updateLink(link);

    assertEquals(1004, service.getLink("1012").getCategory().getId());
    assertEquals(List.of("1001/1002", "1001/1004", "1003/1015", "1004/1012", "1004/1014",
        "1010/1021", "1013/1022", "1025/1023", "1025/1024"), couples());
  }

  @Test
  void removeALinkFromItsCategory() throws SQLException {
    LinkDetail link = service.getLink("1015");
    link.setCategory(null);
    service.updateLink(link);

    assertNull(service.getLink("1015").getCategory());
    assertEquals(List.of("1001/1002", "1001/1004", "1003/1012", "1004/1014", "1010/1021",
        "1013/1022", "1025/1023", "1025/1024"), couples());
    assertEquals(List.of(1004, 1003), categoryIdsOf(service.getAllCategoriesByUser(HAMMETT)));
  }

  @Test
  void deleteLinks() throws SQLException {
    service.deleteLinks(new String[]{"1004", "1005"});

    assertEquals(List.of(1001, 1003, 1002), linkIdsOf(service.getAllLinksByUser(HETFIELD)));
    assertEquals(List.of("1001/1002", "1003/1012", "1003/1015", "1004/1014", "1010/1021",
        "1013/1022", "1025/1023", "1025/1024"), couples());
    assertEquals(List.of(1001), categoryIdsOf(service.getAllCategoriesByUser(HETFIELD)));
  }

  @Test
  void deleteTheDataOfAUser() throws SQLException {
    service.deleteUserData(HAMMETT);

    assertTrue(service.getAllLinksByUser(HAMMETT).isEmpty());
    assertTrue(service.getAllCategoriesByUser(HAMMETT).isEmpty());
    assertEquals(List.of("1001/1002", "1001/1004", "1010/1021", "1013/1022", "1025/1023",
        "1025/1024"), couples());
    assertEquals(5, service.getAllLinksByUser(HETFIELD).size());
    assertEquals(5, service.getAllLinksByUser(HOMER).size());
  }

  @Test
  void deleteTheDataOfAUserKeepsItsLinksAboutComponentInstances() {
    service.deleteUserData(HETFIELD);

    assertTrue(service.getAllLinksByUser(HETFIELD).isEmpty());
    assertTrue(service.getAllCategoriesByUser(HETFIELD).isEmpty());
    assertEquals(List.of(1031, 1030), linkIdsOf(service.getAllLinksByInstance("kmelia1000")));
    assertEquals(List.of(1032), linkIdsOf(service.getAllLinksByInstance("kmelia1001")));
  }

  private static LinkDetail newLink(final String userId) {
    LinkDetail link = new LinkDetail("new name", "new description", "new url", true, true);
    link.setUserId(userId);
    link.setPosition(56);
    link.setHasPosition(true);
    return link;
  }

  private static List<Integer> categoryIdsOf(final List<CategoryDetail> categories) {
    return categories.stream().map(CategoryDetail::getId).toList();
  }

  private static List<Integer> linkIdsOf(final List<LinkDetail> links) {
    return links.stream().map(LinkDetail::getLinkId).toList();
  }

  private static List<String> couples() throws SQLException {
    return JdbcSqlQuery.select("catId, linkId")
        .from("SB_MyLinks_LinkCat")
        .orderBy("catId, linkId")
        .execute(r -> r.getInt(1) + "/" + r.getInt(2));
  }
}
