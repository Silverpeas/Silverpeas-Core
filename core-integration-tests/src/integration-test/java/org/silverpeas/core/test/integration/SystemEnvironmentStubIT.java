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

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.kernel.util.SystemWrapper;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;

/**
 * Integration tests on the setting of the environment for one test by
 * {@link SystemEnvironmentStub}. The tests are ordered: a test changing the environment is
 * followed by a test checking the environment is restored.
 *
 * @author mmoquillon
 */
@IntegrationTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SystemEnvironmentStubIT {

  private static final String SILVERPEAS_HOME = "SILVERPEAS_HOME";
  private static final String VARIABLE = "SILVERPEAS_IT_VARIABLE";
  private static final String PROPERTY = "silverpeas.it.property";

  @RegisterExtension
  final SystemEnvironmentStub environment = new SystemEnvironmentStub();

  @Test
  @Order(1)
  void theHomeOfSilverpeasIsTheDirectoryOfTheTestResources() {
    assertThat(getVariable(SILVERPEAS_HOME), is(testResources()));
  }

  @Test
  @Order(2)
  void theEnvironmentCanBeChangedForATest() {
    String buildDirectory = MavenBuild.getBuildDirectory().toString();
    environment.setVariable(SILVERPEAS_HOME, buildDirectory)
        .setVariable(VARIABLE, "on")
        .setProperty(PROPERTY, "on");

    assertThat(getVariable(SILVERPEAS_HOME), is(buildDirectory));
    assertThat(getVariable(VARIABLE), is("on"));
    assertThat(System.getProperty(PROPERTY), is("on"));
  }

  @Test
  @Order(3)
  void theEnvironmentIsRestoredAfterTheTest() {
    assertThat(getVariable(SILVERPEAS_HOME), is(testResources()));
    assertThat(getVariable(VARIABLE), is(nullValue()));
    assertThat(System.getProperty(PROPERTY), is(nullValue()));
  }

  private static String getVariable(String name) {
    return SystemWrapper.getInstance().getenv(name);
  }

  private static String testResources() {
    return MavenBuild.getTestResourcesDirectory().toString();
  }
}
