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

package org.silverpeas.core.webapi.calendar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.calendar.Calendar;
import org.silverpeas.core.calendar.repository.CalendarRepository;
import org.silverpeas.core.security.authorization.ComponentAccessControl;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.web.http.HttpRequest;
import org.silverpeas.core.web.rs.RESTRequestContext;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import java.util.List;

import static java.util.Collections.singletonList;
import static jakarta.ws.rs.core.Response.Status.FORBIDDEN;
import static jakarta.ws.rs.core.Response.Status.OK;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the access to the calendars of a component instance through the REST resource.
 * Reading the calendars of a component instance, all their events or exporting them requires the
 * user to access the component instance; for a personal one (the user calendar), only its owner
 * can. Any other user, like an attendee of an event planned in a personal calendar, gets only the
 * calendar and the events he's allowed to see.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class CalendarResourceAccessTest {

  private static final String USER_ID = "3";
  private static final String COMPONENT_ID = "userCalendar2_PCI";
  private static final String CALENDAR_ID = "4acd57ee-9271-4ef8-aa86-ecd9766d2788";

  @TestManagedMock
  private ComponentAccessControl componentAccessControl;
  @TestManagedMock
  private CalendarRepository calendarRepository;
  @TestedBean
  private CalendarResource4Test resource;

  private Calendar calendar;

  @BeforeEach
  void setUpCalendar() {
    calendar = mock(Calendar.class);
    when(calendar.getId()).thenReturn(CALENDAR_ID);
    when(calendar.getTitle()).thenReturn("John Doo2");
    when(calendar.getComponentInstanceId()).thenReturn(COMPONENT_ID);
    when(calendarRepository.getById(CALENDAR_ID)).thenReturn(calendar);
  }

  @Test
  void aUserNotAllowedToAccessTheComponentInstanceCannotListItsCalendars() {
    userCanAccessTheComponentInstance(false);

    assertForbidden(() -> resource.getCalendars());

    verify(resource.getCalendarWebManager(), never()).getCalendarsHandledBy(anyString());
  }

  @Test
  void aUserAllowedToAccessTheComponentInstanceCanListItsCalendars() {
    userCanAccessTheComponentInstance(true);
    when(resource.getCalendarWebManager().getCalendarsHandledBy(COMPONENT_ID)).thenReturn(
        singletonList(calendar));

    List<CalendarEntity> calendars = resource.getCalendars();

    assertThat(calendars, hasSize(1));
  }

  @Test
  void aUserNotAllowedToAccessTheCalendarCannotExportIt() {
    userCanAccessTheCalendar(false);

    assertForbidden(() -> resource.exportCalendarAsICalendarFormat(CALENDAR_ID));
  }

  @Test
  void aUserAllowedToAccessTheCalendarCanExportIt() {
    userCanAccessTheCalendar(true);

    Response response = resource.exportCalendarAsICalendarFormat(CALENDAR_ID);

    assertThat(response.getStatus(), is(OK.getStatusCode()));
  }

  @Test
  void aUserNotAllowedToAccessTheCalendarCannotGetTheOccurrencesOfItsEvents() {
    userCanAccessTheCalendar(false);

    assertForbidden(() -> resource.getEventOccurrencesOf(CALENDAR_ID));

    verify(resource.getCalendarWebManager(), never()).getEventOccurrencesOf(any(), any(), any());
  }

  @Test
  void aUserNotAllowedToAccessTheComponentInstanceCannotGetTheNextOccurrencesOfItsEvents() {
    userCanAccessTheComponentInstance(false);

    assertForbidden(() -> resource.getNextEventOccurrences(10));

    verify(resource.getCalendarWebManager(), never()).getNextEventOccurrences(any(), any(), any(),
        any(), any(), any());
  }

  @Test
  void aUserNotAllowedToAccessTheComponentInstanceCannotGetTheParticipationsFromIt() {
    userCanAccessTheComponentInstance(false);

    assertForbidden(() -> resource.getAllEventOccurrencesFrom());

    verify(resource.getCalendarWebManager(), never()).getAllEventOccurrencesByUserIds(any(),
        any(), any(), any());
  }

  @Test
  void aUserNotAllowedToAccessTheCalendarCanStillGetItToViewTheEventsHeParticipatesIn() {
    userCanAccessTheComponentInstance(false);
    userCanAccessTheCalendar(false);

    CalendarEntity entity = resource.getCalendar(CALENDAR_ID);

    assertThat(entity, notNullValue());
  }

  private void userCanAccessTheComponentInstance(final boolean authorized) {
    when(componentAccessControl.isUserAuthorized(USER_ID, COMPONENT_ID)).thenReturn(authorized);
  }

  private void userCanAccessTheCalendar(final boolean authorized) {
    when(calendar.canBeAccessedBy(resource.getUser())).thenReturn(authorized);
  }

  private static void assertForbidden(final Executable action) {
    WebApplicationException e = assertThrows(WebApplicationException.class, action);
    assertThat(e.getResponse().getStatus(), is(FORBIDDEN.getStatusCode()));
  }

  private static class CalendarResource4Test extends CalendarResource {

    private final User user;
    private final RESTRequestContext context = new RESTRequestContext();
    private final HttpRequest request = mock(HttpRequest.class);
    private final CalendarWebManager calendarWebManager = mock(CalendarWebManager.class);

    CalendarResource4Test() {
      this.user = mock(User.class);
      when(user.getId()).thenReturn(USER_ID);
      context.setUser(user);
      when(request.getMethod()).thenReturn("GET");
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
    public HttpRequest getHttpRequest() {
      return request;
    }

    @Override
    public String getComponentId() {
      return COMPONENT_ID;
    }

    @Override
    protected CalendarWebManager getCalendarWebManager() {
      return calendarWebManager;
    }

    @Override
    public CalendarEntity asWebEntity(final Calendar calendar) {
      return mock(CalendarEntity.class);
    }
  }
}
