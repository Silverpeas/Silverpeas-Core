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
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.time.ZoneId;

import static org.hamcrest.MatcherAssert.assertThat;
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
  }
}
