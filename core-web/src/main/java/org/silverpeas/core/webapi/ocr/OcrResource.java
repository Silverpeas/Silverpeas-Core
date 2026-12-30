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
package org.silverpeas.core.webapi.ocr;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.silverpeas.kernel.logging.SilverLogger;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.document.text.DocumentText;
import org.silverpeas.core.document.text.DocumentTextExtractionService;
import org.silverpeas.core.i18n.I18n;
import org.silverpeas.core.util.JSONCodec;
import org.silverpeas.core.util.file.FileRepositoryManager;
import org.silverpeas.core.web.rs.RESTWebService;
import org.silverpeas.core.web.rs.annotation.Authenticated;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.List;

@Tag(name = "Document text", description = "Extracts native and OCR text from PDF documents.")
@WebService
@Authenticated
@Path("ocr")
@Produces(MediaType.APPLICATION_JSON)
public class OcrResource extends RESTWebService {
  @Inject
  private AttachmentService attachments;
  @Inject
  private I18n i18n;
  @Inject
  private ExtractionJobs jobs;
  @Inject
  private DocumentTextExtractionService extraction;

  public record PageText(int number, String nativeText, String ocrText, String text) { }
  public record PdfText(String filename, int pageCount, boolean complete, List<PageText> pages) { }
  public record JobReference(String id) { }
  public record JobStatus(String id, String status) { }

  @Override
  protected String getResourceBasePath() {
    return "ocr";
  }

  @Override
  public String getComponentId() {
    return null;
  }

  private SimpleDocument authorized(String id, String lang) {
    var doc = attachments.searchDocumentById(new SimpleDocumentPK(id),
        lang == null ? i18n.getDefaultLanguage() : lang);
    if (doc == null || doc.getLastPublicVersion() == null) {
      throw new NotFoundException();
    }
    doc = doc.getLastPublicVersion();
    if (!doc.canBeAccessedBy(getUser()) || !doc.isDownloadAllowedForRolesFrom(getUser())) {
      throw new ForbiddenException();
    }
    if (!"application/pdf".equalsIgnoreCase(doc.getContentType())) {
      throw new NotSupportedException();
    }
    return doc;
  }

  @Operation(summary = "Returns native and OCR text for all pages or one page of a PDF attachment.")
  @ApiResponse(responseCode = "200", description = "Text grouped by page",
      content = @Content(mediaType = MediaType.APPLICATION_JSON,
          schema = @Schema(implementation = PdfText.class)))
  @ApiResponse(responseCode = "400", description = "Invalid page number")
  @ApiResponse(responseCode = "403", description = "Access forbidden")
  @ApiResponse(responseCode = "404", description = "Attachment or page not found")
  @ApiResponse(responseCode = "415", description = "A PDF is required")
  @GET
  @Path("attachments/{id}")
  public Response attachment(@PathParam("id") String id, @QueryParam("lang") String lang,
      @QueryParam("page") Integer page) {
    var doc = authorized(id, lang);
    return render(new File(doc.getAttachmentPath()), doc.getFilename(), page, false);
  }

  @Operation(summary = "Returns the text of a PDF attachment as UTF-8.")
  @ApiResponse(responseCode = "200", description = "UTF-8 text",
      content = @Content(mediaType = MediaType.TEXT_PLAIN,
          schema = @Schema(implementation = String.class)))
  @ApiResponse(responseCode = "400", description = "Invalid page number")
  @ApiResponse(responseCode = "403", description = "Access forbidden")
  @ApiResponse(responseCode = "404", description = "Attachment or page not found")
  @ApiResponse(responseCode = "415", description = "A PDF is required")
  @GET
  @Path("attachments/{id}/text")
  @Produces(MediaType.TEXT_PLAIN)
  public Response text(@PathParam("id") String id, @QueryParam("lang") String lang,
      @QueryParam("page") Integer page) {
    var doc = authorized(id, lang);
    return render(new File(doc.getAttachmentPath()), doc.getFilename(), page, true);
  }

  @Operation(summary = "Queues text extraction for a PDF attachment.")
  @ApiResponse(responseCode = "202", description = "Accepted job identifier",
      content = @Content(mediaType = MediaType.APPLICATION_JSON,
          schema = @Schema(implementation = JobReference.class)))
  @ApiResponse(responseCode = "403", description = "Access forbidden")
  @ApiResponse(responseCode = "404", description = "Attachment or page not found")
  @ApiResponse(responseCode = "415", description = "A PDF is required")
  @POST
  @Path("attachments/{id}/extract")
  public Response start(@PathParam("id") String id, @QueryParam("lang") String lang) {
    var doc = authorized(id, lang);
    String job = jobs.start(getUser().getId(), new File(doc.getAttachmentPath()));
    return Response.accepted(JSONCodec.encode(new JobReference(job)))
        .location(getUri().getBaseUriBuilder().path("ocr/jobs").path(job).build()).build();
  }

  @Operation(summary = "Returns the status of an extraction requested by the current user.")
  @ApiResponse(responseCode = "200", description = "Current job status",
      content = @Content(mediaType = MediaType.APPLICATION_JSON,
          schema = @Schema(implementation = JobStatus.class)))
  @ApiResponse(responseCode = "404", description = "Job not found")
  @GET
  @Path("jobs/{id}")
  public Response status(@PathParam("id") String id) {
    return Response.ok(JSONCodec.encode(new JobStatus(id, jobs.status(getUser().getId(), id)))).header("Cache-Control", "no-store").build();
  }

  @Operation(summary = "Extracts text from a PDF sent in the request body.")
  @ApiResponse(responseCode = "200", description = "Text grouped by page",
      content = @Content(mediaType = MediaType.APPLICATION_JSON,
          schema = @Schema(implementation = PdfText.class)))
  @ApiResponse(responseCode = "403", description = "Access forbidden")
  @ApiResponse(responseCode = "413", description = "Upload too large")
  @ApiResponse(responseCode = "415", description = "A PDF is required")
  @RequestBody(required = true, content = @Content(mediaType = "application/pdf"))
  @POST
  @Path("extract")
  @Consumes("application/pdf")
  public Response upload(InputStream input) throws IOException {
    if (getUser().isAnonymous() || getUser().isAccessGuest()) {
      throw new ForbiddenException();
    }
    var tmp = Files.createTempFile("silverpeas-ocr-", ".pdf");
    try {
      long remaining = FileRepositoryManager.getUploadMaximumFileSize();
      try (var output = Files.newOutputStream(tmp)) {
        byte[] buffer = new byte[8192];
        int n;
        while ((n = input.read(buffer)) != -1) {
          if (n > remaining) {
            throw new WebApplicationException(413);
          }
          output.write(buffer, 0, n);
          remaining -= n;
        }
      }
      try (var source = Files.newInputStream(tmp)) {
        if (!java.util.Arrays.equals(source.readNBytes(5), "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII))) {
          throw new NotSupportedException();
        }
      }
      return render(tmp.toFile(), "document.pdf", null, false);
    } finally {
      Files.deleteIfExists(tmp);
    }
  }

  private Response render(File file, String filename, Integer page, boolean plain) {
    if (page != null && page < 1) {
      throw new BadRequestException();
    }
    try {
      var result = extraction.extract(file);
      if (page != null && page > result.pages().size()) {
        throw new NotFoundException();
      }
      String content = plain ? plainText(result, page) : json(filename, result, page);
      return Response.ok(content, plain ? "text/plain;charset=UTF-8" : MediaType.APPLICATION_JSON)
          .header("Cache-Control", "private, no-store")
          .header("X-Extraction-Complete", result.complete()).build();
    } catch (IOException | IllegalStateException e) {
      SilverLogger.getLogger(this).warn("Cannot extract PDF text", e);
      throw new ServiceUnavailableException();
    }
  }

  private static String plainText(DocumentText result, Integer page) {
    return page == null ? result.content() : result.pages().get(page - 1).text();
  }

  static String json(String filename, DocumentText result, Integer number) {
    var pages = result.pages().stream().filter(p -> number == null || p.number() == number)
        .map(p -> new PageText(p.number(), p.nativeText(), p.ocrText(), p.text())).toList();
    return JSONCodec.encode(new PdfText(filename, result.pages().size(), result.complete(), pages));
  }
}
