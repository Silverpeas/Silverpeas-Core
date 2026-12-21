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
package org.silverpeas.core.scheduler.quartz;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.quartz.JobKey;
import org.quartz.JobPersistenceException;
import org.quartz.TriggerKey;
import org.silverpeas.core.scheduler.Job;
import org.silverpeas.core.scheduler.SchedulerEventListener;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the unscheduling of a job by the scheduler wrapping Quartz.
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class QuartzSchedulerTest {

  private static final String JOB_NAME = "a-job";

  private final org.quartz.Scheduler quartz = mock(org.quartz.Scheduler.class);
  private final QuartzScheduler scheduler = new TestQuartzScheduler(quartz);

  @BeforeEach
  void setUpAScheduledJob() throws org.quartz.SchedulerException {
    when(quartz.checkExists(JobKey.jobKey(JOB_NAME))).thenReturn(true);
  }

  /**
   * Once a job with no more firing time has been executed, Quartz removes its trigger by itself:
   * the reading of the triggers of the job fails then if it is done concurrently.
   */
  @Test
  void aJobWhoseTriggerIsConcurrentlyRemovedByQuartzIsUnscheduled()
      throws org.quartz.SchedulerException {
    when(quartz.getTriggersOfJob(any(JobKey.class))).thenThrow(
        new JobPersistenceException("No record found for selection of Trigger"));
    when(quartz.unscheduleJob(any(TriggerKey.class))).thenReturn(false);

    assertDoesNotThrow(() -> scheduler.unscheduleJob(JOB_NAME));
    verify(quartz).deleteJob(JobKey.jobKey(JOB_NAME));
  }

  @Test
  void theTriggerOfAJobIsUnscheduledBeforeDeletingTheJob() throws Exception {
    when(quartz.unscheduleJob(TriggerKey.triggerKey(JOB_NAME))).thenReturn(true);

    scheduler.unscheduleJob(JOB_NAME);

    verify(quartz).unscheduleJob(TriggerKey.triggerKey(JOB_NAME));
    verify(quartz).deleteJob(JobKey.jobKey(JOB_NAME));
  }

  /**
   * A scheduler running the scheduling tasks directly against the given Quartz scheduler.
   */
  private static class TestQuartzScheduler extends QuartzScheduler {

    TestQuartzScheduler(final org.quartz.Scheduler quartz) {
      super(quartz);
    }

    @Override
    protected Object encodeJob(final Job job) {
      return job;
    }

    @Override
    protected Object encodeEventListener(final SchedulerEventListener listener) {
      return listener;
    }

    @Override
    protected <T extends JobExecutor> Class<T> getJobExecutor() {
      return null;
    }

    @Override
    protected <T> void execute(final SchedulingTask<T> schedulingTask)
        throws org.quartz.SchedulerException {
      schedulingTask.execute();
    }

    @Override
    public void init() {
      // nothing to initialize
    }
  }
}
