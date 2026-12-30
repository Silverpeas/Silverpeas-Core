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
package org.silverpeas.core.chat.test;

import org.silverpeas.core.chat.servers.ChatServer;
import org.silverpeas.core.chat.servers.DummyChatServer;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.test.extension.SettingBundleStub;

/**
 * Enables the chat in Silverpeas for some groups of users during a test: the chat is disabled in
 * the settings of Silverpeas. The users of the domain 0 are mapped to a XMPP domain, and the chat
 * server is the {@link DummyChatServer}.
 *
 * @author mmoquillon
 */
public class EnabledChat {

  private final SettingBundleStub settings;

  /**
   * Prepares the chat for the specified groups of users.
   * @param allowedGroupIds the unique identifiers of the groups allowed to use the chat.
   */
  public EnabledChat(String... allowedGroupIds) {
    settings = new SettingBundleStub(
        ResourceLocator.getSettingBundle("org.silverpeas.chat.settings.chat"))
        .put("chat.enable", "true")
        .put("chat.xmpp.rest", "/api/")
        .put("chat.xmpp.httpBind", "/http-bind/")
        .put("chat.xmpp.domain.0", "im.silverpeas.net")
        .put("chat.xmpp.domain.groups", String.join(", ", allowedGroupIds));
  }

  /**
   * Enables the chat. To call in the container, before the test.
   * @throws Exception if the settings cannot be stubbed.
   */
  public void enable() throws Exception {
    settings.beforeEach(null);
  }

  /**
   * Disables the chat and clears the chat server. To call in the container, after the test.
   */
  public void disable() {
    try {
      settings.afterEach(null);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    } finally {
      ((DummyChatServer) ChatServer.get()).clear();
    }
  }
}
