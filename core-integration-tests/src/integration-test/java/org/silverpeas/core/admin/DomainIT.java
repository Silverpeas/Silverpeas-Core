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
package org.silverpeas.core.admin;

import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.domain.model.Domain;
import org.silverpeas.core.admin.service.AdminException;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

@IntegrationTest
@ModifiesData(value = "test-spaces_and_components-dataset.sql", emptyDatabase = true)
class DomainIT {

  @Inject
  private Administration admin;

  @Test
  void testGetDomain() throws AdminException {
    String domainId = "0";
    Domain domain = new Domain();
    domain.setName("Silverpeas");
    domain.setPropFileName("org.silverpeas.domains.domainSP");
    domain.setDriverClassName("org.silverpeas.core.admin.domain.driver.SilverpeasDomainDriver");
    domain.setAuthenticationServer("autDomainSP");
    domain.setId(domainId);
    Domain savedDomain = admin.getDomain(domainId);
    assertThat(savedDomain, is(domain));
  }

  @Test
  void testAddDomain() throws AdminException {
    Domain domain = new Domain();
    domain.setName("Test new");
    domain.setDriverClassName("org.silverpeas.core.admin.domain.driver.sqldriver.SQLDriver");
    domain.setPropFileName("org.silverpeas.domains.domainSQL");
    domain.setAuthenticationServer("autDomainSQL");
    domain.setSilverpeasServerURL("http://localhost:8000");
    String domainId = admin.addDomain(domain);
    assertThat(domainId, is(notNullValue()));
    assertThat(domainId, is("1"));
    domain.setId(domainId);
    Domain savedDomain = admin.getDomain(domainId);
    assertThat(savedDomain, is(domain));
  }
}