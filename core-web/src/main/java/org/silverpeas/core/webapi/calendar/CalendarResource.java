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
 * FLOSS exception. You should have received a copy of the text describing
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

package org.silverpeas.core.webapi.calendar;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import org.silverpeas.core.admin.component.model.SilverpeasComponentInstance;
import org.silverpeas.core.admin.user.model.SilverpeasRole;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.kernel.annotation.NonNull;
import org.silverpeas.kernel.cache.model.SimpleCache;
import org.silverpeas.core.cache.service.CacheAccessorProvider;
import org.silverpeas.core.calendar.Attendee;
import org.silverpeas.core.calendar.Calendar;
import org.silverpeas.core.calendar.CalendarEvent;
import org.silverpeas.core.calendar.CalendarEventOccurrence;
import org.silverpeas.core.contribution.attachment.model.Attachments;
import org.silverpeas.core.contribution.model.LocalizedContribution;
import org.silverpeas.core.importexport.ExportDescriptor;
import org.silverpeas.core.importexport.ExportException;
import org.silverpeas.core.importexport.ImportException;
import org.silverpeas.core.io.upload.FileUploadManager;
import org.silverpeas.core.io.upload.UploadedFile;
import org.silverpeas.core.pdc.pdc.model.PdcPosition;
import org.silverpeas.core.reminder.DurationReminder;
import org.silverpeas.core.reminder.Reminder;
import org.silverpeas.core.security.authorization.ComponentAccessControl;
import org.silverpeas.kernel.util.Mutable;
import org.silverpeas.kernel.util.Pair;
import org.silverpeas.kernel.util.StringUtil;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.core.web.http.RequestParameterDecoder;
import org.silverpeas.core.web.mvc.webcomponent.WebMessager;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.core.rs.doc.BadRequest;
import org.silverpeas.core.rs.doc.NotFound;
import org.silverpeas.core.webapi.reminder.ReminderEntity;

import jakarta.inject.Inject;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.StreamingOutput;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.Collections.singletonList;
import static jakarta.ws.rs.core.Response.Status.FORBIDDEN;
import static jakarta.ws.rs.core.Response.Status.INTERNAL_SERVER_ERROR;
import static org.silverpeas.core.admin.user.model.SilverpeasRole.ADMIN;
import static org.silverpeas.core.admin.user.model.SilverpeasRole.USER;
import static org.silverpeas.core.calendar.icalendar.ICalendarExporter.CALENDAR;
import static org.silverpeas.core.calendar.notification.CalendarEventUserNotificationReminder.CALENDAR_EVENT_USER_NOTIFICATION;
import static org.silverpeas.core.pdc.pdc.model.PdcClassification.aPdcClassificationOfContent;
import static org.silverpeas.core.webapi.calendar.CalendarEventOccurrenceEntity.decodeId;
import static org.silverpeas.core.webapi.calendar.CalendarResourceURIs.CALENDAR_BASE_URI;
import static org.silverpeas.core.webapi.calendar.CalendarWebManager.assertDataConsistency;
import static org.silverpeas.core.webapi.calendar.CalendarWebManager.assertEntityIsDefined;

/**
 * A REST Web resource giving calendar data.
 * @author Yohann Chastagnier
 */
@WebService
@Path(CALENDAR_BASE_URI + "/{componentInstanceId}")
@Authorized
public class CalendarResource extends AbstractCalendarResource {

  @Inject
  private ComponentAccessControl componentAccessControl;

  /**
   * Gets the JSON representation of a list of calendar.
   * If it doesn't exist, a 404 HTTP code is returned.
   * @return the response to the HTTP GET request with the JSON representation of the asked
   * calendars.
   * @see WebProcess#execute()
   */
  @Operation(summary = "Gets the calendars of the application.")
  @ApiResponse(responseCode = "200", description = "The asked calendars.",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = CalendarEntity.class))))
  @NotFound
  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public List<CalendarEntity> getCalendars() {
    assertUserCanAccessCalendars();
    List<Calendar> calendars =
        process(() -> getCalendarWebManager().getCalendarsHandledBy(getComponentId())).execute();
    return asWebEntities(calendars);
  }

  /**
   * Gets the JSON representation of a calendar represented by the given identifier.
   * If it doesn't exist, a 404 HTTP code is returned.
   * @param calendarId the identifier of the aimed calendar
   * @return the response to the HTTP GET request with the JSON representation of the asked
   * calendar.
   * @see WebProcess#execute()
   */
  @Operation(summary = "Gets a calendar represented by the given identifier.")
  @ApiResponse(responseCode = "200", description = "The asked calendar.",
      content = @Content(schema = @Schema(implementation = CalendarEntity.class)))
  @NotFound
  @GET
  @Path("{calendarId}")
  @Produces(MediaType.APPLICATION_JSON)
  public CalendarEntity getCalendar(@PathParam("calendarId") String calendarId) {
    final Calendar calendar = process(() -> Calendar.getById(calendarId)).execute();
    assertDataConsistency(getComponentId(), calendar);
    return asWebEntity(calendar);
  }

  /**
   * Creates the calendar from its JSON representation and returns it once created.<br>
   * If the user isn't authenticated, a 401 HTTP code is returned. If the user isn't authorized to
   * save the calendar, a 403 is returned. If a problem occurs when processing the request, a 503
   * HTTP code is returned.
   * @param calendarEntity the calendar data
   * @return the response to the HTTP POST request with the JSON representation of the created
   * calendar.
   */
  @Operation(summary = "Creates the calendar and returns it once created.")
  @ApiResponse(responseCode = "200", description = "The created calendar.",
      content = @Content(schema = @Schema(implementation = CalendarEntity.class)))
  @POST
  @Produces(MediaType.APPLICATION_JSON)
  public CalendarEntity createCalendar(CalendarEntity calendarEntity) {
    final Calendar calendar = new Calendar(getComponentId(), calendarEntity.getTitle());
    calendarEntity.merge(calendar);
    Calendar createdCalendar =
        process(() -> getCalendarWebManager().saveCalendar(calendar)).execute();
    if (createdCalendar.isSynchronized()) {
      synchronizeCalendar(createdCalendar);
    }
    return asWebEntity(createdCalendar);
  }

  /**
   * Updates the calendar from its JSON representation and returns it once updated. If the calendar
   * to update doesn't match with the requested one, a 400 HTTP code is returned. If the calendar
   * doesn't exist, a 404 HTTP code is returned. If the user isn't authenticated, a 401 HTTP code is
   * returned. If the user isn't authorized to save the calendar, a 403 is returned. If a problem
   * occurs when processing the request, a 503 HTTP code is returned.
   * @param calendarId the identifier of the updated calendar
   * @param calendarEntity the data of the calendar
   * @return the response to the HTTP PUT request with the JSON representation of the updated
   * calendar.
   */
  @Operation(summary = "Updates the calendar and returns it once updated.")
  @ApiResponse(responseCode = "200", description = "The updated calendar.",
      content = @Content(schema = @Schema(implementation = CalendarEntity.class)))
  @BadRequest
  @NotFound
  @PUT
  @Path("{calendarId}")
  @Produces(MediaType.APPLICATION_JSON)
  public CalendarEntity updateCalendar(@PathParam("calendarId") String calendarId,
      CalendarEntity calendarEntity) {
    final Calendar calendar = Calendar.getById(calendarId);
    assertDataConsistency(getComponentId(), calendar);
    boolean synchronizedRequired = calendar.isSynchronized() &&
        !calendar.getExternalCalendarUrl().toString()
            .equals(calendarEntity.getExternalUrl().toString());
    calendarEntity.merge(calendar);
    Calendar updatedCalendar =
        process(() -> getCalendarWebManager().saveCalendar(calendar)).execute();
    if (synchronizedRequired) {
      synchronizeCalendar(updatedCalendar);
    }
    return asWebEntity(updatedCalendar);
  }

  /**
   * Deletes the calendar from its JSON identifier.
   * If the calendar doesn't exist, a 404 HTTP code is returned. If the user isn't authenticated, a
   * 401 HTTP code is returned. If the user isn't authorized to save the calendar, a 403 is
   * returned. If a problem occurs when processing the request, a 503 HTTP code is returned.
   * @param calendarId the identifier of the deleted calendar
   */
  @Operation(summary = "Deletes the calendar referred by the identifier in the path.")
  @NotFound
  @ApiResponse(responseCode = "204", description = "The calendar has been deleted.")
  @DELETE
  @Path("{calendarId}")
  @Produces(MediaType.APPLICATION_JSON)
  public void deleteCalendar(@PathParam("calendarId") String calendarId) {
    final Calendar calendar = Calendar.getById(calendarId);
    assertDataConsistency(getComponentId(), calendar);
    process(() -> {
      getCalendarWebManager().deleteCalendar(calendar);
      return null;
    }).execute();
  }

  /**
   * Exports all the events defined in the specified calendar as an iCal file.
   * If it doesn't exist, a 404 HTTP code is returned.
   * @param calendarId the identifier of the aimed calendar
   * @return the response to the HTTP GET request with the JSON representation of the asked
   * calendar.
   * @see WebProcess#execute()
   */
  @Operation(summary = "Exports all the events defined in the specified calendar as an iCal file.")
  @ApiResponse(responseCode = "200", description = "The asked calendar.")
  @NotFound
  @GET
  @Path("{calendarId}/export/ical")
  @Produces("text/calendar")
  public Response exportCalendarAsICalendarFormat(@PathParam("calendarId") String calendarId) {
    final Calendar calendar = process(() -> Calendar.getById(calendarId)).execute();
    assertDataConsistency(getComponentId(), calendar);
    assertUserCanAccess(calendar);
    return Response.ok((StreamingOutput) output -> {
      try {
        final ExportDescriptor descriptor = ExportDescriptor
            .withOutputStream(output)
            .withParameter(CALENDAR, calendar);
        getCalendarWebManager().exportCalendarAsICalendarFormat(calendar, descriptor);
      } catch (ExportException e) {
        SilverLogger.getLogger(this).error(e);
        throw new WebApplicationException(INTERNAL_SERVER_ERROR);
      }
    })
    .header("Content-Disposition",
        String.format("inline;filename=\"%s\"", calendar.getTitle() + ".ics"))
    .build();
  }

  /**
   * Permits to import one iCalendar file from http request.
   * The file upload is performed by FileUploadResource mechanism.<br>
   * This service is awaiting the upload parameters handled by silverpeas-fileUpload.js plugin.<br>
   * (see {@link FileUploadManager}) in order to get more information.
   * If the user isn't authenticated, a 401 HTTP code is returned.
   * If a problem occurs when processing the request, a 503 HTTP code is returned.
   */
  @Operation(summary = "Loads the iCal file embedded within the HTTP request and imports the " +
      "events in the specified calendar.")
  @ApiResponse(responseCode = "200",
      description = "The events have been imported into the calendar.")
  @POST
  @Path("{calendarId}/import/ical")
  @Produces(MediaType.APPLICATION_JSON)
  public Response importEventsAsICalendarFormat(@PathParam("calendarId") String calendarId) {
    final Calendar calendar = process(() -> Calendar.getById(calendarId)).execute();
    assertDataConsistency(getComponentId(), calendar);
    try {
      FileUploadManager.getUploadedFiles(getHttpRequest(), getUser())
          .forEach(uploadedFile -> performImportEventAsICalendarFormat(calendar, uploadedFile));
    } catch (WebApplicationException e) {
      SilverLogger.getLogger(this).error(e);
      Response.ResponseBuilder response = Response.fromResponse(e.getResponse());
      if (e.getCause() != null && StringUtil.isDefined(e.getCause().getMessage())) {
        response.entity(e.getCause().getMessage());
      } else {
        response.entity(e.getMessage());
      }
      return response.build();
    }
    return Response.ok().build();
  }

  private void performImportEventAsICalendarFormat(final Calendar calendar,
      final UploadedFile uploadedFile) {
    try (final BufferedInputStream bis = new BufferedInputStream(new FileInputStream
        (uploadedFile.getFile()))) {
      getCalendarWebManager().importEventsAsICalendarFormat(calendar, bis);
    } catch (IOException | ImportException e) {
      throw new WebApplicationException(e, INTERNAL_SERVER_ERROR);
    } finally {
      uploadedFile.getUploadSession().clear();
    }
  }

  /**
   * Permits to synchronize manually a calendar for which an external url is set.
   * If the user isn't authenticated, a 401 HTTP code is returned.
   * If a problem occurs when processing the request, a 503 HTTP code is returned.
   */
  @Operation(summary = "Permits to synchronize manually a calendar from its remote counterpart.",
      description = "External calendar (like Google Calendar) can by imported into Silverpeas " +
      "and then synchronized by hand.")
  @ApiResponse(responseCode = "200", description = "The calendar once synchronized.",
      content = @Content(schema = @Schema(implementation = CalendarEntity.class)))
  @PUT
  @Path("{calendarId}/synchronization")
  @Produces(MediaType.APPLICATION_JSON)
  @SuppressWarnings("UnusedReturnValue")
  public Response synchronizeCalendar(@PathParam("calendarId") String calendarId) {
    final Calendar calendar = process(() -> Calendar.getById(calendarId)).execute();
    assertDataConsistency(getComponentId(), calendar);
    if (!synchronizeCalendar(calendar)) {
      return Response.serverError().entity(asWebEntity(calendar)).build();
    }
    return Response.ok(asWebEntity(calendar)).build();
  }

  /**
   * Gets the JSON representation of a list of calendar event occurrence.
   * If it doesn't exist, a 404 HTTP code is returned.
   * @return the response to the HTTP GET request with the JSON representation of the asked
   * occurrences.
   * @see WebProcess#execute()
   */
  @Operation(summary = "Gets the next occurrences of the events defined in all the calendars of " +
      "the application.")
  @ApiResponse(responseCode = "200", description = "The asked occurrences.",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = CalendarEventOccurrenceEntity.class))))
  @NotFound
  @GET
  @Path(CalendarResourceURIs.CALENDAR_EVENT_URI_PART + "/" +
      CalendarResourceURIs.CALENDAR_EVENT_OCCURRENCE_URI_PART + "/next")
  @Produces(MediaType.APPLICATION_JSON)
  public List<CalendarEventOccurrenceEntity> getNextEventOccurrences(
      @QueryParam("limit") Integer limit) {
    assertUserCanAccessCalendars();
    return process(() -> {
      // read request parameters
      CalendarEventOccurrenceRequestParameters params = RequestParameterDecoder
          .decode(getHttpRequest(), CalendarEventOccurrenceRequestParameters.class);
      // next occurrences
      final Stream<CalendarEventOccurrence> occurrences = getCalendarWebManager()
          .getNextEventOccurrences(singletonList(getComponentId()),
              params.getCalendarIdsToExclude(), params.getUsers(), params.getCalendarIdsToInclude(),
              getZoneId(), limit);
      return occurrences.map(this::asOccurrenceWebEntity).toList();
    }).execute();
  }

  /**
   * Gets the JSON representation of a list of calendar event occurrence.
   * If it doesn't exist, a 404 HTTP code is returned.
   * @return the response to the HTTP GET request with the JSON representation of the asked
   * occurrences.
   * @see WebProcess#execute()
   */
  @Operation(summary = "Gets the occurrences of the events in all the calendars of the " +
      "application, indexed by participant.")
  @ApiResponse(responseCode = "200", description = "The asked occurrences.",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = ParticipantCalendarEventOccurrencesEntity.class))))
  @NotFound
  @GET
  @Path(CalendarResourceURIs.CALENDAR_EVENT_URI_PART + "/" +
      CalendarResourceURIs.CALENDAR_EVENT_OCCURRENCE_URI_PART)
  @Produces(MediaType.APPLICATION_JSON)
  public List<ParticipantCalendarEventOccurrencesEntity> getAllEventOccurrencesFrom() {
    assertUserCanAccessCalendars();
    CalendarEventOccurrenceRequestParameters params = RequestParameterDecoder
        .decode(getHttpRequest(), CalendarEventOccurrenceRequestParameters.class);
    final LocalDate startDate = params.getStartDateOfWindowTime().toLocalDate();
    final LocalDate endDate = params.getEndDateOfWindowTime().toLocalDate();
    final Set<User> users = params.getUsers();
    return process(() -> asParticipantOccurrencesEntities(users, getCalendarWebManager()
        .getAllEventOccurrencesByUserIds(Pair.of(singletonList(getComponentId()), getUser()),
            startDate, endDate, users))).execute();
  }

  /**
   * Gets the JSON representation of a list of calendar event occurrence.
   * If it doesn't exist, a 404 HTTP code is returned.
   * @param calendarId the identifier of calendar the occurrences must belong with
   * @return the response to the HTTP GET request with the JSON representation of the asked
   * occurrences.
   * @see WebProcess#execute()
   */
  @Operation(summary = "Gets the occurrences of all of events in the given calendar.")
  @ApiResponse(responseCode = "200", description = "The asked occurrences.",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = CalendarEventOccurrenceEntity.class))))
  @NotFound
  @GET
  @Path("{calendarId}/" + CalendarResourceURIs.CALENDAR_EVENT_URI_PART + "/" +
      CalendarResourceURIs.CALENDAR_EVENT_OCCURRENCE_URI_PART)
  @Produces(MediaType.APPLICATION_JSON)
  public List<CalendarEventOccurrenceEntity> getEventOccurrencesOf(
      @PathParam("calendarId") String calendarId) {
    Calendar calendar = Calendar.getById(calendarId);
    assertDataConsistency(getComponentId(), calendar);
    assertUserCanAccess(calendar);
    CalendarEventOccurrenceRequestParameters params = RequestParameterDecoder
        .decode(getHttpRequest(), CalendarEventOccurrenceRequestParameters.class);
    final LocalDate startDate = params.getStartDateOfWindowTime().toLocalDate();
    final LocalDate endDate = params.getEndDateOfWindowTime().toLocalDate();
    return process(() -> asOccurrenceWebEntities(
        getCalendarWebManager().getEventOccurrencesOf(startDate, endDate, singletonList(calendar))))
        .execute();
  }

  /**
   * Gets the JSON representation of a list of calendar event occurrence of an aimed event.
   * If it doesn't exist, a 404 HTTP code is returned.
   * @param calendarId the identifier of calendar the event must belong with
   * @param eventId the identifier of event the returned occurrences must be linked with
   * @return the response to the HTTP GET request with the JSON representation of the asked
   * occurrences.
   * @see WebProcess#execute()
   */
  @Operation(summary = "Gets a list of occurrence of the calendar event with the given identifier.")
  @ApiResponse(responseCode = "200", description = "The asked occurrences.",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = CalendarEventOccurrenceEntity.class))))
  @NotFound
  @GET
  @Path("{calendarId}/" + CalendarResourceURIs.CALENDAR_EVENT_URI_PART + "/{eventId}/" +
      CalendarResourceURIs.CALENDAR_EVENT_OCCURRENCE_URI_PART)
  @Produces(MediaType.APPLICATION_JSON)
  public List<CalendarEventOccurrenceEntity> getEventOccurrencesOf(
      @PathParam("calendarId") String calendarId, @PathParam("eventId") String eventId) {
    final Calendar calendar = Calendar.getById(calendarId);
    final CalendarEvent event = CalendarEvent.getById(eventId);
    assertDataConsistency(calendar.getComponentInstanceId(), calendar, event);
    CalendarEventOccurrenceRequestParameters params = RequestParameterDecoder
        .decode(getHttpRequest(), CalendarEventOccurrenceRequestParameters.class);
    final LocalDate occStartDate = params.getStartDateOfWindowTime().toLocalDate();
    final LocalDate occEndDate = params.getEndDateOfWindowTime().toLocalDate();
    return process(() -> {
      List<CalendarEventOccurrence> occurrences = getCalendarWebManager()
          .getEventOccurrencesOf(occStartDate, occEndDate, singletonList(calendar));
      occurrences.removeIf(occurrence -> !occurrence.getCalendarEvent().getId().equals(eventId));
      return asOccurrenceWebEntities(occurrences);
    }).execute();
  }

  /**
   * Gets the JSON representation of a calendar event of an aimed event.
   * If it doesn't exist, a 404 HTTP code is returned.
   * @param calendarId the identifier of calendar the event must belong with.
   * @param eventId the identifier of the aimed event.
   * @return the response to the HTTP GET request with the JSON representation of the asked
   * event.
   * @see WebProcess#execute()
   */
  @Operation(summary = "Gets the calendar event with the given identifier.")
  @ApiResponse(responseCode = "200", description = "The asked event.",
      content = @Content(schema = @Schema(implementation = CalendarEventEntity.class)))
  @NotFound
  @GET
  @Path("{calendarId}/" + CalendarResourceURIs.CALENDAR_EVENT_URI_PART + "/{eventId}")
  @Produces(MediaType.APPLICATION_JSON)
  public CalendarEventEntity getEvent(
      @PathParam("calendarId") String calendarId, @PathParam("eventId") String eventId) {
    final Calendar calendar = Calendar.getById(calendarId);
    final CalendarEvent event = process(() -> CalendarEvent.getById(eventId)).execute();
    assertDataConsistency(calendar.getComponentInstanceId(), calendar, event);
    return asEventWebEntity(event);
  }

  /**
   * Creates a calendar event from the JSON representation of an occurrence and returns the
   * created event.<br> If the user isn't authenticated, a 401 HTTP code is returned. If the user
   * isn't authorized to save the calendar, a 403 is returned. If a problem occurs when
   * processing the request, a 503 HTTP code is returned.
   * @param calendarId the identifier of calendar the event must belong with
   * @param eventEntity the calendar event data
   * @return the response to the HTTP POST request with the JSON representation of the created
   * calendar event.
   */
  @Operation(summary = "Creates a calendar event and returns the created event.")
  @ApiResponse(responseCode = "200", description = "The created calendar event.",
      content = @Content(schema = @Schema(implementation = CalendarEventEntity.class)))
  @POST
  @Path("{calendarId}/" + CalendarResourceURIs.CALENDAR_EVENT_URI_PART)
  @Produces(MediaType.APPLICATION_JSON)
  public CalendarEventEntity createEvent(@PathParam("calendarId") String calendarId,
      CalendarEventEntity eventEntity) {
    final Calendar calendar = Calendar.getById(calendarId);
    assertDataConsistency(getComponentId(), calendar);
    final String volatileEventId = eventEntity.getEventId();
    CalendarEvent createdEvent = process(() -> {
      final CalendarEvent event = getCalendarWebManager()
          .createEvent(calendar, eventEntity.getMergedEvent(), volatileEventId);
      Attachments.from(eventEntity.getAttachmentParameters())
          .attachTo(LocalizedContribution.from(event));
      if (!eventEntity.getPdcClassification().isUndefined()) {
        List<PdcPosition> pdcPositions = eventEntity.getPdcClassification().getPdcPositions();
        aPdcClassificationOfContent(event).withPositions(pdcPositions).classifyContent(event);
      }
      final ReminderEntity reminderEntity = eventEntity.getReminder();
      if (reminderEntity != null) {
        final Reminder reminder = new DurationReminder(event.getIdentifier(), getUser(), CALENDAR_EVENT_USER_NOTIFICATION);
        try {
          reminderEntity.mergeInto(reminder).schedule();
        } catch (Exception e) {
          getMessager().addInfo(getBundle()
              .getString("calendar.message.event.reminder.add.error"), event.getTitle());
        }
      }
      return event;
    }).execute();
    return asEventWebEntity(createdEvent);
  }

  /**
   * Gets the JSON representation of a calendar event occurrence of an aimed event.
   * If it doesn't exist, a 404 HTTP code is returned.
   * @param calendarId the identifier of calendar the event must belong with.
   * @param eventId the identifier of event the returned occurrence must be linked with.
   * @param occurrenceId the identifier of the aimed occurrence.
   * @return the response to the HTTP GET request with the JSON representation of the asked
   * occurrence.
   * @see WebProcess#execute()
   */
  @Operation(summary = "Gets the occurrence, with the given identifier, of the calendar event " +
      "referred by the specified event identifier.")
  @ApiResponse(responseCode = "200", description = "The asked occurrence.",
      content = @Content(schema = @Schema(implementation = CalendarEventOccurrenceEntity.class)))
  @NotFound
  @GET
  @Path("{calendarId}/" + CalendarResourceURIs.CALENDAR_EVENT_URI_PART + "/{eventId}/" +
      CalendarResourceURIs.CALENDAR_EVENT_OCCURRENCE_URI_PART + "/{occurrenceId}")
  @Produces(MediaType.APPLICATION_JSON)
  public CalendarEventOccurrenceEntity getEventOccurrence(
      @PathParam("calendarId") String calendarId, @PathParam("eventId") String eventId,
      @PathParam("occurrenceId") String occurrenceId) {
    final Calendar calendar = Calendar.getById(calendarId);
    final CalendarEvent event = CalendarEvent.getById(eventId);
    final CalendarEventOccurrence occurrence =
        CalendarEventOccurrence.getById(decodeId(occurrenceId))
            .orElseThrow(() -> new WebApplicationException("No such occurrence " + occurrenceId,
                Response.Status.NOT_FOUND));
    assertDataConsistency(calendar.getComponentInstanceId(), calendar, event, occurrence);
    return asOccurrenceWebEntity(occurrence);
  }

  /**
   * Updates an occurrence from its JSON representation and returns the list of
   * updated and created events.<br> If the user isn't authenticated, a 401 HTTP code is
   * returned. If the user isn't authorized to save the calendar, a 403 is returned. If a problem
   * occurs when processing the request, a 503 HTTP code is returned.
   * @param calendarId the identifier of calendar the event must belong with.
   * @param eventId the identifier of updated event.
   * @param occurrenceId the identifier of the aimed occurrence.
   * @param occurrenceEntity the calendar event data given threw an occurrence structure
   * @return the response to the HTTP POST request with the JSON representation of the
   * updated/created events.
   */
  @Operation(summary = "Updates an occurrence and returns the list of updated and created events.",
      description = "Modifying a given occurrence of a recurring event can break the recurrence " +
      "rule of the event when the occurrence modification is used as a template for several " +
      "occurrences of the event. Such a case can split the event in two different events at the " +
      "time of template occurrence.")
  @ApiResponse(responseCode = "200", description = "The updated/created events.",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = CalendarEventEntity.class))))
  @PUT
  @Path("{calendarId}/" + CalendarResourceURIs.CALENDAR_EVENT_URI_PART + "/{eventId}/" +
      CalendarResourceURIs.CALENDAR_EVENT_OCCURRENCE_URI_PART + "/{occurrenceId}")
  @Produces(MediaType.APPLICATION_JSON)
  public List<CalendarEventEntity> updateEventOccurrence(@PathParam("calendarId") String calendarId,
      @PathParam("eventId") String eventId, @PathParam("occurrenceId") String occurrenceId,
      CalendarEventOccurrenceUpdateEntity occurrenceEntity) {
    final CalendarEventOccurrence occToUpdate = occurrenceEntity.getMergedOccurrence();
    checkEventOccurrence(calendarId, eventId, occurrenceId, occToUpdate);
    List<CalendarEvent> updatedEvents = process(() -> getCalendarWebManager()
        .saveOccurrence(occToUpdate, occurrenceEntity.getUpdateMethodType(), getZoneId()))
        .execute();

    if (updatedEvents.size() > 1) {
      final CalendarEvent original = updatedEvents.get(0);
      final CalendarEvent created = updatedEvents.get(1);
      final Mutable<Boolean> reminderError = Mutable.of(false);
      Reminder.getByContribution(original.getIdentifier()).stream()
          .filter(r -> CALENDAR_EVENT_USER_NOTIFICATION.asString().equals(r.getProcessName()))
          .map(DurationReminder.class::cast)
          .map(r -> new DurationReminder(created.getIdentifier(), User.getById(r.getUserId()), CALENDAR_EVENT_USER_NOTIFICATION)
              .withText(r.getText()).triggerBefore(r.getDuration(), r.getTimeUnit(), r.getContributionProperty()))
          .forEach(r -> {
            try {
              r.schedule();
            } catch (Exception e) {
              reminderError.set(true);
            }
          });
      reminderError.ifPresent(e -> getMessager().addInfo(
          getBundle().getString("calendar.message.event.reminder.update.error"),
              occToUpdate.getCalendarEvent().getTitle()));
    }

    return asEventWebEntities(updatedEvents);
  }

  private void checkEventOccurrence(final String calendarId,
      final String eventId,
      final String occurrenceId,
      final CalendarEventOccurrence occurrence) {
    final Calendar originalCalendar = Calendar.getById(calendarId);
    final CalendarEvent previousEventData = CalendarEvent.getById(eventId);
    assertDataConsistency(getComponentId(), originalCalendar, previousEventData, occurrence);
    if (!occurrence.getId().equals(decodeId(occurrenceId))) {
      throw new WebApplicationException(Response.Status.NOT_FOUND);
    }
  }

  /**
   * Deletes an event from the JSON representation of an occurrence and returns an updated event if
   * any.<br> If the user isn't authenticated, a 401 HTTP code is returned. If the user isn't
   * authorized to save the calendar, a 403 is returned. If a problem occurs when processing the
   * request, a 503 HTTP code is returned.
   * @param calendarId the identifier of calendar the event must belong with.
   * @param eventId the identifier of deleted event.
   * @param occurrenceId the identifier of the aimed occurrence.
   * @param occurrenceEntity the calendar event data given threw an occurrence structure
   * @return the response to the HTTP POST request with the JSON representation of an updated
   * event if any.
   */
  @Operation(summary = "Deletes the occurrence, with the given identifier, of the event referred " +
      "by the specified identifier and returns the updated event if any.",
      description = "Deleting a occurrence of a recurring event will just update its recurrence " +
      "rule by applying an exception in the recurrence rule. Deleting the single occurrence of a " +
      "non-recurring event will delete the event itself; in this case nothing is returned.")
  @ApiResponse(responseCode = "200", description = "An updated event if any.",
      content = @Content(schema = @Schema(implementation = CalendarEventEntity.class)))
  @DELETE
  @Path("{calendarId}/" + CalendarResourceURIs.CALENDAR_EVENT_URI_PART + "/{eventId}/" +
      CalendarResourceURIs.CALENDAR_EVENT_OCCURRENCE_URI_PART + "/{occurrenceId}")
  @Produces(MediaType.APPLICATION_JSON)
  public CalendarEventEntity deleteEventOccurrence(@PathParam("calendarId") String calendarId,
      @PathParam("eventId") String eventId, @PathParam("occurrenceId") String occurrenceId,
      CalendarEventOccurrenceDeleteEntity occurrenceEntity) {
    final CalendarEventOccurrence occToDelete = occurrenceEntity.getMergedOccurrence();
    checkEventOccurrence(calendarId, eventId, occurrenceId, occToDelete);
    CalendarEvent updatedEvent = process(() -> getCalendarWebManager()
        .deleteOccurrence(occToDelete, occurrenceEntity.getDeleteMethodType(), getZoneId()))
        .execute();
    return updatedEvent != null ? asEventWebEntity(updatedEvent) : null;
  }

  /**
   * Updates the participation status of an attendee about an event.<br> If the user isn't
   * authenticated, a 401 HTTP code is returned. If the user isn't authorized to save the calendar,
   * a 403 is returned. If a problem occurs when processing the request, a 503 HTTP code is
   * returned.
   * @param calendarId the identifier of calendar the event must belong with
   * @param eventId the identifier of event
   * @param attendeeId the identifier of the attendee belonging the event
   * @param answerEntity the new participation status with all needed data to save it.
   * @return the response to the HTTP POST request with the JSON representation of the
   * updated/created events.
   */
  @Operation(summary = "Updates the participation status of an attendee about an event.")
  @ApiResponse(responseCode = "200", description = "The updated/created events.",
      content = @Content(schema = @Schema(implementation = CalendarEventEntity.class)))
  @PUT
  @Path("{calendarId}/" + CalendarResourceURIs.CALENDAR_EVENT_URI_PART + "/{eventId}/" +
      CalendarResourceURIs.CALENDAR_EVENT_OCCURRENCE_URI_PART + "/{occurrenceId}/" +
      CalendarResourceURIs.CALENDAR_EVENT_ATTENDEE_URI_PART + "/{attendeeId}")
  @Produces(MediaType.APPLICATION_JSON)
  public CalendarEventEntity updateEventAttendeeParticipation(
      @PathParam("calendarId") String calendarId, @PathParam("eventId") String eventId,
      @PathParam("occurrenceId") String occurrenceId, @PathParam("attendeeId") String attendeeId,
      CalendarEventAttendeeAnswerEntity answerEntity) {
    if(StringUtil.isLong(attendeeId) && !getUser().getId().equals(attendeeId)) {
      throw new WebApplicationException(FORBIDDEN);
    }
    final Calendar originalCalendar = Calendar.getById(calendarId);
    final CalendarEvent event = CalendarEvent.getById(eventId);
    final CalendarEventOccurrence occurrence =
        CalendarEventOccurrence.getById(decodeId(occurrenceId)).orElse(null);
    assertDataConsistency(originalCalendar.getComponentInstanceId(), originalCalendar, event,
        occurrence);
    answerEntity.setId(attendeeId);
    CalendarEvent updatedEvent = process(() -> getCalendarWebManager()
        .updateOccurrenceAttendeeParticipation(occurrence, answerEntity.getId(),
            answerEntity.getParticipationStatus(), answerEntity.getAnswerMethodType(), getZoneId()))
        .lowestAccessRole(null)
        .execute();
    return updatedEvent != null ? asEventWebEntity(updatedEvent) : null;
  }

  private boolean synchronizeCalendar(@NonNull final Calendar calendar) {
    try {
      getCalendarWebManager().synchronizeCalendar(calendar);
      return true;
    } catch (ImportException e) {
      if (e.getCause() != null) {
        SilverLogger.getLogger(this).error(e);
      } else {
        SilverLogger.getLogger(this).error(e.getMessage());
      }
      getMessager().addError(getBundle()
          .getString("calendar.message.calendar.synchronize.error"), calendar.getTitle());
      return false;
    }
  }

  /**
   * Converts the list of calendar into list of calendar web entities.
   * @param calendars the calendars to convert.
   * @return the calendar web entities.
   */
  public List<CalendarEntity> asWebEntities(Collection<Calendar> calendars) {
    return calendars.stream().map(this::asWebEntity).collect(Collectors.toList());
  }

  /**
   * Converts the calendar into its corresponding web entity. If the specified calendar isn't
   * defined, then an HTTP 404 error is sent back instead of the entity representation of the
   * calendar.
   * @param calendar the calendar to convert.
   * @return the corresponding calendar entity.
   */
  public CalendarEntity asWebEntity(Calendar calendar) {
    assertEntityIsDefined(calendar);
    final CalendarEntity calendarEntity = CalendarEntity.fromCalendar(calendar)
        .withURI(uri().ofCalendar(calendar));
    SilverpeasRole highestCalendarRole =
        SilverpeasComponentInstance.getById(calendar.getComponentInstanceId())
            .orElseThrow(() -> new WebApplicationException(INTERNAL_SERVER_ERROR))
            .getHighestSilverpeasRolesFor(getUser());
    if (calendarEntity.isUserPersonal() ||
        (highestCalendarRole != null && highestCalendarRole.isGreaterThanOrEquals(ADMIN))) {
      calendarEntity
          .withICalPublicURI(uri().ofICalPublic(calendar))
          .withICalPrivateURI(uri().ofICalPrivate(calendar));
    } else if (highestCalendarRole != null && highestCalendarRole.isGreaterThanOrEquals(USER)) {
      calendarEntity.withICalPublicURI(uri().ofICalPublic(calendar));
    } else {
      calendarEntity.setExternalUrl(null);
    }
    return calendarEntity;
  }

  /**
   * Converts the list of calendar event into list of calendar event web entities.
   * @param events the calendar events to convert.
   * @return the calendar event web entities.
   */
  public List<CalendarEventEntity> asEventWebEntities(
      Collection<CalendarEvent> events) {
    return events.stream().map(this::asEventWebEntity).collect(Collectors.toList());
  }

  /**
   * Converts the calendar event into its corresponding web entity. If the specified
   * calendar event isn't defined, then an HTTP 404 error is sent back instead of the
   * entity representation of the calendar event.
   * @param event the calendar event  to convert.
   * @return the corresponding calendar event  entity.
   */
  public CalendarEventEntity asEventWebEntity(CalendarEvent event) {
    assertEntityIsDefined(event.asCalendarComponent());
    SimpleCache cache = CacheAccessorProvider.getThreadCacheAccessor().getCache();
    CalendarEventEntity entity = cache.get(event.getId(), CalendarEventEntity.class);
    if (entity == null) {
      entity = CalendarEventEntity
          .fromEvent(event, getComponentId(), getZoneId(), isEditionMode())
          .withEventURI(uri().ofEvent(event))
          .withCalendarURI(uri().ofCalendar(event.getCalendar()));
      cache.put(event.getId(), entity);
    }
    return entity;
  }

  /**
   * Converts the list of calendar event occurrence into list of calendar event occurrence web
   * entities.
   * @param occurrences the calendar event occurrences to convert.
   * @return the calendar event occurrence web entities.
   */
  public List<CalendarEventOccurrenceEntity> asOccurrenceWebEntities(
      Collection<CalendarEventOccurrence> occurrences) {
    return occurrences.stream().map(this::asOccurrenceWebEntity).collect(Collectors.toList());
  }

  /**
   * Converts the calendar event occurrence into its corresponding web entity. If the specified
   * calendar event occurrence isn't defined, then an HTTP 404 error is sent back instead of the
   * entity representation of the calendar event occurrence.
   * @param occurrence the calendar event occurrence to convert.
   * @return the corresponding calendar event occurrence entity.
   */
  public CalendarEventOccurrenceEntity asOccurrenceWebEntity(
      CalendarEventOccurrence occurrence) {
    assertEntityIsDefined(occurrence.getCalendarEvent().asCalendarComponent());
    final List<CalendarEventAttendeeEntity> attendeeEntities = occurrence.getAttendees().stream()
        .map(attendee -> asAttendeeWebEntity(occurrence, attendee))
        .collect(Collectors.toList());
    final List<CalendarEventAttributeEntity> attributeEntities = occurrence.getAttributes().stream()
            .map(this::asAttributeWebEntity)
            .collect(Collectors.toList());
    return CalendarEventOccurrenceEntity
        .fromOccurrence(occurrence, getComponentId(), getZoneId(), isEditionMode())
        .withCalendarURI(uri().ofCalendar(occurrence.getCalendarEvent().getCalendar()))
        .withEventURI(uri().ofEvent(occurrence.getCalendarEvent()))
        .withOccurrenceURI(uri().ofOccurrence(occurrence))
        .withEventPermalinkURL(uri().ofEventPermalink(occurrence))
        .withOccurrencePermalinkURL(uri().ofOccurrencePermalink(occurrence))
        .withOccurrenceViewURL(uri().ofOccurrenceView(occurrence))
        .withOccurrenceEditionURL(uri().ofOccurrenceEdition(occurrence))
        .withAttendees(attendeeEntities)
        .withAttributes(attributeEntities);
  }

  /**
   * Converts the given participation occurrences into a list of {@link
   * ParticipantCalendarEventOccurrencesEntity} entity.
   * @param users the users.
   * @param occurrences occurrence by users.
   * @return a list of {@link ParticipantCalendarEventOccurrencesEntity} WEB entity.
   */
  private List<ParticipantCalendarEventOccurrencesEntity> asParticipantOccurrencesEntities(
      final Set<User> users, final Map<String, List<CalendarEventOccurrence>> occurrences) {
    List<ParticipantCalendarEventOccurrencesEntity> webEntities = new ArrayList<>();
    users.forEach(user -> webEntities.add(ParticipantCalendarEventOccurrencesEntity.from(user)
        .withOccurrences(asOccurrenceWebEntities(
            Optional.ofNullable(occurrences.get(user.getId())).orElse(Collections.emptyList())))));
    return webEntities;
  }

  /**
   * Converts the calendar event attendee into its corresponding web entity. If the specified
   * calendar event attendee isn't defined, then an HTTP 404 error is sent back instead of the
   * entity representation of the calendar event occurrence.
   *
   * @param occurrence the occurrence the attendees belongs to.
   * @param attendee the calendar event attendee to convert.
   * @return the corresponding calendar event attendee entity.
   */
  public CalendarEventAttendeeEntity asAttendeeWebEntity(
      final CalendarEventOccurrence occurrence, Attendee attendee) {
    assertEntityIsDefined(attendee);
    return CalendarEventAttendeeEntity.from(attendee)
        .withURI(uri().ofOccurrenceAttendee(occurrence, attendee));
  }

  /**
   * Converts the calendar event attribute into its corresponding web entity.
   * @param nameAndValue the data which represents an attribute.
   * @return the corresponding calendar event attribute entity.
   */
  public CalendarEventAttributeEntity asAttributeWebEntity(Map.Entry<String, String> nameAndValue) {
    return CalendarEventAttributeEntity.from(nameAndValue);
  }

  @Override
  protected String getBundleLocation() {
    return "org.silverpeas.calendar.multilang.calendarBundle";
  }

  /**
   * Asserts the current user can access the calendars of the component instance, and then all
   * their events, otherwise an HTTP 403 error is sent back. For a personal component instance,
   * only its owner can; the other users get only the events they are allowed to see, through the
   * resources of these events.
   */
  private void assertUserCanAccessCalendars() {
    if (!componentAccessControl.isUserAuthorized(getUser().getId(), getComponentId())) {
      throw new WebApplicationException(FORBIDDEN);
    }
  }

  /**
   * Asserts the current user can access the specified calendar, and then all its events,
   * otherwise an HTTP 403 error is sent back.
   * @param calendar the calendar to access.
   */
  private void assertUserCanAccess(final Calendar calendar) {
    if (!calendar.canBeAccessedBy(getUser())) {
      throw new WebApplicationException(FORBIDDEN);
    }
  }

  protected CalendarWebManager getCalendarWebManager() {
    return CalendarWebManager.get(getComponentId());
  }

  private WebMessager getMessager() {
    return WebMessager.getInstance();
  }
}
