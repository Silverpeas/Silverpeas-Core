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

package org.silverpeas.web.attachment;

import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.admin.user.model.SilverpeasRole;
import org.silverpeas.core.annotation.Service;
import org.silverpeas.core.contribution.attachment.model.SimpleAttachment;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.security.authorization.AccessControlContext;
import org.silverpeas.core.security.authorization.AccessControlOperation;
import org.silverpeas.core.security.authorization.SimpleDocumentAccessControl;
import org.silverpeas.core.util.ServiceProvider;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * The rights with which the attachment pane of a contribution is displayed to a user. The pane
 * is included by the applications with the profile of the user, but it can also be requested
 * directly with any profile: the profile is then lowered to the one of a simple user when the
 * user isn't authorized to add documents to the contribution, and only the documents the user can
 * access are displayed.
 *
 * @author mmoquillon
 */
@Service
@Singleton
public class AttachmentPaneRights {

  @Inject
  private SimpleDocumentAccessControl documentAccessControl;

  public static AttachmentPaneRights get() {
    return ServiceProvider.getService(AttachmentPaneRights.class);
  }

  /**
   * Gets the profile with which the attachment pane of the specified contribution is displayed to
   * the given user: the asked profile if the user is authorized to add documents to the
   * contribution, otherwise the one of a simple user.
   * @param userId the unique identifier of the user.
   * @param contribution a reference to the contribution to which the documents are attached.
   * @param askedProfile the profile asked for the user.
   * @return the profile with which the documents attached to the contribution are displayed.
   */
  public String getProfile(final String userId, final ResourceReference contribution,
      final String askedProfile) {
    SimpleDocument newDocument =
        new SimpleDocument(new SimpleDocumentPK(null, contribution.getComponentInstanceId()),
            contribution.getLocalId(), 0, false, SimpleAttachment.builder().build());
    AccessControlContext context = AccessControlContext.init()
        .onOperationsOf(AccessControlOperation.CREATION);
    if (documentAccessControl.isUserAuthorized(userId, newDocument, context)) {
      return askedProfile;
    }
    return SilverpeasRole.USER.getName();
  }

  /**
   * Can the specified document be displayed to the given user in the attachment pane? Only
   * the documents the user can access are displayed.
   * @param userId the unique identifier of the user.
   * @param document a document attached to a contribution.
   * @return true if the document can be displayed to the user, false otherwise.
   */
  public boolean canBeDisplayed(final String userId, final SimpleDocument document) {
    return documentAccessControl.isUserAuthorized(userId, document, AccessControlContext.init());
  }
}
