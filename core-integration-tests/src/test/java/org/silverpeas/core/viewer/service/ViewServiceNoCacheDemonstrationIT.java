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

import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.viewer.model.DocumentView;

import java.io.File;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.silverpeas.core.test.util.TestRuntime.awaitUntil;

/**
 * Demonstrates the viewer without its cache: a document viewed twice is converted twice, each
 * view having its own generated files. The demonstration relies on the generated files and not
 * on the conversion durations, which depend on the load of the machine and on the conversion
 * tools, started once for all the tests.
 */
class ViewServiceNoCacheDemonstrationIT extends AbstractViewerIT {

  @Inject
  private ViewService viewService;

  @BeforeEach
  void setup() throws Exception {
    setViewerSettings("org.silverpeas.viewer.test.viewer_without_cache");
  }

  @Test
  void demonstrateNoCache() {
    if (canPerformViewConversionTest()) {
      SimpleDocument document = getSimpleDocumentNamed("file.odt");
      DocumentView firstView = viewService.getDocumentView(ViewerContext.from(document));
      assertDocumentView(firstView, 1);

      // the files generated again are then more recent
      awaitUntil(1001, TimeUnit.MILLISECONDS);
      DocumentView secondView = viewService.getDocumentView(ViewerContext.from(document));
      assertDocumentView(secondView, 2);

      File firstFile = firstView.getPhysicalFile();
      File secondFile = secondView.getPhysicalFile();
      assertThat(secondView, not(sameInstance(firstView)));
      assertThat(secondFile.getParentFile().getName(),
          not(is(firstFile.getParentFile().getName())));
      assertThat(secondFile.getParentFile().lastModified(),
          greaterThan(firstFile.getParentFile().lastModified()));
      assertThat(secondFile.lastModified(), greaterThan(firstFile.lastModified()));
    }
  }

  private void assertDocumentView(DocumentView view, final int nbAttemptedFiles) {
    assertThat(view, notNullValue());
    assertThat(getTemporaryPath().listFiles(), arrayWithSize(nbAttemptedFiles));
    assertThat(view.getPhysicalFile().getParentFile().listFiles(), arrayWithSize(1));
    assertThat(view.getPhysicalFile().getName(), endsWith("file.swf"));
    assertThat(view.getWidth(), is("595"));
    assertThat(view.getHeight(), is("842"));
  }
}
