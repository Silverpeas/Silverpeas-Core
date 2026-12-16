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
package org.silverpeas.web.notificationserver.channel.popup;

import org.silverpeas.core.notification.user.server.channel.popup.POPUPException;
import org.silverpeas.core.notification.user.server.channel.popup.POPUPMessage;
import org.silverpeas.core.notification.user.server.channel.popup.POPUPPersistence;
import org.silverpeas.core.util.URLUtil;
import org.silverpeas.core.web.mvc.controller.AbstractComponentSessionController;
import org.silverpeas.core.web.mvc.controller.ComponentContext;
import org.silverpeas.core.web.mvc.controller.MainSessionController;

/**
 * Class declaration
 * @author
 * @version %I%, %G%
 */
public class POPUPSessionController extends AbstractComponentSessionController {
  protected String currentFunction;

  /**
   * Constructor declaration
   * @see
   */
  public POPUPSessionController(MainSessionController mainSessionCtrl,
      ComponentContext context) {
    super(mainSessionCtrl, context,
        "org.silverpeas.notificationserver.channel.popup.multilang.popup",
        "org.silverpeas.notificationserver.channel.popup.settings.popupIcons");
    setComponentRootName(URLUtil.CMP_POPUP);
  }

  protected String getComponentInstName() {
    return URLUtil.CMP_POPUP;
  }

  /**
   * Method declaration
   * @param currentFunction
   * @see
   */
  public void setCurrentFunction(String currentFunction) {
    this.currentFunction = currentFunction;
  }

  /**
   * Method declaration
   * @return
   * @see
   */
  public String getCurrentFunction() {
    return currentFunction;
  }

  /**
   * Gets the popup message with the specified identifier that was sent to the current user.
   * @param messageId the identifier of the message.
   * @return the popup message.
   * @throws org.silverpeas.core.security.authorization.ForbiddenRuntimeException if no such
   * message was sent to the current user.
   * @throws POPUPException if the message cannot be read.
   */
  public POPUPMessage getMessage(long messageId) throws POPUPException {
    return POPUPPersistence.getMessage(getUserId(), messageId);
  }

}
