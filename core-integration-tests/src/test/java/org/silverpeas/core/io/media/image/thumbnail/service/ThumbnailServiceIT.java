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
package org.silverpeas.core.io.media.image.thumbnail.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.io.media.image.thumbnail.model.ThumbnailDetail;
import org.silverpeas.core.io.media.image.thumbnail.model.ThumbnailReference;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.util.List;
import java.util.Set;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests on the storage of the thumbnails of the contributions by the thumbnail
 * service. The image files themselves are handled by the thumbnail controller.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("thumbnail-data-set.sql")
class ThumbnailServiceIT {

  private static final int PUBLICATION = ThumbnailDetail.THUMBNAIL_OBJECTTYPE_PUBLICATION_VIGNETTE;

  private ThumbnailService service;

  @BeforeEach
  void getTheService() {
    service = ThumbnailServiceProvider.getThumbnailService();
  }

  @Test
  void getAThumbnail() throws Exception {
    ThumbnailDetail thumbnail = service.getCompleteThumbnail(key("kmelia57", 1));

    assertThat(thumbnail, notNullValue());
    assertThat(thumbnail.getInstanceId(), is("kmelia57"));
    assertThat(thumbnail.getObjectId(), is(1));
    assertThat(thumbnail.getObjectType(), is(PUBLICATION));
    assertThat(thumbnail.getOriginalFileName(), is("123456789.jpg"));
    assertThat(thumbnail.getCropFileName(), is("987654321.jpg"));
    assertThat(thumbnail.getMimeType(), is("image/jpeg"));
    assertThat(thumbnail.getXStart(), is(10));
    assertThat(thumbnail.getYStart(), is(11));
    assertThat(thumbnail.getXLength(), is(123));
    assertThat(thumbnail.getYLength(), is(321));
  }

  @Test
  void getANonExistingThumbnail() throws Exception {
    assertThat(service.getCompleteThumbnail(key("kmelia57", 3)), nullValue());
  }

  @Test
  void createAThumbnail() throws Exception {
    ThumbnailDetail thumbnail = thumbnail("kmelia57", 999999);

    service.createThumbnail(thumbnail);

    ThumbnailDetail actual = service.getCompleteThumbnail(key("kmelia57", 999999));
    assertThat(actual, notNullValue());
    assertThat(actual.getOriginalFileName(), is(thumbnail.getOriginalFileName()));
    assertThat(actual.getCropFileName(), is(thumbnail.getCropFileName()));
    assertThat(actual.getMimeType(), is(thumbnail.getMimeType()));
    assertThat(actual.getXStart(), is(thumbnail.getXStart()));
    assertThat(actual.getYStart(), is(thumbnail.getYStart()));
    assertThat(actual.getXLength(), is(thumbnail.getXLength()));
    assertThat(actual.getYLength(), is(thumbnail.getYLength()));
  }

  @Test
  void updateTheCroppingOfAThumbnail() throws Exception {
    ThumbnailDetail thumbnail = service.getCompleteThumbnail(key("kmelia57", 2));
    thumbnail.setCropFileName("7777777.png");
    thumbnail.setXStart(25);
    thumbnail.setYStart(27);
    thumbnail.setXLength(99);
    thumbnail.setYLength(111);

    service.updateThumbnail(thumbnail);

    ThumbnailDetail actual = service.getCompleteThumbnail(key("kmelia57", 2));
    assertThat(actual.getOriginalFileName(), is("223456789.png"));
    assertThat(actual.getCropFileName(), is("7777777.png"));
    assertThat(actual.getXStart(), is(25));
    assertThat(actual.getYStart(), is(27));
    assertThat(actual.getXLength(), is(99));
    assertThat(actual.getYLength(), is(111));
  }

  @Test
  void deleteAThumbnail() throws Exception {
    service.deleteThumbnail(key("kmelia57", 1));

    assertThat(service.getCompleteThumbnail(key("kmelia57", 1)), nullValue());
    assertThat(service.getCompleteThumbnail(key("kmelia57", 2)), notNullValue());
  }

  @Test
  void deleteAllTheThumbnailsOfAComponentInstance() throws Exception {
    service.deleteAllThumbnail("kmelia57");

    assertThat(service.getCompleteThumbnail(key("kmelia57", 1)), nullValue());
    assertThat(service.getCompleteThumbnail(key("kmelia57", 2)), nullValue());
    assertThat(service.getCompleteThumbnail(key("kmelia58", 1)), notNullValue());
  }

  @Test
  void getThumbnailsByTheirReferences() {
    List<ThumbnailDetail> thumbnails = service.getByReference(Set.of(
        new ThumbnailReference(1, "kmelia57", PUBLICATION),
        new ThumbnailReference(1, "kmelia58", PUBLICATION),
        new ThumbnailReference(3, "kmelia57", PUBLICATION)));

    assertThat(thumbnails.stream()
            .map(t -> t.getInstanceId() + "-" + t.getObjectId() + "-" + t.getOriginalFileName())
            .toList(),
        containsInAnyOrder("kmelia57-1-123456789.jpg", "kmelia58-1-323456789.jpg"));
  }

  @Test
  void moveAThumbnailToAnotherComponentInstance() throws Exception {
    service.moveThumbnail(key("kmelia57", 2), "kmelia58");

    assertThat(service.getCompleteThumbnail(key("kmelia57", 2)), nullValue());
    ThumbnailDetail moved = service.getCompleteThumbnail(key("kmelia58", 2));
    assertThat(moved, notNullValue());
    assertThat(moved.getOriginalFileName(), is("223456789.png"));
  }

  private static ThumbnailDetail key(String instanceId, int objectId) {
    return new ThumbnailDetail(instanceId, objectId, PUBLICATION);
  }

  private static ThumbnailDetail thumbnail(String instanceId, int objectId) {
    ThumbnailDetail thumbnail = new ThumbnailDetail(instanceId, objectId, PUBLICATION);
    thumbnail.setOriginalFileName("55555555.jpg");
    thumbnail.setMimeType("image/jpeg");
    thumbnail.setCropFileName("7777777.jpg");
    thumbnail.setXStart(25);
    thumbnail.setYStart(27);
    thumbnail.setXLength(99);
    thumbnail.setYLength(111);
    return thumbnail;
  }
}
