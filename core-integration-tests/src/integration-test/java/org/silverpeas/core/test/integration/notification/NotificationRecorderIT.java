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
package org.silverpeas.core.test.integration.notification;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.notification.NotificationException;
import org.silverpeas.core.notification.user.client.NotificationMetaData;
import org.silverpeas.core.notification.user.client.NotificationParameters;
import org.silverpeas.core.notification.user.client.NotificationSender;
import org.silverpeas.core.notification.user.client.UserRecipient;
import org.silverpeas.core.notification.user.server.NotificationData;
import org.silverpeas.core.notification.user.server.NotificationServer;
import org.silverpeas.core.notification.user.server.NotificationServerException;
import org.silverpeas.core.test.integration.IntegrationTest;

import java.util.List;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;

/**
 * Integration tests on the recording of the user notifications by {@link NotificationRecorder}:
 * the notifications sent during the test are recorded instead of being delivered. The default
 * channels of the users are SMTP, SERVER and SILVERMAIL in the settings of the tests.
 *
 * @author mmoquillon
 */
@IntegrationTest
class NotificationRecorderIT {

  private static final String HOMER = "4";
  private static final String TITLE = "A notification to record";
  private static final String CONTENT = "Recorded content";

  @RegisterExtension
  final NotificationRecorder notifications = new NotificationRecorder();

  @Test
  void noNotificationIsRecordedAtTheStartOfATest() {
    assertThat(notifications.getNotifications(), is(empty()));
  }

  @Test
  void aNotificationAddedToTheServerIsRecorded() throws NotificationServerException {
    NotificationData data = new NotificationData();
    data.setTargetChannel("SILVERMAIL");
    data.setTargetReceipt(HOMER);
    data.setMessage(TITLE);

    NotificationServer.get().addNotification(data);

    assertThat(notifications.getNotifications(), contains(data));
  }

  @Test
  void aNotificationSentToAUserIsRecordedForEachOfItsDefaultChannels()
      throws NotificationException {
    NotificationMetaData metaData =
        new NotificationMetaData(NotificationParameters.PRIORITY_NORMAL, TITLE, CONTENT);
    metaData.setSender("1");
    metaData.addUserRecipient(new UserRecipient(HOMER));

    new NotificationSender(null).notifyUser(metaData);

    await().atMost(10, SECONDS).until(() -> notifications.getNotifications().size() == 3);
    List<NotificationData> sent = notifications.getNotifications();
    assertThat(sent.stream().map(NotificationData::getTargetChannel).toList(),
        containsInAnyOrder("SMTP", "SERVER", "SILVERMAIL"));
    NotificationData silvermail = sent.stream()
        .filter(d -> "SILVERMAIL".equals(d.getTargetChannel()))
        .findFirst()
        .orElseThrow();
    assertThat(silvermail.getTargetReceipt(), is(HOMER));
    assertThat(silvermail.getTargetParam().get("SUBJECT"), is(TITLE));
    assertThat(silvermail.getMessage(), startsWith(CONTENT));
  }
}
