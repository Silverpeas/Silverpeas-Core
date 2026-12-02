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
package org.silverpeas.core.webapi.pdc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.component.model.SilverpeasComponentInstance;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.SilverpeasRole;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.contribution.publication.model.PublicationPK;
import org.silverpeas.core.node.model.NodePK;
import org.silverpeas.core.security.authorization.AccessControlContext;
import org.silverpeas.core.security.authorization.AccessControlOperation;
import org.silverpeas.core.security.authorization.ComponentAccessControl;
import org.silverpeas.core.security.authorization.NodeAccessControl;
import org.silverpeas.core.security.authorization.PublicationAccessControl;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.silverpeas.core.admin.user.model.SilverpeasRole.*;

/**
 * Unit tests on the rights to change the classification on the PdC of a content or the predefined
 * classification of a component instance or of a node.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class PdcClassificationRightsTest {

  private static final String USER_ID = "2";
  private static final String KMELIA_ID = "kmelia1";
  private static final String QUICKINFO_ID = "quickinfo2";
  private static final String CONTENT_ID = "17";
  private static final String NODE_ID = "3";

  @TestManagedMock
  private OrganizationController organizationController;
  @TestManagedMock
  private PublicationAccessControl publicationAccessControl;
  @TestManagedMock
  private ComponentAccessControl componentAccessControl;
  @TestManagedMock
  private NodeAccessControl nodeAccessControl;
  @TestedBean
  private PdcClassificationRights rights;

  private User user;

  @BeforeEach
  void setUpComponentInstancesAndUser() {
    user = mock(User.class);
    when(user.getId()).thenReturn(USER_ID);
    SilverpeasComponentInstance kmelia = mock(SilverpeasComponentInstance.class);
    when(kmelia.isTopicTracker()).thenReturn(true);
    SilverpeasComponentInstance quickinfo = mock(SilverpeasComponentInstance.class);
    when(quickinfo.isTopicTracker()).thenReturn(false);
    when(organizationController.getComponentInstance(KMELIA_ID)).thenReturn(Optional.of(kmelia));
    when(organizationController.getComponentInstance(QUICKINFO_ID))
        .thenReturn(Optional.of(quickinfo));
  }

  @Test
  void aUserAllowedToModifyAPublicationCanClassifyIt() {
    when(publicationAccessControl.isUserAuthorized(eq(USER_ID),
        eq(new PublicationPK(CONTENT_ID, KMELIA_ID)),
        argThat(PdcClassificationRightsTest::isAboutModification)))
        .thenReturn(true);
    assertThat(rights.canClassify(user, CONTENT_ID, KMELIA_ID), is(true));
  }

  @Test
  void aUserNotAllowedToModifyAPublicationCannotClassifyIt() {
    when(publicationAccessControl.isUserAuthorized(anyString(), any(PublicationPK.class),
        any(AccessControlContext.class))).thenReturn(false);
    assertThat(rights.canClassify(user, CONTENT_ID, KMELIA_ID), is(false));
    verify(componentAccessControl, never()).getUserRoles(anyString(), anyString(),
        any(AccessControlContext.class));
  }

  @Test
  void aReaderCannotClassifyAContentOfAnApplicationWithoutPublications() {
    givenTheRolesInTheApplication(QUICKINFO_ID, USER);
    assertThat(rights.canClassify(user, CONTENT_ID, QUICKINFO_ID), is(false));
  }

  @Test
  void aUserWithoutRoleCannotClassifyAContentOfAnApplicationWithoutPublications() {
    givenTheRolesInTheApplication(QUICKINFO_ID);
    assertThat(rights.canClassify(user, CONTENT_ID, QUICKINFO_ID), is(false));
  }

  @Test
  void aWriterCanClassifyAContentOfAnApplicationWithoutPublications() {
    givenTheRolesInTheApplication(QUICKINFO_ID, USER, WRITER);
    assertThat(rights.canClassify(user, CONTENT_ID, QUICKINFO_ID), is(true));
  }

  @Test
  void aPublisherOrAnAdminCanClassifyAContentOfAnApplicationWithoutPublications() {
    givenTheRolesInTheApplication(QUICKINFO_ID, PUBLISHER);
    assertThat(rights.canClassify(user, CONTENT_ID, QUICKINFO_ID), is(true));
    givenTheRolesInTheApplication(QUICKINFO_ID, ADMIN);
    assertThat(rights.canClassify(user, CONTENT_ID, QUICKINFO_ID), is(true));
  }

  @Test
  void nobodyCanClassifyAContentOfAnUnknownApplication() {
    when(organizationController.getComponentInstance("kmelia666")).thenReturn(Optional.empty());
    assertThat(rights.canClassify(user, CONTENT_ID, "kmelia666"), is(false));
  }

  @Test
  void onlyAnAdminOfTheApplicationCanPredefineItsClassification() {
    givenTheRolesInTheApplication(KMELIA_ID, PUBLISHER);
    assertThat(rights.canPredefineClassification(user, null, KMELIA_ID), is(false));
    givenTheRolesInTheApplication(KMELIA_ID, ADMIN);
    assertThat(rights.canPredefineClassification(user, null, KMELIA_ID), is(true));
  }

  @Test
  void onlyAnAdminOfTheFolderCanPredefineItsClassification() {
    givenTheRolesInTheFolder(NODE_ID, WRITER);
    assertThat(rights.canPredefineClassification(user, NODE_ID, KMELIA_ID), is(false));
    givenTheRolesInTheFolder(NODE_ID, ADMIN);
    assertThat(rights.canPredefineClassification(user, NODE_ID, KMELIA_ID), is(true));
  }

  private void givenTheRolesInTheApplication(final String instanceId,
      final SilverpeasRole... roles) {
    when(componentAccessControl.getUserRoles(eq(USER_ID), eq(instanceId),
        any(AccessControlContext.class))).thenReturn(rolesOf(roles));
  }

  private void givenTheRolesInTheFolder(final String nodeId, final SilverpeasRole... roles) {
    when(nodeAccessControl.getUserRoles(eq(USER_ID), eq(new NodePK(nodeId, KMELIA_ID)),
        any(AccessControlContext.class))).thenReturn(rolesOf(roles));
  }

  private static Set<SilverpeasRole> rolesOf(final SilverpeasRole... roles) {
    Set<SilverpeasRole> userRoles = EnumSet.noneOf(SilverpeasRole.class);
    userRoles.addAll(Set.of(roles));
    return userRoles;
  }

  private static boolean isAboutModification(final AccessControlContext context) {
    return context != null &&
        context.getOperations().contains(AccessControlOperation.MODIFICATION);
  }
}
