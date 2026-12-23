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
package org.silverpeas.core.webapi.twofactor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.security.authentication.twofactor.TwoFactorAuthenticationService;
import org.silverpeas.core.security.authentication.twofactor.model.TwoFactorAuthentication;
import org.silverpeas.core.security.totp.TotpService;
import org.silverpeas.core.web.rs.RESTWebService;
import org.silverpeas.core.web.rs.annotation.Authenticated;

import java.util.List;

import static org.silverpeas.core.webapi.twofactor.TwoFactorAuthenticationResourceURIs.QR_CODE_URI_PART;

import static org.silverpeas.core.webapi.twofactor.TwoFactorAuthenticationResourceURIs.BASE_URI;
import static org.silverpeas.core.webapi.twofactor.TwoFactorAuthenticationResourceURIs.RECOVERY_CODES_URI_PART;

/** REST resource for the recovery codes of the currently authenticated user. */
@Tag(name = "Two-factor authentication",
    description = "The two-factor authentication of the authenticated user: the enrollment " +
    "of his TOTP authenticator and his recovery codes.")
@WebService
@Path(BASE_URI)
@Authenticated
public class TwoFactorAuthenticationResource extends RESTWebService {

  @Inject
  private TwoFactorAuthenticationService service;

  @Inject
  private TotpService totpService;

  @Inject
  private QrCodeGenerator qrCodeGenerator;

  @Override
  protected String getResourceBasePath() {
    return BASE_URI;
  }

  @Override
  public String getComponentId() {
    return "";
  }

  /**
   * Generates the QR code for the current user's TOTP authenticator enrollment.
   * The secret itself is never exposed by this endpoint; the QR code contains the
   * same otpauth URI that is displayed during enrollment.
   */
  @Operation(summary = "Gets the QR code to enroll the TOTP authenticator of the user.",
      description = "The QR code is available only while the enrollment of the two-factor " +
          "authentication of the user is pending.")
  @ApiResponse(responseCode = "200", description = "The QR code, as a PNG image.",
      content = @Content(mediaType = "image/png"))
  @ApiResponse(responseCode = "404", description = "No enrollment is pending for the user.")
  @GET
  @Path(QR_CODE_URI_PART)
  @Produces("image/png")
  public Response getQrCode() {
    final int userId = Integer.parseInt(getUser().getId());
    final TwoFactorAuthentication authentication = service.getAuthentication(userId)
        .orElseThrow(() -> new IllegalStateException("Two-factor authentication is not configured"));
    if (!authentication.isPending()) {
      return Response.status(Response.Status.NOT_FOUND).build();
    }
    final String uri = totpService.buildOtpAuthUri(authentication.getSecret(), getUser().getLogin());
    final byte[] png = qrCodeGenerator.generate(uri, 256);
    return Response.ok(png, "image/png")
        .header("Cache-Control", "no-store, no-cache, must-revalidate")
        .header("Pragma", "no-cache")
        .build();
  }

  /**
   * Generates a new set of recovery codes for the current authenticated user.
   * The generated codes are returned once; only their hashes are persisted.
   */
  @Operation(summary = "Generates a new set of recovery codes for the user.",
      description = "The codes replace any previous ones. They are returned only once: just " +
          "their hashes are kept by Silverpeas.")
  @ApiResponse(responseCode = "200", description = "The new recovery codes.",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = String.class))))
  @POST
  @Path(RECOVERY_CODES_URI_PART)
  @Produces(MediaType.APPLICATION_JSON)
  public List<String> generateRecoveryCodes() {
    return service.generateRecoveryCodes(Integer.parseInt(getUser().getId()));
  }
}
