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
package org.silverpeas.core.webapi.sharing;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.sharing.model.Ticket;
import org.silverpeas.core.sharing.services.SharingServiceProvider;
import org.silverpeas.core.web.rs.RESTWebService;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;

@Tag(name = "Sharing",
    description = "The contributions shared outside of Silverpeas. A sharing link carries a " +
    "token that both identifies the link and grants access to the shared contribution, without " +
    "any authentication nor authorization.")
@WebService
@Path(SharingResource.PATH + "/{token}")
public class SharingResource extends RESTWebService {

  static final String PATH = "sharing";

  @PathParam("token")
  private String token;

  @Override
  protected String getResourceBasePath() {
    return PATH;
  }

  @Override
  public String getComponentId() {
    return null;
  }

  @Operation(summary = "Gets the contribution the given sharing link refers to.")
  @ApiResponse(responseCode = "200", description = "The shared contribution.",
      content = @Content(schema = @Schema(implementation = SharingEntity.class)))
  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public SharingEntity getSharing() {
    Ticket ticket = SharingServiceProvider.getSharingTicketService().getTicket(token);
    if (ticket == null || !ticket.isValid()) {
      throw new WebApplicationException(Response.Status.NOT_FOUND);
    }
    URI webApplicationRootUri = getUri().getWebResourcePathBuilder()
        .path("nodes")
        .path(ticket.getComponentId())
        .path(token)
        .path(String.valueOf(ticket.getSharedObjectId()))
        .build();
    return new SharingEntity(getUri().getRequestUri(), webApplicationRootUri, ticket);
  }

  @Operation(summary = "Checks the given security code opens the given sharing link.",
      description = "The number of failed attempts is limited: once the limit is reached, the " +
          "sharing link is locked for a while and any code is then refused.")
  @Parameter(name = "X-Verification-Code", in = ParameterIn.HEADER,
      description = "The security code protecting the sharing link, if any.")
  @ApiResponse(responseCode = "200", description = "Whether the code opens the sharing link: " +
      "always true for a link protected by no security code.",
      content = @Content(schema = @Schema(implementation = Boolean.class)))
  @ApiResponse(responseCode = "404", description = "The sharing link doesn't exist or has expired.")
  @GET
  @Path("/check")
  @Produces(MediaType.APPLICATION_JSON)
  public boolean checkSecurityCode() {
    String securityCode = this.getHttpRequest().getHeader("X-Verification-Code");
    Ticket ticket = SharingServiceProvider.getSharingTicketService().getTicket(token);
    return verifySecurityCode(ticket, securityCode);
  }

  static boolean verifySecurityCode(Ticket ticket, String securityCode) {
    if (ticket == null || !ticket.isValid()) {
      throw new WebApplicationException(Response.Status.NOT_FOUND);
    }
    return SharingCodeVerifier.verify(ticket, securityCode);
  }


}
