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
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.function.Executable;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.calendar.Calendar;
import org.silverpeas.core.calendar.CalendarEventOccurrenceGenerator;
import org.silverpeas.core.calendar.ICalendarEventImportProcessor;
import org.silverpeas.core.calendar.ICalendarImportResult;
import org.silverpeas.core.calendar.icalendar.ICalendarExporter;
import org.silverpeas.core.importexport.ImportException;
import org.silverpeas.core.personalization.UserMenuDisplay;
import org.silverpeas.core.personalization.UserPreferences;
import org.silverpeas.core.personalization.service.PersonalizationService;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.test.unit.extention.RequesterProvider;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.kernel.test.extension.LocalizationBundleStub;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.time.ZoneId;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the rights checked by the web manager of calendars before creating, modifying,
 * synchronizing a calendar or importing events into it.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class CalendarWebManagerRightsTest {

  private static final String CURRENT_USER_ID = "26";
  private static final String FR = LocalizationBundleStub.LANGUAGE_FR;

  @RegisterExtension
  static LocalizationBundleStub bundle =
      new LocalizationBundleStub("org.silverpeas.calendar.multilang.calendarBundle", FR);

  @TestManagedMock
  private PersonalizationService personalizationService;
  @TestManagedMock
  private ICalendarExporter iCalendarExporter;
  @TestManagedMock
  private CalendarEventOccurrenceGenerator generator;
  @TestManagedMock
  private ICalendarEventImportProcessor importProcessor;
  @TestedBean
  private CalendarWebManager manager;

  private User currentUser;

  @RequesterProvider
  public User getCurrentRequester() {
    UserDetail user = new UserDetail();
    user.setId(CURRENT_USER_ID);
    currentUser = user;
    return user;
  }

  @BeforeEach
  void setUpMessages() {
    var preferences = new UserPreferences(CURRENT_USER_ID, FR, ZoneId.of("UTC"));
    preferences.setDisplay(UserMenuDisplay.DEFAULT);
    when(personalizationService.getUserSettings(CURRENT_USER_ID)).thenReturn(preferences);
    bundle.put(FR, "calendar.message.calendar.created", "created");
    bundle.put(FR, "calendar.message.calendar.updated", "updated");
    bundle.put(FR, "calendar.message.event.imported", "imported");
  }

  @Test
  void aUserNotAbleToManageCalendarsCannotCreateOne() {
    Calendar calendar = aCalendar(false, false, false);
    assertForbidden(() -> manager.saveCalendar(calendar));
    verify(calendar, never()).save();
  }

  @Test
  void aUserAbleToManageCalendarsCanCreateOne() {
    Calendar calendar = aCalendar(false, true, false);
    manager.saveCalendar(calendar);
    verify(calendar).save();
  }

  @Test
  void aUserNotAbleToModifyACalendarCannotUpdateIt() {
    Calendar calendar = aCalendar(true, true, false);
    assertForbidden(() -> manager.saveCalendar(calendar));
    verify(calendar, never()).save();
  }

  @Test
  void aUserAbleToModifyACalendarCanUpdateIt() {
    Calendar calendar = aCalendar(true, true, true);
    manager.saveCalendar(calendar);
    verify(calendar).save();
  }

  @Test
  void aUserNotAbleToModifyACalendarCannotSynchronizeIt()
      throws ImportException, MalformedURLException {
    Calendar calendar = aCalendar(true, true, false);
    when(calendar.isSynchronized()).thenReturn(true);
    when(calendar.getExternalCalendarUrl())
        .thenReturn(URI.create("https://calendars.silverpeas.org/events.ics").toURL());
    assertForbidden(() -> manager.synchronizeCalendar(calendar));
    verify(calendar, never()).synchronize();
  }

  @Test
  void aUserNotAbleToManageACalendarCannotImportEventsIntoIt() throws ImportException {
    Calendar calendar = aCalendar(true, false, false);
    InputStream events = new ByteArrayInputStream(new byte[0]);
    assertForbidden(() -> manager.importEventsAsICalendarFormat(calendar, events));
    verify(importProcessor, never()).importInto(any(Calendar.class), any(InputStream.class));
  }

  @Test
  void aUserAbleToManageACalendarCanImportEventsIntoIt() throws ImportException {
    Calendar calendar = aCalendar(true, true, false);
    InputStream events = new ByteArrayInputStream(new byte[0]);
    when(importProcessor.importInto(calendar, events)).thenReturn(new ICalendarImportResult());
    manager.importEventsAsICalendarFormat(calendar, events);
    verify(importProcessor).importInto(calendar, events);
  }

  private Calendar aCalendar(final boolean persisted, final boolean manageable,
      final boolean modifiable) {
    Calendar calendar = mock(Calendar.class);
    when(calendar.getId()).thenReturn(persisted ? "1" : null);
    when(calendar.getTitle()).thenReturn("Events");
    when(calendar.getComponentInstanceId()).thenReturn("almanach9");
    when(calendar.isPersisted()).thenReturn(persisted);
    when(calendar.canBeManagedBy(currentUser)).thenReturn(manageable);
    when(calendar.canBeModifiedBy(currentUser)).thenReturn(modifiable);
    return calendar;
  }

  private static void assertForbidden(final Executable action) {
    WebApplicationException e = assertThrows(WebApplicationException.class, action);
    assertThat(e.getResponse().getStatus(), is(Response.Status.FORBIDDEN.getStatusCode()));
  }
}
