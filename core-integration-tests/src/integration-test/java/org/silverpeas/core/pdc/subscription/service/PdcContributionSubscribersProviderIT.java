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
package org.silverpeas.core.pdc.subscription.service;

import org.silverpeas.core.test.integration.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.contribution.model.ContributionIdentifier;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.subscription.ContributionSubscribersProvider;
import org.silverpeas.core.subscription.service.ResourceSubscriptionProvider;
import org.silverpeas.core.util.ServiceProvider;

import java.util.Set;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests on the plugging of the PdC into the subscription API of Silverpeas as a
 * provider of the subscribers concerned by a contribution.
 * <p>
 * These tests are only about a contribution that isn't classified on the PdC. The rules about the
 * subscribers of a classified contribution are covered by the unit tests.
 * </p>
 * @author mmoquillon
 */
@IntegrationTest
class PdcContributionSubscribersProviderIT {

  private static final String COMPONENT_ID = "kmelia42";

  @Test
  void thePdcIsAProviderOfSubscribersKnownByTheSubscriptionApi() {
    final Set<ContributionSubscribersProvider> providers =
        ServiceProvider.getAllServices(ContributionSubscribersProvider.class);

    assertThat(providers, hasItem(instanceOf(PdcContributionSubscribersProvider.class)));
  }

  @Test
  void nobodyIsConcernedByAContributionThatIsNotClassified() {
    final ContributionIdentifier contribution =
        ContributionIdentifier.from(COMPONENT_ID, "23", "Publication");

    assertThat(ResourceSubscriptionProvider.getSubscribersConcernedBy(contribution), is(empty()));
  }

  /**
   * Looking for the subscribers concerned by a contribution mustn't register its application as a
   * provider of contents classified on the PdC.
   */
  @Test
  void lookingForTheSubscribersDoesntRegisterTheApplicationInTheContentManager()
      throws Exception {
    final ContributionIdentifier contribution =
        ContributionIdentifier.from(COMPONENT_ID, "23", "Publication");

    ResourceSubscriptionProvider.getSubscribersConcernedBy(contribution);

    final long registered = JdbcSqlQuery.countAll()
        .from("SB_ContentManager_Instance")
        .where("componentId = ?", COMPONENT_ID)
        .execute();
    assertThat(registered, is(0L));
  }
}
