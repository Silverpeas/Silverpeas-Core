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
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.test.extension.SettingBundleStub;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;

/**
 * Integration tests checking that the settings can be changed for one test with the
 * {@link SettingBundleStub} extension of the Silverpeas kernel. Built from the bundle itself, the
 * stub overrides only the settings put into it, the others keeping their value. The tests are
 * ordered: a test changing a setting is followed by a test checking the setting is restored.
 *
 * @author mmoquillon
 */
@IntegrationTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SettingBundleStubIT {

  private static final String GENERAL_SETTINGS = "org.silverpeas.general";
  private static final String TEMP_PATH = "tempPath";
  private static final String STUBBED_TEMP_PATH = "/stubbed/temp";

  @RegisterExtension
  final SettingBundleStub settings =
      new SettingBundleStub(ResourceLocator.getSettingBundle(GENERAL_SETTINGS));

  @Test
  @Order(1)
  void theSettingsNotChangedKeepTheirValue() {
    assertThat(getTempPath(), not(STUBBED_TEMP_PATH));
  }

  @Test
  @Order(2)
  void aSettingCanBeChangedForATest() {
    settings.put(TEMP_PATH, STUBBED_TEMP_PATH);
    assertThat(getTempPath(), is(STUBBED_TEMP_PATH));
  }

  @Test
  @Order(3)
  void theSettingIsRestoredAfterTheTest() {
    assertThat(getTempPath(), not(STUBBED_TEMP_PATH));
  }

  private static String getTempPath() {
    return ResourceLocator.getSettingBundle(GENERAL_SETTINGS).getString(TEMP_PATH);
  }
}
