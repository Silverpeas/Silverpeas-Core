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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.importexport.ImportException;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.kernel.test.extension.SettingBundleStub;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the synchronization of a calendar with its external counterpart.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv
class ICalendarEventSynchronizationTest {

  private static final String ICALENDAR =
      "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Silverpeas//Test//EN\r\nEND:VCALENDAR\r\n";

  @RegisterExtension
  SettingBundleStub securitySettings =
      new SettingBundleStub(ResourceLocator.getSettingBundle("org.silverpeas.util.security"));

  @TestManagedMock
  private ICalendarEventImportProcessor importer;
  @TestedBean
  private ICalendarEventSynchronization synchronization;

  @Test
  void aCalendarIsNeverSynchronizedWithAnExternalCalendarOutOfHttp()
      throws MalformedURLException {
    for (String url : List.of("file:///etc/passwd", "ftp://calendars.silverpeas.org/events.ics",
        "jar:file:///opt/silverpeas/lib/calendar.jar!/events.ics")) {
      AtomicBoolean fetched = new AtomicBoolean(false);
      Calendar calendar = aSynchronizedCalendarWith(aWatchedUrl(url, fetched));

      assertThrows(ImportException.class, () -> synchronization.synchronize(calendar), url);
      assertThat(url, fetched.get(), is(false));
    }
  }

  @Test
  void aCalendarIsNeverSynchronizedWithAnExternalCalendarOutOfTheAllowedDomains()
      throws MalformedURLException {
    securitySettings.put("security.external.calendar.domains.allowed",
        "https://calendar.google.com");
    for (String url : List.of("http://127.0.0.1:18080/events.ics",
        "https://intranet.silverpeas.org/events.ics")) {
      AtomicBoolean fetched = new AtomicBoolean(false);
      Calendar calendar = aSynchronizedCalendarWith(aWatchedUrl(url, fetched));

      assertThrows(ImportException.class, () -> synchronization.synchronize(calendar), url);
      assertThat(url, fetched.get(), is(false));
    }
  }

  @Test
  void aCalendarIsSynchronizedWithAnExternalCalendarOfAnAllowedDomain()
      throws MalformedURLException {
    securitySettings.put("security.external.calendar.domains.allowed",
        "https://calendar.google.com");
    String url = "https://calendar.google.com/calendar/ical/basic.ics";
    AtomicBoolean fetched = new AtomicBoolean(false);
    Calendar calendar = aSynchronizedCalendarWith(aWatchedUrl(url, fetched));

    try {
      synchronization.synchronize(calendar);
    } catch (ImportException e) {
      // the calendar isn't persisted in this test: only the fetching of its content matters
    }
    assertThat(fetched.get(), is(true));
  }

  private static Calendar aSynchronizedCalendarWith(final URL externalUrl) {
    Calendar calendar = mock(Calendar.class);
    when(calendar.getId()).thenReturn("1");
    when(calendar.getComponentInstanceId()).thenReturn("almanach9");
    when(calendar.isPersisted()).thenReturn(true);
    when(calendar.isSynchronized()).thenReturn(true);
    when(calendar.getExternalCalendarUrl()).thenReturn(externalUrl);
    return calendar;
  }

  /**
   * Gets the specified URL with a handler recording any fetching of its content. The deprecated
   * constructor is used as {@link URL#of(URI, URLStreamHandler)} refuses to override the handler
   * of the file and jar protocols.
   */
  @SuppressWarnings("deprecation")
  private static URL aWatchedUrl(final String url, final AtomicBoolean fetched)
      throws MalformedURLException {
    return new URL(null, url, new URLStreamHandler() {
      @Override
      protected URLConnection openConnection(final URL u) {
        fetched.set(true);
        return new URLConnection(u) {
          @Override
          public void connect() {
            connected = true;
          }

          @Override
          public InputStream getInputStream() {
            return new ByteArrayInputStream(ICALENDAR.getBytes(StandardCharsets.UTF_8));
          }
        };
      }
    });
  }
}
