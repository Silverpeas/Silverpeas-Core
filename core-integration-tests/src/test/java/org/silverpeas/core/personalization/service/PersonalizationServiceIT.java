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
/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package org.silverpeas.core.personalization.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.personalization.UserMenuDisplay;
import org.silverpeas.core.personalization.UserPreferences;
import org.silverpeas.core.personalization.dao.PersonalizationMatcher;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.sql.SQLException;
import java.time.ZoneId;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

/**
 * @author Yohann Chastagnier
 */
@IntegrationTest
@ModifiesData("personalization-data-set.sql")
class PersonalizationServiceIT {

  private PersonalizationService service;

  @BeforeEach
  void getTheService() {
    service = ServiceProvider.getService(PersonalizationService.class);
  }

  @Test
  void testGetUserSettings() {
    String userId = "1000";
    UserPreferences expectedDetail = new UserPreferences(userId, "fr", ZoneId.of("Europe/Paris"));
    expectedDetail.setLook("Initial");
    expectedDetail.setPersonalWorkSpaceId("");
    expectedDetail.setDisplay(UserMenuDisplay.DISABLE);
    expectedDetail.enableThesaurus(false);
    expectedDetail.enableDragAndDrop(true);
    expectedDetail.enableWebdavEdition(true);

    UserPreferences detail = service.getUserSettings(userId);
    assertThat(detail, notNullValue());
    assertThat(detail, PersonalizationMatcher.matches(expectedDetail));

    userId = "1010";
    detail = service.getUserSettings(userId);
    assertThat(detail, notNullValue());
    expectedDetail = new UserPreferences(userId, "en", ZoneId.of("UTC"));
    expectedDetail.setLook("Silverpeas");
    expectedDetail.setPersonalWorkSpaceId("WA26");
    expectedDetail.setDisplay(UserMenuDisplay.ALL);
    expectedDetail.enableThesaurus(false);
    expectedDetail.enableDragAndDrop(true);
    expectedDetail.enableWebdavEdition(true);
    assertThat(detail, PersonalizationMatcher.matches(expectedDetail));

    userId = "5000";
    detail = service.getUserSettings(userId);
    assertThat(detail, notNullValue());
    expectedDetail = new UserPreferences(userId, "fr", ZoneId.of("Europe/Paris"));
    expectedDetail.setLook("Initial");
    expectedDetail.setPersonalWorkSpaceId("");
    expectedDetail.setDisplay(UserMenuDisplay.DEFAULT);
    expectedDetail.enableThesaurus(false);
    expectedDetail.enableDragAndDrop(true);
    expectedDetail.enableWebdavEdition(true);
    assertThat(detail, PersonalizationMatcher.matches(expectedDetail));
  }

  @Test
  void testInsertPersonalizeDetail() {
    String userId = "1020";
    UserPreferences expectedDetail = new UserPreferences(userId, "fr", ZoneId.of("Europe/Paris"));
    expectedDetail.setLook("Test");
    expectedDetail.setPersonalWorkSpaceId("WA500");
    expectedDetail.setDisplay(UserMenuDisplay.BOOKMARKS);
    expectedDetail.enableThesaurus(false);
    expectedDetail.enableDragAndDrop(false);
    expectedDetail.enableWebdavEdition(false);
    service.saveUserSettings(expectedDetail);
    UserPreferences detail = service.getUserSettings(userId);
    assertThat(detail, notNullValue());
    assertThat(detail, PersonalizationMatcher.matches(expectedDetail));
    assertThat(storedPreferencesOf(userId).orElseThrow(),
        PersonalizationMatcher.matches(expectedDetail));

    userId = "1030";
    UserPreferences otherDetail = new UserPreferences(userId, "de", ZoneId.of("Europe/Berlin"));
    otherDetail.setLook("Silverpeas_V6");
    otherDetail.setPersonalWorkSpaceId("WA38");
    otherDetail.setDisplay(UserMenuDisplay.DEFAULT);
    otherDetail.enableThesaurus(true);
    otherDetail.enableDragAndDrop(true);
    otherDetail.enableWebdavEdition(true);
    service.saveUserSettings(otherDetail);
    assertThat(storedPreferencesOf(userId).orElseThrow(),
        PersonalizationMatcher.matches(otherDetail));
  }

  @Test
  void testUpdatePersonalizeDetail() throws SQLException {
    String userId = "1000";
    UserPreferences preferences = service.getUserSettings(userId);
    preferences.setLanguage("en");
    preferences.setZoneId(ZoneId.of("UTC"));
    preferences.setDisplay(UserMenuDisplay.BOOKMARKS);
    preferences.enableThesaurus(true);
    service.saveUserSettings(preferences);

    assertThat(service.getUserSettings(userId), PersonalizationMatcher.matches(preferences));
    assertThat(storedPreferencesOf(userId).orElseThrow(),
        PersonalizationMatcher.matches(preferences));
    assertThat(JdbcSqlQuery.countAll().from("Personalization").where("id = ?", userId).execute(),
        is(1L));
  }

  @Test
  void resetDefaultSpaceRemovesItFromThePreferencesOfTheUsers() {
    service.resetDefaultSpace("WA26");

    assertThat(storedPreferencesOf("1010").orElseThrow().getPersonalWorkSpaceId(),
        is(emptyOrNullString()));
    assertThat(storedPreferencesOf("2020").orElseThrow().getPersonalWorkSpaceId(),
        is(emptyOrNullString()));
    UserPreferences others = storedPreferencesOf("1000").orElseThrow();
    assertThat(others.getLook(), is("Initial"));
  }

  /**
   * Gets the preferences of the specified user as stored in the database.
   */
  private static Optional<UserPreferences> storedPreferencesOf(String userId) {
    try {
      return Optional.ofNullable(JdbcSqlQuery.select(
              "id, languages, zoneId, look, personalWSpace, thesaurusStatus, dragAndDropStatus, " +
                  "webdavEditingStatus, menuDisplay")
          .from("Personalization")
          .where("id = ?", userId)
          .executeUnique(row -> {
            var preferences = new UserPreferences(row.getString(1), row.getString(2),
                ZoneId.of(row.getString(3)));
            preferences.setLook(row.getString(4));
            preferences.setPersonalWorkSpaceId(row.getString(5));
            preferences.enableThesaurus(row.getBoolean(6));
            preferences.enableDragAndDrop(row.getBoolean(7));
            preferences.enableWebdavEdition(row.getBoolean(8));
            preferences.setDisplay(UserMenuDisplay.valueOf(row.getString(9)));
            return preferences;
          }));
    } catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }
}
