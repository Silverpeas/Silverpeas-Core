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

import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests on the access to the properties of the Maven build.
 *
 * @author mmoquillon
 */
class MavenBuildTest {

  @Test
  void theTestResourcesAreInTheBuildDirectory() {
    assertThat(MavenBuild.getBuildDirectory().getFileName().toString(), is("target"));
    assertThat(MavenBuild.getTestResourcesDirectory(),
        is(MavenBuild.getBuildDirectory().resolve("test-classes")));
  }

  @Test
  void theVersionOfSilverpeasIsTheOneOfTheBuild() {
    assertThat(MavenBuild.getSilverpeasVersion(), not(emptyString()));
  }

  @Test
  void gettingAnUnknownPropertyFails() {
    assertThrows(IllegalArgumentException.class, () -> MavenBuild.getProperty("unknown"));
  }
}
