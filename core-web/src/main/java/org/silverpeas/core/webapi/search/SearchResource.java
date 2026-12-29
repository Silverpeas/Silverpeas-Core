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

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.index.indexing.model.FieldDescription;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.index.search.model.SearchResult;
import org.silverpeas.core.search.SearchService;
import org.silverpeas.core.util.DateUtil;
import org.silverpeas.kernel.util.StringUtil;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.core.web.rs.RESTWebService;
import org.silverpeas.core.web.rs.annotation.Authenticated;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.text.ParseException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;

/**
 * @author Nicolas Eysseric
 */
@WebService
@Path(SearchResource.PATH)
@Authenticated
public class SearchResource extends RESTWebService {

  static final String PATH = "search";

  @Inject
  private SearchService searchService;

  private static final String NEXT_CURSOR = "X-Silverpeas-Next-Cursor";
  private static final String RESTARTED = "X-Silverpeas-Search-Restarted";

  @Operation(summary = "Searches the contributions matching the given criteria and accessible to " +
      "the requester.", description = "Repeat the same search with the returned cursor to " +
      "extend the result list. Results are cumulative. If the cached ranking expires or " +
      "changes, the search starts again from the first batch.")
  @ApiResponse(responseCode = "200", description = "The contributions matching the search criteria.",
      headers = {
          @Header(name = NEXT_CURSOR, description = "Cursor for the next batch, if available.",
              schema = @Schema(implementation = String.class)),
          @Header(name = RESTARTED, description = "True when the ranking was restarted.",
              schema = @Schema(implementation = Boolean.class))
      },
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = ResultEntity.class))))
  @ApiResponse(responseCode = "500", description = "The search failed.")
  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public List<ResultEntity> search(@QueryParam("query") String query,
      @QueryParam("taxonomyPosition") String position,
      @QueryParam("spaceId") String spaceId, @QueryParam("appId") List<String> appIds,
      @QueryParam("startDate") String startDate, @QueryParam("endDate") String endDate,
      @QueryParam("form") String form,
      @Parameter(description = "Value of the X-Silverpeas-Next-Cursor response header.")
      @QueryParam("rerankingCursor") String rerankingCursor) {
    QueryDescription queryDescription = new QueryDescription(query);
    queryDescription.setSearchingUser(getUser().getId());
    queryDescription.setRerankingCursor(rerankingCursor);
    queryDescription.setTaxonomyPosition(position);
    queryDescription.setRequestedLanguage("*");

    setCreationDateInterval(queryDescription, startDate, endDate);

    // determine where to search
    setComponents(queryDescription, spaceId, appIds);

    // add query parameters about form
    if (StringUtil.isDefined(form)) {
      List<String> paramNames = Collections.list(getHttpRequest().getParameterNames());
      setQueryFormFields(queryDescription, form, paramNames);
    }

    List<ResultEntity> entities = new ArrayList<>();
    try {
      List<SearchResult> results = searchService.search(queryDescription);
      if (queryDescription.getNextRerankingCursor() != null) {
        getHttpServletResponse().setHeader(NEXT_CURSOR,
            queryDescription.getNextRerankingCursor());
      }
      if (queryDescription.isRerankingRestarted()) {
        getHttpServletResponse().setHeader(RESTARTED, "true");
      }
      for (SearchResult result : results) {
        entities.add(ResultEntity.fromSearchResult(result));
      }
    } catch (Exception e) {
      SilverLogger.getLogger(this).error("Error during search...", e);
      throw new WebApplicationException(Response.Status.INTERNAL_SERVER_ERROR);
    }

    return entities;
  }

  private void setComponents(QueryDescription queryDescription, String spaceId, List<String> appIds) {
    String userId = getUser().getId();
    final Consumer<String> addComponent = queryDescription::addComponent;
    if (!StringUtil.isDefined(spaceId) && appIds.isEmpty()) {
      Arrays.stream(getOrganisationController().getAvailCompoIds(userId))
          .forEach(addComponent);
    } else if (!appIds.isEmpty()) {
      appIds.stream()
          .filter(i -> getOrganisationController().isComponentAvailableToUser(i, userId))
          .forEach(addComponent);
    } else {
      Arrays.stream(getOrganisationController().getAvailCompoIds(spaceId, userId))
          .forEach(addComponent);
    }
  }

  private void setCreationDateInterval(QueryDescription queryDescription, String startDate,
      String endDate) {
    if (StringUtil.isDefined(startDate)) {
      try {
        queryDescription.setRequestedCreatedAfter(LocalDate.parse(startDate));
      } catch (Exception e) {
        SilverLogger.getLogger(this).error("Can't parse start date as Long : {0}",
            new String[] {startDate}, e);
      }
    }

    if (StringUtil.isDefined(endDate)) {
      try {
        queryDescription.setRequestedCreatedBefore(LocalDate.parse(endDate));
      } catch (Exception e) {
        SilverLogger.getLogger(this).error("Can't parse end date as Long : {0}",
            new String[] {endDate}, e);
      }
    }
  }

  private void setQueryFormFields(QueryDescription queryDescription, String form,
      List<String> paramNames) {
    List<FieldDescription> formQuery = new ArrayList<>();
    for (String paramName : paramNames) {
      if (paramName.startsWith("field_")) {
        String fieldName = paramName.replace("field_", "");
        String value = getHttpRequest().getParameter(paramName);
        formQuery.add(new FieldDescription(form+"$$"+fieldName, value, "fr"));
      } else if (paramName.startsWith("fieldDate_")) {
        String fieldName = paramName.replace("fieldDate_", "");
        String value = getHttpRequest().getParameter(paramName);
        String sDate = value.substring(0, value.indexOf(","));
        String eDate = value.substring(value.indexOf(",")+1);
        Date fromDate = null;
        Date toDate = null;
        try {
          fromDate = DateUtil.parseISO8601Date(sDate);
        } catch (ParseException e) {
          // ignore unparsable date
        }
        try {
          toDate = DateUtil.parseISO8601Date(eDate);
        } catch (ParseException e) {
          // ignore unparsable date
        }
        if (fromDate != null || toDate != null) {
          formQuery.add(new FieldDescription(form+"$$"+fieldName, fromDate, toDate, "fr"));
        }
      }
    }
    queryDescription.setFieldQueries(formQuery);
  }

  @Override
  protected String getResourceBasePath() {
    return PATH;
  }

  @Override
  public String getComponentId() {
    return "";
  }

}
