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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.contribution.model.SilverpeasContent;
import org.silverpeas.core.contribution.rating.model.ContributionRating;
import org.silverpeas.core.contribution.rating.model.ContributionRatingPK;
import org.silverpeas.core.contribution.rating.model.RaterRatingPK;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.sql.SQLException;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests on the rating of the contributions by the users, from the service down to
 * the persistence of the ratings.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("rating-data-set.sql")
class RatingServiceIT {

  private static final String INSTANCE_ID = "kmelia12";
  private static final String PUBLICATION = "Publication";

  private RatingService service;

  @BeforeEach
  void getTheService() {
    service = ServiceProvider.getService(RatingService.class);
  }

  @Test
  void getTheRatingOfAContribution() {
    ContributionRating rating = service.getRating(publication("365"));

    assertThat(rating.getContributionId(), is("365"));
    assertThat(rating.getInstanceId(), is(INSTANCE_ID));
    assertThat(rating.getContributionType(), is(PUBLICATION));
    assertThat(rating.getRaterRatings(), allOf(hasEntry("2", 4), hasEntry("3", 2)));
    assertThat(rating.getRatingAverage(), is(3f));
    assertThat(rating.getRaterRating(User.getById("2")).getValue(), is(4));
  }

  @Test
  void getTheRatingOfANonRatedContribution() {
    ContributionRating rating = service.getRating(publication("1000"));

    assertThat(rating.getContributionId(), is("1000"));
    assertThat(rating.getRaterRatings().isEmpty(), is(true));
    assertThat(rating.getRatingAverage(), is(0f));
  }

  @Test
  void getTheRatingsOfSeveralContributionsAtOnce() {
    Map<String, ContributionRating> ratings =
        service.getRatings(new Publication("365"), new Publication("122"),
            new Publication("1000"));

    assertThat(ratings.keySet(), containsInAnyOrder("365", "122", "1000"));
    assertThat(ratings.get("365").getRaterRatings().size(), is(2));
    assertThat(ratings.get("122").getRaterRatings(), is(Map.of("3", 4)));
    assertThat(ratings.get("1000").getRaterRatings().isEmpty(), is(true));
  }

  @Test
  void aUserRatesAContribution() {
    RaterRatingPK pk = raterRating("122", "2");
    assertThat(service.hasUserRating(pk), is(false));

    service.updateRating(pk, 3);

    assertThat(service.hasUserRating(pk), is(true));
    assertThat(service.getRating(publication("122")).getRaterRatings(),
        is(Map.of("2", 3, "3", 4)));
  }

  @Test
  void aUserChangesItsRating() throws SQLException {
    service.updateRating(raterRating("365", "3"), 5);

    assertThat(service.getRating(publication("365")).getRaterRatings(),
        is(Map.of("2", 4, "3", 5)));
    assertThat(storedRatings(), hasSize(4));
  }

  @Test
  void deleteTheRatingOfAUser() {
    service.deleteRaterRating(raterRating("365", "3"));

    assertThat(service.getRating(publication("365")).getRaterRatings(), is(Map.of("2", 4)));
  }

  @Test
  void deleteAllTheRatingsOfAContribution() throws SQLException {
    service.deleteRating(publication("365"));

    assertThat(service.getRating(publication("365")).getRaterRatings().isEmpty(), is(true));
    assertThat(storedRatings(), containsInAnyOrder("kmelia12-122-Publication-3",
        "suggestionBox2-12-Suggestion-2"));
  }

  @Test
  void deleteTheRatingsOfANonRatedContributionDeletesNothing() throws SQLException {
    service.deleteRating(publication("1000"));

    assertThat(storedRatings(), hasSize(4));
  }

  @Test
  void moveTheRatingsOfAContributionToAnotherComponentInstance() throws SQLException {
    service.moveRating(publication("365"), "kmelia100");

    assertThat(service.getRating(publication("365")).getRaterRatings().isEmpty(), is(true));
    assertThat(service.getRating(new ContributionRatingPK("365", "kmelia100", PUBLICATION))
        .getRaterRatings(), is(Map.of("2", 4, "3", 2)));
    assertThat(storedRatings(), hasSize(4));
  }

  @Test
  void deleteTheRatingsOfAComponentInstance() throws SQLException {
    service.deleteComponentRatings(INSTANCE_ID);

    assertThat(storedRatings(), contains("suggestionBox2-12-Suggestion-2"));
  }

  private static ContributionRatingPK publication(String id) {
    return new ContributionRatingPK(id, INSTANCE_ID, PUBLICATION);
  }

  private static RaterRatingPK raterRating(String publicationId, String raterId) {
    return new RaterRatingPK(publicationId, INSTANCE_ID, PUBLICATION, User.getById(raterId));
  }

  private static List<String> storedRatings() throws SQLException {
    return JdbcSqlQuery.select("instanceId, externalId, externalType, author")
        .from("SB_Notation_Notation")
        .execute(r -> String.join("-", r.getString(1), r.getString(2), r.getString(3),
            r.getString(4)));
  }

  /**
   * A publication of the component instance, as rated by the users: only its identifier matters
   * for the rating.
   */
  private record Publication(String id) implements SilverpeasContent {

    @Override
    public String getId() {
      return id;
    }

    @Override
    public String getComponentInstanceId() {
      return INSTANCE_ID;
    }

    @Override
    public String getContributionType() {
      return PUBLICATION;
    }

    @Override
    public Date getCreationDate() {
      return null;
    }

    @Override
    public Date getLastUpdateDate() {
      return null;
    }

    @Override
    public User getCreator() {
      return null;
    }

    @Override
    public User getLastUpdater() {
      return null;
    }
  }
}
