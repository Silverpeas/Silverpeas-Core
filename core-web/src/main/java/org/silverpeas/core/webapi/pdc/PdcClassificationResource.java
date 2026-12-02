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

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import org.silverpeas.kernel.SilverpeasException;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.contribution.contentcontainer.content.ContentManagerException;
import org.silverpeas.core.pdc.pdc.model.ClassifyPosition;
import org.silverpeas.core.pdc.pdc.model.PdcException;
import org.silverpeas.core.personalization.UserPreferences;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.core.web.rs.RESTWebService;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.core.rs.doc.BadRequest;
import org.silverpeas.core.rs.doc.Conflict;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HttpMethod;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import java.net.URI;
import java.util.List;

import static org.silverpeas.core.webapi.pdc.PdcClassificationEntity.*;
import static org.silverpeas.core.webapi.pdc.PdcServiceProvider.forContentOfId;
import static org.silverpeas.core.webapi.pdc.PdcServiceProvider.inComponentOfId;

/**
 * A REST Web resource that represents the classification of a Silverpeas's resource on the
 * classification plan (named PdC).
 * <p>
 * A classification on the PdC is defined by the different positions of the classified resource on
 * the axis of the PdC. A position is then a set of one or more values in the different axis of the
 * PdC. A classification on the PdC can be or not modifiable; by default a predefined classification
 * used to classify new published contents isn't modifiable whereas the classification of a content
 * can be modified.
 * </p>
 * <p>
 * The positions of a given classification can be accessed with this Web resource by the URI of the
 * position; classifications and positions are exposed in the Web by Silverpeas and are thus
 * uniquely identified by a URI in the Web.
 * </p>
 */
@WebService
@Path(PdcClassificationResource.PATH + "/{componentId:[a-zA-Z]+[0-9]+}/{contentId}")
@Authorized
public class PdcClassificationResource extends RESTWebService {

  static final String PATH = "pdc/classification";

  @Inject
  private PdcServiceProvider pdcServiceProvider;
  @Inject
  private PdcClassificationRights rights;
  @PathParam("componentId")
  private String componentId;
  @PathParam("contentId")
  private String contentId;

  @Override
  protected String getResourceBasePath() {
    return PATH;
  }

  @Override
  public String getComponentId() {
    return this.componentId;
  }

  protected String getContentId() {
    return this.contentId;
  }

  /**
   * Validates the authorization of the user to request this web resource. Any user accessing the
   * component instance can get the classification of a content, but only those that can modify
   * the content can change its classification.
   *
   * @param validation the validation instance to use.
   * @throws WebApplicationException if the rights of the user are not enough to request this web
   * resource.
   */
  @Override
  public void validateUserAuthorization(final UserPrivilegeValidation validation) {
    super.validateUserAuthorization(validation);
    if (!HttpMethod.GET.equals(getHttpServletRequest().getMethod()) &&
        !rights.canClassify(getUser(), getContentId(), getComponentId())) {
      throw new WebApplicationException(Status.FORBIDDEN);
    }
  }

  /**
   * Gets classification on the PdC of the resource identified by the requested URI. The PdC
   * classification is sent back in JSON. If the user isn't authenticated, a 401 HTTP code is
   * returned. If the user isn't authorized to access the requested resource, a 403 is returned. If
   * a problem occurs when processing the request, a 503 HTTP code is returned.
   *
   * @return a web entity representing the PdC classification of the resource. The entity is
   * serialized in JSON.
   */
  @Operation(summary = "Gets classification on the PdC of the resource identified by the " +
      "requested URI.", description = "The PdC classification is sent back in JSON.")
  @ApiResponse(responseCode = "200",
      description = "A web entity representing the PdC classification of the resource.",
      content = @Content(schema = @Schema(implementation = PdcClassificationEntity.class)))
  @GET
  @Produces({MediaType.APPLICATION_JSON})
  public PdcClassificationEntity getPdCClassification() {
    try {
      URI itsURI = getUri().getRequestUri();
      return thePdcClassificationOfTheRequestedResource(identifiedBy(itsURI));
    } catch (ContentManagerException | PdcException ex) {
      SilverLogger.getLogger(this).error(ex);
      throw new WebApplicationException(ex, Status.NOT_FOUND);
    } catch (Exception ex) {
      SilverLogger.getLogger(this).error(ex);
      throw new WebApplicationException(ex, Status.SERVICE_UNAVAILABLE);
    }
  }

  /**
   * Deletes the specified existing position by its unique identifier. If the PdC position doesn't
   * exist, nothing is done, so that the HTTP DELETE request remains idempotent as defined in the
   * HTTP specification. If the user isn't authenticated, a 401 HTTP code is returned. If the user
   * isn't authorized to access the resource PdC classification, a 403 is returned. If the position
   * is the single one for the content on the PdC and the PdC contains at least one mandatory axis,
   * a 409 is returned. If a problem occurs when processing the request, a 503 HTTP code is
   * returned.
   *
   * @param positionId the unique identifier of the position to delete in the classification of the
   * requested resource.
   */
  @Operation(summary = "Deletes the specified existing position by its unique identifier.",
      description = "If the PdC position doesn't exist, nothing is done, so that the HTTP DELETE " +
      "request remains idempotent as defined in the HTTP specification.")
  @Conflict
  @ApiResponse(responseCode = "204", description = "The position has been deleted.")
  @DELETE
  @Path("{positionId}")
  public void deletePdcPosition(@PathParam("positionId") int positionId) {
    try {
      pdcServiceProvider().deletePosition(positionId, forContentOfId(getContentId()),
          inComponentOfId(getComponentId()));
    } catch (PdcPositionDeletionException ex) {
      SilverLogger.getLogger(this).error(ex.getMessage(), ex);
      throw new WebApplicationException(Status.CONFLICT);
    } catch (ContentManagerException | PdcException ex) {
      SilverLogger.getLogger(this).warn(ex.getMessage());
    } catch (Exception ex) {
      SilverLogger.getLogger(this).error(ex);
      throw new WebApplicationException(ex, Status.SERVICE_UNAVAILABLE);
    }
  }

  /**
   * Adds a new position on the PdC into the classification of the resource identified by the
   * requested URI. If the JSON representation of the position isn't correct (no values), then a 400
   * HTTP code is returned. If the user isn't authenticated, a 401 HTTP code is returned. If the user
   * isn't authorized to access the comment, a 403 is returned. If a problem occurs when processing
   * the request, a 503 HTTP code is returned.
   *
   * @param newPosition a web entity representing the PdC position to add. The entity is passed
   * within the request and it is serialized in JSON.
   * @return the response with the status of the position adding and, in the case of a successful
   * operation, the new PdC classification of the resource resulting of the position adding.
   */
  @Operation(summary = "Adds a new position on the PdC into the classification of the resource " +
      "identified by the requested URI.")
  @ApiResponse(responseCode = "200",
      description = "The response with the status of the position adding and, in the case of a " +
      "successful operation, the new PdC classification of the resource resulting of the " +
      "position adding.")
  @BadRequest
  @POST
  @Produces(MediaType.APPLICATION_JSON)
  @Consumes(MediaType.APPLICATION_JSON)
  public Response addPdcPosition(final PdcPositionEntity newPosition) {
    if (newPosition.getPositionValues().isEmpty()) {
      throw new WebApplicationException(Status.BAD_REQUEST);
    }
    try {
      ClassifyPosition position = newPosition.toClassifyPosition();
      pdcServiceProvider().addPosition(
          position,
          forContentOfId(getContentId()),
          inComponentOfId(getComponentId()));
      String positionId = String.valueOf(position.getPositionId());
      URI newPositionURI = getUri().getAbsolutePathBuilder().path(positionId).build();
      URI itsURI = getUri().getAbsolutePath();
      return Response.created(newPositionURI).
          entity(thePdcClassificationOfTheRequestedResource(identifiedBy(itsURI))).
          build();
    } catch (ContentManagerException ex) {
      SilverLogger.getLogger(this).error(ex);
      throw new WebApplicationException(ex, Status.NOT_FOUND);
    } catch (PdcException ex) {
      SilverLogger.getLogger(this).error(ex);
      throw new WebApplicationException(ex, Status.BAD_REQUEST);
    } catch (Exception ex) {
      SilverLogger.getLogger(this).error(ex);
      throw new WebApplicationException(ex, Status.SERVICE_UNAVAILABLE);
    }
  }

  /**
   * Updates an existing position on the PdC into the classification of the resource identified by
   * the requested URI. If the JSON representation of the position isn't correct (no values), then a
   * 400 HTTP code is returned. If the user isn't authenticated, a 401 HTTP code is returned. If the
   * user isn't authorized to access the comment, a 403 is returned. If a problem occurs when
   * processing the request, a 503 HTTP code is returned.
   *
   * @param modifiedPosition a web entity representing the new state of the PdC position to update.
   * The entity is passed within the request and it is serialized in JSON.
   * @return the response with the status of the position update and, in the case of a successful
   * operation, the new PdC classification of the resource resulting of the position update.
   */
  @Operation(summary = "Updates an existing position on the PdC into the classification of the " +
      "resource identified by the requested URI.")
  @ApiResponse(responseCode = "200",
      description = "The response with the status of the position update and, in the case of a " +
      "successful operation, the new PdC classification of the resource resulting of the " +
      "position update.",
      content = @Content(schema = @Schema(implementation = PdcClassificationEntity.class)))
  @BadRequest
  @PUT
  @Produces(MediaType.APPLICATION_JSON)
  @Consumes(MediaType.APPLICATION_JSON)
  @Path("{positionId}")
  public PdcClassificationEntity updatePdcPosition(@PathParam("positionId") String positionId,
      final PdcPositionEntity modifiedPosition) {
    if (!positionId.equals(modifiedPosition.getId())
        || modifiedPosition.getPositionValues().isEmpty()) {
      throw new WebApplicationException(Status.BAD_REQUEST);
    }
    try {
      ClassifyPosition position = modifiedPosition.toClassifyPosition();
      pdcServiceProvider().updatePosition(
          position,
          forContentOfId(getContentId()),
          inComponentOfId(getComponentId()));
      URI itsURI = getUri().getWebResourcePathBuilder()
          .path("{contentId}")
          .build(getContentId());
      return thePdcClassificationOfTheRequestedResource(identifiedBy(itsURI));
    } catch (ContentManagerException | PdcPositionNotFoundException ex) {
      SilverLogger.getLogger(this).error(ex);
      throw new WebApplicationException(ex, Status.NOT_FOUND);
    } catch (PdcException ex) {
      SilverLogger.getLogger(this).error(ex);
      throw new WebApplicationException(ex, Status.BAD_REQUEST);
    } catch (Exception ex) {
      SilverLogger.getLogger(this).error(ex);
      throw new WebApplicationException(ex, Status.SERVICE_UNAVAILABLE);
    }
  }

  private PdcClassificationEntity thePdcClassificationOfTheRequestedResource(final URI uri) throws
      SilverpeasException {
    UserPreferences userPreferences = getUserPreferences();
    List<ClassifyPosition> contentPositions = pdcServiceProvider().getAllPositions(
        forContentOfId(getContentId()),
        inComponentOfId(getComponentId()));
    PdcClassificationEntity theClassificationEntity = aPdcClassificationEntity(
        fromPositions(contentPositions),
        inLanguage(userPreferences.getLanguage()),
        atURI(uri));
    if (userPreferences.isThesaurusEnabled()) {
      UserThesaurusHolder theUserThesaurus =
          pdcServiceProvider().getThesaurusOfUser(UserDetail.from(getUser()));
      theClassificationEntity.withSynonymsFrom(theUserThesaurus);
    }
    return theClassificationEntity;
  }

  private PdcServiceProvider pdcServiceProvider() {
    return pdcServiceProvider;
  }

  private static URI identifiedBy(final URI uri) {
    return uri;
  }
}
