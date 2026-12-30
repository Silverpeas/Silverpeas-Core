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
package org.silverpeas.core.webapi.workflow;

import org.silverpeas.core.notification.user.server.NotificationData;
import org.silverpeas.core.test.integration.notification.NotificationRecorder;

import java.util.List;
import java.util.Map;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;

import static org.silverpeas.core.test.integration.data.CommonDataSet.HAMMETT_API_TOKEN;
import static org.silverpeas.core.test.integration.data.CommonDataSet.HOMER_API_TOKEN;

/**
 * The data of the integration tests on the {@link ReplacementResource} web service, as loaded by
 * the {@code replacement-resource-dataset.sql} data set, and the URIs of the replacements.
 * @author mmoquillon
 */
final class ReplacementResources {

  static final String DATA_SET = "replacement-resource-dataset.sql";

  static final String HOMER = "4";
  static final String HETFIELD = "2";
  static final String HAMMETT = "3";
  /**
   * Supervisor of both the workflow instances.
   */
  static final String MARGE = "7";

  static final String WORKFLOW_1024 = "workflow1024";
  static final String WORKFLOW_1042 = "workflow1042";
  static final String UNKNOWN_WORKFLOW = "workflow1032";

  private static final Map<String, String> API_TOKENS = Map.of(
      HOMER, HOMER_API_TOKEN,
      HAMMETT, HAMMETT_API_TOKEN,
      HETFIELD, "2b9e6f3c7d1a4e8f9a0b1c2d3e4f5a6b",
      MARGE, "7c3d9e1f2a4b4c6d8e0f1a2b3c4d5e6f");

  private ReplacementResources() {
  }

  static String apiTokenOf(final String userId) {
    return API_TOKENS.get(userId);
  }

  static String replacementsUri(final String workflowId) {
    return "workflow/" + workflowId + "/replacements";
  }

  static String replacementUri(final String workflowId, final String replacementId) {
    return replacementsUri(workflowId) + "/" + replacementId;
  }

  static String withIncumbent(final String replacementsUri, final String incumbentId) {
    return withParameter(replacementsUri, "incumbent", incumbentId);
  }

  static String withSubstitute(final String replacementsUri, final String substituteId) {
    return withParameter(replacementsUri, "substitute", substituteId);
  }

  private static String withParameter(final String uri, final String name, final String value) {
    final String sep = uri.contains("?") ? "&" : "?";
    return uri + sep + name + "=" + value;
  }

  /**
   * Asserts the specified users are notified about a replacement, within their Silvermail
   * inbox. The notifications being sent once the transaction committed, they are awaited.
   * @param notifications the recorder of the notifications.
   * @param userIds the unique identifiers of the users to notify.
   */
  static void assertTheUsersAreNotified(final NotificationRecorder notifications,
      final String... userIds) {
    await().atMost(10, SECONDS)
        .untilAsserted(() -> assertThat(silvermailReceivers(notifications),
            containsInAnyOrder(userIds)));
  }

  private static List<String> silvermailReceivers(final NotificationRecorder notifications) {
    return notifications.getNotifications()
        .stream()
        .filter(n -> "SILVERMAIL".equals(n.getTargetChannel()))
        .map(NotificationData::getTargetReceipt)
        .toList();
  }
}
