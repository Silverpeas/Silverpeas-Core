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

import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.security.authorization.AccessControlContext;
import org.silverpeas.core.security.authorization.AccessControlOperation;
import org.silverpeas.core.security.authorization.SimpleDocumentAccessControl;
import org.silverpeas.core.util.DateUtil;
import org.silverpeas.core.web.http.HttpRequest;
import org.silverpeas.core.web.mvc.webcomponent.SilverpeasAuthenticatedHttpServlet;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.StringUtil;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

/**
 * Servlet performing, on behalf of the attachment pane, the actions on the documents attached
 * to a contribution: the locking of a document and the reordering of the documents. The user
 * must be authorized to modify the documents on which an action is asked.
 */
public class AjaxServlet extends SilverpeasAuthenticatedHttpServlet {

  private static final long serialVersionUID = 1L;
  private static final String FILE_LANGUAGE = "FileLanguage";

  @Inject
  private AttachmentService attachmentService;
  @Inject
  private SimpleDocumentAccessControl documentAccessControl;

  @Override
  protected void doGet(HttpServletRequest req, HttpServletResponse resp) {
    doPost(req, resp);
  }

  @Override
  protected void doPost(HttpServletRequest request, HttpServletResponse resp) {
    HttpRequest req = HttpRequest.decorate(request);

    String action = req.getParameter("Action");
    if ("Checkout".equals(action)) {
      checkout(req, resp);
    } else if ("Sort".equals(action)) {
      sort(req, resp);
    } else {
      sendError(resp, HttpServletResponse.SC_BAD_REQUEST);
    }
  }

  private void checkout(HttpRequest req, HttpServletResponse resp) {
    String documentId = req.getParameter("Id");
    String fileLanguage = req.getParameter(FILE_LANGUAGE);
    SimpleDocument document =
        attachmentService.searchDocumentById(new SimpleDocumentPK(documentId), fileLanguage);
    if (document == null) {
      sendError(resp, HttpServletResponse.SC_NOT_FOUND);
    } else if (!canBeModified(document)) {
      sendError(resp, HttpServletResponse.SC_FORBIDDEN);
    } else {
      String result = "nok";
      if (attachmentService.lock(documentId, getUserId(), fileLanguage)) {
        SimpleDocument lockedDocument =
            attachmentService.searchDocumentById(new SimpleDocumentPK(documentId), fileLanguage);
        result = DateUtil.getOutputDateAndHour(lockedDocument.getReservation(),
            req.getUserLanguage());
      }
      write(resp, result);
    }
  }

  private void sort(HttpRequest req, HttpServletResponse resp) {
    String orderedList = req.getParameter("orderedList");
    String componentId = (String) req.getSession().getAttribute("Silverpeas_Attachment_ComponentId");

    StringTokenizer tokenizer = new StringTokenizer(orderedList, ",");
    List<SimpleDocument> attachments = new ArrayList<>();
    while (tokenizer.hasMoreTokens()) {
      String id = tokenizer.nextToken();
      SimpleDocumentPK pk;
      if (StringUtil.isLong(id)) {
        pk = new SimpleDocumentPK(null, componentId).setOldSilverpeasId(Long.valueOf(id));
      } else {
        pk = new SimpleDocumentPK(id, componentId);
      }
      SimpleDocument document = attachmentService.searchDocumentById(pk, null);
      if (document == null) {
        sendError(resp, HttpServletResponse.SC_NOT_FOUND);
        return;
      }
      if (!canBeModified(document)) {
        sendError(resp, HttpServletResponse.SC_FORBIDDEN);
        return;
      }
      attachments.add(document);
    }
    attachmentService.reorderDocuments(attachments);
    write(resp, "ok");
  }

  /**
   * Is the specified document can be modified by the current user? Locking a document or
   * changing its position among the other documents of a contribution is a modification of it:
   * the user has to be authorized to modify it; being authenticated isn't enough.
   * @param document a document attached to a contribution.
   * @return true if the current user can modify the document, false otherwise.
   */
  private boolean canBeModified(final SimpleDocument document) {
    AccessControlContext context = AccessControlContext.init()
        .onOperationsOf(AccessControlOperation.MODIFICATION);
    return documentAccessControl.isUserAuthorized(getUserId(), document, context);
  }

  private String getUserId() {
    return User.getCurrentRequester().getId();
  }

  private void write(HttpServletResponse resp, String result) {
    try {
      // a plain text answer: without a declared type, the browser would parse it as XML
      resp.setContentType("text/plain");
      resp.setCharacterEncoding("UTF-8");
      resp.getWriter().write(result);
    } catch (IOException e) {
      SilverLogger.getLogger(this).error(e);
      resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    }
  }
}
