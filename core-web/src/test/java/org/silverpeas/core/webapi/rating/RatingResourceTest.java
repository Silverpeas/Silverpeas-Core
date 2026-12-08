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
package org.silverpeas.core.webapi.rating;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.ApplicationService;
import org.silverpeas.core.ApplicationServiceProvider;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.contribution.model.Contribution;
import org.silverpeas.core.contribution.model.ContributionIdentifier;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.web.rs.RESTRequestContext;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import jakarta.ws.rs.WebApplicationException;
import java.util.Optional;

import static jakarta.ws.rs.core.Response.Status.FORBIDDEN;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the authorization to read or to set, through the REST resource, the rating of a
 * contribution: beyond the access to the component instance, the user must be authorized by the
 * application to access the rated contribution; otherwise he could rate, by its id, a contribution
 * the application itself wouldn't let him access (for example a draft publication of another
 * user).
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class RatingResourceTest {

  private static final String USER_ID = "2009";
  private static final String COMPONENT_ID = "kmelia6";
  private static final String CONTRIBUTION_TYPE = "Publication";
  private static final String CONTRIBUTION_ID = "34";

  @TestManagedMock
  private ApplicationServiceProvider applicationServiceProvider;
  @TestManagedMock
  private ApplicationService applicationService;
  @TestedBean
  private RatingResource4Test resource;

  private Contribution contribution;
  private UserPrivilegeValidation validation;

  @BeforeEach
  void setUp() {
    contribution = mock(Contribution.class);
    validation = mock(UserPrivilegeValidation.class);
    when(applicationServiceProvider.getApplicationServiceById(COMPONENT_ID)).thenReturn(
        Optional.of(applicationService));
    doReturn(Optional.of(contribution)).when(applicationService).getContributionById(any());
  }

  @Test
  void aUserAllowedToAccessTheContributionIsAuthorized() {
    when(contribution.canBeAccessedBy(resource.getUser())).thenReturn(true);

    assertDoesNotThrow(() -> resource.validateUserAuthorization(validation));

    verify(validation).validateUserAuthorizationOnComponentInstance(any(User.class),
        eq(COMPONENT_ID));
    verify(applicationService).getContributionById(argThat(RatingResourceTest::isRatedOne));
    verify(contribution).canBeAccessedBy(resource.getUser());
  }

  @Test
  void aUserNotAllowedToAccessTheContributionIsRejected() {
    when(contribution.canBeAccessedBy(resource.getUser())).thenReturn(false);

    WebApplicationException e = assertThrows(WebApplicationException.class,
        () -> resource.validateUserAuthorization(validation));

    assertThat(e.getResponse().getStatus(), is(FORBIDDEN.getStatusCode()));
  }

  @Test
  void whenTheContributionCannotBeResolvedOnlyTheComponentAccessIsChecked() {
    doReturn(Optional.empty()).when(applicationService).getContributionById(any());

    assertDoesNotThrow(() -> resource.validateUserAuthorization(validation));

    verify(validation).validateUserAuthorizationOnComponentInstance(any(User.class),
        eq(COMPONENT_ID));
    verify(contribution, never()).canBeAccessedBy(any(User.class));
  }

  @Test
  void whenNoApplicationServiceIsDefinedOnlyTheComponentAccessIsChecked() {
    when(applicationServiceProvider.getApplicationServiceById(COMPONENT_ID)).thenReturn(
        Optional.empty());

    assertDoesNotThrow(() -> resource.validateUserAuthorization(validation));

    verify(validation).validateUserAuthorizationOnComponentInstance(any(User.class),
        eq(COMPONENT_ID));
    verify(contribution, never()).canBeAccessedBy(any(User.class));
  }

  @Test
  void aUserNotAllowedToAccessTheComponentInstanceIsRejectedBeforeAnyContributionCheck() {
    doThrow(new WebApplicationException(FORBIDDEN)).when(validation)
        .validateUserAuthorizationOnComponentInstance(any(User.class), anyString());

    WebApplicationException e = assertThrows(WebApplicationException.class,
        () -> resource.validateUserAuthorization(validation));

    assertThat(e.getResponse().getStatus(), is(FORBIDDEN.getStatusCode()));
    verify(applicationServiceProvider, never()).getApplicationServiceById(anyString());
  }

  private static boolean isRatedOne(final ContributionIdentifier id) {
    return COMPONENT_ID.equals(id.getComponentInstanceId()) &&
        CONTRIBUTION_ID.equals(id.getLocalId()) && CONTRIBUTION_TYPE.equals(id.getType());
  }

  private static class RatingResource4Test extends RatingResource {

    private final User user;
    private final RESTRequestContext context = new RESTRequestContext();

    RatingResource4Test() {
      this.user = mock(User.class);
      when(user.getId()).thenReturn(USER_ID);
      context.setUser(user);
    }

    @Override
    protected User getUser() {
      return user;
    }

    @Override
    public RESTRequestContext getSilverpeasContext() {
      return context;
    }

    @Override
    public String getComponentId() {
      return COMPONENT_ID;
    }

    @Override
    protected String getContributionId() {
      return CONTRIBUTION_ID;
    }

    @Override
    protected String getContributionType() {
      return CONTRIBUTION_TYPE;
    }
  }
}
