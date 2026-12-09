package org.silverpeas.web.publication;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jetbrains.annotations.Nullable;
import org.silverpeas.core.web.mvc.controller.MainSessionController;
import org.silverpeas.core.web.publication.LatestPublicationsProvider;
import org.silverpeas.kernel.logging.SilverLogger;

import java.io.IOException;
import java.io.Serial;

public class LatestPublicationsServlet extends HttpServlet {
  @Serial
  private static final long serialVersionUID = 1L;
  private static final int MAX_LIMIT = 100;
  private static final String SPACE_ID = "WA\\d+";
  private static final String POSITIVE_INTEGER = "[1-9]\\d*";

  @Inject
  private LatestPublicationsProvider publicationProvider;

  @Override
  protected void doGet(HttpServletRequest request, HttpServletResponse response) {
    try {
      response.setHeader("Cache-Control", "no-store");
      var session = request.getSession(false);
      var controller = session == null ? null : (MainSessionController)
          session.getAttribute(MainSessionController.MAIN_SESSION_CONTROLLER_ATT);
      if (controller == null || controller.getUserId() == null) {
        response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
        return;
      }
      String spaceId = request.getParameter("spaceId");
      String limit = request.getParameter("limit");
      String includeSubspaces = request.getParameter("includeSubspaces");
      if (spaceId == null || !spaceId.matches(SPACE_ID) ||
          limit == null || !limit.matches(POSITIVE_INTEGER) ||
          !("true".equals(includeSubspaces) || "false".equals(includeSubspaces))) {
        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        return;
      }
      final Integer count = getCount(response, limit);
      if (count != null) {
        request.setAttribute("publications",
            publicationProvider.getPublications(spaceId, controller.getUserId(), count,
                Boolean.parseBoolean(includeSubspaces)));
        response.setContentType("text/html;charset=UTF-8");
        request.getRequestDispatcher("/WEB-INF/jsp/latestPublications.jsp")
            .forward(request, response);
      }
    } catch (IOException | ServletException e) {
      SilverLogger.getLogger(this).error(e);
      if (!response.isCommitted()) {
        response.resetBuffer();
        response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
      }
    }
  }

  @Nullable
  private static Integer getCount(HttpServletResponse response, String limit) throws IOException {
    final int count;
    try {
      count = Integer.parseInt(limit);
    } catch (NumberFormatException e) {
      response.sendError(HttpServletResponse.SC_BAD_REQUEST);
      return null;
    }
    if (count > MAX_LIMIT) {
      response.sendError(HttpServletResponse.SC_BAD_REQUEST);
      return null;
    }
    return count;
  }
}
