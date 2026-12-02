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

import org.silverpeas.core.admin.component.model.SilverpeasComponentInstance;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.SilverpeasRole;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.annotation.Service;
import org.silverpeas.core.contribution.publication.model.PublicationPK;
import org.silverpeas.core.node.model.NodePK;
import org.silverpeas.core.security.authorization.AccessControlContext;
import org.silverpeas.core.security.authorization.AccessControlOperation;
import org.silverpeas.core.security.authorization.ComponentAccessControl;
import org.silverpeas.core.security.authorization.NodeAccessControl;
import org.silverpeas.core.security.authorization.PublicationAccessControl;
import org.silverpeas.kernel.util.StringUtil;

import jakarta.inject.Inject;
import java.util.Set;

/**
 * The rights of a user on the classification on the PdC: who can change the classification of a
 * content and who can predefine the classification of the contents of an application or of a
 * folder.
 *
 * @author mmoquillon
 */
@Service
public class PdcClassificationRights {

  @Inject
  private OrganizationController organizationController;
  @Inject
  private PublicationAccessControl publicationAccessControl;
  @Inject
  private ComponentAccessControl componentAccessControl;
  @Inject
  private NodeAccessControl nodeAccessControl;

  /**
   * Can the specified user change the classification on the PdC of the specified content? The
   * classification is a part of the content, so the user has to be able to modify the content: in
   * an application managing publications, the user must have the right to modify the publication;
   * in the other applications, the user must play at least the writer role.
   *
   * @param user a user.
   * @param contentId the unique identifier of the content in its application.
   * @param componentId the unique identifier of the application.
   * @return true if the user can classify the content, false otherwise.
   */
  public boolean canClassify(final User user, final String contentId, final String componentId) {
    return organizationController.getComponentInstance(componentId)
        .map(i -> isAPublicationsManager(i) ?
            canModifyThePublication(user, contentId, componentId) :
            hasAtLeastTheRole(SilverpeasRole.WRITER, rolesInTheApplication(user, componentId)))
        .orElse(false);
  }

  /**
   * Can the specified user predefine the classification on the PdC of the contents to be
   * published in the specified application or in the specified folder of that application? Only
   * an administrator of the application or, when rights are defined on the folders, of the folder
   * can.
   *
   * @param user a user.
   * @param nodeId the unique identifier of a folder in the application. Null for the application
   * itself.
   * @param componentId the unique identifier of the application.
   * @return true if the user can predefine the classification, false otherwise.
   */
  public boolean canPredefineClassification(final User user, final String nodeId,
      final String componentId) {
    Set<SilverpeasRole> roles = StringUtil.isDefined(nodeId) ?
        nodeAccessControl.getUserRoles(user.getId(), new NodePK(nodeId, componentId),
            AccessControlContext.init()) :
        rolesInTheApplication(user, componentId);
    return hasAtLeastTheRole(SilverpeasRole.ADMIN, roles);
  }

  private static boolean isAPublicationsManager(final SilverpeasComponentInstance instance) {
    return instance.isTopicTracker();
  }

  private boolean canModifyThePublication(final User user, final String publicationId,
      final String componentId) {
    return publicationAccessControl.isUserAuthorized(user.getId(),
        new PublicationPK(publicationId, componentId),
        AccessControlContext.init().onOperationsOf(AccessControlOperation.MODIFICATION));
  }

  private Set<SilverpeasRole> rolesInTheApplication(final User user, final String componentId) {
    return componentAccessControl.getUserRoles(user.getId(), componentId,
        AccessControlContext.init());
  }

  private static boolean hasAtLeastTheRole(final SilverpeasRole expected,
      final Set<SilverpeasRole> roles) {
    SilverpeasRole highest = SilverpeasRole.getHighestFrom(roles);
    return highest != null && highest.isGreaterThanOrEquals(expected);
  }
}
