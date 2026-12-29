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

import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.util.StringUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Class used to realize some treatment with SearchEngineSetting.properties file.
 * @author David Derigent
 */
public class SearchEnginePropertiesManager {

  private static final String SETTINGS = "org.silverpeas.index.search.searchEngineSettings";
  private static List<String> fieldsNameList = null;

  public static int progressiveBatchSize() {
    var settings = ResourceLocator.getSettingBundle(SETTINGS);
    if (rerankingLimit() == 0 ||
        !settings.getBoolean("search.hybrid.reranking.progressive.enabled", false)) {
      return 0;
    }
    return Math.clamp(settings.getInteger("search.hybrid.reranking.batchSize", 15), 1, 50);
  }

  public static int progressiveCandidateLimit() {
    return Math.clamp(ResourceLocator.getSettingBundle(SETTINGS)
        .getInteger("search.hybrid.reranking.maxCandidates", 150), 1, 1000);
  }

  public static int rerankingCacheSeconds() {
    return Math.clamp(ResourceLocator.getSettingBundle(SETTINGS)
        .getInteger("search.hybrid.reranking.cache.ttlSeconds", 180), 1, 3600);
  }

  public static int rerankingLimit() {
    var settings = ResourceLocator.getSettingBundle(SETTINGS);
    if (!isHybridSearchEnabled() || !settings.getBoolean("search.hybrid.reranking.enabled", false)) {
      return 0;
    }
    return Math.clamp(settings.getInteger("search.hybrid.reranking.maxResults", 10), 0, 50);
  }

  public static float rerankingMinimumScore() {
    var value = ResourceLocator.getSettingBundle(SETTINGS)
        .getString("search.hybrid.reranking.minScore", "");
    try {
      float threshold = value.isBlank() ? Float.NEGATIVE_INFINITY : Float.parseFloat(value);
      return Float.isFinite(threshold) ? threshold : Float.NEGATIVE_INFINITY;
    } catch (NumberFormatException ignored) {
      return Float.NEGATIVE_INFINITY;
    }
  }

  public static boolean isHybridRootFolderExcluded() {
    return ResourceLocator.getSettingBundle(SETTINGS)
        .getBoolean("search.hybrid.excludeRootFolder", true);
  }

  public static boolean isHybridSearchEnabled() {
    return ResourceLocator.getSettingBundle(SETTINGS)
        .getBoolean("search.hybrid.enabled", false);
  }

  /**
   *
   */
  private SearchEnginePropertiesManager() {
  }

  /**
   * gets the list of form XML fields name use to sort search result
   * @return a list of fields name
   */
  public synchronized static List<String> getFieldsNameList() {
    if (fieldsNameList == null) {
      fieldsNameList = new ArrayList<>();
      SettingBundle settings =
          ResourceLocator.getSettingBundle(SETTINGS);
      String property = settings.getString("sorting.formXML.fields", "");
      if (StringUtil.isDefined(property)) {
        String[] tokens = property.split(",");
        for (String token: tokens) {
          token = token.trim();
          if (!token.isEmpty()) {
            fieldsNameList.add(token);
          }
        }
      }
    }
    return fieldsNameList;
  }
}