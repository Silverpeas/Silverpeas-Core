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
package org.silverpeas.core.admin.domain.driver.ldapdriver;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.admin.domain.exception.ReadOnlyDomainException;
import org.silverpeas.core.admin.service.AdminException;
import org.silverpeas.core.admin.user.model.Group;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.admin.user.model.UserFull;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.ldap.EmbeddedLdapServer;

import java.util.Arrays;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

@IntegrationTest
class LDAPDriverIT {

  @RegisterExtension
  final EmbeddedLdapServer ldapServer =
      new EmbeddedLdapServer("opendj", "opendj/silverpeas-ldap.ldif", "dc=silverpeas,dc=org");

  private String connectionId;
  private final LDAPDriver driver = new LDAPDriver();

  @BeforeEach
  void prepareConnection() throws Exception {
    driver.init(0, "org.silverpeas.domains.domainLDAP", null);
    connectionId = LDAPUtility.openConnection(driver.driverSettings);
  }

  @AfterEach
  void closeConnection() throws AdminException {
    LDAPUtility.closeConnection(connectionId);
  }

  @Test
  void getAllUsers() throws Exception {
    List<String> userNames = Arrays.asList(
        "Thibaut", "Aaren", "Aarika", "Aaron", "Aartjan", "Abagael", "Abagail",
        "Abahri", "Abbas", "Abbe");
    UserDetail[] users = driver.getAllUsers();
    assertThat(users, notNullValue());
    assertThat(users, arrayWithSize(10));
    for (UserDetail aUser : users) {
      assertThat(userNames, hasItem(aUser.getFirstName()));
    }
  }

  @Test
  void getAllGroups() throws Exception {
    Group[] groups = driver.getAllGroups();
    assertThat(groups, notNullValue());
    assertThat(groups, arrayWithSize(3));
    List<String> groupNames = Arrays.asList("Groupe 1", "Groupe 2", "Groupe 3");
    List<String> groupDescriptions = Arrays.asList(
        "Description du premier groupe", "Description du second groupe",
        "Description du troisème groupe");
    for (Group group : groups) {
      assertThat(groupNames, hasItem(group.getName()));
      assertThat(groupDescriptions, hasItem(group.getDescription()));
    }
  }

  @Test
  void getAUser() throws Exception {
    UserDetail user = driver.getUser("user.7");
    assertThat(user, notNullValue());
    assertThat(user.getFirstName(), is("Abahri"));
    assertThat(user.getLastName(), is("Abazari"));
  }

  @Test
  void getAUserFull() throws Exception {
    UserFull user = driver.getUserFull("user.7");
    assertThat(user, notNullValue());
    assertThat(user.getFirstName(), is("Abahri"));
    assertThat(user.getLastName(), is("Abazari"));
    assertThat(user.getValue("city"), is("Hattiesburg"));
  }

  @Test
  void getAGroup() throws Exception {
    Group group = driver.getGroup("a95b39de-ea91-45cb-9af0-890670075d54");
    assertThat(group, notNullValue());
    assertThat(group.getName(), is("Groupe 1"));
    assertThat(group.getDescription(), is("Description du premier groupe"));
  }

  @Test
  void updateAUserFull() throws Exception {
    String newCity = "Grenoble";
    UserFull user = driver.getUserFull("user.7");
    assertThat(user.getValue("city"), is("Hattiesburg"));
    user.setValue("city", newCity);
    user.setValue("matricule", "123");
    user.setValue("homePhone", "");
    driver.updateUserFull(user);

    user = driver.getUserFull("user.7");
    // checks an updatable field is well updated
    assertThat(user.getValue("city"), is(newCity));
    // checks a non-updatable field is not updated
    assertThat(user.getValue("matricule"), is("7"));
    // checks reset is ok
    assertThat(user.getValue("homePhone"), is(emptyOrNullString()));
  }

  @Test
  void updateAUserFullWithoutChangesDoesNotWriteIntoTheDirectory() throws Exception {
    LDAPDriver readOnlyDriver = new LDAPDriver();
    readOnlyDriver.init(0, "org.silverpeas.domains.domainLDAPReadOnly", null);
    UserFull user = readOnlyDriver.getUserFull("user.7");
    assertThat(user.getValue("city"), is("Hattiesburg"));

    // no failure as nothing is written with the access account without write rights
    readOnlyDriver.updateUserFull(user);

    user = driver.getUserFull("user.7");
    assertThat(user.getFirstName(), is("Abahri"));
    assertThat(user.getValue("city"), is("Hattiesburg"));
  }

  @Test
  void updateAUserFullWithChangesIsRefusedWithoutWriteRightsOnTheDirectory()
      throws Exception {
    LDAPDriver readOnlyDriver = new LDAPDriver();
    readOnlyDriver.init(0, "org.silverpeas.domains.domainLDAPReadOnly", null);
    UserFull user = readOnlyDriver.getUserFull("user.7");
    user.setValue("city", "Grenoble");

    assertThrows(ReadOnlyDomainException.class, () -> readOnlyDriver.updateUserFull(user));

    UserFull storedUser = driver.getUserFull("user.7");
    assertThat(storedUser.getValue("city"), is("Hattiesburg"));
  }
}
