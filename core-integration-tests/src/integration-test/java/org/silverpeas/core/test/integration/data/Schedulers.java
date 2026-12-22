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

import org.quartz.impl.SchedulerRepository;
import org.silverpeas.core.initialization.Initialization;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.scheduler.SchedulerProvider;
import org.silverpeas.kernel.SilverpeasException;

import java.util.stream.Stream;

/**
 * The schedulers of Silverpeas: the volatile one, whose jobs are kept in memory, and the
 * persistent one, whose jobs are stored into the database. They are started once the database
 * schema is created, as the persistent scheduler requires its tables, and the jobs scheduled by a
 * test modifying the data are removed after it.
 *
 * @author mmoquillon
 */
public final class Schedulers {

  private Schedulers() {
  }

  /**
   * Starts the schedulers.
   */
  public static void start() {
    Stream.of(SchedulerProvider.getVolatileScheduler(), SchedulerProvider.getPersistentScheduler())
        .map(Initialization.class::cast)
        .forEach(Schedulers::init);
  }

  /**
   * Removes all the jobs of the schedulers, with their triggers. The persistent jobs are removed
   * within a transaction, as the persistent scheduler is managed by the container.
   */
  public static void clear() {
    Transaction.performInOne(() -> {
      for (org.quartz.Scheduler quartz : SchedulerRepository.getInstance().lookupAll()) {
        if (!quartz.isShutdown()) {
          quartz.clear();
        }
      }
      return null;
    });
  }

  private static void init(Initialization scheduler) {
    try {
      scheduler.init();
    } catch (SilverpeasException e) {
      throw new IllegalStateException(e);
    }
  }
}
