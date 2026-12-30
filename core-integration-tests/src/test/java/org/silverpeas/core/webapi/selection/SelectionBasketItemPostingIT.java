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

import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.service.PublicationService;
import org.silverpeas.core.selection.SelectionBasket;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.test.integration.web.Authentication;
import org.silverpeas.core.test.integration.web.WebClient;
import org.silverpeas.core.test.integration.web.WebResourceCreationTest;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.silverpeas.core.test.integration.data.CommonDataSet.HOMER_API_TOKEN;
import static org.silverpeas.core.webapi.selection.SelectionBaskets.*;

/**
 * Integration tests on the putting of items into the selection basket of a user through the
 * {@link SelectionBasketResource} web service. With an API token, the basket is the one of the
 * session opened just for the request, so it is empty; the items are otherwise put within a
 * session opened for Homer.
 */
@IntegrationTest
@ModifiesData(DATA_SET)
class SelectionBasketItemPostingIT implements WebResourceCreationTest {

  @RegisterExtension
  final WebClient webClient = new WebClient();

  @Inject
  private PublicationService service;

  @Test
  void postAnItemIntoAnEmptyBasket() {
    SelectionBasketEntry expected = aResource();
    List<SelectionBasketEntry> content = postAndGetBasketContent(expected,
        Authentication.apiToken(apiToken()));
    assertThat(content.size(), is(1));
    assertThat(content.get(0).getItem(), is(expected.getItem()));
  }

  @Test
  void postAnEventIntoAnEmptyBasket() {
    SelectionBasketEntry expected = aCalendarEvent();
    List<SelectionBasketEntry> content = postAndGetBasketContent(expected,
        Authentication.apiToken(apiToken()));
    assertThat(content.size(), is(1));
    assertThat(content.get(0).getItem(), is(expected.getItem()));
  }

  @Test
  void postTwoItemsIntoAnEmptyBasket() {
    Authentication session = openSessionOfHomer();
    SelectionBasketEntry expected1 = aResource();
    postAndGetBasketContent(expected1, session);

    SelectionBasketEntry expected2 = anotherResource();
    List<SelectionBasketEntry> content = postAndGetBasketContent(expected2, session);
    assertThat(content.size(), is(2));
    assertThat(content.get(0).getItem(), is(expected2.getItem()));
    assertThat(content.get(1).getItem(), is(expected1.getItem()));
  }

  @Test
  void postTwoDifferentKindsOfItemIntoAnEmptyBasket() {
    Authentication session = openSessionOfHomer();
    SelectionBasketEntry expected1 = aResource();
    postAndGetBasketContent(expected1, session);

    SelectionBasketEntry expected2 = aCalendarEvent();
    List<SelectionBasketEntry> content = postAndGetBasketContent(expected2, session);
    assertThat(content.size(), is(2));
    assertThat(content.get(0).getItem(), is(expected2.getItem()));
    assertThat(content.get(1).getItem(), is(expected1.getItem()));
  }

  @Test
  void postTwoIdenticalItemsIntoAnEmptyBasket() {
    Authentication session = openSessionOfHomer();
    SelectionBasketEntry expected = aResource();
    postAndGetBasketContent(expected, session);

    List<SelectionBasketEntry> content = postAndGetBasketContent(expected, session);
    assertThat(content.size(), is(1));
    assertThat(content.get(0).getItem(), is(expected.getItem()));
  }

  @Test
  void postAnItemIntoANonEmptyBasket() {
    Authentication session = openSessionOfHomer();
    PublicationDetail publication = publications(service).get(1);
    SelectionBasket.get().put(publication);

    SelectionBasketEntry expected = aResource();
    List<SelectionBasketEntry> content = postAndGetBasketContent(expected, session);
    assertThat(content.size(), is(2));
    assertThat(content.get(0).getItem(), is(expected.getItem()));
    assertThat(content.get(1).getItem().getIdentifier(), is(publication.getIdentifier()));
  }

  private Authentication openSessionOfHomer() {
    return webClient.openSessionOf(User.getById("4"), HOMER_PASSWORD);
  }

  private List<SelectionBasketEntry> postAndGetBasketContent(final SelectionBasketEntry entry,
      final Authentication authentication) {
    try (Response response = post(entry, aResourceURI(), authentication)) {
      assertThat(response.getStatus(), is(Response.Status.CREATED.getStatusCode()));
      return basketContentIn(response);
    }
  }

  private SelectionBasketEntry anotherResource() {
    return new SelectionBasketEntry(BasketItem.from(publications(service).get(1)));
  }

  private SelectionBasketEntry aCalendarEvent() {
    return new SelectionBasketEntry(BasketItem.from(calendarEvents().get(1)));
  }

  @Override
  public WebClient webClient() {
    return webClient;
  }

  @Override
  public String aResourceURI() {
    return basketUri();
  }

  @Override
  public SelectionBasketEntry aResource() {
    return new SelectionBasketEntry(BasketItem.from(publications(service).get(0)));
  }

  @Override
  public String apiToken() {
    return HOMER_API_TOKEN;
  }
}
