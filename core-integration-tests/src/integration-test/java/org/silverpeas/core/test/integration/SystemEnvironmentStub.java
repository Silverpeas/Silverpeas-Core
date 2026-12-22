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

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.silverpeas.kernel.util.SystemWrapper;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * JUnit extension setting environment variables and system properties for a test only: their
 * previous values are restored after the test. As the environment of Silverpeas is shared by all
 * the tests of the deployment, a test has to set it through this extension rather than directly.
 * It is registered as a field of the test class:
 * <pre>{@code
 *   @RegisterExtension
 *   final SystemEnvironmentStub environment = new SystemEnvironmentStub()
 *       .setVariable("SILVERPEAS_HOME", MavenBuild.getBuildDirectory().toString());
 * }</pre>
 * The environment variables are those got through the {@link SystemWrapper} of Silverpeas. A
 * variable or a property set during the test is also restored after it. The environment is changed
 * only for the tests running within the container.
 *
 * @author mmoquillon
 */
public class SystemEnvironmentStub implements BeforeEachCallback, AfterEachCallback {

  private final Map<String, String> variables = new LinkedHashMap<>();
  private final Map<String, String> properties = new LinkedHashMap<>();
  private final Map<String, Optional<String>> previousVariables = new HashMap<>();
  private final Map<String, Optional<String>> previousProperties = new HashMap<>();
  private boolean active = false;

  /**
   * Sets the specified environment variable for the test.
   *
   * @param name the name of the variable.
   * @param value its value during the test.
   * @return itself.
   */
  public SystemEnvironmentStub setVariable(String name, String value) {
    variables.put(name, value);
    if (active) {
      applyVariable(name, value);
    }
    return this;
  }

  /**
   * Sets the specified system property for the test.
   *
   * @param name the name of the property.
   * @param value its value during the test.
   * @return itself.
   */
  public SystemEnvironmentStub setProperty(String name, String value) {
    properties.put(name, value);
    if (active) {
      applyProperty(name, value);
    }
    return this;
  }

  @Override
  public void beforeEach(ExtensionContext context) {
    if (TestExecution.isInContainer(context)) {
      active = true;
      variables.forEach(this::applyVariable);
      properties.forEach(this::applyProperty);
    }
  }

  @Override
  public void afterEach(ExtensionContext context) {
    if (active) {
      Map<String, String> environment = SystemWrapper.getInstance().getenv();
      previousVariables.forEach((name, value) ->
          value.ifPresentOrElse(v -> environment.put(name, v), () -> environment.remove(name)));
      previousProperties.forEach((name, value) ->
          value.ifPresentOrElse(v -> System.setProperty(name, v),
              () -> System.clearProperty(name)));
      previousVariables.clear();
      previousProperties.clear();
      active = false;
    }
  }

  private void applyVariable(String name, String value) {
    Map<String, String> environment = SystemWrapper.getInstance().getenv();
    previousVariables.putIfAbsent(name, Optional.ofNullable(environment.get(name)));
    environment.put(name, value);
  }

  private void applyProperty(String name, String value) {
    previousProperties.putIfAbsent(name, Optional.ofNullable(System.getProperty(name)));
    SystemWrapper.getInstance().setProperty(name, value);
  }
}
