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
import org.silverpeas.core.contribution.tracking.Publication.PublicationID;
import org.silverpeas.core.contribution.tracking.TestContext.TrackingEventRecord;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.util.Date;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.notNullValue;

/**
 * Integration tests on the operations provided by the {@link ContributionTrackingService} object in
 * order to check the tracking event are correctly saved in the database.
 *
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("tracking-data-set.sql")
class ContributionTrackingServiceIT {

  @Inject
  ContributionTrackingService trackingService;

  TestContext context = new TestContext();

  @BeforeEach
  void setUp() {
    assertThat(trackingService, notNullValue());
  }

  @AfterEach
  void cleanUp() {
    CacheAccessorProvider.getThreadCacheAccessor().getCache().clear();
  }

  @Test
  void saveAMajorModification() {
    context.setUpUserRequester();
    context.setUpModificationType(false);

    Date now = new Date();
    var publication = context.getPublication("100");
    var updated = publication.copy();
    publication.setLastUpdate(now, "1");

    withinTransaction(() -> trackingService.update(publication, updated));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.MAJOR_UPDATE, updated);
  }

  @Test
  void saveAMinorModification() {
    context.setUpUserRequester();
    context.setUpModificationType(true);

    Date now = new Date();
    var publication = context.getPublication("100");
    var updated = publication.copy();
    updated.setLastUpdate(now, User.getCurrentRequester().getId());

    withinTransaction(() -> trackingService.update(publication, updated));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.MINOR_UPDATE, updated);
  }

  @Test
  void saveASimpleModification() {
    context.setUpUserRequester();

    Date now = new Date();
    var publication = context.getPublication("100");
    var updated = publication.copy();
    updated.setLastUpdate(now, User.getCurrentRequester().getId());

    withinTransaction(() -> trackingService.update(publication, updated));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.UPDATE, updated);
  }

  @Test
  void saveASimpleModificationInABatchProcess() {
    // no requester in a batch process

    Date now = new Date();
    var publication = context.getPublication("100");
    var updated = publication.copy();
    updated.setLastUpdate(now, "3");

    withinTransaction(() -> trackingService.update(publication, updated));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.UPDATE, updated);
  }

  @Test
  void saveASimpleModificationWithoutAnyUpdaterInABatchProcess() {
    // no requester in a batch process

    Date now = new Date();
    var publication = context.getPublication("100");
    var updated = publication.copy();
    updated.setLastUpdate(now, null);

    withinTransaction(() -> trackingService.update(publication, updated));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.UPDATE, updated);
  }

  @Test
  void saveADeletion() {
    context.setUpUserRequester();

    var publication = context.getPublication("100");

    withinTransaction(() -> trackingService.delete(publication));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.DELETION, publication);
  }

  @Test
  void saveADeletionInABatchProcess() {
    // no requester in a batch process

    var publication = context.getPublication("100");

    withinTransaction(() -> trackingService.delete(publication));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.DELETION, publication);
  }

  @Test
  void saveACreation() {
    context.setUpUserRequester();

    var publication = context.getPublication("100");

    withinTransaction(() -> trackingService.create(publication));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.CREATION, publication);
  }

  @Test
  void saveACreationInABatchProcess() {
    // no requester in a batch process

    var publication = context.getPublication("100");

    withinTransaction(() -> trackingService.create(publication));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.CREATION, publication);
  }

  @Test
  void saveACreationWithoutAnyCreatorInABatchProcess() {
    // no requester in a batch process

    var publication = context.getPublication("100");
    publication.setCreatorId(null);

    withinTransaction(() -> trackingService.create(publication));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.CREATION, publication);
  }

  @Test
  void saveAnInnerMove() {
    context.setUpUserRequester();

    var publication = context.getPublication("100");

    withinTransaction(() -> trackingService.move(publication, publication));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.INNER_MOVE, publication);
  }

  @Test
  void saveAnOuterMove() {
    context.setUpUserRequester();

    var publication = context.getPublication("100");
    var moved = publication.copy();
    moved.setIdentifier(new PublicationID(publication.getIdentifier().getLocalId(), "kmelia100"));

    withinTransaction(() -> trackingService.move(publication, moved));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.OUTER_MOVE, publication);
  }

  @Test
  void saveAnInnerMoveInABatchProcess() {
    // no requester in a batch process

    var publication = context.getPublication("100");

    withinTransaction(() -> trackingService.move(publication, publication));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.INNER_MOVE, publication);
  }

  @Test
  void saveAnOuterMoveInABatchProcess() {
    // no requester in a batch process

    var publication = context.getPublication("100");
    var moved = publication.copy();
    moved.setIdentifier(new PublicationID(publication.getIdentifier().getLocalId(), "kmelia100"));

    withinTransaction(() -> trackingService.move(publication, moved));

    TrackingEventRecord event =
        context.getLastTrackingEventOn(publication.getIdentifier().getLocalId());
    context.assertThatRecordMatches(event, TrackedActionType.OUTER_MOVE, publication);
  }

  private void withinTransaction(final Runnable runnable) {
    Transaction.performInOne(() -> {
      runnable.run();
      return null;
    });
  }
}
