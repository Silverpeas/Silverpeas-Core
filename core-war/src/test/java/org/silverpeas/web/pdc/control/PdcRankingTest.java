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
package org.silverpeas.web.pdc.control;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.pdc.pdc.model.GlobalSilverResult;
import org.silverpeas.core.search.SearchService;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.web.http.HttpRequest;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.web.pdc.QueryParameters;
import org.silverpeas.web.pdc.servlets.PdcSearchRequestRouter;
import org.silverpeas.web.pdc.servlets.ThesaurusHelper;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnableSilverTestEnv(context = JEETestContext.class)
class PdcRankingTest {
  @Test
  void navigationAndExportsRecheckPermissionsBeforeRenderingOrExporting() throws Exception {
    try (var ignored = mockStatic(ThesaurusHelper.class)) {
      for (String action : List.of("LastResults", "SortResults", "FilterSearchResult",
          "MoreResults", "Pagination", "ExportPublications", "ExportAttachementsToPDF")) {
        var controller = mock(PdcSearchSessionController.class);
        var request = mock(HttpRequest.class);
        when(request.getParameter("Index")).thenReturn("0");
        when(controller.getQueryParameters()).thenReturn(mock(QueryParameters.class));
        when(controller.getSortOrder()).thenReturn(SortOrder.DESC);
        when(controller.getNextRerankingCursor()).thenReturn("current");
        var destination = new PdcSearchRequestRouter().getDestination(action, controller, request);
        assertFalse(destination.contains("errorpage"), action);
        var order = inOrder(controller);
        order.verify(controller).refreshRanking(false);
        if (action.startsWith("Export")) {
          order.verify(controller).getGlobalSR();
        } else {
          order.verify(controller).getSortedResultsToDisplay(true);
        }
        verify(controller, never()).refreshRanking(true);
      }
    }
  }

  @Test
  void shrinkingResultsReturnToTheFirstPage() throws Exception {
    checkContinuation(0, false, 0);
  }

  @Test
  void unchangedResultsNotifyTheUserWithoutMoving() throws Exception {
    checkContinuation(3, false, null);
  }

  @Test
  void restartingDoesNotAdvanceOrReportAnEmptyBatch() throws Exception {
    checkContinuation(3, true, null);
  }

  @Test
  void additionalResultsOpenThePageContainingTheFirstNewEntry() throws Exception {
    checkContinuation(5, false, 2);
  }

  private void checkContinuation(int count, boolean restarted, Integer first) throws Exception {
    try (var ignored = mockStatic(ThesaurusHelper.class)) {
      var controller = mock(PdcSearchSessionController.class);
      var request = mock(HttpRequest.class);
      when(request.getParameter("rerankingCursor")).thenReturn("next");
      when(controller.getNextRerankingCursor()).thenReturn("next");
      when(controller.getQueryParameters()).thenReturn(mock(QueryParameters.class));
      when(controller.getSortOrder()).thenReturn(SortOrder.DESC);
      when(controller.getNbResToDisplay()).thenReturn(2);
      var item = mock(GlobalSilverResult.class);
      when(controller.getGlobalSR()).thenReturn(List.of(item, item, item));
      when(controller.refreshRanking(true)).thenAnswer(call -> {
        when(controller.getGlobalSR()).thenReturn(java.util.Collections.nCopies(count, item));
        return restarted;
      });
      var destination = new PdcSearchRequestRouter().getDestination("MoreResults", controller, request);
      assertFalse(destination.contains("errorpage"));
      verify(request).setAttribute("RankingRestarted", restarted);
      verify(request, times(!restarted && count == 3 ? 1 : 0))
          .setAttribute("NoAdditionalResults", true);
      if (first == null) {
        verify(controller, never()).setIndexOfFirstResultToDisplay(anyInt());
      } else {
        verify(controller).setIndexOfFirstResultToDisplay(first);
      }
    }
  }

  @Test
  void rechecksLastSearchAndDiscardsRevokedSelectionsEvenWithoutACursor() throws Exception {
    var controller = mock(PdcSearchSessionController.class, CALLS_REAL_METHODS);
    var query = new QueryDescription("voyage");
    query.setTaxonomyPosition("1:2");
    var service = mock(SearchService.class);
    try (var services = mockStatic(SearchService.class)) {
      services.when(SearchService::get).thenReturn(service);
      when(service.search(query)).thenReturn(List.of());
      controller.executeSearch(query, null);
      var revoked = mock(GlobalSilverResult.class);
      controller.getGlobalSR().add(revoked);
      controller.setFilteredSR(List.of(revoked));
      controller.setSelectedSilverContents(new ArrayList<>(List.of(revoked)));
      controller.setIndexOfFirstResultToDisplay(15);
      assertFalse(controller.refreshRanking(false));
      verify(service, times(2)).search(same(query));
      assertTrue(controller.getGlobalSR().isEmpty());
      assertTrue(controller.getFilteredSR().isEmpty());
      assertTrue(controller.getSelectedSilverContents().isEmpty());
      assertEquals(0, controller.getIndexOfFirstResultToDisplay());
    }
  }
}
