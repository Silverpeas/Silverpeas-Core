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
package org.silverpeas.core.webapi.search;

import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.search.SearchService;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnableSilverTestEnv(context = JEETestContext.class)
class SearchCursorTest {
  @TestManagedMock
  private SearchService service;
  @TestedBean
  private TestResource resource;

  public static class TestResource extends SearchResource {
    private final HttpServletResponse response = mock(HttpServletResponse.class);

    @Override
    protected User getUser() {
      var user = mock(User.class);
      when(user.getId()).thenReturn("7");
      return user;
    }

    @Override
    protected OrganizationController getOrganisationController() {
      var organization = mock(OrganizationController.class);
      when(organization.isComponentAvailableToUser("kmelia1", "7")).thenReturn(true);
      return organization;
    }

    @Override
    public HttpServletResponse getHttpServletResponse() {
      return response;
    }
  }

  @Test
  void completedSearchOmitsProgressHeaders() {
    resource.search("voyage", null, null, List.of("kmelia1"), null, null, null, null);
    verifyNoInteractions(resource.response);
  }

  @Test
  void continuationUsesCurrentPermissionsAndForwardsProgress() throws Exception {
    when(service.search(any())).thenAnswer(call -> {
      QueryDescription query = call.getArgument(0);
      assertEquals("7", query.getSearchingUser());
      assertEquals("previous", query.getRerankingCursor());
      assertEquals("1:2", query.getTaxonomyPosition());
      assertEquals(LocalDate.of(2026, 1, 1), query.getRequestedCreatedAfter());
      assertEquals(List.of("kmelia1"), List.copyOf(query.getWhereToSearch()));
      query.setRerankingProgress("next", true);
      return List.of();
    });
    resource.search("voyage", "1:2", null, List.of("kmelia1", "kmelia2"),
        "2026-01-01", null, null, "previous");
    verify(resource.response).setHeader("X-Silverpeas-Next-Cursor", "next");
    verify(resource.response).setHeader("X-Silverpeas-Search-Restarted", "true");
  }
}
