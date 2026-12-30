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

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.silverpeas.core.notification.user.server.NotificationData;
import org.silverpeas.core.test.integration.TestExecution;

import java.util.List;

/**
 * JUnit extension recording the user notifications sent during a test instead of delivering
 * them: they are recorded as they would be given to the channels (SMTP, Silvermail, ...), one
 * {@link NotificationData} per recipient and channel. It is registered as a field of the test
 * class:
 * <pre>{@code
 *   @RegisterExtension
 *   final NotificationRecorder notifications = new NotificationRecorder();
 * }</pre>
 * As the notifications can be sent asynchronously, a test has to wait for them before checking
 * them. The notifications are recorded only for the tests running within the container.
 *
 * @author mmoquillon
 */
public class NotificationRecorder implements BeforeEachCallback, AfterEachCallback {

  @Override
  public void beforeEach(ExtensionContext context) {
    if (TestExecution.isInContainer(context)) {
      RecordingNotificationServer.startRecording();
    }
  }

  @Override
  public void afterEach(ExtensionContext context) {
    if (TestExecution.isInContainer(context)) {
      RecordingNotificationServer.stopRecording();
    }
  }

  /**
   * Gets the notifications recorded so far during the current test.
   *
   * @return the recorded notifications, in the order they were sent.
   */
  public List<NotificationData> getNotifications() {
    return RecordingNotificationServer.getRecords();
  }
}
