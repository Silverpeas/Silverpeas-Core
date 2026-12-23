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
package org.silverpeas.core.test.integration.data;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;
import org.silverpeas.core.test.integration.TestExecution;

import java.util.Optional;

/**
 * JUnit extension managing the data of the integration tests. Within the container:
 * <ul>
 *   <li>the common data set is loaded once, before the first test of the deployment, then the
 *   schedulers are started and the content repositories are emptied;</li>
 *   <li>the data sets of a test annotated with {@link ModifiesData} are loaded before it, and the
 *   state of Silverpeas is restored after it: the scheduled jobs are removed, the common data set
 *   is reloaded, the content repositories are emptied and the caches are cleared.</li>
 * </ul>
 * The extension does nothing on the client side, where the tests are only relayed to the
 * container.
 *
 * @author mmoquillon
 */
public class TestDataExtension implements BeforeEachCallback, AfterEachCallback {

  @Override
  public void beforeEach(ExtensionContext context) {
    if (TestExecution.isInContainer(context)) {
      if (TestDatabase.loadCommonDataSetIfNeeded()) {
        Schedulers.start();
        ContentRepositories.clear();
        SilverpeasCaches.clear();
      }
      getDataModification(context).ifPresent(m -> {
        if (m.emptyDatabase()) {
          TestDatabase.empty();
        }
        TestDatabase.load(context.getRequiredTestClass(), m.value());
        // the data set can change data the caches got from the common data set
        SilverpeasCaches.clear();
      });
    }
  }

  @Override
  public void afterEach(ExtensionContext context) {
    if (TestExecution.isInContainer(context)) {
      Database.closeConnections();
    }
    if (TestExecution.isInContainer(context) && getDataModification(context).isPresent()) {
      Schedulers.clear();
      TestDatabase.restoreCommonDataSet();
      ContentRepositories.clear();
      SilverpeasCaches.clear();
    }
  }

  private static Optional<ModifiesData> getDataModification(ExtensionContext context) {
    return AnnotationSupport.findAnnotation(context.getRequiredTestMethod(), ModifiesData.class)
        .or(() -> AnnotationSupport.findAnnotation(context.getRequiredTestClass(),
            ModifiesData.class));
  }
}
