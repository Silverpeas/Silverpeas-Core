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
package org.silverpeas.core.io.file;

import org.silverpeas.core.annotation.Service;
import org.silverpeas.core.util.URLUtil;
import org.apache.commons.io.FileUtils;
import org.silverpeas.core.contribution.attachment.AttachmentServiceProvider;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.i18n.I18NHelper;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import static org.apache.commons.lang3.StringUtils.stripEnd;
import static org.silverpeas.core.util.StringDataExtractor.RegexpPatternDirective.regexp;
import static org.silverpeas.core.util.StringDataExtractor.RegexpPatternDirective.regexps;
import static org.silverpeas.core.util.StringDataExtractor.from;
import static org.silverpeas.kernel.util.StringUtil.isDefined;

/**
 * A processor to verify if the given path corresponds to an attachment URL link in order to
 * transform it into the FileSystem attachment path.<br>
 * This processor must have a high priority.<br>
 * @author Yohann Chastagnier
 */
@Service
public class AttachmentUrlLinkProcessor extends AbstractSilverpeasFileProcessor {

  private static final int PRIORITY = MAX_PRIORITY - 20;
  /**
   * An attachment URL link is either the download link of an attachment (/File/{id}) or its URL
   * (/attached_file/componentId/{instanceId}/attachmentId/{id}/...), both being relative to the
   * application or absolute.
   */
  private static final Pattern ATTACHMENT_URL_LINK_PATTERN = Pattern.compile(
      "(?i)^(?:https?://[^/]+)?" + Pattern.quote(stripEnd(URLUtil.getApplicationURL(), "/")) +
          "/+(?:File|attached_file)/");
  private static final List<Pattern> ATTACHMENT_ID_FROM_LINK_PATTERNS = Arrays
      .asList(Pattern.compile("(?i)/attachmentId/([a-z\\-0-9]+)/"),
          Pattern.compile("(?i)/File/([a-z\\-0-9]+)"));

  private static final List<Pattern> ATTACHMENT_LANG_FROM_LINK_PATTERNS = Arrays
      .asList(Pattern.compile("(?i)/lang/([a-z]+)/"),
          Pattern.compile("(?i)ContentLanguage=([a-z]+)"));

  private static final Pattern SIZE_DIRECTIVE_FROM_LINK = Pattern.compile("(?i)/size/([0-9 x]+)");

  /**
   * Gets the path of the file of the attachment referred by the specified attachment URL link. The
   * processing is done only for an attachment URL link (an URL starting with the application URL),
   * and never for a file path, even if this path contains such a link: a file path can be built
   * from data coming from a request and then can't be taken for a reference to an attachment,
   * otherwise the file of any attachment could be got without any access control.
   * @param attachmentLink the path to process.
   * @param context the context of the processing.
   * @return the path of the file of the referred attachment or the specified path if it isn't an
   * attachment URL link.
   */
  @Override
  public String processBefore(final String attachmentLink, final ProcessingContext context) {
    if (context == ProcessingContext.GETTING &&
        ATTACHMENT_URL_LINK_PATTERN.matcher(attachmentLink).find()) {

      // Identify the id of the attachment
      String attachmentId =
          from(attachmentLink).withDirectives(regexps(ATTACHMENT_ID_FROM_LINK_PATTERNS, 1))
              .extractUnique();

      if (!isDefined(attachmentId)) {
        return attachmentLink;
      }

      // Identify the content language requested
      String contentLanguage =
          from(attachmentLink).withDirectives(regexps(ATTACHMENT_LANG_FROM_LINK_PATTERNS, 1))
              .extractUnique();
      contentLanguage = I18NHelper.checkLanguage(contentLanguage);

      // Getting the attachment
      SimpleDocumentPK sdPK = new SimpleDocumentPK(attachmentId);
      SimpleDocument attachment = AttachmentServiceProvider.getAttachmentService().
          searchDocumentById(sdPK, contentLanguage);
      if (attachment == null) {
        return SilverpeasFile.NO_FILE.getPath();
      }

      // Verifying the size directive from url
      String specifiedSize =
          from(attachmentLink).withDirective(regexp(SIZE_DIRECTIVE_FROM_LINK, 1)).extractUnique();

      File attachmentFile = new File(attachment.getAttachmentPath());
      if (isDefined(specifiedSize)) {
        attachmentFile = FileUtils
            .getFile(attachmentFile.getParentFile(), specifiedSize, attachmentFile.getName());
      }
      return attachmentFile.getPath();
    }
    return attachmentLink;
  }

  @Override
  public SilverpeasFile processAfter(final SilverpeasFile file, final ProcessingContext context) {
    return file;
  }

  @Override
  public int getPriority() {
    return PRIORITY;
  }
}
