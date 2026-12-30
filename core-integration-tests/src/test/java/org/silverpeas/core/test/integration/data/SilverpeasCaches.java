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
package org.silverpeas.core.test.integration.data;

import org.silverpeas.core.admin.domain.model.DomainCache;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.cache.service.CacheAccessorProvider;
import org.silverpeas.core.util.ServiceProvider;

/**
 * The caches of Silverpeas that keep persistent data in memory. They have to be cleared once the
 * data in the database are changed behind the back of Silverpeas, as when the common data set of
 * the integration tests is loaded or restored.
 *
 * @author mmoquillon
 */
public final class SilverpeasCaches {

  private SilverpeasCaches() {
  }

  /**
   * Clears the application cache and the cache of the current thread, and reloads the cache of
   * the administration (users, groups, spaces, component instances, ...) from the database.
   */
  public static void clear() {
    CacheAccessorProvider.getApplicationCacheAccessor().getCache().clear();
    CacheAccessorProvider.getThreadCacheAccessor().getCache().clear();
    ServiceProvider.getService(Administration.class).reloadCache();
    // not cleared by the reloading of the administration cache
    ServiceProvider.getService(DomainCache.class).clearCache();
  }
}
