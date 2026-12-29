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
package org.silverpeas.core.notification.user.server.channel.popup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.notification.user.server.NotificationData;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests on the popup messages sent to the users, from the service down to their
 * persistence.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("popup-message-data-set.sql")
class PopupMessageServiceIT {

  private PopupMessageService service;

  @BeforeEach
  void getTheService() {
    service = PopupMessageService.get();
  }

  @Test
  void readTheOldestMessageOfAUser() {
    PopupMsg message = service.read("1000");

    assertThat(message, notNullValue());
    assertThat(message.getID(), is("1000"));
    assertThat(message.getWhat(), is("ALERT"));
    assertThat(message.getContent(), is("Toto chez les papoos"));
    assertThat(message.getSenderId(), is("42"));
    assertThat(message.getSenderName(), is("Toto"));
    assertThat(message.isAnswerAllowed(), is(true));
  }

  @Test
  void aUserWithoutMessagesReadsNothing() {
    assertThat(service.read("1020"), nullValue());
  }

  @Test
  void pushAMessageToAUser() throws SQLException {
    service.push("1020", notification("Hello the world!", null));

    PopupMsg message = service.read("1020");
    assertThat(message, notNullValue());
    assertThat(message.getWhat(), is("ALERT"));
    assertThat(message.getContent(), is("Hello the world!"));
    assertThat(message.getSenderId(), is("2"));
    assertThat(message.getSenderName(), is("Bart"));
    assertThat(storedMessagesOf("1020"), contains(message.getID()));
  }

  @Test
  void pushACommunicationToAUser() {
    service.push("1020", notification("Let's talk", "COMMUNICATION"));

    PopupMsg message = service.read("1020");
    assertThat(message.getWhat(), is("COMMUNICATION"));
    assertThat(message.getContent(), is("Let's talk"));
  }

  @Test
  void theRecipientDeletesAMessage() throws SQLException {
    service.deleteById("1000", "1000");

    assertThat(storedMessagesOf("1000"), contains("1001"));
    assertThat(service.read("1000").getID(), is("1001"));
  }

  @Test
  void aUserCannotDeleteTheMessageOfAnother() throws SQLException {
    service.deleteById("1010", "1000");

    assertThat(storedMessagesOf("1000"), contains("1000", "1001"));
  }

  @Test
  void deleteAllTheMessagesOfAUserSentBySilverpeas() throws SQLException {
    service.deleteAll("1000");

    assertThat(storedMessagesOf("1000"), contains("1000"));
    assertThat(storedMessagesOf("1010"), contains("1002"));
  }

  private static NotificationData notification(String message, String comment) {
    NotificationData notification = new NotificationData();
    notification.setMessage(message);
    notification.setComment(comment);
    notification.setSenderId("2");
    notification.setSenderName("Bart");
    Map<String, Object> parameters = new HashMap<>();
    parameters.put("SOURCE", "test");
    parameters.put("URL", "/test");
    notification.setTargetParam(parameters);
    return notification;
  }

  private static List<String> storedMessagesOf(String userId) throws SQLException {
    return JdbcSqlQuery.select("id")
        .from("ST_PopupMessage")
        .where("userId = ?", Integer.parseInt(userId))
        .orderBy("id")
        .execute(r -> r.getString(1));
  }
}
