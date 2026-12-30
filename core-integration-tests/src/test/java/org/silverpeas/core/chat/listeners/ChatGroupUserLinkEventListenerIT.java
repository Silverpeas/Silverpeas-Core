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
package org.silverpeas.core.chat.listeners;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.user.GroupManager;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.chat.servers.ChatServer;
import org.silverpeas.core.chat.servers.DummyChatServer;
import org.silverpeas.core.chat.test.EnabledChat;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests on the registration in the chat server of the users added into a group.
 */
@IntegrationTest
@ModifiesData("/org/silverpeas/core/chat/chat-dataset.sql")
class ChatGroupUserLinkEventListenerIT {

  private static final String CHAT_GROUP = "1002";
  private static final String GROUP_WITHOUT_CHAT = "1001";

  private final EnabledChat chat = new EnabledChat("1000", CHAT_GROUP);
  private DummyChatServer server;
  private GroupManager groupManager;

  @BeforeEach
  void setUp() throws Exception {
    chat.enable();
    server = (DummyChatServer) ChatServer.get();
    groupManager = ServiceProvider.getService(GroupManager.class);
  }

  @AfterEach
  void tearDown() {
    chat.disable();
  }

  @Test
  void aUserAddedIntoAGroupWithoutChatIsNotRegistered() {
    final String userId = "1002";
    addUserInGroup(userId, GROUP_WITHOUT_CHAT);

    assertFalse(server.wasExecuted(DummyChatServer.CREATE_USER, User.getById(userId)));
  }

  @Test
  void aUserAddedIntoAChatGroupIsRegistered() {
    final String userId = "1003";
    addUserInGroup(userId, CHAT_GROUP);

    assertTrue(server.wasExecuted(DummyChatServer.CREATE_USER, User.getById(userId)));
  }

  private void addUserInGroup(String userId, String groupId) {
    Transaction.performInNew(() -> {
      assertTrue(groupManager.getAllGroupsOfUser(userId).isEmpty());
      groupManager.addUserInGroup(userId, groupId);
      return null;
    });
  }
}
