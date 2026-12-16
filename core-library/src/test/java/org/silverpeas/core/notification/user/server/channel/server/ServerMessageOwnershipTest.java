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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests on the checks ensuring a user can delete only the server messages he is the
 * recipient of.
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class ServerMessageOwnershipTest {

  private static final String RECIPIENT_ID = "2043";
  private static final String OTHER_USER_ID = "2044";
  private static final String MESSAGE_ID = "12";
  private static final String UNKNOWN_MESSAGE_ID = "666";

  @TestManagedMock
  ServerMessageBeanRepository repository;

  @TestedBean
  DefaultServerMessageService service;

  private ServerMessageBean message;

  @BeforeEach
  void setUpMessage() {
    message = mock(ServerMessageBean.class);
    when(message.getId()).thenReturn(MESSAGE_ID);
    when(message.getUserId()).thenReturn(Long.parseLong(RECIPIENT_ID));
    when(message.getBody()).thenReturn("not a long text identifier");
    when(repository.getById(MESSAGE_ID)).thenReturn(message);
  }

  @Test
  @DisplayName("A user cannot delete the server message of another user")
  void deletionOfAnotherUserMessageIsIgnored() {
    service.deleteById(OTHER_USER_ID, MESSAGE_ID);
    verify(repository, never()).delete(any(ServerMessageBean.class));
  }

  @Test
  @DisplayName("The deletion of an unknown server message does nothing")
  void deletionOfUnknownMessageIsIgnored() {
    service.deleteById(RECIPIENT_ID, UNKNOWN_MESSAGE_ID);
    verify(repository, never()).delete(any(ServerMessageBean.class));
  }

  @Test
  @DisplayName("A user can delete his own server message")
  void deletionOfOwnMessageIsDone() {
    service.deleteById(RECIPIENT_ID, MESSAGE_ID);
    verify(repository).delete(message);
  }
}
