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
package org.silverpeas.core.test.integration.ldap;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.opends.server.util.EmbeddedUtils;
import org.silverpeas.core.admin.domain.driver.ldapdriver.LDAPDriver;
import org.silverpeas.core.admin.user.model.UserFull;
import org.silverpeas.core.test.integration.IntegrationTest;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests on the directory server managed by {@link EmbeddedLdapServer}: it keeps
 * running between the tests, but its entries are restored before each of them, and it is
 * restarted after a stop. The tests are ordered: a test modifying an entry is followed by a test
 * checking it was restored.
 * @author mmoquillon
 */
@IntegrationTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class EmbeddedLdapServerIT {

  private static final String USER_ID = "user.7";
  private static final String CITY = "city";
  private static final String INITIAL_CITY = "Hattiesburg";

  @RegisterExtension
  final EmbeddedLdapServer ldapServer =
      new EmbeddedLdapServer("opendj", "opendj/silverpeas-ldap.ldif", "dc=silverpeas,dc=org");

  @Test
  @Order(1)
  void anEntryCanBeModified() throws Exception {
    LDAPDriver driver = driver();
    UserFull user = driver.getUserFull(USER_ID);
    user.setValue(CITY, "Grenoble");
    driver.updateUserFull(user);

    assertThat(driver.getUserFull(USER_ID).getValue(CITY), is("Grenoble"));
  }

  @Test
  @Order(2)
  void theEntriesAreRestoredBeforeEachTest() throws Exception {
    assertThat(EmbeddedUtils.isRunning(), is(true));
    assertThat(driver().getUserFull(USER_ID).getValue(CITY), is(INITIAL_CITY));
  }

  @Test
  @Order(3)
  void theServerCanBeStopped() {
    EmbeddedLdapServer.stop();
    assertThat(EmbeddedUtils.isRunning(), is(false));
  }

  @Test
  @Order(4)
  void theServerIsRestartedAfterAStop() throws Exception {
    assertThat(EmbeddedUtils.isRunning(), is(true));
    assertThat(driver().getUserFull(USER_ID).getValue(CITY), is(INITIAL_CITY));
  }

  private static LDAPDriver driver() throws Exception {
    LDAPDriver driver = new LDAPDriver();
    driver.init(0, "org.silverpeas.domains.domainLDAP", null);
    return driver;
  }
}
