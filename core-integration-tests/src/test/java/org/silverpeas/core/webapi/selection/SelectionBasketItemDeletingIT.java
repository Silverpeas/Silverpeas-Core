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
import org.silverpeas.core.test.integration.web.WebResourceDeletionTest;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.silverpeas.core.test.integration.data.CommonDataSet.HOMER_API_TOKEN;
import static org.silverpeas.core.webapi.selection.SelectionBaskets.*;

/**
 * Integration tests on the removal of items from the selection basket of a user through the
 * {@link SelectionBasketResource} web service. With an API token, the basket is the one of the
 * session opened just for the request, so it is empty; the items are otherwise put within a
 * session opened for Homer.
 */
@IntegrationTest
@ModifiesData(DATA_SET)
class SelectionBasketItemDeletingIT implements WebResourceDeletionTest {

  @RegisterExtension
  final WebClient webClient = new WebClient();

  @Inject
  private PublicationService service;

  @Test
  void popAnEmptyBasket() {
    try (Response response = deleteAt(aResourceURI())) {
      assertThat(response.getStatus(), is(Response.Status.NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void popSingleItemFromANonEmptyBasket() {
    Authentication session = openSessionOfHomer();
    SelectionBasket.get().put(publication(1));

    assertThat(deleteAndGetBasketContent(aResourceURI(), session).isEmpty(), is(true));
  }

  @Test
  void popAnItemFromANonEmptyBasket() {
    Authentication session = openSessionOfHomer();
    PublicationDetail publication = publication(0);
    SelectionBasket.get().put(publication);
    SelectionBasket.get().put(publication(1));

    assertTheBasketContainsOnly(deleteAndGetBasketContent(aResourceURI(), session), publication);
  }

  @Test
  void deleteAnItemInAnEmptyBasket() {
    try (Response response = deleteAt(uriPathOf(publication(0)))) {
      assertThat(response.getStatus(), is(Response.Status.NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void deleteANonExistingItemInANonEmptyBasket() {
    Authentication session = openSessionOfHomer();
    SelectionBasket.get().put(publication(1));

    try (Response response = deleteAt(uriPathOf(publication(0)), session)) {
      assertThat(response.getStatus(), is(Response.Status.NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void deleteAnItemInABasketWithASingleItem() {
    Authentication session = openSessionOfHomer();
    PublicationDetail publication = publication(1);
    SelectionBasket.get().put(publication);

    assertThat(deleteAndGetBasketContent(uriPathOf(publication), session).isEmpty(), is(true));
  }

  @Test
  void deleteAnItemInABasketWithSeveralItems() {
    Authentication session = openSessionOfHomer();
    PublicationDetail publication1 = publication(0);
    PublicationDetail publication2 = publication(1);
    SelectionBasket.get().put(publication1);
    SelectionBasket.get().put(publication2);

    assertTheBasketContainsOnly(deleteAndGetBasketContent(uriPathOf(publication1), session),
        publication2);
  }

  @Test
  void deleteAtAGivenIndexInAnEmptyBasket() {
    try (Response response = deleteAt(uriPathOf(0))) {
      assertThat(response.getStatus(), is(Response.Status.NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void deleteAtAnInvalidIndexInANonEmptyBasket() {
    Authentication session = openSessionOfHomer();
    SelectionBasket.get().put(publication(1));

    try (Response response = deleteAt(uriPathOf(1), session)) {
      assertThat(response.getStatus(), is(Response.Status.NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  void deleteAtAGivenIndexInABasketWithASingleItem() {
    Authentication session = openSessionOfHomer();
    SelectionBasket.get().put(publication(1));

    assertThat(deleteAndGetBasketContent(uriPathOf(0), session).isEmpty(), is(true));
  }

  @Test
  void deleteAtAGivenIndexABasketWithSeveralItems() {
    Authentication session = openSessionOfHomer();
    PublicationDetail publication1 = publication(0);
    PublicationDetail publication2 = publication(1);
    SelectionBasket.get().put(publication1);
    SelectionBasket.get().put(publication2);

    assertTheBasketContainsOnly(deleteAndGetBasketContent(uriPathOf(1), session), publication2);
  }

  private Authentication openSessionOfHomer() {
    return webClient.openSessionOf(User.getById("4"), HOMER_PASSWORD);
  }

  private PublicationDetail publication(final int index) {
    return publications(service).get(index);
  }

  private List<SelectionBasketEntry> deleteAndGetBasketContent(final String uri,
      final Authentication session) {
    try (Response response = deleteAt(uri, session)) {
      assertThat(response.getStatus(), is(Response.Status.OK.getStatusCode()));
      return basketContentIn(response);
    }
  }

  private static void assertTheBasketContainsOnly(final List<SelectionBasketEntry> content,
      final PublicationDetail publication) {
    assertThat(content.size(), is(1));
    assertThat(content.get(0).getURI(), is(uriOf(publication)));
    assertThat(content.get(0), is(new SelectionBasketEntry(BasketItem.from(publication))));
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
