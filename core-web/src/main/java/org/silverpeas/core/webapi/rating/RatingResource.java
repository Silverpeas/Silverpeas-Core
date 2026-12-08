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
package org.silverpeas.core.webapi.rating;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import org.silverpeas.core.ApplicationServiceProvider;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.contribution.model.Contribution;
import org.silverpeas.core.contribution.model.ContributionIdentifier;
import org.silverpeas.core.contribution.rating.model.ContributionRating;
import org.silverpeas.core.contribution.rating.model.ContributionRatingPK;
import org.silverpeas.core.contribution.rating.model.RaterRating;
import org.silverpeas.core.contribution.rating.model.RaterRatingPK;
import org.silverpeas.core.contribution.rating.service.RatingService;
import org.silverpeas.core.notification.message.MessageNotifier;
import org.silverpeas.kernel.util.StringUtil;
import org.silverpeas.core.web.rs.RESTWebService;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.core.web.rs.annotation.Authorized;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

/**
 * A REST Web resource representing a given rating.
 * It is a web service that provides an access to a rating referenced by its URL.
 */
@WebService
@Path(RatingResource.PATH + "/{componentId}/{contributionType}/{contributionId}")
@Authorized
public class RatingResource extends RESTWebService {

  static final String PATH = "rating";

  @PathParam("componentId")
  private String componentId;
  @PathParam("contributionType")
  private String contributionType;
  @PathParam("contributionId")
  private String contributionId;

  @Override
  protected String getBundleLocation() {
    return "org.silverpeas.notation.multilang.notation";
  }

  @Override
  protected String getResourceBasePath() {
    return PATH;
  }

  @Override
  public String getComponentId() {
    return componentId;
  }

  /**
   * Gets the identifier of the rated contribution.
   * @return the local identifier of the contribution in its component instance.
   */
  protected String getContributionId() {
    return contributionId;
  }

  /**
   * Gets the type of the rated contribution.
   * @return the type of the contribution.
   */
  protected String getContributionType() {
    return contributionType;
  }

  /**
   * Validates the authorization of the user to read or to set the rating of the targeted
   * contribution.
   * <p>
   * The user has first to be authorized to access the component instance (the default rule of a
   * {@link org.silverpeas.core.web.rs.ProtectedWebResource}). But, because the rating is the one
   * of a precise contribution identified in the URI, the access rule defined by the application on
   * that contribution has also to be satisfied: otherwise any user accessing the application could
   * rate, by its id, a contribution the application itself wouldn't let him access (for example,
   * in kmelia, a draft publication of another user). So, when the application is able to resolve
   * the contribution, the user is required to be authorized to access it
   * ({@link Contribution#canBeAccessedBy(org.silverpeas.core.admin.user.model.User)}). When the
   * contribution cannot be resolved (the application defines no transverse service or the id
   * doesn't map any contribution), only the access to the component instance is checked, as
   * before.
   * </p>
   * @param validation the validation instance to use.
   */
  @Override
  public void validateUserAuthorization(final UserPrivilegeValidation validation) {
    super.validateUserAuthorization(validation);
    final ContributionIdentifier id = ContributionIdentifier.from(getComponentId(),
        getContributionId(), getContributionType());
    ApplicationServiceProvider.get()
        .getApplicationServiceById(getComponentId())
        .flatMap(s -> s.<Contribution>getContributionById(id))
        .ifPresent(contribution -> {
          if (!contribution.canBeAccessedBy(getUser())) {
            throw new WebApplicationException(Status.FORBIDDEN);
          }
        });
  }

  /**
   * Gets the JSON representation of the rating associated to defined content.
   * @return the response to the HTTP GET request with the JSON representation of the rating.
   */
  @Operation(summary = "Gets the rating associated to defined content.")
  @ApiResponse(responseCode = "200", description = "The rating.",
      content = @Content(schema = @Schema(implementation = RaterRatingEntity.class)))
  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public RaterRatingEntity getRaterRating() {
    try {
      ContributionRating contributionRating = RatingService.get().getRating(getRatingPK());
      return asWebEntity(contributionRating.getRaterRating(UserDetail.from(getUser())));
    } catch (Exception ex) {
      throw new WebApplicationException(ex, Status.SERVICE_UNAVAILABLE);
    }
  }

  @Operation(summary = "Rates the given contribution on behalf of the authenticated user.")
  @ApiResponse(responseCode = "200", description = "The rating of the user once saved.",
      content = @Content(schema = @Schema(implementation = RaterRatingEntity.class)))
  @POST
  @Produces(MediaType.APPLICATION_JSON)
  public Response saveRating(String note) {
    RatingService ratingService = RatingService.get();
    if (!StringUtil.isDefined(note)) {
      ratingService.deleteRaterRating(getRaterRatingPK());
      MessageNotifier.addSuccess(getBundle().getString("notation.vote.delete.ok"));
    } else {
      ratingService.updateRating(getRaterRatingPK(), Integer.parseInt(note));
      MessageNotifier.addSuccess(getBundle().getString("notation.vote.ok"));
    }
    RaterRatingEntity newRating = getRaterRating();
    return Response.ok(newRating).build();
  }

  private ContributionRatingPK getRatingPK() {
    return new ContributionRatingPK(getContributionId(), getComponentId(), getContributionType());
  }

  private RaterRatingPK getRaterRatingPK() {
    return new RaterRatingPK(getContributionId(), getComponentId(), getContributionType(),
        UserDetail.from(getUser()));
  }

  /**
   * Converts the rating into its corresponding web entity.
   * @param raterRating the rater rating to convert.
   * @return the corresponding rating entity.
   */
  protected RaterRatingEntity asWebEntity(final RaterRating raterRating) {
    return RaterRatingEntity.fromRaterRating(raterRating);
  }
}
