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
package org.silverpeas.core.test.jcr;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.cache.service.CacheAccessorProvider;
import org.silverpeas.core.contribution.attachment.process.SimpleDocumentDummyHandledFileConverter;
import org.silverpeas.core.contribution.attachment.repository.JcrContext;
import org.silverpeas.core.contribution.attachment.util.AttachmentSettings;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.kernel.test.extension.SettingBundleStub;

/**
 * Base class of the integration tests on the documents stored in the JCR repository. The content
 * of the repository and the files of the documents are deleted after each test.
 *
 * @author Yohann Chastagnier
 */
@IntegrationTest
@ModifiesData(value = "/org/silverpeas/core/admin/test-spaces_and_components-dataset.sql",
    emptyDatabase = true)
public abstract class JcrIntegrationIT {

  protected SettingBundleStub attachmentSettings;

  @RegisterExtension
  final JcrContext jcrContext = new JcrContext();

  public JcrContext getJcr() {
    return jcrContext;
  }

  @BeforeEach
  void setup() throws Exception {
    CacheAccessorProvider.getThreadCacheAccessor().getCache().clear();
    ServiceProvider.getService(SimpleDocumentDummyHandledFileConverter.class).init();
    // created in the container: the settings of the attachments require CDI
    attachmentSettings = new SettingBundleStub(AttachmentSettings.class, "settings");
    attachmentSettings.beforeEach(null);
  }

  @AfterEach
  void restoreAttachmentSettings() throws Exception {
    attachmentSettings.afterEach(null);
  }
}
