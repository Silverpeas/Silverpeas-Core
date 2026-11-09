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

package org.silverpeas.web.usercalendar.services;

import org.silverpeas.core.admin.component.model.PersonalComponentInstance;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.core.webapi.calendar.CalendarResource;

import jakarta.enterprise.inject.Typed;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import static org.silverpeas.web.usercalendar.services.UserCalendarResource.USER_CALENDAR_BASE_URI;

/**
 * A REST Web resource giving calendar data.
 * @author Yohann Chastagnier
 */
@WebService
// restricts the bean types to this class: otherwise, as RESTEasy looks up each Web resource by
// its class in the bean container, the resource it extends would be ambiguously resolved
@Typed(UserCalendarResource.class)
@Path(USER_CALENDAR_BASE_URI + "/{componentInstanceId}")
@Authorized
public class UserCalendarResource extends CalendarResource {

  static final String USER_CALENDAR_BASE_URI = "usercalendar";

  /**
   * Any authenticated user can request the personal calendar of another user: the attendees of
   * the events planned in it read these events and answer to them through this resource. The
   * access to the calendars themselves, and then to all their events, is reserved to the owner of
   * the personal calendar and is checked by the resources reading them.
   * @param validation the validator of the user privileges.
   */
  @Override
  public void validateUserAuthorization(final UserPrivilegeValidation validation) {
    if (PersonalComponentInstance.from(getComponentId()).isEmpty() ||
        User.getCurrentRequester() == null || User.getCurrentRequester().isAnonymous()) {
      throw new WebApplicationException(Response.Status.UNAUTHORIZED);
    }
  }
}
