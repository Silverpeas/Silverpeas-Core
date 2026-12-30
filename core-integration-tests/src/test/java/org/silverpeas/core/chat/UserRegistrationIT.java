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
package org.silverpeas.core.chat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.chat.servers.ChatServer;
import org.silverpeas.core.chat.servers.DummyChatServer;
import org.silverpeas.core.chat.test.EnabledChat;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests on the registration of a user, with his contacts, in the chat server.
 */
@IntegrationTest
@ModifiesData("chat-dataset.sql")
class UserRegistrationIT {

  private final EnabledChat chat = new EnabledChat("1000", "1002");
  private DummyChatServer server;
  private ChatUsersRegistration registration;

  @BeforeEach
  void setUp() throws Exception {
    chat.enable();
    server = (DummyChatServer) ChatServer.get();
    registration = ServiceProvider.getService(ChatUsersRegistration.class);
  }

  @AfterEach
  void tearDown() {
    chat.disable();
  }

  @Test
  void registerAUserWithItsContacts() {
    User user = User.getById("1000");
    User contact = User.getById("1001");
    registration.registerUser(user);

    assertTrue(server.wasExecuted(DummyChatServer.CREATE_USER, user, contact));
    assertTrue(server.wasExecuted(DummyChatServer.CREATE_RELATION_SHIP, user, contact));
  }
}
