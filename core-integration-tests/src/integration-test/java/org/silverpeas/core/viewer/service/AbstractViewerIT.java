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
package org.silverpeas.core.viewer.service;

import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.reflect.FieldUtils;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.silverpeas.core.contribution.attachment.model.SimpleAttachment;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.io.media.image.option.DimensionOption;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.MavenBuild;
import org.silverpeas.core.util.Charsets;
import org.silverpeas.core.util.ImageUtil;
import org.silverpeas.core.util.file.FileRepositoryManager;
import org.silverpeas.core.viewer.model.Preview;
import org.silverpeas.core.viewer.model.ViewerSettings;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;

import java.io.File;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.silverpeas.core.test.util.TestRuntime.awaitUntil;

/**
 * Base class of the integration tests on the viewer. The tools used by the viewer to convert the
 * documents are initialized once for the whole suite (see
 * {@link org.silverpeas.core.test.office.DocumentToolsInitializationListener}). Before each test,
 * the temporary directory is emptied and the viewer is set up with the settings of the tests
 * ({@code org.silverpeas.viewer.test.viewer}, or another one given by
 * {@link #setViewerSettings(String)}); after each test, the temporary directory is emptied again
 * and the viewer gets back its settings.
 * @author Yohann Chastagnier
 */
@IntegrationTest
public abstract class AbstractViewerIT {

  public static final String CONVERSION_DURATION_FILE_NAME = "CONVERSION_DURATION";
  public static final String DOCUMENT_VIEW_FILE_NAME = "DOCUMENT_VIEW";

  private static final String DOC_ID = "doc-id";
  private static final String DOC_TYPE = "doc-type";
  private static final String LANG = "fr";
  private static final String VIEWER_SETTINGS_FIELD = "settings";

  static final DimensionOption IMG_PORTRAIT = DimensionOption.widthAndHeight(595, 842);
  static final DimensionOption IMG_LANDSCAPE = DimensionOption.widthAndHeight(612, 792);

  private SettingBundle originalViewerSettings;

  @BeforeEach
  void prepareTheViewer() throws Exception {
    originalViewerSettings =
        (SettingBundle) FieldUtils.readStaticField(ViewerSettings.class, VIEWER_SETTINGS_FIELD,
            true);
    setViewerSettings("org.silverpeas.viewer.test.viewer");
    clearTemporaryPath();
    assertThat(getTemporaryPath().mkdirs(), is(true));
  }

  @AfterEach
  void restoreTheViewer() throws Exception {
    clearTemporaryPath();
    getTemporaryPath().mkdirs();
    FieldUtils.writeStaticField(ViewerSettings.class, VIEWER_SETTINGS_FIELD,
        originalViewerSettings, true);
  }

  protected static File getTemporaryPath() {
    return new File(FileRepositoryManager.getTemporaryPath());
  }

  void setViewerSettings(final String viewerSettings) throws IllegalAccessException {
    SettingBundle settings = ResourceLocator.getSettingBundle(viewerSettings);
    FieldUtils.writeStaticField(ViewerSettings.class, VIEWER_SETTINGS_FIELD, settings, true);
  }

  protected void clearTemporaryPath() {
    FileUtils.deleteQuietly(getTemporaryPath());
    awaitUntil(250, TimeUnit.MILLISECONDS);
  }

  File getDocumentNamed(final String name) {
    return MavenBuild.getTestResourcesDirectory()
        .resolve("org/silverpeas/core/viewer")
        .resolve(name)
        .toFile();
  }

  protected SimpleDocument getSimpleDocumentNamed(final String name) {
    final File document = getDocumentNamed(name);
    SimpleAttachment attachment = SimpleAttachment.builder("fr")
        .setFilename(name)
        .setTitle("title")
        .setDescription("description")
        .setSize(document.length())
        .setContentType("contentType")
        .setCreationData("me", new Date())
        .build();
    return new SimpleDocument(new SimpleDocumentPK("simple_doc_UUID_" + name, "instanceId"),
        "foreignId", 0, false, attachment) {
      private static final long serialVersionUID = 4437882040649114634L;

      @Override
      public String getAttachmentPath() {
        return document.getPath();
      }
    };
  }

  boolean canPerformViewConversionTest() {
    if (SwfToolManager.get().isActivated()) {
      return true;
    }
    Logger.getAnonymousLogger().severe("SwfTools are not available, test is skipped.");
    Logger.getAnonymousLogger().severe("Please install pdf2swf and swfrender tools.");
    return false;
  }

  void saveInTemporaryPath(String simpleFileName, String value) throws Exception {
    FileUtils.writeStringToFile(new File(getTemporaryPath(), simpleFileName), value,
        Charsets.UTF_8);
  }

  String readAndRemoveFromTemporaryPath(String simpleFileName) throws Exception {
    File fileToReadAndRemove = new File(getTemporaryPath(), simpleFileName);
    try {
      return FileUtils.readFileToString(fileToReadAndRemove, Charsets.UTF_8);
    } finally {
      FileUtils.deleteQuietly(fileToReadAndRemove);
    }
  }

  @SuppressWarnings("SameParameterValue")
  Long readAndRemoveFromTemporaryPathAsLong(String simpleFileName) throws Exception {
    return Long.valueOf(readAndRemoveFromTemporaryPath(simpleFileName));
  }

  ViewerContext createViewerContext(final String originalFileName, final File originalSourceFile) {
    return new ViewerContext(DOC_ID, DOC_TYPE, originalFileName, originalSourceFile, LANG);
  }

  void assertPreviewDimensions(final Preview preview, final DimensionOption... dimensions) {
    final List<Integer> widths = Stream.of(dimensions).map(DimensionOption::getWidth).toList();
    final List<Integer> heights = Stream.of(dimensions).map(DimensionOption::getHeight).toList();
    assertThat(widths.stream()
        .anyMatch(w -> Matchers.closeTo(w, 1.0).matches(asDouble(preview.getWidth()))), is(true));
    assertThat(heights.stream()
        .anyMatch(h -> Matchers.closeTo(h, 1.0).matches(asDouble(preview.getHeight()))), is(true));
    final String[] previewSize = ImageUtil.getWidthAndHeight(preview.getPhysicalFile());
    assertThat(
        widths.stream().anyMatch(w -> Matchers.closeTo(w, 1.0).matches(asDouble(previewSize[0]))),
        is(true));
    assertThat(
        heights.stream().anyMatch(h -> Matchers.closeTo(h, 1.0).matches(asDouble(previewSize[1]))),
        is(true));
  }

  private static double asDouble(final String nb) {
    return Double.parseDouble(nb);
  }
}
