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
package org.silverpeas.core.notification.user.server.channel.silvermail;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.PaginationPage;
import org.silverpeas.core.notification.user.server.channel.silvermail.SilvermailCriteria.QUERY_ORDER_BY;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.sql.SQLException;
import java.util.Date;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Integration tests on the inbox of the users, that is to say the messages of the SILVERMAIL
 * notification channel, from the persistence facade used by the channel and by the web pages of
 * the inbox down to the storage of the messages.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("silvermail-data-set.sql")
class SilvermailPersistenceIT {

  private static final String INBOX = "INBOX";
  private static final String USER_ID = "2";
  private static final String OTHER_USER_ID = "3";

  @Test
  void aNotificationIsStoredInTheInboxOfTheUser() throws Exception {
    SILVERMAILMessage notification = new SILVERMAILMessage();
    notification.setUserId(Long.parseLong(OTHER_USER_ID));
    notification.setSenderName("Bart");
    notification.setSubject("Hello");
    notification.setBody("Hello the world!");
    notification.setSource("Tests");
    notification.setUrl("/test");
    notification.setDate(new Date());

    SILVERMAILPersistence.addMessage(notification);

    List<SILVERMAILMessage> messages = inboxOf(OTHER_USER_ID, QUERY_ORDER_BY.RECEPTION_DATE_DESC);
    assertThat(messages, hasSize(2));
    SILVERMAILMessage message = messages.get(0);
    assertThat(message.getSubject(), is("Hello"));
    assertThat(message.getBody(), is("Hello the world!"));
    assertThat(message.getSenderName(), is("Bart"));
    assertThat(message.getSource(), is("Tests"));
    assertThat(message.getUrl(), is("/test"));
    assertThat(message.getReaden(), is(0));
    assertThat(SILVERMAILPersistence.countNotReadMessagesOfFolder(OTHER_USER_ID, INBOX), is(2L));
  }

  @Test
  void getTheMessagesOfTheInboxOfAUser() {
    List<SILVERMAILMessage> messages = inboxOf(USER_ID, QUERY_ORDER_BY.RECEPTION_DATE_ASC);

    assertThat(messages.stream().map(SILVERMAILMessage::getId).toList(),
        contains(1000L, 1001L, 1002L));
    assertThat(messages.stream().map(SILVERMAILMessage::getBody).toList(),
        contains("A new publication", "Another publication", "An idea to validate"));
    assertThat(messages.get(0).getUserLogin(), not(emptyOrNullString()));
  }

  @Test
  void getTheMessagesOfTheInboxPageByPageAndInAGivenOrder() {
    List<SILVERMAILMessage> page = SILVERMAILPersistence.getMessageOfFolder(USER_ID, INBOX,
        new PaginationPage(1, 2), QUERY_ORDER_BY.FROM_ASC);

    assertThat(page.stream().map(SILVERMAILMessage::getSenderName).toList(),
        contains("Administrateur", "Toto Loufoc"));
  }

  @Test
  void countTheUnreadMessagesOfAUser() {
    assertThat(SILVERMAILPersistence.countNotReadMessagesOfFolder(USER_ID, INBOX), is(2L));
    assertThat(SILVERMAILPersistence.countNotReadMessagesOfFolder("1000", INBOX), is(0L));
  }

  @Test
  void readAMessageMarksItAsRead() {
    SILVERMAILMessage message = SILVERMAILPersistence.getMessageAndMarkAsRead(USER_ID, 1000);

    assertThat(message.getBody(), is("A new publication"));
    assertThat(SILVERMAILPersistence.getMessage(USER_ID, 1000).getReaden(), is(1));
    assertThat(SILVERMAILPersistence.countNotReadMessagesOfFolder(USER_ID, INBOX), is(1L));
  }

  @Test
  void aUserCannotReadTheMessageOfAnother() {
    assertThrows(RuntimeException.class, () -> SILVERMAILPersistence.getMessage(USER_ID, 1003));
  }

  @Test
  void markAllTheMessagesOfTheInboxAsRead() {
    SILVERMAILPersistence.markAllMessagesAsRead(USER_ID);

    assertThat(SILVERMAILPersistence.countNotReadMessagesOfFolder(USER_ID, INBOX), is(0L));
    assertThat(SILVERMAILPersistence.countNotReadMessagesOfFolder(OTHER_USER_ID, INBOX), is(1L));
  }

  @Test
  void markOnlyTheMessagesOfTheUserAsRead() {
    SILVERMAILPersistence.markMessagesAsRead(USER_ID, List.of("1000", "1003"));

    assertThat(SILVERMAILPersistence.countNotReadMessagesOfFolder(USER_ID, INBOX), is(1L));
    assertThat(SILVERMAILPersistence.countNotReadMessagesOfFolder(OTHER_USER_ID, INBOX), is(1L));
  }

  @Test
  void deleteOnlyTheMessagesOfTheUser() throws SQLException {
    SILVERMAILPersistence.deleteMessages(USER_ID, List.of("1000", "1003"));

    assertThat(storedMessages(), contains("1001", "1002", "1003"));
  }

  @Test
  void deleteAMessage() throws SQLException {
    SILVERMAILPersistence.deleteMessage(USER_ID, 1002);

    assertThat(storedMessages(), contains("1000", "1001", "1003"));
  }

  @Test
  void aUserCannotDeleteTheMessageOfAnother() throws SQLException {
    assertThrows(RuntimeException.class, () -> SILVERMAILPersistence.deleteMessage(USER_ID, 1003));

    assertThat(storedMessages(), hasSize(4));
  }

  @Test
  void deleteAllTheMessagesOfTheInbox() throws SQLException {
    SILVERMAILPersistence.deleteAllMessagesInFolder(USER_ID);

    assertThat(storedMessages(), contains("1003"));
  }

  private static List<SILVERMAILMessage> inboxOf(String userId, QUERY_ORDER_BY order) {
    return SILVERMAILPersistence.getMessageOfFolder(userId, INBOX, null, order);
  }

  private static List<String> storedMessages() throws SQLException {
    return JdbcSqlQuery.select("id")
        .from("ST_SilverMailMessage")
        .orderBy("id")
        .execute(r -> r.getString(1));
  }
}
