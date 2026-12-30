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
package org.silverpeas.core.document.text;

import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

import org.silverpeas.kernel.logging.SilverLogger;

/** Shared by the configured PDF reader. Only one caller can probe after a pause. */
final class TesseractCircuitBreaker {
  private final int threshold;
  private final int pauseSeconds;
  private final LongSupplier clock;
  private int failures;
  private long retryAt;
  private boolean probing;
  private long generation;

  TesseractCircuitBreaker(int threshold, int pauseSeconds, LongSupplier clock) {
    this.threshold = Math.max(1, threshold);
    this.pauseSeconds = Math.max(1, pauseSeconds);
    this.clock = clock;
  }

  synchronized boolean suspended() {
    return probing || failures >= threshold && clock.getAsLong() - retryAt < 0;
  }

  // Null indicates a skipped call. An empty transcription is a successful recognition.
  String execute(Callable<String> operation) throws Exception {
    long ticket;
    synchronized (this) {
      if (suspended()) {
        return null;
      }
      probing = failures >= threshold;
      ticket = generation;
    }
    boolean success = false;
    try {
      String result = operation.call();
      success = result != null;
      return result;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw e;
    } finally {
      finish(ticket, success);
    }
  }

  private synchronized void finish(long ticket, boolean success) {
    // Completions from before the suspension cannot reopen the circuit.
    if (ticket != generation) {
      return;
    }
    boolean probe = probing;
    probing = false;
    if (Thread.currentThread().isInterrupted()) {
      return;
    }
    if (success) {
      failures = 0;
      if (probe) {
        SilverLogger.getLogger(this).info("Tesseract available again");
      }
    } else if (++failures >= threshold) {
      generation++;
      failures = threshold;
      retryAt = clock.getAsLong() + TimeUnit.SECONDS.toNanos(pauseSeconds);
      SilverLogger.getLogger(this).warn("Tesseract suspended for {0} seconds", pauseSeconds);
    }
  }
}
