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
package org.silverpeas.core.chat.servers;

import jakarta.annotation.Priority;
import jakarta.enterprise.inject.Alternative;
import jakarta.interceptor.Interceptor;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.annotation.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The chat server of the integration tests, in place of the remote XMPP server: it records the
 * operations asked by Silverpeas so that the tests can check them. A user created by it is
 * then known as existing in the chat server, as with an actual server.
 * <p>
 * The chat is disabled in the settings of Silverpeas: this server is then called only by the
 * tests enabling it. They have to clear it after them.
 * </p>
 *
 * @author mmoquillon
 */
@DefaultChatServer
@Service
@Alternative
@Priority(Interceptor.Priority.APPLICATION + 10)
public class DummyChatServer implements ChatServer {

  public static final String CREATE_USER = "createUser";
  public static final String DELETE_USER = "deleteUser";
  public static final String CREATE_RELATION_SHIP = "createRelationShip";
  public static final String DELETE_RELATION_SHIP = "deleteRelationShip";

  private final Map<String, List<User>> events = new HashMap<>();
  private final List<User> existingUsers = new ArrayList<>();

  /**
   * Forgets all the operations recorded until now and all the users created.
   */
  public synchronized void clear() {
    this.events.clear();
    this.existingUsers.clear();
  }

  /**
   * Was the specified operation executed with exactly the given users, in the given order? For a
   * user operation, the users are those of all its executions; for a relationship operation, they
   * are those of its last execution.
   * @param method the name of the operation.
   * @param users the expected users.
   * @return true if the operation was executed with the users, false otherwise.
   */
  public synchronized boolean wasExecuted(final String method, final User... users) {
    return events.getOrDefault(method, List.of()).equals(List.of(users));
  }

  @Override
  public synchronized void createUser(final User user) {
    events.computeIfAbsent(CREATE_USER, k -> new ArrayList<>()).add(user);
    existingUsers.add(user);
  }

  @Override
  public synchronized void deleteUser(final User user) {
    events.computeIfAbsent(DELETE_USER, k -> new ArrayList<>()).add(user);
    existingUsers.remove(user);
  }

  @Override
  public synchronized void createRelationShip(final User user1, final User user2) {
    events.put(CREATE_RELATION_SHIP, List.of(user1, user2));
  }

  @Override
  public synchronized void deleteRelationShip(final User user1, final User user2) {
    events.put(DELETE_RELATION_SHIP, List.of(user1, user2));
  }

  @Override
  public synchronized boolean isUserExisting(final User user) {
    return existingUsers.contains(user);
  }
}
