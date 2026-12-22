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

import org.jboss.arquillian.junit5.ArquillianExtension;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;

import java.util.Optional;

/**
 * JUnit extension managing the data of the integration tests. Within the container:
 * <ul>
 *   <li>the common data set is loaded once, before the first test of the deployment;</li>
 *   <li>the data sets of a test annotated with {@link ModifiesData} are loaded before it, and the
 *   state of Silverpeas is restored after it.</li>
 * </ul>
 * The extension does nothing on the client side, where the tests are only relayed to the
 * container.
 *
 * @author mmoquillon
 */
public class TestDataExtension implements BeforeEachCallback, AfterEachCallback {

  @Override
  public void beforeEach(ExtensionContext context) {
    if (isRunInContainer(context)) {
      if (TestDatabase.loadCommonDataSetIfNeeded()) {
        SilverpeasCaches.clear();
      }
      getDataModification(context).ifPresent(m ->
          TestDatabase.load(context.getRequiredTestClass(), m.value()));
    }
  }

  @Override
  public void afterEach(ExtensionContext context) {
    if (isRunInContainer(context) && getDataModification(context).isPresent()) {
      TestDatabase.restoreCommonDataSet();
      SilverpeasCaches.clear();
    }
  }

  private static boolean isRunInContainer(ExtensionContext context) {
    return context.getConfigurationParameter(ArquillianExtension.RUNNING_INSIDE_ARQUILLIAN)
        .map(Boolean::parseBoolean)
        .orElse(false);
  }

  private static Optional<ModifiesData> getDataModification(ExtensionContext context) {
    return AnnotationSupport.findAnnotation(context.getRequiredTestMethod(), ModifiesData.class)
        .or(() -> AnnotationSupport.findAnnotation(context.getRequiredTestClass(),
            ModifiesData.class));
  }
}
