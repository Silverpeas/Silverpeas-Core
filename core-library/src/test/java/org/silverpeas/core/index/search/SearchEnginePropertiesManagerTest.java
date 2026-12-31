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
package org.silverpeas.core.index.search;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

@EnableSilverTestEnv(context = JEETestContext.class)
class SearchEnginePropertiesManagerTest {

  @Test
  void onlyFiniteThresholdsEnableFiltering() {
    var settings = mock(SettingBundle.class);
    try (var locator = mockStatic(ResourceLocator.class)) {
      locator.when(() -> ResourceLocator.getSettingBundle(
          "org.silverpeas.index.search.searchEngineSettings")).thenReturn(settings);
      for (String value : new String[]{"", " ", "invalid", "NaN", "Infinity", "-Infinity"}) {
        when(settings.getString("search.hybrid.reranking.minScore", "")).thenReturn(value);
        assertEquals(Float.NEGATIVE_INFINITY, SearchEnginePropertiesManager.rerankingMinimumScore());
      }
      when(settings.getString("search.hybrid.reranking.minScore", "")).thenReturn("-1.5");
      assertEquals(-1.5f, SearchEnginePropertiesManager.rerankingMinimumScore());
    }
  }

  @Test
  void hybridSearchIsDisabledWhenTheSettingIsMissing() {
    assertFalse(SearchEnginePropertiesManager.isHybridSearchEnabled());
  }

  @Test
  void rootFolderIsExcludedByDefault() {
    assertTrue(SearchEnginePropertiesManager.isHybridRootFolderExcluded());
  }

  @Test
  void hybridSearchFollowsTheConfiguredValue() {
    var settings = mock(SettingBundle.class);
    try (var locator = mockStatic(ResourceLocator.class)) {
      locator.when(() -> ResourceLocator.getSettingBundle(
          "org.silverpeas.index.search.searchEngineSettings")).thenReturn(settings);
      when(settings.getBoolean("search.hybrid.enabled", false)).thenReturn(true, false);
      when(settings.getBoolean("search.hybrid.excludeRootFolder", true)).thenReturn(false, true);
      assertFalse(SearchEnginePropertiesManager.isHybridRootFolderExcluded());
      assertTrue(SearchEnginePropertiesManager.isHybridRootFolderExcluded());
      assertTrue(SearchEnginePropertiesManager.isHybridSearchEnabled());
      assertFalse(SearchEnginePropertiesManager.isHybridSearchEnabled());
    }
  }
}
