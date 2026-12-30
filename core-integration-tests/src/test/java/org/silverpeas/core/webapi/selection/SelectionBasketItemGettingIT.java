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
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.contribution.model.Contribution;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.service.PublicationService;
import org.silverpeas.core.selection.SelectionBasket;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.test.integration.web.Authentication;
import org.silverpeas.core.test.integration.web.WebClient;
import org.silverpeas.core.test.integration.web.WebResourceGettingTest;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.silverpeas.core.test.integration.data.CommonDataSet.HOMER_API_TOKEN;
import static org.silverpeas.core.webapi.selection.SelectionBaskets.*;

/**
 * Integration tests on the getting of the content of the selection basket of a user through the
 * {@link SelectionBasketResource} web service. The items are put into the basket of Homer within
 * a session opened for him.
 */
@IntegrationTest
@ModifiesData(DATA_SET)
class SelectionBasketItemGettingIT implements WebResourceGettingTest {

  @RegisterExtension
  final WebClient webClient = new WebClient();

  @Inject
  private PublicationService service;

  @Test
  void gettingEmptyBasketContent() {
    try (Response response = getAt(aResourceURI(), Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.OK.getStatusCode()));
      assertThat(basketContentIn(response).isEmpty(), is(true));
    }
  }

  @Test
  void gettingBasketContentWithOneSingleItem() {
    Authentication session = openSessionOfHomer();
    PublicationDetail publication = publications(service).get(0);
    SelectionBasket.get().put(publication);

    List<SelectionBasketEntry> content = getBasketContent(session);
    assertThat(content.size(), is(1));
    assertThat(content.get(0).getURI(), is(uriOf(publication)));
    assertThat(content.get(0), is(new SelectionBasketEntry(BasketItem.from(publication))));
  }

  @Test
  void gettingBasketContent() {
    Authentication session = openSessionOfHomer();
    List<Contribution> publications = new ArrayList<>(publications(service));
    publications.forEach(p -> SelectionBasket.get().put(p));

    assertTheBasketContainsInReverseOrder(getBasketContent(session), publications);
  }

  @Test
  void gettingBasketContentWithDifferentTypesOfItem() {
    Authentication session = openSessionOfHomer();
    List<Contribution> contributions = new ArrayList<>(publications(service));
    contributions.addAll(calendarEvents());
    contributions.forEach(c -> SelectionBasket.get().put(c));

    assertTheBasketContainsInReverseOrder(getBasketContent(session), contributions);
  }

  private Authentication openSessionOfHomer() {
    return webClient.openSessionOf(User.getById("4"), HOMER_PASSWORD);
  }

  private List<SelectionBasketEntry> getBasketContent(final Authentication session) {
    try (Response response = getAt(aResourceURI(), MediaType.APPLICATION_JSON_TYPE, session,
        Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.OK.getStatusCode()));
      return basketContentIn(response);
    }
  }

  /**
   * The last item put into the basket is the first one in its content.
   */
  private static void assertTheBasketContainsInReverseOrder(
      final List<SelectionBasketEntry> content, final List<Contribution> contributions) {
    assertThat(content.size(), is(contributions.size()));
    int last = contributions.size() - 1;
    IntStream.rangeClosed(0, last).forEach(i -> {
      Contribution contribution = contributions.get(last - i);
      assertThat(content.get(i).getURI(), is(uriOf(contribution)));
      assertThat(content.get(i), is(new SelectionBasketEntry(BasketItem.from(contribution))));
    });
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
  public String anUnexistingResourceURI() {
    return anUnexistingBasketUri();
  }

  @Override
  public String apiToken() {
    return HOMER_API_TOKEN;
  }
}
