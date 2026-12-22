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

import ai.onnxruntime.OrtException;
import jakarta.annotation.PreDestroy;
import org.silverpeas.core.annotation.Provider;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.SystemWrapper;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Scores authorized query/document pairs locally, one pair at a time to bound memory. */
@Provider
public class LocalReranker implements AutoCloseable {
  private final Supplier<Path> directory;
  private OnnxTextModel model;
  private final ModelRetry retry;

  public LocalReranker() {
    this(() -> Path.of(SystemWrapper.getInstance().getenv("SILVERPEAS_HOME"),
        "models", "mmarco-mMiniLMv2-L12-H384-v1"));
  }

  LocalReranker(Supplier<Path> directory) {
    this(directory, System::nanoTime);
  }

  LocalReranker(Supplier<Path> directory, LongSupplier clock) {
    retry = new ModelRetry(clock);
    this.directory = directory;
  }

  public synchronized Optional<float[]> score(String query, List<String> documents) {
    if (retry.waiting() || documents.isEmpty()) {
      return Optional.empty();
    }
    try {
      if (model == null) {
        model = new OnnxTextModel(directory.get(), 512);
      }
      var scores = new float[documents.size()];
      for (int i = 0; i < documents.size(); i++) {
        scores[i] = model.relevance(query, documents.get(i));
      }
      return Optional.of(scores);
    } catch (IOException | OrtException | RuntimeException | LinkageError e) {
      close();
      retry.failed();
      SilverLogger.getLogger(this).warn(e);
      return Optional.empty();
    }
  }

  @PreDestroy
  @Override
  public synchronized void close() {
    retry.reset();
    if (model != null) {
      try {
        model.close();
      } catch (OrtException e) {
        SilverLogger.getLogger(this).warn(e);
      } finally {
        model = null;
      }
    }
  }
}
