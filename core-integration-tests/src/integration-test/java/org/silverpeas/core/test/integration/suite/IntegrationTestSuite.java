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
package org.silverpeas.core.test.integration.suite;

import org.jboss.arquillian.container.test.api.Deployment;
import org.jboss.shrinkwrap.api.spec.WebArchive;

/**
 * The suite of the integration tests of Silverpeas Core. It defines the single archive deployed
 * in WildFly for all the integration tests.
 *
 * @author mmoquillon
 * @see SuiteDeploymentController
 */
public final class IntegrationTestSuite {

  private IntegrationTestSuite() {
  }

  /**
   * Creates the archive deployed for all the integration tests. It is called once, at the start of
   * the suite.
   *
   * @return the web archive with the code under test, its dependencies and all the integration
   * tests.
   */
  @Deployment
  public static WebArchive createSuiteArchive() {
    return SuiteArchiveBuilder.fromMavenBuild().build();
  }
}
