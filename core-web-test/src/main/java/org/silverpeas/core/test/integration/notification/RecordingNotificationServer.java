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

import jakarta.annotation.Priority;
import jakarta.enterprise.inject.Alternative;
import jakarta.interceptor.Interceptor;
import org.silverpeas.core.annotation.Bean;
import org.silverpeas.core.notification.user.server.NotificationData;
import org.silverpeas.core.notification.user.server.NotificationServer;
import org.silverpeas.core.notification.user.server.NotificationServerException;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The notification server of the integration tests. While the recording is off, it delivers the
 * notifications as the actual server does. While it is on, it records them instead of delivering
 * them. The recording is switched on and off by the {@link NotificationRecorder} extension.
 * <p>
 * The server is a dependent bean: the recording state is shared by all its instances, and by all
 * the threads, as the notifications can be sent asynchronously.
 * </p>
 *
 * @author mmoquillon
 */
@Bean
@Alternative
@Priority(Interceptor.Priority.APPLICATION + 10)
public class RecordingNotificationServer extends NotificationServer {

  private static final List<NotificationData> RECORDS = new CopyOnWriteArrayList<>();
  private static volatile boolean recording = false;

  /**
   * Hidden constructor for the IoC container.
   */
  protected RecordingNotificationServer() {
    super();
  }

  @Override
  public long addNotification(NotificationData data) throws NotificationServerException {
    if (recording) {
      RECORDS.add(data);
      return 0;
    }
    return super.addNotification(data);
  }

  static void startRecording() {
    RECORDS.clear();
    recording = true;
  }

  static void stopRecording() {
    recording = false;
    RECORDS.clear();
  }

  static List<NotificationData> getRecords() {
    return List.copyOf(RECORDS);
  }
}
