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
package org.silverpeas.core.test.integration.data;

import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.service.AdminException;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.space.SpaceInst;
import org.silverpeas.core.admin.space.SpaceProfileInst;
import org.silverpeas.core.admin.user.constant.UserAccessLevel;
import org.silverpeas.core.admin.user.model.GroupDetail;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.admin.user.model.UserReference;
import org.silverpeas.core.security.token.exception.TokenException;
import org.silverpeas.core.security.token.persistent.PersistentResourceToken;
import org.silverpeas.core.test.integration.IntegrationTest;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.arrayContainingInAnyOrder;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests checking the common data set, as seen by the administration of Silverpeas.
 * They guard the data the other tests rely on: the users of each access level, the groups and
 * the tree of spaces with their profiles.
 *
 * @author mmoquillon
 */
@IntegrationTest
class CommonDataSetIT {

  @Inject
  private Administration admin;

  @Test
  void thereIsAUserForEachAccessLevel() throws AdminException {
    assertThat(accessLevelOf("0"), is(UserAccessLevel.ADMINISTRATOR));
    assertThat(accessLevelOf("1"), is(UserAccessLevel.ADMINISTRATOR));
    assertThat(accessLevelOf("2"), is(UserAccessLevel.USER));
    assertThat(accessLevelOf("4"), is(UserAccessLevel.USER));
    assertThat(accessLevelOf("5"), is(UserAccessLevel.DOMAIN_ADMINISTRATOR));
    assertThat(accessLevelOf("6"), is(UserAccessLevel.GUEST));
    assertThat(accessLevelOf("7"), is(UserAccessLevel.PDC_MANAGER));
  }

  @Test
  void theGroupsFormATreeWithTheirMembers() throws AdminException {
    assertThat(names(admin.getAllRootGroups()), contains("Groupe 1"));
    assertThat(names(List.of(admin.getAllSubGroups("1"))), contains("Groupe 1.1"));
    assertThat(ids(admin.getAllUsersOfGroup("2")), containsInAnyOrder("4"));
    assertThat(ids(admin.getAllUsersOfGroup("1")), containsInAnyOrder("2", "3", "4"));
  }

  @Test
  void theSpacesFormATree() throws AdminException {
    assertThat(admin.getAllRootSpaceIds(), arrayContainingInAnyOrder("WA1", "WA3"));
    assertThat(admin.getAllSubSpaceIds("WA1"), arrayContainingInAnyOrder("WA2"));
    assertThat(admin.getAllSubSpaceIds("WA3"), arrayContainingInAnyOrder("WA4"));
    assertThat(admin.getSpaceInstById("WA4").isInheritanceBlocked(), is(true));
  }

  @Test
  void theProfilesOfASpaceAreInheritedByItsSubspaces() throws AdminException {
    SpaceInst space = admin.getSpaceInstById("WA2");
    assertThat(groupsOf(space, "publisher"), contains("1"));
    assertThat(usersOf(space, "reader"), contains("4"));
  }

  @Test
  void aSpaceManagerManagesTheSpaceAndItsSubspaces() throws AdminException {
    assertThat(admin.getUserManageableSpaceIds("3"), arrayContainingInAnyOrder("1", "2"));
  }

  private UserAccessLevel accessLevelOf(String userId) throws AdminException {
    return admin.getUserDetail(userId).getAccessLevel();
  }

  private static List<String> names(List<GroupDetail> groups) {
    return groups.stream().map(GroupDetail::getName).toList();
  }

  private static List<String> ids(UserDetail[] users) {
    return Arrays.stream(users).map(UserDetail::getId).toList();
  }

  private static List<String> groupsOf(SpaceInst space, String role) {
    return profiles(space, role).flatMap(p -> p.getAllGroups().stream()).toList();
  }

  private static List<String> usersOf(SpaceInst space, String role) {
    return profiles(space, role).flatMap(p -> p.getAllUsers().stream()).toList();
  }

  private static Stream<SpaceProfileInst> profiles(SpaceInst space, String role) {
    return space.getAllSpaceProfilesInst().stream().filter(p -> role.equals(p.getName()));
  }

  @Test
  void someUsersHaveAnApiToken() throws TokenException {
    assertThat(PersistentResourceToken.getOrCreateToken(new UserReference(CommonDataSet.HOMER))
        .getValue(), is(CommonDataSet.HOMER_API_TOKEN));
    assertThat(PersistentResourceToken.getOrCreateToken(new UserReference(CommonDataSet.HAMMETT))
        .getValue(), is(CommonDataSet.HAMMETT_API_TOKEN));
  }
}
