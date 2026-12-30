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
package org.silverpeas.core.contribution.rating.service;

import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.component.ComponentInstanceDeletion;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.sameInstance;

/**
 * @author Yohann Chastagnier
 */
@IntegrationTest
@ModifiesData("component-instance-rating-deletion-data-set.sql")
class ComponentInstanceRatingDeletionIT {

  @Inject
  private RatingService ratingServiceByInjection;

  private ComponentInstanceDeletion ratingService;

  @BeforeEach
  void setup() {
    ratingService = ServiceProvider.getService(DefaultRatingService.class);
    assertThat(ratingService, sameInstance(ratingServiceByInjection));
  }

  @Test
  void verifyingSqlTestData() throws Exception {
    assertThat("Ratings", getRatings(),
        contains("0-kmelia382-1155-Publication", "1-kmelia382-1157-Publication",
            "3-kmelia383-1160-Publication", "4-kmelia384-1161-Publication",
            "2-suggestionBox26-45a554b55-Suggestion"));
  }

  @Test
  void deleteKmelia382() throws Exception {
    ratingService.delete("kmelia382");

    assertThat("Ratings", getRatings(),
        contains("3-kmelia383-1160-Publication", "4-kmelia384-1161-Publication",
            "2-suggestionBox26-45a554b55-Suggestion"));
  }

  @Test
  void deleteKmelia383() throws Exception {
    ratingService.delete("kmelia383");

    assertThat("Ratings", getRatings(),
        contains("0-kmelia382-1155-Publication", "1-kmelia382-1157-Publication",
            "4-kmelia384-1161-Publication", "2-suggestionBox26-45a554b55-Suggestion"));
  }

  @Test
  void deleteKmelia384() throws Exception {
    ratingService.delete("kmelia384");

    assertThat("Ratings", getRatings(),
        contains("0-kmelia382-1155-Publication", "1-kmelia382-1157-Publication",
            "3-kmelia383-1160-Publication", "2-suggestionBox26-45a554b55-Suggestion"));
  }

  /**
   * Returns the list of ratings (SB_Notation_Notation table).
   * @return list of strings which the schema is: [id]-[instanceid]-[externalId]-[externalType]
   * @throws Exception if an error occurs
   */
  private List<String> getRatings() throws Exception {
    return JdbcSqlQuery
        .select("id, instanceid, externalId, externalType from SB_Notation_Notation")
        .addSqlPart("order by externalId")
        .execute(row -> row.getInt(1) + "-" + row.getString(2) + "-" + row.getString(3) + "-" +
            row.getString(4));
  }
}