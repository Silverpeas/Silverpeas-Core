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
package org.silverpeas.core.notification.system.synchronous;

import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.notification.system.*;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.util.ServiceProvider;

import java.time.Instant;
import java.util.Date;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Integration test on the synchronous mode Silverpeas API Notification.
 * @author mmoquillon
 */
@IntegrationTest
class SynchronousNotificationIT {

  @Inject
  private SynchronousTestResourceEventNotifier notifier;

  @Inject
  private SynchronousEventBucket bucket;

  @BeforeEach
  void checkInjection() {
    assertThat(notifier, notNullValue());
    assertThat(bucket, notNullValue());
  }

  @AfterEach
  void emptyBucket() {
    bucket.empty();
  }

  @Test
  void emptyTest() {
    // just to test the deployment into wildfly works fine.
  }

  @Test
  void synchronousNotificationShouldWork() {
    TestResourceEvent event =
        new TestResourceEvent(ResourceEvent.Type.CREATION, aTestResource());

    notifier.notify(event);

    assertThat(bucket.isEmpty(), is(false));
    assertThat(bucket.getContent().size(), is(1));
    assertThat(bucket.getContent().contains(event), is(true));
  }

  @Test
  void synchronousNotificationOnCreationShouldWork() {
    notifier.notifyEventOn(ResourceEvent.Type.CREATION, aTestResource());

    assertThat(bucket.isEmpty(), is(false));
    assertThat(bucket.getContent().size(), is(1));
    assertThat(bucket.getContent().get(0).getType(), is(ResourceEvent.Type.CREATION));
    assertThat(bucket.getContent().get(0).getTransition().getBefore(), nullValue());
    assertThat(bucket.getContent().get(0).getTransition().getAfter(), notNullValue());
  }

  @Test
  void synchronousNotificationOnUpdateShouldWork() {
    notifier.notifyEventOn(ResourceEvent.Type.UPDATE, aTestResource(), aTestResource());

    assertThat(bucket.isEmpty(), is(false));
    assertThat(bucket.getContent().size(), is(1));
    assertThat(bucket.getContent().get(0).getType(), is(ResourceEvent.Type.UPDATE));
    assertThat(bucket.getContent().get(0).getTransition().getBefore(), notNullValue());
    assertThat(bucket.getContent().get(0).getTransition().getAfter(), notNullValue());
  }

  @Test
  void synchronousNotificationOnRemovingShouldWork() {
    notifier.notifyEventOn(ResourceEvent.Type.REMOVING, aTestResource());

    assertThat(bucket.isEmpty(), is(false));
    assertThat(bucket.getContent().size(), is(1));
    assertThat(bucket.getContent().get(0).getType(), is(ResourceEvent.Type.REMOVING));
    assertThat(bucket.getContent().get(0).getTransition().getBefore(), notNullValue());
    assertThat(bucket.getContent().get(0).getTransition().getAfter(), notNullValue());
  }

  @Test
  void synchronousNotificationOnDeletionShouldWork() {
    notifier.notifyEventOn(ResourceEvent.Type.DELETION, aTestResource());

    assertThat(bucket.isEmpty(), is(false));
    assertThat(bucket.getContent().size(), is(1));
    assertThat(bucket.getContent().get(0).getType(), is(ResourceEvent.Type.DELETION));
    assertThat(bucket.getContent().get(0).getTransition().getBefore(), notNullValue());
    assertThat(bucket.getContent().get(0).getTransition().getAfter(), nullValue());

    GenericTestResource resource =
        ServiceProvider.getService(SynchronousGenericResourceEventListener.class).getResource();
    assertThat(resource, notNullValue());
    assertThat(resource instanceof TestResource, is(true));
  }

  @Test
  void synchronousNotificationOnUpdateWithAMissingArgumentShouldFail() {
    TestResource resource = aTestResource();
    assertThrows(ArrayIndexOutOfBoundsException.class,
        () -> notifier.notifyEventOn(ResourceEvent.Type.UPDATE, resource));
  }

  private TestResource aTestResource() {
    Date now = Date.from(Instant.now());
    return new TestResource("42", "Toto Chez-les-Papoos", now);
  }
}
