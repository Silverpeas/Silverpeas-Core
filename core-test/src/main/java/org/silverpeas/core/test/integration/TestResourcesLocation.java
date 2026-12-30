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

import jakarta.annotation.Priority;
import org.silverpeas.kernel.SilverpeasResourcesLocation;

import java.nio.file.Path;

/**
 * Location of the resources of Silverpeas for the integration tests. The settings and the
 * localization bundles are first looked for in the resources of the tests, as they are in the
 * classpath, and then in the production configuration put in the Silverpeas home of the tests by
 * the build. The loggers are configured by the resources of the tests.
 * <p>
 * It takes precedence over the location of the resources of the unit tests, which doesn't know
 * the production configuration.
 * </p>
 *
 * @author mmoquillon
 */
@Priority(200)
public class TestResourcesLocation implements SilverpeasResourcesLocation {

  @Override
  public Path getLoggersRootPath() {
    return MavenBuild.getTestResourcesDirectory().resolve("org/silverpeas/util/logging");
  }

  @Override
  public Path getL10nBundlesRootPath() {
    return getConfigurationFilesRootPath();
  }

  @Override
  public Path getConfigurationFilesRootPath() {
    return MavenBuild.getTestResourcesDirectory().resolve("properties");
  }
}
