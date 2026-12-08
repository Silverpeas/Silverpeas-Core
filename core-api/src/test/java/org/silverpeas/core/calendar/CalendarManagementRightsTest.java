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
package org.silverpeas.core.calendar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.silverpeas.core.admin.user.model.SilverpeasRole;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.cache.service.CacheAccessorProvider;
import org.silverpeas.core.security.authorization.AccessControlContext;
import org.silverpeas.core.security.authorization.ComponentAccessControl;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.kernel.test.extension.SettingBundleStub;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.silverpeas.core.admin.user.model.SilverpeasRole.*;

/**
 * Unit tests on the rights to manage a calendar (to create it, to synchronize it, to import events
 * into it) and on the external calendars a calendar can be synchronized with: only those accessible
 * by HTTP or by HTTPS and whose domain is allowed in the security settings.
 *
 * @author mmoquillon
 */
@Execution(ExecutionMode.SAME_THREAD)
@EnableSilverTestEnv
class CalendarManagementRightsTest {

  private static final String USER_ID = "26";
  private static final String INSTANCE_ID = "almanach9";
  private static final String CALENDAR_TITLE = "Events";
  private static final String MAIN_CALENDAR_TITLE = "###main###";

  private static final String ALLOWED_DOMAINS = "security.external.calendar.domains.allowed";

  @RegisterExtension
  SettingBundleStub securitySettings =
      new SettingBundleStub(ResourceLocator.getSettingBundle("org.silverpeas.util.security"));

  @TestManagedMock
  private ComponentAccessControl componentAccessControl;

  private User user;

  @BeforeEach
  void setUpUser() {
    CacheAccessorProvider.getThreadCacheAccessor().getCache().clear();
    user = mock(User.class);
    when(user.getId()).thenReturn(USER_ID);
    when(componentAccessControl.isUserAuthorized(anySet())).thenCallRealMethod();
  }

  @Test
  void anAdminCanManageACalendar() {
    givenTheRolesInTheApplication(ADMIN);
    Calendar calendar = new Calendar(INSTANCE_ID, CALENDAR_TITLE);
    assertThat(calendar.canBeManagedBy(user), is(true));
    assertThat(calendar.canBeModifiedBy(user), is(true));
  }

  @Test
  void anAdminCanManageTheMainCalendarButNotModifyIt() {
    givenTheRolesInTheApplication(ADMIN);
    Calendar calendar = new Calendar(INSTANCE_ID, MAIN_CALENDAR_TITLE);
    assertThat(calendar.canBeManagedBy(user), is(true));
    assertThat(calendar.canBeModifiedBy(user), is(false));
  }

  @Test
  void aPublisherCannotManageACalendar() {
    givenTheRolesInTheApplication(PUBLISHER);
    Calendar calendar = new Calendar(INSTANCE_ID, CALENDAR_TITLE);
    assertThat(calendar.canBeManagedBy(user), is(false));
    assertThat(calendar.canBeModifiedBy(user), is(false));
  }

  @Test
  void aWriterCannotManageACalendar() {
    givenTheRolesInTheApplication(WRITER);
    Calendar calendar = new Calendar(INSTANCE_ID, CALENDAR_TITLE);
    assertThat(calendar.canBeManagedBy(user), is(false));
  }

  @Test
  void aReaderCannotManageACalendar() {
    givenTheRolesInTheApplication(USER);
    Calendar calendar = new Calendar(INSTANCE_ID, CALENDAR_TITLE);
    assertThat(calendar.canBeManagedBy(user), is(false));
  }

  @Test
  void aUserWithoutRoleCannotManageACalendar() {
    givenTheRolesInTheApplication();
    Calendar calendar = new Calendar(INSTANCE_ID, CALENDAR_TITLE);
    assertThat(calendar.canBeManagedBy(user), is(false));
  }

  @Test
  void aCalendarCanBeSynchronizedWithAnExternalCalendarOverHttp() throws MalformedURLException {
    securitySettings.put(ALLOWED_DOMAINS, "*");
    for (String url : List.of("http://calendars.silverpeas.org/events.ics",
        "https://calendars.silverpeas.org/events.ics",
        "HTTPS://calendars.silverpeas.org/events.ics")) {
      Calendar calendar = new Calendar(INSTANCE_ID, CALENDAR_TITLE);
      URL externalUrl = URI.create(url).toURL();
      calendar.setExternalCalendarUrl(externalUrl);
      assertThat(url, calendar.isSynchronized(), is(true));
      assertThat(calendar.getExternalCalendarUrl().toString(), is(externalUrl.toString()));
    }
  }

  @Test
  void aCalendarCannotBeSynchronizedWithAnExternalCalendarOverAnotherProtocol()
      throws MalformedURLException {
    for (String url : List.of("file:///etc/passwd", "ftp://calendars.silverpeas.org/events.ics",
        "jar:file:///opt/silverpeas/lib/calendar.jar!/events.ics")) {
      Calendar calendar = new Calendar(INSTANCE_ID, CALENDAR_TITLE);
      URL externalUrl = URI.create(url).toURL();
      assertThrows(IllegalArgumentException.class,
          () -> calendar.setExternalCalendarUrl(externalUrl), url);
      assertThat(url, calendar.isSynchronized(), is(false));
    }
  }

  @Test
  void aCalendarCanBeSynchronizedWithAnExternalCalendarOfAnyDomainWhenAllAreAllowed()
      throws MalformedURLException {
    securitySettings.put(ALLOWED_DOMAINS, "*");
    assertThatTheExternalCalendarsAreAllowed("http://intranet.silverpeas.org/events.ics",
        "https://calendar.google.com/calendar/ical/basic.ics");
  }

  @Test
  void aCalendarCanBeSynchronizedWithAnExternalCalendarOfAnAllowedDomain()
      throws MalformedURLException {
    securitySettings.put(ALLOWED_DOMAINS,
        "https://calendar.google.com, https://calendars.silverpeas.org:8443/");
    assertThatTheExternalCalendarsAreAllowed(
        "https://calendar.google.com/calendar/ical/basic.ics",
        "HTTPS://Calendar.Google.COM/calendar/ical/basic.ics",
        "https://calendar.google.com:443/calendar/ical/basic.ics",
        "https://calendars.silverpeas.org:8443/events.ics");
  }

  @Test
  void aCalendarCannotBeSynchronizedWithAnExternalCalendarOutOfTheAllowedDomains()
      throws MalformedURLException {
    securitySettings.put(ALLOWED_DOMAINS,
        "https://calendar.google.com, https://calendars.silverpeas.org:8443");
    assertThatTheExternalCalendarsAreRefused(
        "http://calendar.google.com/calendar/ical/basic.ics",
        "https://calendar.google.com:8443/calendar/ical/basic.ics",
        "https://calendars.silverpeas.org/events.ics",
        "https://calendar.google.com.attacker.org/events.ics",
        "http://127.0.0.1:18080/events.ics");
  }

  @Test
  void aCalendarCanBeSynchronizedWithAnExternalCalendarOfAnyDomainWhenNoDomainIsSet()
      throws MalformedURLException {
    securitySettings.put(ALLOWED_DOMAINS, "");
    assertThatTheExternalCalendarsAreAllowed("http://intranet.silverpeas.org/events.ics",
        "https://calendar.google.com/calendar/ical/basic.ics");
  }

  private void assertThatTheExternalCalendarsAreAllowed(final String... urls)
      throws MalformedURLException {
    for (String url : urls) {
      Calendar calendar = new Calendar(INSTANCE_ID, CALENDAR_TITLE);
      calendar.setExternalCalendarUrl(URI.create(url).toURL());
      assertThat(url, calendar.isSynchronized(), is(true));
    }
  }

  private void assertThatTheExternalCalendarsAreRefused(final String... urls)
      throws MalformedURLException {
    for (String url : urls) {
      Calendar calendar = new Calendar(INSTANCE_ID, CALENDAR_TITLE);
      URL externalUrl = URI.create(url).toURL();
      assertThrows(IllegalArgumentException.class,
          () -> calendar.setExternalCalendarUrl(externalUrl), url);
      assertThat(url, calendar.isSynchronized(), is(false));
    }
  }

  private void givenTheRolesInTheApplication(final SilverpeasRole... roles) {
    Set<SilverpeasRole> userRoles =
        roles.length == 0 ? EnumSet.noneOf(SilverpeasRole.class) : EnumSet.of(roles[0], roles);
    when(componentAccessControl.getUserRoles(eq(USER_ID), eq(INSTANCE_ID),
        any(AccessControlContext.class))).thenReturn(userRoles);
  }
}
