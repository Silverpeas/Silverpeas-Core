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
 * "http://www.silverpeas.org/docs/core/legal/floss_exception.html"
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

import jakarta.inject.Inject;
import org.jboss.arquillian.container.test.api.Deployment;
import org.jboss.arquillian.junit.Arquillian;
import org.jboss.shrinkwrap.api.Archive;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.silverpeas.core.date.TemporalConverter;
import org.silverpeas.core.importexport.ImportException;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.datasource.OperationContext;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.LibCoreWarBuilder;
import org.silverpeas.core.test.integration.SQLRequester;
import org.silverpeas.core.test.integration.rule.MavenTargetDirectoryRule;
import org.silverpeas.core.test.stub.UserImpl;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;

/**
 * Integration test on the synchronization of a synchronized calendar.
 * @author mmoquillon
 */
@RunWith(Arquillian.class)
public class CalendarSynchronizationIT extends BaseCalendarTest {

  /**
   * Empty calendar for the tests below.
   */
  private static final String CALENDAR_ID = "ID_CAL_WITHOUT_EVENT";
  /**
   * Path of an external calendar without any events.
   */
  private static final String EMPTY_EXTERNAL_CALENDAR =
      "org/silverpeas/core/calendar/ICAL_EMPTY_TEST_SYNCHRO.ics";
  /**
   * Path of an external calendar with at least two events.
   */
  private static final String EXTERNAL_CALENDAR =
      "org/silverpeas/core/calendar/ICAL_TEST_SYNCHRO.ics";
  /**
   * Path of an external calendar with a lot of events.
   */
  private static final String GOOGLE_EXTERNAL_CALENDAR =
      "org/silverpeas/core/calendar/ICAL-EXPORT-SP-GOO-2017-05-03_00.ics";
  /**
   * Date time to set the last update date of an already imported event in order to simulate the
   * event was updated in the external calendar for some of the synchronization tests below. This
   * date time takes into account the actual datetime of the event in the external calendar (ics).
   */
  private static final Instant UPDATE_DATETIME = Instant.parse("2017-06-11T13:51:54Z");

  @Rule
  public MavenTargetDirectoryRule mavenTargetDirectoryRule =
      new MavenTargetDirectoryRule(CalendarSynchronizationIT.class);

  @Inject
  private ICalendarEventSynchronization synchronization;

  private ICalendarFileServer externalCalendarServer;
  private String emptyExternalUrl;
  private String externalUrl;

  @Deployment
  public static Archive<?> createTestArchive() {
    return LibCoreWarBuilder.onFullWarForTestClass(CalendarSynchronizationIT.class)
        .addMavenDependencies("com.googlecode.owasp-java-html-sanitizer:owasp-java-html-sanitizer")
        .addClasses(UserImpl.class)
        .addAsResource(BaseCalendarTest.TABLE_CREATION_SCRIPT.substring(1))
        .addAsResource(INITIALIZATION_SCRIPT.substring(1))
        .addAsResource("org/silverpeas/util/logging")
        .addAsResource("org/silverpeas/calendar/settings")
        .addAsResource("org/silverpeas/util/timezone.properties")
        .build();
  }

  @Before
  public void calendarShouldBeEmpty() throws Exception {
    List<SQLRequester.ResultLine> events = getCalendarEventTableLinesByCalendarId(CALENDAR_ID);
    assertThat(events.isEmpty(), is(true));

    externalCalendarServer =
        new ICalendarFileServer(mavenTargetDirectoryRule.getResourceTestDirFile().toPath());
    emptyExternalUrl = externalCalendarServer.getUrlOf(EMPTY_EXTERNAL_CALENDAR);
    externalUrl = externalCalendarServer.getUrlOf(EXTERNAL_CALENDAR);

    OperationContext.fromUser(getUser());
  }

  @After
  public void stopTheExternalCalendarServer() throws IOException {
    externalCalendarServer.close();
  }

  @Test
  public void synchronizeFromAnEmptyCalendarShouldDoesNothing() throws Exception {
    Calendar calendar = prepareCalendarWithExternal(emptyExternalUrl);

    ICalendarImportResult result = calendar.synchronize();
    assertThat(result.isEmpty(), is(true));

    calendar = Calendar.getById(calendar.getId());
    assertThat(calendar.getLastSynchronizationDate().isPresent(), is(true));
    assertThat(toLocalDate(calendar.getLastSynchronizationDate().get()), is(LocalDate.now()));
    assertThat(calendar.isEmpty(), is(true));
  }

  @Test
  public void synchronizeFromANonEmptyCalendarShouldAddAllEvents() throws Exception {
    Calendar calendar = prepareCalendarWithExternal(externalUrl);

    ICalendarImportResult result = calendar.synchronize();
    assertThat(result.added(), is(2));
    assertThat(result.updated(), is(0));
    assertThat(result.deleted(), is(0));

    final Calendar synchronizedCalendar = Calendar.getById(CALENDAR_ID);
    assertThat(synchronizedCalendar.getLastSynchronizationDate().isPresent(), is(true));
    assertThat(toLocalDate(synchronizedCalendar.getLastSynchronizationDate().get()),
        is(LocalDate.now()));
    assertThat(synchronizedCalendar.isEmpty(), is(false));

    List<CalendarEvent> events = Calendar.getEvents()
        .filter(f -> f.onCalendar(synchronizedCalendar))
        .stream()
        .collect(Collectors.toList());
    assertThat(events.size(), is(2));
    events.forEach(e ->
        assertThat(toLocalDate(e.getLastSynchronizationDate()), is(LocalDate.now())));
  }

  @Test
  public void synchronizeASecondTimeFromANonEmptyCalendarShouldDoesNothing() throws Exception {
    Calendar calendar = prepareSynchronizedCalendar();
    Optional<Instant> maybeSyncDate = calendar.getLastSynchronizationDate();
    assertThat(maybeSyncDate.isPresent(), is(true));
    Instant lastSynchronizationDate = maybeSyncDate.get();

    ICalendarImportResult result = calendar.synchronize();
    assertThat(result.isEmpty(), is(true));

    Calendar synchronizedCalendar = Calendar.getById(CALENDAR_ID);
    maybeSyncDate = synchronizedCalendar.getLastSynchronizationDate();
    assertThat(maybeSyncDate.isPresent(), is(true));
    Instant actualLastSynchronizationDate = maybeSyncDate.get();
    assertThat(actualLastSynchronizationDate, greaterThan(lastSynchronizationDate));
    assertThat(synchronizedCalendar.isEmpty(), is(false));

    List<CalendarEvent> events = Calendar.getEvents()
        .filter(f -> f.onCalendar(synchronizedCalendar))
        .stream()
        .collect(Collectors.toList());
    assertThat(events.size(), is(2));
    events.forEach(e ->
        assertThat(toLocalDate(e.getLastSynchronizationDate()), is(LocalDate.now())));
  }

  @Test
  public void eventUpdateAfterSynchronization() throws Exception {
    final Calendar calendar = prepareSynchronizedCalendar();
    Instant lastSynchronizationDate = calendar.getLastSynchronizationDate().orElse(null);

    Optional<CalendarEvent> maybeEvent =
        Calendar.getEvents().filter(f -> f.onCalendar(calendar)).stream().findFirst();
    assertThat(maybeEvent.isPresent(), is(true));
    CalendarEvent event = maybeEvent.get();
    updateLastUpdateDate(event);

    ICalendarImportResult result = calendar.synchronize();
    assertThat(result.added(), is(0));
    assertThat(result.updated(), is(1));
    assertThat(result.deleted(), is(0));

    Calendar synchronizedCalendar = Calendar.getById(CALENDAR_ID);
    Optional<Instant> maybeSyncDate = synchronizedCalendar.getLastSynchronizationDate();
    assertThat(maybeSyncDate.isPresent(), is(true));
    Instant actualLastSynchronizationDate = maybeSyncDate.get();
    assertThat(actualLastSynchronizationDate, greaterThan(lastSynchronizationDate));
  }

  @Test
  public void eventDeletionAfterSynchronization() throws Exception {
    final Calendar calendar = prepareSynchronizedCalendar();
    Optional<Instant> maybeSyncDate = calendar.getLastSynchronizationDate();
    assertThat(maybeSyncDate.isPresent(), is(true));
    Instant lastSynchronizationDate = maybeSyncDate.get();

    CalendarEvent nextDeletedEvent = addExternalEventIn(calendar);

    ICalendarImportResult result = calendar.synchronize();
    assertThat(result.added(), is(0));
    assertThat(result.updated(), is(0));
    assertThat(result.deleted(), is(1));

    Calendar synchronizedCalendar = Calendar.getById(CALENDAR_ID);
    maybeSyncDate = synchronizedCalendar.getLastSynchronizationDate();
    assertThat(maybeSyncDate.isPresent(), is(true));
    Instant actualLastSynchronizationDate = maybeSyncDate.get();
    assertThat(actualLastSynchronizationDate, greaterThan(lastSynchronizationDate));
    assertThat(synchronizedCalendar.externalEvent(nextDeletedEvent.getExternalId()).isPresent(),
        is(false));
    assertThat(synchronizedCalendar.event(nextDeletedEvent.getId()).isPresent(), is(false));
  }

  @Test
  public void eventAddingUpdateAndDeletionAfterSynchronization() throws Exception {
    final Calendar calendar = prepareSynchronizedCalendar();
    Optional<Instant> maybeSyncDate = calendar.getLastSynchronizationDate();
    assertThat(maybeSyncDate.isPresent(), is(true));
    Instant lastSynchronizationDate = maybeSyncDate.get();

    List<CalendarEvent> events = Calendar.getEvents()
        .filter(f -> f.onCalendar(calendar))
        .stream()
        .collect(Collectors.toList());
    final String externalId = UUID.randomUUID().toString();
    updateLastUpdateDate(events.get(0));
    updateExternalId(events.get(1), externalId);

    ICalendarImportResult result = calendar.synchronize();
    assertThat(result.added(), is(1));
    assertThat(result.updated(), is(1));
    assertThat(result.deleted(), is(1));

    Calendar synchronizedCalendar = Calendar.getById(CALENDAR_ID);
    maybeSyncDate = synchronizedCalendar.getLastSynchronizationDate();
    assertThat(maybeSyncDate.isPresent(), is(true));
    Instant actualLastSynchronizationDate = maybeSyncDate.get();
    assertThat(actualLastSynchronizationDate, greaterThan(lastSynchronizationDate));
    assertThat(synchronizedCalendar.externalEvent(externalId).isPresent(), is(false));
    assertThat(synchronizedCalendar.event(externalId).isPresent(), is(false));

    events = Calendar.getEvents()
        .filter(f -> f.onCalendar(synchronizedCalendar))
        .stream()
        .collect(Collectors.toList());
    assertThat(events.size(), is(2));
    events.forEach(e ->
        assertThat(toLocalDate(e.getLastSynchronizationDate()), is(LocalDate.now())));
  }

  @Test
  public void synchronizeAllCalendars() throws Exception {
    Calendar calendar = Calendar.getById("ID_1");
    String externalCalendarUrl = externalCalendarServer.getUrlOf(GOOGLE_EXTERNAL_CALENDAR);
    calendar.setExternalCalendarUrl(URI.create(externalCalendarUrl).toURL());
    calendar.save();

    assertThat(calendar.getLastSynchronizationDate().isPresent(), is(false));

    synchronization.synchronizeAll();

    final List<Calendar> synchronizedCalendars = Calendar.getSynchronizedCalendars();
    assertThat(synchronizedCalendars, hasSize(1));
    synchronizedCalendars.forEach(c -> {
      assertThat(c.getLastSynchronizationDate().isPresent(), is(true));
      assertThat(c.isEmpty(), is(false));
    });
  }

  private Calendar prepareCalendarWithExternal(final String externalUrl)
      throws MalformedURLException {
    Calendar calendar = Calendar.getById(CALENDAR_ID);
    calendar.setExternalCalendarUrl(URI.create(externalUrl).toURL());
    calendar.save();
    assertThat(calendar.getLastSynchronizationDate().isPresent(), is(false));
    return calendar;
  }

  private Calendar prepareSynchronizedCalendar() throws MalformedURLException, ImportException {
    Calendar calendar = prepareCalendarWithExternal(externalUrl);
    calendar.synchronize();
    return calendar;
  }

  private void updateLastUpdateDate(final CalendarEvent event) {
    final String componentId = event.asCalendarComponent().getId();
    Transaction.performInOne(() -> {
      JdbcSqlQuery.update("sb_cal_components")
          .withUpdateParam("lastUpdateDate", UPDATE_DATETIME)
          .where("id = ?", componentId)
          .execute();
      return null;
    });
  }

  private CalendarEvent addExternalEventIn(final Calendar calendar) {
    CalendarEvent event = CalendarEvent.on(LocalDate.now().minusMonths(2))
        .withExternalId(UUID.randomUUID().toString())
        .withTitle("next deleted event")
        .withDescription("This event will be deleted at the next synchronization");
    event.setLastSynchronizationDate(OffsetDateTime.now().minusDays(2).toInstant());
    return event.planOn(calendar);
  }

  private void updateExternalId(final CalendarEvent event, final String externalId) {
    Transaction.performInOne(() -> {
      JdbcSqlQuery.update("sb_cal_event")
          .withUpdateParam("externalId", externalId)
          .where("id = ?", event.getId())
          .execute();
      return null;
    });
  }

  private LocalDate toLocalDate(final Instant instant) {
    return TemporalConverter.asLocalDate(instant, ZoneId.systemDefault());
  }

  /**
   * A minimal HTTP server serving the iCalendar files of the tests from a given directory: a
   * calendar is synchronized only with an external calendar accessible by HTTP or by HTTPS.
   */
  private static class ICalendarFileServer implements AutoCloseable {

    private final ServerSocket socket;
    private final Path root;

    ICalendarFileServer(final Path root) throws IOException {
      this.root = root.toAbsolutePath().normalize();
      this.socket = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
      Thread thread = new Thread(this::serve, "ICalendarFileServer");
      thread.setDaemon(true);
      thread.start();
    }

    String getUrlOf(final String path) {
      return "http://127.0.0.1:" + socket.getLocalPort() + "/" + path;
    }

    private void serve() {
      while (!socket.isClosed()) {
        try (Socket client = socket.accept()) {
          answer(client);
        } catch (IOException e) {
          // either the server is closed or the request is invalid: go on with the next one
        }
      }
    }

    private void answer(final Socket client) throws IOException {
      BufferedReader request =
          new BufferedReader(new InputStreamReader(client.getInputStream(), US_ASCII));
      String requestLine = request.readLine();
      String header = request.readLine();
      while (header != null && !header.isEmpty()) {
        header = request.readLine();
      }
      String[] requestParts = requestLine == null ? new String[0] : requestLine.split(" ");
      Path file = requestParts.length < 2 ? root :
          root.resolve(requestParts[1].substring(1)).normalize();
      OutputStream response = client.getOutputStream();
      if (file.startsWith(root) && Files.isRegularFile(file)) {
        byte[] content = Files.readAllBytes(file);
        response.write(("HTTP/1.0 200 OK\r\nContent-Type: text/calendar\r\nContent-Length: " +
            content.length + "\r\n\r\n").getBytes(US_ASCII));
        response.write(content);
      } else {
        response.write("HTTP/1.0 404 Not Found\r\nContent-Length: 0\r\n\r\n".getBytes(US_ASCII));
      }
      response.flush();
    }

    @Override
    public void close() throws IOException {
      socket.close();
    }
  }
}
