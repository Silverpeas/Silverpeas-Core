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
import org.silverpeas.core.security.encryption.cipher.CryptMD5;
import org.silverpeas.core.web.util.VolatileSecurityTokenSupplier;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.StringUtil;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Navigation case : user validates his answer to his login question.
 * @author ehugonnet
 */
@Service
public class ValidationAnswerHandler extends ChangeQuestionAnswerFunctionHandler {

  /**
   * Name of the session attribute carrying the unique identifier of the user who has correctly
   * answered its personal question, and then for which the password can be reset.
   */
  static final String PASSWORD_RESET_USER_ID = "Silverpeas.PasswordReset.UserId";
  private static final String LOGIN_ERROR_DESTINATION = "/Login?ErrorCode=2";

  @Inject
  private VolatileSecurityTokenSupplier tokenSupplier;

  @Override
  public String getFunction() {
    return "ValidateAnswer";
  }

  @Override
  public String doAction(HttpServletRequest request) {
    String login = request.getParameter("Login");
    String domainId = request.getParameter("DomainId");
    String answer = request.getParameter("answer");
    if (!isPasswordResetByPersonalQuestionEnabled()) {
      return LOGIN_ERROR_DESTINATION;
    }

    try {
      String userId = getAdminService().getUserIdByLoginAndDomain(login, domainId);
      UserDetail userDetail = getAdminService().getUserDetail(userId);
      if (!hasPersonalQuestion(userDetail)) {
        // the password of a user without any personal question cannot be reset this way
        return LOGIN_ERROR_DESTINATION;
      }
      request.setAttribute("userDetail", userDetail);
      request.setAttribute("userLanguage", userDetail.getUserPreferences().getLanguage());

      if (isTheAnswerToThePersonalQuestion(answer, userDetail)) {
        var tokens = tokenSupplier.generate(ChangePasswordHandler.FUNCTION);
        request.getSession().setAttribute(PASSWORD_RESET_USER_ID, userId);
        request.setAttribute("token1", tokens.getFirst());
        request.setAttribute("token2", tokens.getSecond());
        return getGeneral().getString("userResetPasswordPage");
      } else {
        // Invalid answer.
        return performQuestionAnswerError(request, getGeneral().getString("userLoginQuestionPage"),
            userDetail);
      }
    } catch (Exception e) {
      SilverLogger.getLogger(this)
          .error("validation answer error with login {0}", new String[]{login}, e);
      return LOGIN_ERROR_DESTINATION;
    }
  }

  private static boolean hasPersonalQuestion(UserDetail user) {
    return user != null && StringUtil.isDefined(user.getLoginQuestion()) &&
        StringUtil.isDefined(user.getLoginAnswer());
  }

  private boolean isTheAnswerToThePersonalQuestion(String answer, UserDetail user) {
    if (!StringUtil.isDefined(answer)) {
      return false;
    }
    boolean encryptedAnswer = getAuthenticationSettings().getBoolean("loginAnswerEncrypted", false);
    String givenAnswer = encryptedAnswer ? CryptMD5.encrypt(answer) : answer;
    return givenAnswer.equals(user.getLoginAnswer());
  }
}
