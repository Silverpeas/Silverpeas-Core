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
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.component.model.ComponentInst;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.calendar.CalendarEvent;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.service.PublicationService;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.silverpeas.core.webapi.selection.SelectionBaskets.*;

/**
 * Integration tests on the mapping between the items of a selection basket and the resources
 * they refer to.
 */
@IntegrationTest
@ModifiesData(DATA_SET)
class BasketItemConversionIT {

  @Inject
  private OrganizationController controller;
  @Inject
  private PublicationService service;

  @Test
  void aBasketItemMapsAContribution() {
    PublicationDetail publication = publications(service).get(0);
    BasketItem basketItem = BasketItem.from(publication);
    assertThat(basketItem.isContribution(), is(true));
    assertThat(basketItem, is(publication));
  }

  @Test
  void aBasketItemMapsAResource() {
    ComponentInst app = controller.getComponentInst(TOTO_INSTANCE);
    BasketItem basketItem = BasketItem.from(app);
    assertThat(basketItem.isComponentInstance(), is(true));
    assertThat(basketItem, is(app));
  }

  @Test
  void aBasketItemMapsAPlannedContribution() {
    CalendarEvent event = calendarEvents().get(1);
    BasketItem basketItem = BasketItem.from(event);
    assertThat(basketItem.isContribution(), is(true));
    assertThat(basketItem.isPlanned(), is(true));
    assertThat(basketItem, is(event));
  }

  @Test
  void aContributionCanBeObtainedByItsMappedBasketItem() {
    PublicationDetail publication = publications(service).get(1);
    BasketItem basketItem = BasketItem.from(publication);
    assertThat(basketItem.isContribution(), is(true));
    PublicationDetail contribution = basketItem.toContribution();
    assertThat(contribution, notNullValue());
    assertThat(contribution, is(publication));
  }

  @Test
  void aResourceCanBeObtainedByItsMappedBasketItem() {
    ComponentInst app = controller.getComponentInst(TOTO_INSTANCE);
    BasketItem basketItem = BasketItem.from(app);
    assertThat(basketItem.isComponentInstance(), is(true));
    ComponentInst resource = basketItem.toResource();
    assertThat(resource, notNullValue());
    assertThat(resource, is(app));
  }

  @Test
  void aPlannedContributionCanBeObtainedByItsMappedBasketItem() {
    CalendarEvent event = calendarEvents().get(1);
    BasketItem basketItem = BasketItem.from(event);
    assertThat(basketItem.isContribution(), is(true));
    CalendarEvent plannable = basketItem.toContribution();
    assertThat(plannable, notNullValue());
    assertThat(plannable.isPlanned(), is(true));
    assertThat(plannable, is(event));
  }

  @Test
  void aContributionCanBeObtainedAsAResourceByItsMappedBasketItem() {
    PublicationDetail publication = publications(service).get(0);
    BasketItem basketItem = BasketItem.from(publication);
    assertThat(basketItem.isContribution(), is(true));
    PublicationDetail resource = basketItem.toResource();
    assertThat(resource, notNullValue());
    assertThat(resource, is(publication));
  }
}
