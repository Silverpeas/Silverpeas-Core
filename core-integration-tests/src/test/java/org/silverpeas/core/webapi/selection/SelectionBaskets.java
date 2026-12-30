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
package org.silverpeas.core.webapi.selection;

import jakarta.ws.rs.core.GenericType;
import jakarta.ws.rs.core.Response;
import org.silverpeas.core.SilverpeasResource;
import org.silverpeas.core.calendar.Calendar;
import org.silverpeas.core.calendar.CalendarEvent;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.service.PublicationService;

import java.net.URI;
import java.time.Month;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThan;

/**
 * The data of the integration tests on the selection basket, as loaded by the
 * {@code selection-basket-dataset.sql} data set, and the URIs of the basket and of its items.
 * @author mmoquillon
 */
final class SelectionBaskets {

  static final String DATA_SET = "selection-basket-dataset.sql";
  static final String HOMER_PASSWORD = "sasa";
  static final String TOTO_INSTANCE = "toto1000";

  private static final String ITEM_URI =
      "http://localhost:8080/silverpeas/services/selection/item/%s";
  private static final String ITEM_URI_PATH = SelectionBasketResource.BASE_URI_PATH + "/item/%s";
  private static final String INDEX_URI_PATH =
      SelectionBasketResource.BASE_URI_PATH + "/index/%d";

  private SelectionBaskets() {
  }

  static String basketUri() {
    return SelectionBasketResource.BASE_URI_PATH;
  }

  static String anUnexistingBasketUri() {
    return basketUri() + "/id/tartempion";
  }

  static URI uriOf(final SilverpeasResource resource) {
    return URI.create(String.format(ITEM_URI, resource.getIdentifier().asString()));
  }

  static String uriPathOf(final SilverpeasResource resource) {
    return String.format(ITEM_URI_PATH, resource.getIdentifier().asString());
  }

  static String uriPathOf(final int index) {
    return String.format(INDEX_URI_PATH, index);
  }

  /**
   * Gets the publications of the application toto1000, sorted by their identifier so that an
   * index refers always the same publication.
   * @param service the service of the publications.
   * @return the sorted publications.
   */
  static List<PublicationDetail> publications(final PublicationService service) {
    return service.getAllPublications(TOTO_INSTANCE)
        .stream()
        .sorted(Comparator.comparing(p -> p.getPK().getId()))
        .toList();
  }

  static List<CalendarEvent> calendarEvents() {
    List<CalendarEvent> events = Calendar.getById("CAL_ID_1")
        .in(YearMonth.of(2011, Month.JULY))
        .getEvents();
    assertThat(events.size(), greaterThan(1));
    return events;
  }

  static List<SelectionBasketEntry> basketContentIn(final Response response) {
    return response.readEntity(new GenericType<>() {
    });
  }
}
