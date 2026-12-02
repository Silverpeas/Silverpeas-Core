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
package org.silverpeas.core.webapi.pdc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.web.rs.RESTRequestContext;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.WebApplicationException;

import static org.apache.commons.lang3.reflect.FieldUtils.writeField;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the authorization to request the web resources on the PdC classification of a
 * content and on the predefined PdC classification: reading them requires only an access to the
 * application whereas changing them requires the rights to do so.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class PdcClassificationResourcesAuthorizationTest {

  private static final String COMPONENT_ID = "kmelia1";
  private static final String CONTENT_ID = "1";
  private static final String NODE_ID = "3";

  @TestManagedMock
  private PdcServiceProvider pdcServiceProvider;
  @TestManagedMock
  private PdcClassificationRights rights;
  @TestedBean
  private ClassificationResource4Test classificationResource;
  @TestedBean
  private PredefinedClassificationResource4Test predefinedClassificationResource;

  private final User user = mock(User.class);
  private final HttpServletRequest request = mock(HttpServletRequest.class);
  private final UserPrivilegeValidation validation = mock(UserPrivilegeValidation.class);

  @BeforeEach
  void setUpTheRequest() throws IllegalAccessException {
    RESTRequestContext context = mock(RESTRequestContext.class);
    when(context.getUser()).thenReturn(user);
    classificationResource.with(context, request);
    predefinedClassificationResource.with(context, request);
    writeField(classificationResource, "componentId", COMPONENT_ID, true);
    writeField(classificationResource, "contentId", CONTENT_ID, true);
    writeField(predefinedClassificationResource, "componentId", COMPONENT_ID, true);
  }

  @Test
  void theClassificationOfAContentIsReadWithAnAccessToTheApplication() {
    when(request.getMethod()).thenReturn("GET");
    assertDoesNotThrow(() -> classificationResource.validateUserAuthorization(validation));
    verify(validation).validateUserAuthorizationOnComponentInstance(user, COMPONENT_ID);
    verify(rights, never()).canClassify(any(User.class), anyString(), anyString());
  }

  @ParameterizedTest
  @ValueSource(strings = {"POST", "PUT", "DELETE"})
  void theClassificationOfAContentIsChangedOnlyWithTheRightToClassifyIt(final String method) {
    when(request.getMethod()).thenReturn(method);
    when(rights.canClassify(user, CONTENT_ID, COMPONENT_ID)).thenReturn(false);
    WebApplicationException ex = assertThrows(WebApplicationException.class,
        () -> classificationResource.validateUserAuthorization(validation));
    assertThat(ex.getResponse().getStatus(), is(403));

    when(rights.canClassify(user, CONTENT_ID, COMPONENT_ID)).thenReturn(true);
    assertDoesNotThrow(() -> classificationResource.validateUserAuthorization(validation));
  }

  @Test
  void thePredefinedClassificationIsReadWithAnAccessToTheApplication() {
    when(request.getMethod()).thenReturn("GET");
    assertDoesNotThrow(
        () -> predefinedClassificationResource.validateUserAuthorization(validation));
    verify(validation).validateUserAuthorizationOnComponentInstance(user, COMPONENT_ID);
    verify(rights, never()).canPredefineClassification(any(User.class), any(), anyString());
  }

  @ParameterizedTest
  @ValueSource(strings = {"POST", "PUT"})
  void thePredefinedClassificationIsChangedOnlyWithTheRightToPredefineIt(final String method) {
    when(request.getMethod()).thenReturn(method);
    when(request.getParameter("nodeId")).thenReturn(NODE_ID);
    when(rights.canPredefineClassification(user, NODE_ID, COMPONENT_ID)).thenReturn(false);
    WebApplicationException ex = assertThrows(WebApplicationException.class,
        () -> predefinedClassificationResource.validateUserAuthorization(validation));
    assertThat(ex.getResponse().getStatus(), is(403));

    when(rights.canPredefineClassification(user, NODE_ID, COMPONENT_ID)).thenReturn(true);
    assertDoesNotThrow(
        () -> predefinedClassificationResource.validateUserAuthorization(validation));
  }

  @Test
  void noRightIsGivenWithoutAnAccessToTheApplication() {
    when(request.getMethod()).thenReturn("DELETE");
    when(rights.canClassify(user, CONTENT_ID, COMPONENT_ID)).thenReturn(true);
    WebApplicationException forbidden = new WebApplicationException(403);
    doThrow(forbidden)
        .when(validation)
        .validateUserAuthorizationOnComponentInstance(user, COMPONENT_ID);
    assertThrows(WebApplicationException.class,
        () -> classificationResource.validateUserAuthorization(validation));
  }

  static class ClassificationResource4Test extends PdcClassificationResource {
    private RESTRequestContext context;
    private HttpServletRequest request;

    void with(final RESTRequestContext context, final HttpServletRequest request) {
      this.context = context;
      this.request = request;
    }

    @Override
    public RESTRequestContext getSilverpeasContext() {
      return context;
    }

    @Override
    public HttpServletRequest getHttpServletRequest() {
      return request;
    }
  }

  static class PredefinedClassificationResource4Test extends PdcPredefinedClassificationResource {
    private RESTRequestContext context;
    private HttpServletRequest request;

    void with(final RESTRequestContext context, final HttpServletRequest request) {
      this.context = context;
      this.request = request;
    }

    @Override
    public RESTRequestContext getSilverpeasContext() {
      return context;
    }

    @Override
    public HttpServletRequest getHttpServletRequest() {
      return request;
    }
  }
}
