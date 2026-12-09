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
package org.silverpeas.core.web.authentication.credentials;

import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.annotation.Service;
import org.silverpeas.core.security.authentication.AuthenticationCredential;
import org.silverpeas.core.web.util.VolatileSecurityTokenSupplier;
import org.silverpeas.kernel.logging.SilverLogger;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Navigation case: user has changed his password.
 * @author ehugonnet
 */
@Service
public class ChangePasswordHandler extends ChangePasswordFunctionHandler {

  /**
   * Name of the function performed by this handler. It is also the function for which the volatile
   * security tokens required by this handler are generated.
   */
  static final String FUNCTION = "ChangePassword";
  private static final String LOGIN_DESTINATION = "/Login";

  @Inject
  private VolatileSecurityTokenSupplier tokenSupplier;

  @Override
  public String getFunction() {
    return FUNCTION;
  }

  @Override
  public String doAction(HttpServletRequest request) {
    String password = request.getParameter("password");
    String checkId = request.getParameter("checkId");
    String token1 = request.getParameter("token1");
    String token2 = request.getParameter("token2");
    if (!isPasswordResetByPersonalQuestionEnabled()) {
      return LOGIN_DESTINATION;
    }
    // the password reset is only for the user who has answered its personal question before, and
    // not for the one whose the login is passed in the request
    HttpSession session = request.getSession();
    String userId = (String) session.getAttribute(ValidationAnswerHandler.PASSWORD_RESET_USER_ID);
    if (userId == null) {
      SilverLogger.getLogger(this).error("password reset without any answer validated before");
      return LOGIN_DESTINATION;
    }
    try {
      // Reset password.
      assertPasswordHasBeenCorrectlyChecked(checkId, password);
      tokenSupplier.consume(FUNCTION, token1, token2);
      session.removeAttribute(ValidationAnswerHandler.PASSWORD_RESET_USER_ID);
      UserDetail user = getAdminService().getUserDetail(userId);
      AuthenticationCredential credential = AuthenticationCredential
          .newWithAsLogin(user.getLogin())
          .withAsDomainId(user.getDomainId());
      getAuthenticator().resetPassword(credential, password);
      return "/AuthenticationServlet?Login=" + user.getLogin() + "&Password=" + password
          + "&DomainId=" + user.getDomainId();
    } catch (Exception e) {
      SilverLogger.getLogger(this)
          .error("change password error for user {0}. Error: {1}", userId, e.getMessage());
      return LOGIN_DESTINATION;
    }
  }
}
