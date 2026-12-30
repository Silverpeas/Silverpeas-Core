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
package org.silverpeas.core.notification.user.server.channel.server;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.sql.SQLException;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests on the server messages sent to the sessions of the users, from the service
 * down to their persistence.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("server-message-data-set.sql")
class ServerMessageServiceIT {

  private static final String USER_ID = "1000";
  private static final String SESSION_ID = "1234";
  private static final String OTHER_SESSION_ID = "30";

  private ServerMessageService service;

  @BeforeEach
  void getTheService() {
    service = ServerMessageService.get();
  }

  @Test
  void readTheFirstMessageOfAUserSession() {
    ServerMsg message = service.read(USER_ID, SESSION_ID);

    assertThat(message, notNullValue());
    assertThat(message.getID(), is("1000"));
    assertThat(message.getWhat(), is("ALERT"));
    assertThat(message.getContent(), is("Toto chez les papoos"));
  }

  @Test
  void readOnlyTheMessagesOfTheSession() {
    ServerMsg message = service.read(USER_ID, OTHER_SESSION_ID);

    assertThat(message.getID(), is("1002"));
    assertThat(service.read(USER_ID, "9999"), nullValue());
  }

  @Test
  void pushAMessageToAUserSession() throws SQLException {
    service.push("1010", "Hello the world!", SESSION_ID);

    ServerMsg message = service.read("1010", SESSION_ID);
    assertThat(message, notNullValue());
    assertThat(message.getContent(), is("Hello the world!"));
    assertThat(storedMessagesOf("1010", SESSION_ID), contains(message.getID()));
    assertThat(service.read("1010", OTHER_SESSION_ID), nullValue());
  }

  @Test
  void theRecipientDeletesAMessage() throws SQLException {
    service.deleteById(USER_ID, "1000");

    assertThat(storedMessagesOf(USER_ID, SESSION_ID), contains("1001"));
  }

  @Test
  void aUserCannotDeleteTheMessageOfAnother() throws SQLException {
    service.deleteById("1010", "1000");

    assertThat(storedMessagesOf(USER_ID, SESSION_ID), contains("1000", "1001"));
  }

  @Test
  void deleteAllTheMessagesOfAUserSession() throws SQLException {
    service.deleteAll(USER_ID, SESSION_ID);

    assertThat(storedMessagesOf(USER_ID, SESSION_ID), empty());
    assertThat(storedMessagesOf(USER_ID, OTHER_SESSION_ID), contains("1002"));
  }

  private static List<String> storedMessagesOf(String userId, String sessionId)
      throws SQLException {
    return JdbcSqlQuery.select("id")
        .from("ST_ServerMessage")
        .where("userId = ?", Integer.parseInt(userId))
        .and("sessionId = ?", sessionId)
        .orderBy("id")
        .execute(r -> r.getString(1));
  }
}
