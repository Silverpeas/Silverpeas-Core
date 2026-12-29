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

import jakarta.enterprise.concurrent.ManagedExecutorService;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ServiceUnavailableException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.silverpeas.core.document.text.DocumentText;
import org.silverpeas.core.document.text.DocumentTextExtractionService;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnableSilverTestEnv(context = JEETestContext.class)
class ExtractionJobsTest {
  @Mock private ManagedExecutorService executor;
  @Mock private DocumentTextExtractionService extraction;
  @InjectMocks private ExtractionJobs jobs;

  @Test
  void executionReportsCompletePartialAndFailedToOwnerOnly() throws Exception {
    try (var mocks = MockitoAnnotations.openMocks(this)) {
      var file = new File("test.pdf");
      when(extraction.extract(file)).thenReturn(new DocumentText(List.of(), true, ""))
          .thenReturn(new DocumentText(List.of(), false, "")).thenThrow(new IOException());
      for (String expected : List.of("complete", "partial", "failed")) {
        String id = jobs.start("owner", file);
        assertEquals("pending", jobs.status("owner", id));
        assertThrows(NotFoundException.class, () -> jobs.status("other", id));
        var task = ArgumentCaptor.forClass(Runnable.class);
        verify(executor).execute(task.capture());
        task.getValue().run();
        assertEquals(expected, jobs.status("owner", id));
        clearInvocations(executor);
      }
    }
  }

  @Test
  void rejectionAndQueueLimitReturnUnavailable() throws Exception {
    try (var mocks = MockitoAnnotations.openMocks(this)) {
      var file = new File("test.pdf");
      doThrow(new RejectedExecutionException()).doNothing().when(executor).execute(any());
      assertThrows(ServiceUnavailableException.class, () -> jobs.start("owner", file));
      for (int i = 0; i < 16; i++) {
        jobs.start("owner", file);
      }
      assertThrows(ServiceUnavailableException.class, () -> jobs.start("owner", file));
    }
  }
}
