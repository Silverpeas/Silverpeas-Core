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
package org.silverpeas.core.test.integration;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import org.silverpeas.core.admin.component.PersonalComponentRegistry;
import org.silverpeas.core.admin.component.WAComponentRegistry;
import org.silverpeas.core.initialization.Initialization;
import org.silverpeas.core.initialization.SilverpeasServiceInitialization;
import org.silverpeas.core.process.annotation.AbstractDummyHandledFileConverter;
import org.silverpeas.core.subscription.service.AbstractResourceSubscriptionService;
import org.silverpeas.core.webapi.viewer.RegisteredResourceViewProvider;

import java.util.function.Predicate;

/**
 * Runs, at the deployment of the test suite, the initializations of Silverpeas the tests need, as
 * Silverpeas does at its start in production. Not all of them are run: most of the others
 * schedule background jobs that would change the data under the tests.
 * <ul>
 *   <li>the registries of the applications and of the personal components, loaded from the
 *   descriptors in {@code SILVERPEAS_HOME/xmlcomponents};</li>
 *   <li>the subscription services, by which the subscribers to a resource are found;</li>
 *   <li>the providers of the resources to view, by which the viewer web services find the
 *   documents to view;</li>
 *   <li>the converters of the documents into the dummy files with which the creation, the copy
 *   or the move of attachments is simulated before being done.</li>
 * </ul>
 *
 * @author mmoquillon
 */
public class SilverpeasInitializations implements ServletContextListener {

  private static final Predicate<Initialization> REQUIRED_BY_TESTS =
      i -> i instanceof WAComponentRegistry || i instanceof PersonalComponentRegistry ||
          i instanceof AbstractResourceSubscriptionService ||
          i instanceof RegisteredResourceViewProvider ||
          i instanceof AbstractDummyHandledFileConverter;

  @Override
  public void contextInitialized(ServletContextEvent event) {
    SilverpeasServiceInitialization.start(REQUIRED_BY_TESTS);
  }

  @Override
  public void contextDestroyed(ServletContextEvent event) {
    SilverpeasServiceInitialization.stop(REQUIRED_BY_TESTS);
  }
}
