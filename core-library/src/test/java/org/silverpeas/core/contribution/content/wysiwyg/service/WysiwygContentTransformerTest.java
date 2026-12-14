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
package org.silverpeas.core.contribution.content.wysiwyg.service;

import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.reflect.FieldUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.annotation.Bean;
import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.attachment.SimpleDocumentUrlAccordingToHtmlSizeDirectiveTranslator;
import org.silverpeas.core.contribution.attachment.SimpleDocumentUrlToDataSourceScanner;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.contribution.content.LinkUrlDataSource;
import org.silverpeas.core.contribution.content.LinkUrlDataSourceScanner;
import org.silverpeas.core.contribution.content.wysiwyg.service.directive.ImageUrlAccordingToHtmlSizeDirective;
import org.silverpeas.core.contribution.content.wysiwyg.service.process.MailContentProcess;
import org.silverpeas.core.html.PermalinkRegistry;
import org.silverpeas.core.io.file.AttachmentUrlLinkProcessor;
import org.silverpeas.core.io.file.SilverpeasFileProcessor;
import org.silverpeas.core.io.file.SilverpeasFileProvider;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.util.URLUtil;
import org.silverpeas.core.util.file.FileUtil;
import org.silverpeas.kernel.test.annotations.TestManagedBean;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.kernel.test.extension.SettingBundleStub;

import jakarta.activation.FileDataSource;
import jakarta.inject.Singleton;
import jakarta.servlet.http.HttpServletRequest;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

import static java.util.Collections.singletonList;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.*;
import static org.silverpeas.core.util.StringDataExtractor.RegexpPatternDirective.regexp;
import static org.silverpeas.core.util.StringDataExtractor.from;
import static org.silverpeas.kernel.util.StringUtil.defaultStringIfNotDefined;

@EnableSilverTestEnv(context = JEETestContext.class)
public class WysiwygContentTransformerTest {

  private static final String ODT_NAME = "LibreOffice.odt";
  private static final String IMAGE_NAME = "image-test.jpg";

  private File originalOdt;
  private File originalImage;
  private List<File> filesWithResize;

  private static final String ODT_ATTACHMENT_ID = "72f56ba9-b089-40c4-b16c-255e93658259";

  @RegisterExtension
  protected SettingBundleStub urlSettings = new SettingBundleStub("org.silverpeas.wysiwyg.settings.wysiwygSettings");

  @RegisterExtension
  static SettingBundleStub mailSettings = new SettingBundleStub("org.silverpeas.mail.mail");

  @RegisterExtension
  static SettingBundleStub securitySettings =
      new SettingBundleStub("org.silverpeas.util.security");

  @TestManagedMock
  private AttachmentService attachmentService;

  @TestManagedBean
  private MailContentProcess.WysiwygCkeditorMediaLinkUrlToDataSourceScanner ckScanner;

  @TestManagedBean
  private SimpleDocumentUrlToDataSourceScanner attScanner;

  @TestManagedBean
  private SimpleDocumentUrlAccordingToHtmlSizeDirectiveTranslator attSrcTranslator;

  @TestManagedBean
  private GalleryLinkUrlDataSourceScanner4Test gallScanner;

  @TestManagedBean
  private GalleryImageUrlAccordingToHtmlSizeDirectiveTranslator4Test gallTranslator;

  @TestManagedBean
  private PermalinkRegistry permalinkRegistry;

  @SuppressWarnings("unchecked")
  @BeforeEach
  void setup() throws Exception {
    urlSettings.put("mail.mime.multipart", "relative");
    filesWithResize = new ArrayList<>();
    mailSettings.put("image.resize.min-width", "0");
    // the stub is shared by all the tests, as SecuritySettings keeps the bundle it got first
    securitySettings.removeAll();
    securitySettings.put("security.external.iframe.hosts.allowed", "www.youtube.com");
    securitySettings.put("security.external.media.hosts.allowed", "www.youtube.com");
    securitySettings.put("security.external.script.hosts.allowed", "scripts.example.org");
    originalOdt = new File(Objects.requireNonNull(getClass().getResource("/" + ODT_NAME)).getPath());
    assertThat(originalOdt.exists(), is(true));
    originalImage = new File(Objects.requireNonNull(getClass().getResource("/" + IMAGE_NAME)).getPath());
    assertThat(originalImage.exists(), is(true));
    addFileIntoContextWithWidth(100);

    // SilverpeasFile
    List<SilverpeasFileProcessor> processors = (List<SilverpeasFileProcessor>) FieldUtils
        .readDeclaredStaticField(SilverpeasFileProvider.class, "processors", true);
    processors.clear();
    SilverpeasFileProvider.addProcessor(new AttachmentUrlLinkProcessor());

    /*
    Mocking methods of attachment service instance
     */

    // searchDocumentById returns always a simple document which the PK is the one specified
    // from method parameters.
    when(attachmentService.searchDocumentById(any(SimpleDocumentPK.class), anyString()))
        .then(invocation -> {
          SimpleDocumentPK pk = (SimpleDocumentPK) invocation.getArguments()[0];
          SimpleDocument simpleDocument = mock(SimpleDocument.class);
          when(simpleDocument.getPk()).thenReturn(pk);
          if (pk.getId().contains(ODT_ATTACHMENT_ID)) {
            when(simpleDocument.getAttachmentPath()).thenReturn(originalOdt.getPath());
          } else {
            when(simpleDocument.getAttachmentPath()).thenReturn(originalImage.getPath());
          }
          return simpleDocument;
        });

    /*
    Setting the server start URL
     */
    HttpServletRequest mockHttpServletRequest = mock(HttpServletRequest.class);
    when(mockHttpServletRequest.getScheme()).thenReturn("http");
    when(mockHttpServletRequest.getServerName()).thenReturn("www.unit-test-silverpeas.org");
    when(mockHttpServletRequest.getServerPort()).thenReturn(80);
    URLUtil.setCurrentServerUrl(mockHttpServletRequest);
  }

  private void addFileIntoContextWithWidth(int width) throws IOException {
    File originalImageWithWidthResizing = new File(originalImage.getParentFile(),
        width + "x/" + IMAGE_NAME);
    filesWithResize.add(originalImageWithWidthResizing);
    FileUtils.touch(originalImageWithWidthResizing);
    assertThat(originalImageWithWidthResizing.exists(), is(true));
    File originalImageWithResizeWidthAndHeightResizing = new File(originalImage.getParentFile(),
        width + "x" + width + "/" + IMAGE_NAME);
    filesWithResize.add(originalImageWithResizeWidthAndHeightResizing);
    FileUtils.touch(originalImageWithResizeWidthAndHeightResizing);
    assertThat(originalImageWithResizeWidthAndHeightResizing.exists(), is(true));
  }

  @SuppressWarnings("unchecked")
  @AfterEach
  void destroy() throws Exception {
    filesWithResize.forEach(FileUtils::deleteQuietly);

    // SilverpeasFile
    List<SilverpeasFileProcessor> processors = (List<SilverpeasFileProcessor>) FieldUtils
        .readDeclaredStaticField(SilverpeasFileProvider.class, "processors", true);
    processors.clear();
  }

  @Test
  void toMailContent() throws Exception {
    WysiwygContentTransformer transformer = WysiwygContentTransformer
        .on(getContentOfDocumentNamed("wysiwygWithSeveralTypesOfLink.txt"));

    MailContentProcess.MailResult mailResult = transformer.toMailContent();

    assertThat(mailResult.getWysiwygContent(), is(getContentOfDocumentNamed(
        "wysiwygWithSeveralTypesOfLinkTransformedForMailSendingResultWithImageResizePreProcessing.txt")));
  }

  @Test
  void toMailContentWithMinimalWidthForImages() throws Exception {
    addFileIntoContextWithWidth(400);
    mailSettings.put("image.resize.min-width", "400");
    WysiwygContentTransformer transformer = WysiwygContentTransformer
        .on(getContentOfDocumentNamed("wysiwygWithSeveralTypesOfLink.txt"));

    MailContentProcess.MailResult mailResult = transformer.toMailContent();

    assertThat(mailResult.getWysiwygContent(), is(getContentOfDocumentNamed(
        "wysiwygWithSeveralTypesOfLinkTransformedForMailSendingResultWithImageResizePreProcessingWithImageMinimalWidth.txt")));
  }

  @Test
  void manageImageResizing() {
    WysiwygContentTransformer transformer =
        WysiwygContentTransformer.on(getContentOfDocumentNamed("wysiwygWithSeveralImages.txt"));

    String result = transformer.modifyImageUrlAccordingToHtmlSizeDirective().transform();

    assertThat(result, is(getContentOfDocumentNamed(
        "wysiwygWithSeveralImagesTransformedForImageResizingResult.txt")));
  }

  @Test
  void applyingSilverpeasLinkCss() {
    WysiwygContentTransformer transformer =
        WysiwygContentTransformer.on(getContentOfDocumentNamed("wysiwygWithSeveralTypesOfLink.txt"));

    String result = transformer.applySilverpeasLinkCssDirective().transform();

    assertThat(result, is(getContentOfDocumentNamed(
        "wysiwygWithSeveralTypesOfLinkTransformedForCssLinkApplierResult.txt")));
  }

  @Test
  void applyingSilverpeasBlankLinks() {
    WysiwygContentTransformer transformer =
        WysiwygContentTransformer.on(getContentOfDocumentNamed("wysiwygWithSeveralTypesOfLink.txt"));

    String result = transformer.applyOpenLinkOnBlankDirective().transform();

    assertThat(result, is(getContentOfDocumentNamed(
        "wysiwygWithSeveralTypesOfLinkTransformedForOpeningOnBlankPage.txt")));
  }

  @Test
  void sanitizeFromHtml() {
    WysiwygContentTransformer transformer =
        WysiwygContentTransformer.on(getContentOfDocumentNamed("wysiwygWithFullHtml.txt"));

    String result = transformer.applySanitizeDirective().transform();

    assertThat(result, is(getContentOfDocumentNamed(
        "wysiwygWithFullHtmlTransformedBySanitization.txt")));
  }

  @Test
  void sanitizeForRenderingDropsWhatCanActOnTheBrowser() {
    assertThat(sanitizedForRendering("<script>alert(1)</script><p>text</p>"), is("<p>text</p>"));
    assertThat(sanitizedForRendering("<img src=\"/silverpeas/x.png\" onerror=\"alert(1)\" />"),
        is("<img src=\"/silverpeas/x.png\" />"));
    // the event callback isn't preceded by a whitespace, which declares it all the same
    assertThat(sanitizedForRendering("<img src=\"/silverpeas/x.png\"onerror=alert(1) />"),
        is("<img src=\"/silverpeas/x.png\" />"));
    assertThat(sanitizedForRendering("<a href=\"javascript:alert(1)\">a link</a>"),
        is("<a>a link</a>"));
    // the HTML entities are decoded by the tokenizer before the scheme is looked at
    assertThat(sanitizedForRendering("<a href=\"&#106;avascript:alert(1)\">a link</a>"),
        is("<a>a link</a>"));
    // the element is dropped along with its content, but not with what follows it
    assertThat(sanitizedForRendering("<svg onload=\"alert(1)\"><circle/></svg>after"), is("after"));
    assertThat(sanitizedForRendering("<object><param name=\"a\"></object>after"), is("after"));
  }

  /**
   * The WYSIWYG editor of Silverpeas is set up to accept any content, so the rendering must not
   * apply an allow list narrower than what the users are entitled to write. In particular, the
   * media its own plugins produce and the attributes its own scripts read have to go through.
   */
  @Test
  void sanitizeForRenderingKeepsTheContentAsItIs() {
    assertThat(sanitizedForRendering(
            "<video controls><source src=\"/silverpeas/v.mp4\" type=\"video/mp4\"></video>"),
        is("<video controls=\"controls\"><source src=\"/silverpeas/v.mp4\" type=\"video/mp4\" />" +
            "</video>"));
    assertThat(sanitizedForRendering("<audio controls src=\"/silverpeas/a.mp3\"></audio>"),
        is("<audio controls=\"controls\" src=\"/silverpeas/a.mp3\"></audio>"));
    assertThat(sanitizedForRendering("<pre><code class=\"language-java\">int i;</code></pre>"),
        is("<pre><code class=\"language-java\">int i;</code></pre>"));
    assertThat(sanitizedForRendering("<figure><figcaption>a caption</figcaption></figure>"),
        is("<figure><figcaption>a caption</figcaption></figure>"));
    // the userzoom and identitycard plugins carry the user id by the rel attribute, which the
    // silverpeas-userZoom script reads back
    assertThat(sanitizedForRendering("<span class=\"userToZoom\" rel=\"42\">John</span>"),
        is("<span class=\"userToZoom\" rel=\"42\">John</span>"));
    assertThat(sanitizedForRendering("<p data-sp-id=\"7\" style=\"color:red\">text</p>"),
        is("<p data-sp-id=\"7\" style=\"color:red\">text</p>"));
    assertThat(
        sanitizedForRendering("<a href=\"https://www.silverpeas.org\" target=\"_blank\">a link</a>"),
        is("<a href=\"https://www.silverpeas.org\" target=\"_blank\">a link</a>"));
  }

  /**
   * The media obey the very rule applied to the iframes: those Silverpeas hosts itself are always
   * allowed, the external ones have to be declared. An inlined image is carried by the content
   * itself and is therefore kept.
   */
  @Test
  void sanitizeForRenderingKeepsOnlyTheMediaReferringAnAllowedSource() {
    assertThat(sanitizedForRendering("<img src=\"/silverpeas/x.png\" />"),
        is("<img src=\"/silverpeas/x.png\" />"));
    assertThat(sanitizedForRendering("<img src=\"/weblib/images/logo.png\" />"),
        is("<img src=\"/weblib/images/logo.png\" />"));
    assertThat(sanitizedForRendering("<img src=\"https://www.unallowed.org/x.png\" />"), is(""));
    assertThat(sanitizedForRendering("<img src=\"https://www.youtube.com/x.png\" />"),
        is("<img src=\"https://www.youtube.com/x.png\" />"));
    // the renderer escapes the equal signs of the attribute values, which the browsers decode back
    assertThat(sanitizedForRendering("<img src=\"data:image/png;base64,iVBORw0KGgo=\" />"),
        is("<img src=\"data:image/png;base64,iVBORw0KGgo&#61;\" />"));
    assertThat(sanitizedForRendering("<img src=\"data:text/html;base64,PHNjcmlwdD4=\" />"), is(""));
    assertThat(sanitizedForRendering(
            "<video src=\"https://www.unallowed.org/v.mp4\">a fallback</video>"), is(""));
    // the poster of a video is an image, only the attribute is dropped
    assertThat(sanitizedForRendering(
            "<video src=\"/silverpeas/v.mp4\" poster=\"https://www.unallowed.org/p.png\"></video>"),
        is("<video src=\"/silverpeas/v.mp4\"></video>"));
  }

  /**
   * The name of an attached file is commonly made of characters forbidden by the URI syntax,
   * whitespaces for example, that the browsers accept all the same by encoding them. Such a media
   * is as legitimate as another one hosted by Silverpeas and has to be kept as it is.
   */
  @Test
  void sanitizeForRenderingKeepsTheMediaWhoseSourceHasCharactersTheBrowsersEncode() {
    final String image = "<img src=\"/silverpeas/attached_file/componentId/kmelia1/attachmentId/" +
        "2/lang/fr/name/my image (1).png\" alt=\"\" />";
    assertThat(sanitizedForRendering(image), is(image));
    final String video = "<video src=\"/silverpeas/v 1.mp4\" poster=\"/silverpeas/p 1.png\"></video>";
    assertThat(sanitizedForRendering(video), is(video));
    assertThat(sanitizedForRendering("<img src=\"https://www.unallowed.org/my image.png\" />"),
        is(""));
    assertThat(sanitizedForRendering("<img src=\"/silverpeas/../other/my image.png\" />"), is(""));
  }

  /**
   * Whereas the default sanitization, aimed at the contents extracted out of Silverpeas, keeps
   * strictly the safe content.
   */
  @Test
  void defaultSanitizeDropsThePresentationAttributes() {
    String result = WysiwygContentTransformer.on("<div class=\"aClass\" id=\"anId\">text</div>")
        .applySanitizeDirective()
        .transform();
    assertThat(result, is("<div>text</div>"));
  }

  /**
   * The rendering keeps the iframes Silverpeas accepts at the very moment a content embedding them
   * is submitted, so that sanitizing a content doesn't drop what has been legitimately stored.
   */
  @Test
  void sanitizeForRenderingKeepsOnlyTheIFramesReferringAnAllowedSource() {
    assertThat(sanitizedForRendering("<iframe src=\"https://www.youtube.com/embed/xyz\"></iframe>"),
        is("<iframe src=\"https://www.youtube.com/embed/xyz\"></iframe>"));
    assertThat(sanitizedForRendering("<iframe src=\"/silverpeas/Rkmelia/kmelia1/Main\"></iframe>"),
        is("<iframe src=\"/silverpeas/Rkmelia/kmelia1/Main\"></iframe>"));
    assertThat(sanitizedForRendering("<iframe src=\"https://www.evil.org/\"></iframe>"), is(""));
    assertThat(sanitizedForRendering("<iframe src=\"http://www.youtube.com/embed/xyz\"></iframe>"),
        is(""));
    assertThat(sanitizedForRendering("<iframe src=\"/other/app\"></iframe>"), is(""));
    assertThat(sanitizedForRendering("<iframe src=\"/silverpeas/../other/app\"></iframe>"), is(""));
    assertThat(sanitizedForRendering("<iframe src=\"javascript:alert(1)\"></iframe>"), is(""));
    assertThat(sanitizedForRendering("<iframe></iframe>"), is(""));
    assertThat(
        sanitizedForRendering("<iframe srcdoc=\"&lt;script&gt;alert(1)&lt;/script&gt;\"></iframe>"),
        is(""));
  }

  /**
   * The rendering keeps the scripts Silverpeas accepts at the very moment a content referring them
   * is submitted: those loading their code from the platform itself or from an allowed host. Such
   * a script has no code by itself to carry.
   */
  @Test
  void sanitizeForRenderingKeepsOnlyTheScriptsReferringAnAllowedSource() {
    assertThat(sanitizedForRendering("<p>text</p><script src=\"/weblib/custom.js\"></script>"),
        is("<p>text</p><script src=\"/weblib/custom.js\"></script>"));
    assertThat(sanitizedForRendering(
            "<script type=\"text/javascript\" src=\"/silverpeas/js/custom.js\" defer></script>after"),
        is("<script type=\"text/javascript\" src=\"/silverpeas/js/custom.js\" defer=\"defer\">" +
            "</script>after"));
    assertThat(
        sanitizedForRendering("<script src=\"https://scripts.example.org/api.js\"></script>"),
        is("<script src=\"https://scripts.example.org/api.js\"></script>"));
    assertThat(sanitizedForRendering("<script src=\"/weblib/custom.js\">alert(1)</script>after"),
        is("<script src=\"/weblib/custom.js\"></script>after"));
    assertThat(
        sanitizedForRendering("<script src=\"/weblib/custom.js\" onload=\"alert(1)\"></script>"),
        is("<script src=\"/weblib/custom.js\"></script>"));
    assertThat(sanitizedForRendering("<script>alert(1)</script>after"), is("after"));
    assertThat(sanitizedForRendering("<script src=\"/other/evil.js\"></script>after"),
        is("after"));
    assertThat(sanitizedForRendering("<script src=\"/weblib/../other/evil.js\"></script>after"),
        is("after"));
    assertThat(
        sanitizedForRendering("<script src=\"/weblib/&#46;&#46;/other/evil.js\"></script>after"),
        is("after"));
    assertThat(
        sanitizedForRendering("<script src=\"https&colon;//www.evil.org/evil.js\"></script>after"),
        is("after"));
    assertThat(
        sanitizedForRendering("<script src=\"http://scripts.example.org/api.js\"></script>after"),
        is("after"));
    // the hosts allowed for the iframes and the media aren't for the scripts
    assertThat(
        sanitizedForRendering("<script src=\"https://www.youtube.com/api.js\"></script>after"),
        is("after"));
  }

  /**
   * The files attached to the contributions are uploaded by the users: a script loading its code
   * from one of them is kept only once it is explicitly allowed.
   */
  @Test
  void sanitizeForRenderingKeepsTheScriptsLoadedFromAnAttachedFileOnlyOnceExplicitlyEnabled() {
    final String attachedFile =
        "/silverpeas/attached_file/componentId/kmelia1/attachmentId/7088b9d6/lang/fr/name/";
    final String script = "<script src=\"" + attachedFile + "custom.js\"></script>";
    assertThat(sanitizedForRendering(script + "after"), is("after"));
    assertThat(sanitizedForRendering("<script src=\"/silverpeas/File/7088b9d6\"></script>after"),
        is("after"));

    securitySettings.put("security.script.attachments.allowed", "");
    assertThat(sanitizedForRendering(script + "after"), is("after"));

    securitySettings.put("security.script.attachments.allowed", "false");
    assertThat(sanitizedForRendering(script + "after"), is("after"));

    securitySettings.put("security.script.attachments.allowed", "true");
    assertThat(sanitizedForRendering(script + "after"), is(script + "after"));
  }

  /**
   * The rendering keeps the stylesheets loaded from an allowed source, as the image galleries
   * proposed by the templates of the WYSIWYG editor do. The rule on their source is the one of the
   * scripts.
   */
  @Test
  void sanitizeForRenderingKeepsOnlyTheStylesheetsReferringAnAllowedSource() {
    assertThat(sanitizedForRendering(
            "<link href=\"/silverpeas/wysiwyg/jsp/gallery/css/gallery.css\" rel=\"stylesheet\">" +
                "<ul class=\"sp-gallery-Patchwork\"><li>image</li></ul>"),
        is("<link href=\"/silverpeas/wysiwyg/jsp/gallery/css/gallery.css\" rel=\"stylesheet\" />" +
            "<ul class=\"sp-gallery-Patchwork\"><li>image</li></ul>"));
    assertThat(sanitizedForRendering("<link rel=\"StyleSheet\" href=\"/weblib/custom.css\">after"),
        is("<link rel=\"StyleSheet\" href=\"/weblib/custom.css\" />after"));
    assertThat(sanitizedForRendering(
            "<link rel=\"alternate stylesheet\" href=\"https://scripts.example.org/a.css\">"),
        is("<link rel=\"alternate stylesheet\" href=\"https://scripts.example.org/a.css\" />"));
    assertThat(sanitizedForRendering(
            "<link rel=\"stylesheet\" href=\"/weblib/custom.css\" onload=\"alert(1)\">"),
        is("<link rel=\"stylesheet\" href=\"/weblib/custom.css\" />"));
    assertThat(sanitizedForRendering("<link rel=\"stylesheet\" href=\"/other/evil.css\">after"),
        is("after"));
    assertThat(
        sanitizedForRendering("<link rel=\"stylesheet\" href=\"/weblib/../other/evil.css\">after"),
        is("after"));
    assertThat(
        sanitizedForRendering("<link rel=\"stylesheet\" href=\"https://www.evil.org/a.css\">after"),
        is("after"));
    assertThat(sanitizedForRendering(
            "<link rel=\"stylesheet\" href=\"http://scripts.example.org/a.css\">after"),
        is("after"));
    assertThat(sanitizedForRendering(
            "<link rel=\"stylesheet\" href=\"data:text/css,p{color:red}\">after"),
        is("after"));
    assertThat(sanitizedForRendering("<link rel=\"stylesheet\">after"), is("after"));
  }

  /**
   * The other links are always dropped, even when they refer an allowed source: they aren't
   * meant to be within a content and some of them load resources or run code.
   */
  @Test
  void sanitizeForRenderingDropsTheLinksOtherThanStylesheets() {
    assertThat(sanitizedForRendering("<link href=\"/weblib/custom.css\">after"), is("after"));
    assertThat(sanitizedForRendering(
            "<link rel=\"preload\" as=\"script\" href=\"/weblib/custom.js\">after"),
        is("after"));
    assertThat(sanitizedForRendering("<link rel=\"import\" href=\"/weblib/page.html\">after"),
        is("after"));
    assertThat(sanitizedForRendering("<link rel=\"icon\" href=\"/weblib/favicon.ico\">after"),
        is("after"));
    assertThat(sanitizedForRendering("<link rel=\"stylesheets\" href=\"/weblib/custom.css\">after"),
        is("after"));
  }

  /**
   * A stylesheet loaded from a file attached to a contribution is uploaded by the users as are the
   * scripts: it is kept only once the scripts from the attached files are explicitly allowed.
   */
  @Test
  void sanitizeForRenderingKeepsTheStylesheetsLoadedFromAnAttachedFileOnlyOnceExplicitlyEnabled() {
    final String stylesheet = "<link rel=\"stylesheet\" href=\"" +
        "/silverpeas/attached_file/componentId/kmelia1/attachmentId/7088b9d6/lang/fr/name/" +
        "custom.css\" />";
    assertThat(sanitizedForRendering(stylesheet + "after"), is("after"));

    securitySettings.put("security.script.attachments.allowed", "true");
    assertThat(sanitizedForRendering(stylesheet + "after"), is(stylesheet + "after"));
  }

  /**
   * Whereas an attached file is always kept as the source of an image and of an iframe, by which
   * the PDF documents are commonly embedded within the contents: the document an iframe embeds is
   * served by Silverpeas along with a content security policy forbidding it any script.
   */
  @Test
  void sanitizeForRenderingKeepsTheImagesAndTheIFramesReferringAnAttachedFile() {
    final String attachedFile =
        "/silverpeas/attached_file/componentId/kmelia1/attachmentId/7088b9d6/lang/fr/name/";
    final String image = "<img src=\"" + attachedFile + "image.png\" />";
    final String iframe = "<iframe src=\"" + attachedFile + "document.pdf\"></iframe>";
    assertThat(sanitizedForRendering(image + iframe), is(image + iframe));
    assertThat(sanitizedForRendering("<iframe src=\"/silverpeas/File/7088b9d6\"></iframe>"),
        is("<iframe src=\"/silverpeas/File/7088b9d6\"></iframe>"));
  }

  private String sanitizedForRendering(final String content) {
    return WysiwygContentTransformer.on(content).applySanitizeForRenderingDirective().transform();
  }

  @Test
  void sanitizeFromSimpleText() {
    WysiwygContentTransformer transformer = WysiwygContentTransformer.on("Silverpeas's < simple\nText\t or > toto");

    String result = transformer.applySanitizeDirective().transform();

    assertThat(result, is("Silverpeas&#39;s &lt; simple\nText\t or &gt; toto"));
  }

  @Test
  void applyingMailLinkCss() {
    WysiwygContentTransformer transformer =
        WysiwygContentTransformer.on(getContentOfDocumentNamed("wysiwygWithSeveralTypesOfLink.txt"));

    String result = transformer.applyMailLinkCssDirective().transform();

    assertThat(result, is(getContentOfDocumentNamed(
        "wysiwygWithSeveralTypesOfLinkTransformedForMailCssLinkResult.txt")));
  }

  /*
  TOOL METHODS
   */

  private static synchronized String getContentOfDocumentNamed(final String name) {
    try {
      return FileUtil.readFileToString(Objects.requireNonNull(getDocumentNamed(name)));
    } catch (IOException e) {
      return null;
    }
  }

  private static synchronized File getDocumentNamed(final String name) {
    final URL documentLocation = WysiwygContentTransformerTest.class.getResource(name);
    try {
      return new File(Objects.requireNonNull(documentLocation).toURI());
    } catch (URISyntaxException e) {
      return null;
    }
  }

  @Bean
  @Singleton
  public static class GalleryLinkUrlDataSourceScanner4Test implements LinkUrlDataSourceScanner {

    private static final Pattern GALLERY_CONTENT_LINK_PATTERN = Pattern.compile("(?i)=\"([^\"]*/GalleryInWysiwyg/[^\"]+)");

    @Override
    public List<LinkUrlDataSource> scanHtml(final String htmlContent) {
      final List<LinkUrlDataSource> result = new ArrayList<>();
      from(htmlContent).withDirectives(singletonList(regexp(GALLERY_CONTENT_LINK_PATTERN, 1))).extract().forEach(l -> {
        final File imageFile = mock(File.class);
        when(imageFile.exists()).thenReturn(true);
        when(imageFile.getPath()).thenReturn("image.jpg");
        result.add(new LinkUrlDataSource(l, () -> new FileDataSource(imageFile)));
      });
      return result;
    }
  }

  @Bean
  @Singleton
  public static class GalleryImageUrlAccordingToHtmlSizeDirectiveTranslator4Test
      implements ImageUrlAccordingToHtmlSizeDirective.SrcTranslator {

    @Override
    public boolean isCompliantUrl(final String url) {
      return defaultStringIfNotDefined(url).contains("/GalleryInWysiwyg/");
    }

    @Override
    public String translateUrl(final String url, final String width, final String height) {
      return url + "&amp;Size=TEST";
    }
  }
}