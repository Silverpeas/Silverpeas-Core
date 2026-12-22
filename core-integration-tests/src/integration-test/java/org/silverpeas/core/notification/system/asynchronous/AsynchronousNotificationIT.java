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
package org.silverpeas.core.notification.system.asynchronous;

import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.contribution.ContributionOperationContextPropertyHandler;
import org.silverpeas.core.notification.system.*;
import org.silverpeas.core.notification.user.UserSubscriptionNotificationSendingHandler;
import org.silverpeas.core.test.integration.IntegrationTest;

import java.time.Instant;
import java.util.Date;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.silverpeas.core.test.util.TestRuntime.awaitUntil;

/**
 * Integration test on the asynchronous mode of the Silverpeas API Notification.
 * @author mmoquillon
 */
@IntegrationTest
class AsynchronousNotificationIT {

  private enum ADDITIONAL_PARAMETER {
    NONE, WITH_VALUE, WITHOUT_VALUE
  }

  @Inject
  private JMSQueueTestResourceEventNotifier queueNotifier;

  @Inject
  private JMSTopicTestResourceEventNotifier topicNotifier;

  @Inject
  private AsynchronousEventBucket bucket;

  @Inject
  private Event<TestResourceEvent> notification;

  @BeforeEach
  void checkInjection() {
    assertThat(queueNotifier, notNullValue());
    assertThat(bucket, notNullValue());
    // the events sent through JMS by the previous tests can be received belatedly
    bucket.empty();
  }

  @AfterEach
  void emptyBucket() {
    bucket.empty();
  }

  @Test
  void emptyTest() {
    // just to test the deployment into wildfly works fine.
    assertThat(true, is(true));
  }

  @Test
  void asynchronousWithQueueNotificationShouldWork() {
    TestResourceEvent event = new TestResourceEvent(ResourceEvent.Type.CREATION, aTestResource());
    ADDITIONAL_PARAMETER additionalParameter =
        setupAdditionalParameter(event, ADDITIONAL_PARAMETER.NONE);

    queueNotifier.notify(event);

    waitForReception();
    assertThatEventIsWellReceived(1, event, additionalParameter);
  }

  @Test
  void asynchronousWithTopicsNotificationShouldWork() {
    TestResourceEvent event = new TestResourceEvent(ResourceEvent.Type.CREATION, aTestResource());
    ADDITIONAL_PARAMETER additionalParameter =
        setupAdditionalParameter(event, ADDITIONAL_PARAMETER.WITHOUT_VALUE);

    topicNotifier.notify(event);

    waitForReception();
    assertThatEventIsWellReceived(2, event, additionalParameter);
  }

  @Test
  void asynchronousNotificationFromSynchronousOneShouldWork() {
    TestResourceEvent event = new TestResourceEvent(ResourceEvent.Type.CREATION, aTestResource());
    ADDITIONAL_PARAMETER additionalParameter =
        setupAdditionalParameter(event, ADDITIONAL_PARAMETER.WITH_VALUE);

    notification.fire(event);

    waitForReception();
    assertThatEventIsWellReceived(3, event, additionalParameter);
  }

  @Test
  void asynchronousNotificationOnCreationShouldWork() {
    TestResourceEvent event = new TestResourceEvent(ResourceEvent.Type.CREATION, aTestResource());
    ADDITIONAL_PARAMETER additionalParameter =
        setupAdditionalParameter(event, ADDITIONAL_PARAMETER.NONE);

    queueNotifier.notify(event);

    waitForReception();
    assertThatEventIsWellReceived(1, event, additionalParameter);
    assertThat(bucket.getContent().get(0).getTransition().getBefore(), nullValue());
    assertThat(bucket.getContent().get(0).getTransition().getAfter(), notNullValue());
  }

  @Test
  void asynchronousNotificationOnUpdateShouldWork() {
    TestResourceEvent event =
        new TestResourceEvent(ResourceEvent.Type.UPDATE, aTestResource(), aTestResource());
    ADDITIONAL_PARAMETER additionalParameter =
        setupAdditionalParameter(event, ADDITIONAL_PARAMETER.WITH_VALUE);

    queueNotifier.notify(event);

    waitForReception();
    assertThatEventIsWellReceived(1, event, additionalParameter);
    assertThat(bucket.getContent().get(0).getTransition().getBefore(), notNullValue());
    assertThat(bucket.getContent().get(0).getTransition().getAfter(), notNullValue());
  }

  @Test
  void asynchronousNotificationOnRemovingShouldWork() {
    TestResourceEvent event = new TestResourceEvent(ResourceEvent.Type.REMOVING, aTestResource());
    ADDITIONAL_PARAMETER additionalParameter =
        setupAdditionalParameter(event, ADDITIONAL_PARAMETER.WITHOUT_VALUE);

    queueNotifier.notify(event);

    waitForReception();
    assertThatEventIsWellReceived(1, event, additionalParameter);
    assertThat(bucket.getContent().get(0).getTransition().getBefore(), notNullValue());
    assertThat(bucket.getContent().get(0).getTransition().getAfter(), notNullValue());
  }

  @Test
  void asynchronousNotificationOnDeletionShouldWork() {
    TestResourceEvent event = new TestResourceEvent(ResourceEvent.Type.DELETION, aTestResource());
    ADDITIONAL_PARAMETER additionalParameter =
        setupAdditionalParameter(event, ADDITIONAL_PARAMETER.WITH_VALUE);

    queueNotifier.notify(event);

    waitForReception();
    assertThatEventIsWellReceived(1, event, additionalParameter);
    assertThat(bucket.getContent().get(0).getTransition().getBefore(), notNullValue());
    assertThat(bucket.getContent().get(0).getTransition().getAfter(), nullValue());
  }

  @Test
  void asynchronousNotificationOnUpdateWithAMissingArgumentShouldFail() {
    TestResource resource = aTestResource();
    assertThrows(ArrayIndexOutOfBoundsException.class,
        () -> queueNotifier.notify(new TestResourceEvent(ResourceEvent.Type.UPDATE, resource)));
  }

  private TestResource aTestResource() {
    Date now = Date.from(Instant.now());
    return new TestResource("42", "Toto Chez-les-Papoos", now);
  }

  private ADDITIONAL_PARAMETER setupAdditionalParameter(TestResourceEvent event,
      ADDITIONAL_PARAMETER additionalParameter) {
    switch (additionalParameter) {
      case WITH_VALUE:
        event.putParameter("aParameterName", "anyValue");
        break;
      case WITHOUT_VALUE:
        event.putParameter("aParameterName", null);
        break;
      default:
    }
    return additionalParameter;
  }

  private void waitForReception() {
    awaitUntil(1000, MILLISECONDS);
  }

  private void assertThatEventIsWellReceived(int count, TestResourceEvent event,
      final ADDITIONAL_PARAMETER additionalParameter) {
    assertThat(bucket.isEmpty(), is(false));
    assertThat(bucket.getContent().size(), is(count));
    assertThat(bucket.getContent().contains(event), is(true));
    for (TestResourceEvent resourceEvent : bucket.getContent()) {
      switch (additionalParameter) {
        case WITH_VALUE:
          assertThat(resourceEvent.getParameters(), hasSize(1));
          assertThat(resourceEvent.getParameters(), hasItem("aParameterName"));
          assertThat(resourceEvent.getParameterValue("aParameterName"), is("anyValue"));
          break;
        case WITHOUT_VALUE:
          assertThat(resourceEvent.getParameters(), hasSize(1));
          assertThat(resourceEvent.getParameters(), hasItem("aParameterName"));
          assertThat(resourceEvent.getParameterValue("aParameterName"), nullValue());
          break;
        default:
          assertThat(resourceEvent.getParameters(), empty());
      }
    }
  }
}
