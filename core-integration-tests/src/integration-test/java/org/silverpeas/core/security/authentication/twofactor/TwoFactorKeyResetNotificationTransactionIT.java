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
package org.silverpeas.core.security.authentication.twofactor;

import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.UserTransaction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.annotation.Bean;
import org.silverpeas.core.notification.user.server.NotificationData;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.notification.NotificationRecorder;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.util.List;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;

/**
 * Verifies the users are notified of the reset of their two-factor authentication key only once
 * the reset is committed: the notification is then sent in a new transaction, the one of the
 * reset being completed.
 */
@IntegrationTest
class TwoFactorKeyResetNotificationTransactionIT {

  private static final String HETFIELD = "2";
  private static final String HAMMETT = "3";
  /**
   * The default notification channels of the users in the settings of the tests.
   */
  private static final int CHANNELS_COUNT = 3;

  @RegisterExtension
  final NotificationRecorder notifications = new NotificationRecorder();

  @Inject
  private ResetPublisher publisher;

  @Test
  void committedResetIsNotifiedToTheUsersAfterTheCommit() throws Exception {
    UserTransaction transaction = transaction();
    transaction.begin();
    try {
      publisher.publish(HETFIELD, HAMMETT);
      assertThat(notifications.getNotifications(), is(empty()));
      transaction.commit();
    } catch (Exception e) {
      transaction.rollback();
      throw e;
    }
    assertTheUsersAreNotified(HETFIELD, HAMMETT);
  }

  @Test
  void rolledBackResetIsNotNotified() throws Exception {
    UserTransaction transaction = transaction();
    transaction.begin();
    try {
      publisher.publish(HETFIELD, HAMMETT);
    } finally {
      transaction.rollback();
    }
    await().during(1, SECONDS)
        .atMost(2, SECONDS)
        .until(() -> notifications.getNotifications().isEmpty());
  }

  @Test
  void resetOutsideATransactionIsNotified() {
    publisher.publish(HETFIELD, HAMMETT);
    assertTheUsersAreNotified(HETFIELD, HAMMETT);
  }

  private void assertTheUsersAreNotified(String... userIds) {
    await().atMost(10, SECONDS)
        .until(() -> notifications.getNotifications().size() == userIds.length * CHANNELS_COUNT);
    List<String> receivers = notifications.getNotifications().stream()
        .filter(n -> "SILVERMAIL".equals(n.getTargetChannel()))
        .map(NotificationData::getTargetReceipt)
        .toList();
    assertThat(receivers, containsInAnyOrder(userIds));
  }

  private UserTransaction transaction() throws NamingException {
    return InitialContext.doLookup("java:comp/UserTransaction");
  }

  /**
   * Publishes the reset of the two-factor authentication key of some users, as the
   * authentication service does.
   */
  @Bean
  public static class ResetPublisher {
    @Inject
    private Event<TwoFactorKeyReset> events;

    public void publish(String... userIds) {
      events.fire(new TwoFactorKeyReset(List.of(userIds)));
    }
  }
}
