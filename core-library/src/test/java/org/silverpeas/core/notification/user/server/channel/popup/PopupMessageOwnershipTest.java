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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.security.authorization.ForbiddenRuntimeException;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests on the checks ensuring a user can read and delete only the popup messages he is the
 * recipient of.
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class PopupMessageOwnershipTest {

  private static final String RECIPIENT_ID = "2043";
  private static final String OTHER_USER_ID = "2044";
  private static final String MESSAGE_ID = "22";
  private static final String UNKNOWN_MESSAGE_ID = "666";

  @TestManagedMock
  OrganizationController organizationController;

  @TestManagedMock
  POPUPMessageBeanRepository repository;

  @TestedBean
  DefaultPopupMessageService service;

  private POPUPMessageBean message;

  @BeforeEach
  void setUpMessage() {
    message = mock(POPUPMessageBean.class);
    when(message.getId()).thenReturn(MESSAGE_ID);
    when(message.getUserId()).thenReturn(Long.parseLong(RECIPIENT_ID));
    when(message.getBody()).thenReturn("not a long text identifier");
    when(repository.getById(MESSAGE_ID)).thenReturn(message);
  }

  @Test
  @DisplayName("A user cannot read the popup message of another user")
  void readOfAnotherUserMessageIsForbidden() {
    long messageId = Long.parseLong(MESSAGE_ID);
    assertThrows(ForbiddenRuntimeException.class,
        () -> POPUPPersistence.getMessage(OTHER_USER_ID, messageId));
  }

  @Test
  @DisplayName("An unknown popup message cannot be read")
  void readOfUnknownMessageIsForbidden() {
    long messageId = Long.parseLong(UNKNOWN_MESSAGE_ID);
    assertThrows(ForbiddenRuntimeException.class,
        () -> POPUPPersistence.getMessage(RECIPIENT_ID, messageId));
  }

  @Test
  @DisplayName("A user can read his own popup message")
  void readOfOwnMessageIsDone() throws POPUPException {
    POPUPMessage read = POPUPPersistence.getMessage(RECIPIENT_ID, Long.parseLong(MESSAGE_ID));
    assertThat(read.getId(), is(Long.parseLong(MESSAGE_ID)));
    assertThat(read.getUserId(), is(Long.parseLong(RECIPIENT_ID)));
    assertThat(read.getBody(), is("not a long text identifier"));
  }

  @Test
  @DisplayName("A user cannot delete the popup message of another user")
  void deletionOfAnotherUserMessageIsIgnored() {
    service.deleteById(OTHER_USER_ID, MESSAGE_ID);
    verify(repository, never()).delete(any(POPUPMessageBean.class));
  }

  @Test
  @DisplayName("The deletion of an unknown popup message does nothing")
  void deletionOfUnknownMessageIsIgnored() {
    service.deleteById(RECIPIENT_ID, UNKNOWN_MESSAGE_ID);
    verify(repository, never()).delete(any(POPUPMessageBean.class));
  }

  @Test
  @DisplayName("A user can delete his own popup message")
  void deletionOfOwnMessageIsDone() {
    service.deleteById(RECIPIENT_ID, MESSAGE_ID);
    verify(repository).delete(message);
  }
}
