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
package org.silverpeas.core.webapi.ocr;

import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.ManagedExecutorService;
import jakarta.inject.Inject;
import org.silverpeas.core.annotation.Service;
import org.silverpeas.kernel.logging.SilverLogger;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ServiceUnavailableException;
import org.silverpeas.core.document.text.DocumentTextExtractionService;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;

/** Bounded, user-scoped job status only. Reading the result requires a new access check. */
@Service
public class ExtractionJobs {
  @Inject
  private DocumentTextExtractionService extraction;

  @Resource(lookup = "java:comp/DefaultManagedExecutorService")
  private ManagedExecutorService executor;
  private final Map<String, Job> jobs = new LinkedHashMap<>();

  private static final class Job {
    final String owner;
    volatile String state = "pending";

    Job(String owner) {
      this.owner = owner;
    }

    void run(File file, DocumentTextExtractionService extraction) {
      state = "running";
      try {
        state = extraction.extract(file).complete()
            ? "complete" : "partial";
      } catch (IOException | RuntimeException e) {
        state = "failed";
        SilverLogger.getLogger(this).warn("Document extraction failed", e);
      }
    }

    boolean active() {
      return state.equals("pending") || state.equals("running");
    }
  }

  public synchronized String start(String owner, File file) {
    if (jobs.values().stream().filter(Job::active).count() >= 16) {
      throw new ServiceUnavailableException();
    }
    if (jobs.size() >= 256) {
      jobs.values().stream().filter(j -> !j.active()).findFirst().ifPresent(jobs.values()::remove);
    }
    var job = new Job(owner);
    String id = UUID.randomUUID().toString();
    try {
      executor.execute(() -> job.run(file, extraction));
    } catch (RejectedExecutionException e) {
      SilverLogger.getLogger(this).warn("Document extraction rejected", e);
      throw new ServiceUnavailableException();
    }
    jobs.put(id, job);
    return id;
  }

  public synchronized String status(String owner, String id) {
    var job = jobs.get(id);
    if (job == null || !job.owner.equals(owner)) {
      throw new NotFoundException();
    }
    return job.state;
  }
}
