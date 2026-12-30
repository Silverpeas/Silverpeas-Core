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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Properties;

/**
 * The properties of the Maven build of the integration tests, as written by Maven in the
 * {@code maven.properties} resource: the paths of the build and of the test resources, the
 * version of Silverpeas, ... As the integration tests and WildFly run on the same host, these
 * paths are valid on both the client side and the container side.
 *
 * @author mmoquillon
 */
public final class MavenBuild {

  private static final Properties PROPERTIES = load();

  private MavenBuild() {
  }

  /**
   * Gets the build directory of the integration tests ({@code target}).
   *
   * @return the path of the build directory.
   */
  public static Path getBuildDirectory() {
    return Path.of(getProperty("project.build.directory"));
  }

  /**
   * Gets the directory into which the resources of the integration tests are copied by Maven
   * ({@code target/test-classes}).
   *
   * @return the path of the test resources directory.
   */
  public static Path getTestResourcesDirectory() {
    return Path.of(getProperty("test.resources.directory"));
  }

  /**
   * Gets the home directory of the WildFly into which the tests are deployed.
   *
   * @return the path of the WildFly home directory.
   */
  public static Path getWildflyHome() {
    return Path.of(getProperty("wildfly.home"));
  }

  /**
   * Gets the version of Silverpeas under test.
   *
   * @return the version of Silverpeas.
   */
  public static String getSilverpeasVersion() {
    return getProperty("silverpeas.version");
  }

  /**
   * Gets the value of the specified property of the build.
   *
   * @param name the name of a property.
   * @return the value of the property.
   * @throws IllegalArgumentException if the build defines no such property.
   */
  public static String getProperty(String name) {
    String value = PROPERTIES.getProperty(name, "").trim();
    if (value.isEmpty()) {
      throw new IllegalArgumentException("No such Maven build property: " + name);
    }
    return value;
  }

  private static Properties load() {
    try (InputStream input = MavenBuild.class.getResourceAsStream("/maven.properties")) {
      if (input == null) {
        throw new IllegalStateException("No maven.properties resource in the classpath");
      }
      Properties properties = new Properties();
      properties.load(input);
      return properties;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
