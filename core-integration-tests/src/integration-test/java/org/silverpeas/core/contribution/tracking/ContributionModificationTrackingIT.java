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
 * FLOSS exception. You should have received a copy of the text describing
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

package org.silverpeas.core.contribution.tracking;

import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.cache.service.CacheAccessorProvider;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.util.Date;
import java.util.concurrent.Callable;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.notNullValue;

/**
 * Integration tests on the tracking system about the contribution modifications through the
 * handling of ({@link Publication}s annotated with the {@link ModificationTracked} (id est the
 * publications are elective to the modification tracking).
 *
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("tracking-data-set.sql")
class ContributionModificationTrackingIT {

  @Inject
  PublicationService publicationService;

  TestContext context = new TestContext();

  @BeforeEach
  void setUp() throws Exception {
    assertThat(publicationService, notNullValue());
  }

  @AfterEach
  void cleanUp() {
    CacheAccessorProvider.getThreadCacheAccessor().getCache().clear();
  }

  @Test
  void aPublicationHasAMajorUpdateWithExplicitUpdateDate() {
    context.setUpUserRequester();
    context.setUpModificationType(false);

    var publication = context.getPublication("100");

    withinTransaction(() -> {
      Date now = new Date();
      publication.setLastUpdate(now, User.getCurrentRequester().getId());
      publicationService.updatePublication(publication);
    });

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.MAJOR_UPDATE, publication);
  }

  @Test
  void aPublicationHasAMinorUpdateWithExplicitUpdateDate() {
    context.setUpUserRequester();
    context.setUpModificationType(true);

    var publication = context.getPublication("100");

    withinTransaction(() -> {
      publication.setLastUpdate(new Date(), User.getCurrentRequester().getId());
      publicationService.updatePublication(publication);
    });

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.MINOR_UPDATE, publication);
  }

  @Test
  void aPublicationHasAnUpdateWithExplicitUpdateDate() {
    context.setUpUserRequester();

    var publication = context.getPublication("100");

    withinTransaction(() -> {
      publication.setLastUpdate(new Date(), User.getCurrentRequester().getId());
      publicationService.updatePublication(publication);
    });

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.UPDATE, publication);
  }

  @Test
  void aPublicationHasAMajorDefaultUpdate() {
    context.setUpUserRequester();
    context.setUpModificationType(false);

    var publication = context.getPublication("100");

    withinTransaction(() -> {
      publication.setLastUpdate(publication.getLastUpdateDate(), "3");
      publicationService.updatePublication(publication);
    });

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.MAJOR_UPDATE, publication);
  }

  @Test
  void aPublicationHasAMinorDefaultUpdate() {
    context.setUpUserRequester();
    context.setUpModificationType(true);

    var publication = context.getPublication("100");

    withinTransaction(() -> {
      publication.setLastUpdate(publication.getLastUpdateDate(), "3");
      publicationService.updatePublication(publication);
    });

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.MINOR_UPDATE, publication);
  }

  @Test
  void aPublicationHasADefaultUpdate() {
    context.setUpUserRequester();

    var publication = context.getPublication("100");

    withinTransaction(() -> {
      publication.setLastUpdate(publication.getLastUpdateDate(),
          User.getCurrentRequester().getId());
      publicationService.updatePublication(publication);
    });

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.UPDATE, publication);
  }

  @Test
  void aPublicationIsUpdatedByABatchProcess() {
    // no requester behind a batch process
    // a publication update in a batch process is always a simple one

    var publication = context.getPublication("100");

    withinTransaction(() -> {
      publication.setLastUpdate(publication.getLastUpdateDate(), "3");
      publicationService.updatePublication(publication);
    });

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.UPDATE, publication);
  }

  @Test
  void aPublicationIsDeleted() {
    context.setUpUserRequester();

    var publication = context.getPublication("100");

    withinTransaction(() -> publicationService.deletePublication(publication));

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.DELETION, publication);
  }

  @Test
  void aPublicationIsDeletedInABatchProcess() {
    // no requester behind a batch process

    var publication = context.getPublication("100");

    withinTransaction(() -> publicationService.deletePublication(publication));

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.DELETION, publication);
  }

  @Test
  void aPublicationIsCreated() {
    context.setUpUserRequester();

    var publication = getWithinTransaction(() -> {
      var newPublication = Publication.builder()
          .setTitleAndDescription("A new publication", "A new publication for testing purpose")
          .setContent("Content of my new publication")
          .created(new Date(), User.getCurrentRequester().getId())
          .build();
      return publicationService.createNewPublication(newPublication, TestContext.KMELIA_ID);
    });

    var actual = context.getPublication(publication.getIdentifier().getLocalId());
    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(actual.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.CREATION, actual);
  }

  @Test
  void aPublicationIsCreatedInABatchProcess() {
    // no requester behind a batch process

    Publication publication = getWithinTransaction(() -> {
      var newPublication = Publication.builder()
          .setTitleAndDescription("A new publication", "A new publication for testing purpose")
          .setContent("Content of my new publication")
          .created(new Date(), "3")
          .build();
      return publicationService.createNewPublication(newPublication, TestContext.KMELIA_ID);
    });

    var actual = context.getPublication(publication.getIdentifier().getLocalId());
    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(actual.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.CREATION, actual);
  }

  @Test
  void aPublicationIsMovedWithinAnApplication() {
    context.setUpUserRequester();

    var publication = context.getPublication("100");

    withinTransaction(() -> {
      // we simulate a move within the same component instance
      publicationService.movePublication(publication,
          publication.getIdentifier().getComponentInstanceId());
    });

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.INNER_MOVE, publication);
  }

  @Test
  void aPublicationIsMovedIntoAnotherApplication() {
    context.setUpUserRequester();

    var publication = context.getPublication("100");

    withinTransaction(() ->
        publicationService.movePublication(publication, "kmelia300"));

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.OUTER_MOVE, publication);
  }

  @Test
  void aPublicationIsMovedWithinAnApplicationByABatchProcess() {
    // no requester behind a batch process

    var publication = context.getPublication("100");

    withinTransaction(() -> {
      // we simulate a move within the same component instance
      publicationService.movePublication(publication,
          publication.getIdentifier().getComponentInstanceId());
    });

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.INNER_MOVE, publication);
  }

  @Test
  void aPublicationIsMovedIntoAnotherApplicationByABatchProcess() {
    // no requester behind a batch process

    var publication = context.getPublication("100");

    withinTransaction(() ->
        publicationService.movePublication(publication, "kmelia300"));

    TestContext.TrackingEventRecord record =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(record, TrackedActionType.OUTER_MOVE, publication);
  }

  private void withinTransaction(final Runnable runnable) {
    Transaction.performInOne(() -> {
      runnable.run();
      return null;
    });
  }

  private <T> T getWithinTransaction(final Callable<T> runnable) {
    return Transaction.performInOne(runnable::call);
  }
}
