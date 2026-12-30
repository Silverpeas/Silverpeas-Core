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

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.silverpeas.core.scheduler.EmptyJob;
import org.silverpeas.core.scheduler.Scheduler;
import org.silverpeas.core.scheduler.SchedulerException;
import org.silverpeas.core.scheduler.SchedulerProvider;
import org.silverpeas.core.scheduler.trigger.JobTrigger;
import org.silverpeas.core.test.integration.IntegrationTest;

import java.time.OffsetDateTime;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests on the state of the schedulers managed by {@link TestDataExtension}: they are
 * started with the loading of the common data set, and the jobs scheduled by a test modifying the
 * data are removed after it. The tests are ordered: a test scheduling jobs is followed by a test
 * checking they were removed.
 *
 * @author mmoquillon
 */
@IntegrationTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SchedulersIT {

  private static final String VOLATILE_JOB = "volatile-test-job";
  private static final String PERSISTENT_JOB = "persistent-test-job";

  @Test
  @Order(1)
  @ModifiesData
  void jobsCanBeScheduledInBothSchedulers() throws SchedulerException {
    JobTrigger nextYear = JobTrigger.triggerAt(OffsetDateTime.now().plusYears(1));
    volatileScheduler().scheduleJob(new EmptyJob(VOLATILE_JOB), nextYear);
    persistentScheduler().scheduleJob(new EmptyJob(PERSISTENT_JOB), nextYear);

    assertThat(volatileScheduler().isJobScheduled(VOLATILE_JOB), is(true));
    assertThat(persistentScheduler().isJobScheduled(PERSISTENT_JOB), is(true));
  }

  @Test
  @Order(2)
  void theJobsAreRemovedAfterATestModifyingTheData() {
    assertThat(volatileScheduler().isJobScheduled(VOLATILE_JOB), is(false));
    assertThat(persistentScheduler().isJobScheduled(PERSISTENT_JOB), is(false));
  }

  private static Scheduler volatileScheduler() {
    return SchedulerProvider.getVolatileScheduler();
  }

  private static Scheduler persistentScheduler() {
    return SchedulerProvider.getPersistentScheduler();
  }
}
