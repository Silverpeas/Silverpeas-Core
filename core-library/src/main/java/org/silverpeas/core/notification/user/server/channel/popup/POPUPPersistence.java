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

import org.silverpeas.core.admin.service.OrganizationControllerProvider;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.exception.SilverpeasException;
import org.silverpeas.core.persistence.jdbc.LongText;
import org.silverpeas.core.security.authorization.ForbiddenRuntimeException;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.kernel.logging.SilverLogger;

public class POPUPPersistence {

  private POPUPPersistence() {
  }

  private static POPUPMessageBeanRepository getRepository() {
    return ServiceProvider.getService(POPUPMessageBeanRepository.class);
  }

  /**
   * Gets the popup message with the specified identifier that was sent to the given user.
   * @param userId the identifier of the user who is the recipient of the message.
   * @param msgId the identifier of the message.
   * @return the popup message.
   * @throws ForbiddenRuntimeException if no such message was sent to the given user.
   * @throws POPUPException if the message cannot be read.
   */
  public static POPUPMessage getMessage(String userId, long msgId) throws POPUPException {
    POPUPMessageBean smb = getRepository().getById(String.valueOf(msgId));
    if (smb == null || !String.valueOf(smb.getUserId()).equals(userId)) {
      throw new ForbiddenRuntimeException(
          "User " + userId + " isn't the recipient of the popup message " + msgId);
    }
    try {
      POPUPMessage result = new POPUPMessage();
      result.setId(Long.parseLong(smb.getId()));
      result.setUserId(smb.getUserId());
      result.setUserLogin(getUserLogin(smb.getUserId()));
      result.setSenderId(smb.getSenderId());
      result.setSenderName(smb.getSenderName());
      result.setBody(getBody(smb));
      result.setAnswerAllowed(smb.getAnswerAllowed());
      result.setUrl(smb.getUrl());
      result.setSource(smb.getSource());
      result.setDate(smb.getMsgDate());
      result.setTime(smb.getMsgTime());
      return result;
    } catch (Exception e) {
      throw new POPUPException("POPUPPersistence.getMessage()",
          SilverpeasException.ERROR, "POPUP.EX_CANT_READ_MSG", "MsgId=" + msgId, e);
    }
  }

  /**
   * Gets the body of the specified message: either the long text it refers to or, if the body
   * isn't a reference to a long text, the body itself.
   */
  private static String getBody(POPUPMessageBean smb) {
    try {
      int longTextId = Integer.parseInt(smb.getBody());
      return LongText.getLongText(longTextId);
    } catch (NumberFormatException e) {
      return smb.getBody();
    } catch (Exception e) {
      SilverLogger.getLogger(POPUPPersistence.class).error(e);
      return smb.getBody();
    }
  }

  private static String getUserLogin(long userId) {
    UserDetail ud = OrganizationControllerProvider.getOrganisationController()
        .getUserDetail(Long.toString(userId));
    return ud != null ? ud.getLogin() : "";
  }
}
