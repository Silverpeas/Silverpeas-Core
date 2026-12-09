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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.admin.user.service.UserProvider;
import org.silverpeas.core.personalization.UserPreferences;
import org.silverpeas.core.security.authentication.AuthenticationCredential;
import org.silverpeas.core.security.authentication.AuthenticationService;
import org.silverpeas.core.security.authentication.password.ForgottenPasswordMailManager;
import org.silverpeas.core.security.authentication.password.service.PasswordRulesService;
import org.silverpeas.core.security.authorization.ForbiddenRuntimeException;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.web.util.VolatileSecurityTokenSupplier;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.kernel.test.extension.SettingBundleStub;
import org.silverpeas.kernel.util.Pair;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Tests on the reset of a forgotten password by answering the personal question of the user: the
 * display of the question, the validation of the answer and the effective reset of the password.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class PasswordResetByPersonalQuestionTest {

  private static final String DOMAIN_ID = "0";
  private static final String TOKEN_ID = "token-id";
  private static final String TOKEN_VALUE = "token-value";
  private static final String CHECK_ID = "check-id";
  private static final String NEW_PASSWORD = "N3w-Passw0rd!";
  private static final String QUESTION_PAGE = "/defaultLoginQuestion.jsp";
  private static final String RESET_PAGE = "/defaultResetPassword.jsp";

  @RegisterExtension
  SettingBundleStub generalLook = new SettingBundleStub(
      ResourceLocator.getSettingBundle("org.silverpeas.lookAndFeel.generalLook"))
      .put("forgottenPwdActive", "personalQuestion");

  @TestManagedMock
  private Administration admin;
  @TestManagedMock
  private ForgottenPasswordMailManager mailManager;
  @TestManagedMock
  private AuthenticationService authenticator;
  @TestManagedMock
  private PasswordRulesService passwordRules;
  @TestManagedMock
  private VolatileSecurityTokenSupplier tokenSupplier;

  @TestedBean
  private LoginQuestionHandler loginQuestionHandler;
  @TestedBean
  private ValidationAnswerHandler validationAnswerHandler;
  @TestedBean
  private ChangePasswordHandler changePasswordHandler;

  private final Map<String, Object> sessionAttributes = new HashMap<>();
  private UserDetail userWithQuestion;

  @BeforeEach
  void setUpUsersAndTokens() throws Exception {
    userWithQuestion = aUser("1", "jdoe", "Name of my first pet?", "Rex");
    aUser("2", "nobody", "", "");

    when(tokenSupplier.generate(ChangePasswordHandler.FUNCTION))
        .thenReturn(Pair.of(TOKEN_ID, TOKEN_VALUE));
    doThrow(new ForbiddenRuntimeException("The security token doesn't match!"))
        .when(tokenSupplier).consume(any(), any(), any());
    doNothing().when(tokenSupplier).consume(ChangePasswordHandler.FUNCTION, TOKEN_ID, TOKEN_VALUE);
    when(passwordRules.isChecked(CHECK_ID, NEW_PASSWORD)).thenReturn(true);
  }


  @Test
  void theQuestionOfTheUserIsDisplayed() {
    String destination = loginQuestionHandler.doAction(aRequestFor("jdoe"));
    assertThat(destination, is(QUESTION_PAGE));
  }

  @Test
  void noQuestionIsDisplayedForAUserWithoutQuestion() {
    String destination = loginQuestionHandler.doAction(aRequestFor("nobody"));
    assertThat(destination, is(not(QUESTION_PAGE)));
  }

  @Test
  void noQuestionIsDisplayedWhenThePasswordResetByQuestionIsDisabled() {
    generalLook.put("forgottenPwdActive", "reinit");
    String destination = loginQuestionHandler.doAction(aRequestFor("jdoe"));
    assertThat(destination, is(not(QUESTION_PAGE)));
  }


  @Test
  void theRightAnswerAllowsTheUserToResetItsPassword() {
    HttpServletRequest request = aRequestFor("jdoe");
    when(request.getParameter("answer")).thenReturn("Rex");

    String destination = validationAnswerHandler.doAction(request);

    assertThat(destination, is(RESET_PAGE));
    verify(request).setAttribute("token1", TOKEN_ID);
    verify(request).setAttribute("token2", TOKEN_VALUE);
    assertThat(sessionAttributes.get(ValidationAnswerHandler.PASSWORD_RESET_USER_ID),
        is(userWithQuestion.getId()));
  }

  @Test
  void anEmptyAnswerIsRefusedForAUserWithoutQuestion() {
    HttpServletRequest request = aRequestFor("nobody");
    when(request.getParameter("answer")).thenReturn("");

    String destination = validationAnswerHandler.doAction(request);

    assertThePasswordResetIsNotAllowed(destination);
  }

  @Test
  void noAnswerIsRefusedForAUserWithoutQuestion() {
    String destination = validationAnswerHandler.doAction(aRequestFor("nobody"));
    assertThePasswordResetIsNotAllowed(destination);
  }

  @Test
  void anEmptyAnswerIsRefusedForAUserWithAQuestion() {
    HttpServletRequest request = aRequestFor("jdoe");
    when(request.getParameter("answer")).thenReturn("");

    String destination = validationAnswerHandler.doAction(request);

    assertThePasswordResetIsNotAllowed(destination);
  }

  @Test
  void aWrongAnswerIsRefused() {
    HttpServletRequest request = aRequestFor("jdoe");
    when(request.getParameter("answer")).thenReturn("Medor");

    String destination = validationAnswerHandler.doAction(request);

    assertThePasswordResetIsNotAllowed(destination);
  }

  @Test
  void theRightAnswerIsRefusedWhenThePasswordResetByQuestionIsDisabled() {
    generalLook.put("forgottenPwdActive", "reinit");
    HttpServletRequest request = aRequestFor("jdoe");
    when(request.getParameter("answer")).thenReturn("Rex");

    String destination = validationAnswerHandler.doAction(request);

    assertThePasswordResetIsNotAllowed(destination);
  }

  private void assertThePasswordResetIsNotAllowed(String destination) {
    assertThat(destination, is(not(RESET_PAGE)));
    verify(tokenSupplier, never()).generate(any());
    assertThat(sessionAttributes.isEmpty(), is(true));
  }


  @Test
  void thePasswordOfTheUserHavingAnsweredIsReset() throws Exception {
    sessionAttributes.put(ValidationAnswerHandler.PASSWORD_RESET_USER_ID,
        userWithQuestion.getId());

    String destination = changePasswordHandler.doAction(aPasswordResetRequestFor("jdoe"));

    AuthenticationCredential credential = theCredentialWhosePasswordIsReset();
    assertThat(credential.getLogin(), is("jdoe"));
    assertThat(credential.getDomainId(), is(DOMAIN_ID));
    assertThat(destination, startsWith("/AuthenticationServlet?Login=jdoe&"));
    assertThat(sessionAttributes.isEmpty(), is(true));
  }

  @Test
  void onlyThePasswordOfTheUserHavingAnsweredIsReset() throws Exception {
    sessionAttributes.put(ValidationAnswerHandler.PASSWORD_RESET_USER_ID,
        userWithQuestion.getId());

    changePasswordHandler.doAction(aPasswordResetRequestFor("nobody"));

    AuthenticationCredential credential = theCredentialWhosePasswordIsReset();
    assertThat(credential.getLogin(), is("jdoe"));
  }

  @Test
  void noPasswordIsResetWithoutAnyAnswerValidatedBefore() throws Exception {
    String destination = changePasswordHandler.doAction(aPasswordResetRequestFor("jdoe"));

    assertThat(destination, is("/Login"));
    verify(authenticator, never()).resetPassword(any(), any());
  }

  @Test
  void noPasswordIsResetWithInvalidTokens() throws Exception {
    sessionAttributes.put(ValidationAnswerHandler.PASSWORD_RESET_USER_ID,
        userWithQuestion.getId());
    HttpServletRequest request = aPasswordResetRequestFor("jdoe");
    when(request.getParameter("token2")).thenReturn("another-value");

    String destination = changePasswordHandler.doAction(request);

    assertThat(destination, is("/Login"));
    verify(authenticator, never()).resetPassword(any(), any());
  }

  @Test
  void noPasswordIsResetWhenThePasswordResetByQuestionIsDisabled() throws Exception {
    generalLook.put("forgottenPwdActive", "reinit");
    sessionAttributes.put(ValidationAnswerHandler.PASSWORD_RESET_USER_ID,
        userWithQuestion.getId());

    String destination = changePasswordHandler.doAction(aPasswordResetRequestFor("jdoe"));

    assertThat(destination, is("/Login"));
    verify(authenticator, never()).resetPassword(any(), any());
  }

  private AuthenticationCredential theCredentialWhosePasswordIsReset() throws Exception {
    ArgumentCaptor<AuthenticationCredential> credential =
        ArgumentCaptor.forClass(AuthenticationCredential.class);
    verify(authenticator).resetPassword(credential.capture(), eq(NEW_PASSWORD));
    return credential.getValue();
  }

  private UserDetail aUser(String id, String login, String question, String answer)
      throws Exception {
    UserDetail user = mock(UserDetail.class);
    when(user.getId()).thenReturn(id);
    when(user.getLogin()).thenReturn(login);
    when(user.getDomainId()).thenReturn(DOMAIN_ID);
    when(user.getLoginQuestion()).thenReturn(question);
    when(user.getLoginAnswer()).thenReturn(answer);
    when(user.getUserPreferences()).thenReturn(mock(UserPreferences.class));
    when(admin.getUserIdByLoginAndDomain(login, DOMAIN_ID)).thenReturn(id);
    when(admin.getUserDetail(id)).thenReturn(user);
    when(UserProvider.get().getUser(id)).thenReturn(user);
    return user;
  }

  private HttpServletRequest aRequestFor(String login) {
    HttpServletRequest request = mock(HttpServletRequest.class);
    HttpSession session = mock(HttpSession.class);
    when(request.getSession()).thenReturn(session);
    when(request.getSession(anyBoolean())).thenReturn(session);
    when(session.getAttribute(anyString()))
        .then(i -> sessionAttributes.get(i.<String>getArgument(0)));
    doAnswer(i -> sessionAttributes.put(i.getArgument(0), i.getArgument(1)))
        .when(session).setAttribute(anyString(), any());
    doAnswer(i -> sessionAttributes.remove(i.<String>getArgument(0)))
        .when(session).removeAttribute(anyString());
    when(request.getParameter("Login")).thenReturn(login);
    when(request.getParameter("DomainId")).thenReturn(DOMAIN_ID);
    return request;
  }

  private HttpServletRequest aPasswordResetRequestFor(String login) {
    HttpServletRequest request = aRequestFor(login);
    when(request.getParameter("password")).thenReturn(NEW_PASSWORD);
    when(request.getParameter("checkId")).thenReturn(CHECK_ID);
    when(request.getParameter("token1")).thenReturn(TOKEN_ID);
    when(request.getParameter("token2")).thenReturn(TOKEN_VALUE);
    return request;
  }
}
