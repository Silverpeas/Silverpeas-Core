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
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Shares one local multilingual E5 session. Empty results allow lexical search to continue.
 * Long passages are split and pooled. Queries are truncated at 512 tokens.
 */
@Provider
public class LocalEmbeddingService implements AutoCloseable {
  private final BooleanSupplier enabled;
  private final Supplier<Path> directory;
  private E5Model model;
  private final ModelRetry retry;

  public LocalEmbeddingService() {
    this(SearchEnginePropertiesManager::isHybridSearchEnabled,
        () -> Path.of(SystemWrapper.getInstance().getenv("SILVERPEAS_HOME"),
            "models", "multilingual-e5-small"));
  }

  LocalEmbeddingService(BooleanSupplier enabled, Supplier<Path> directory) {
    this(enabled, directory, System::nanoTime);
  }

  LocalEmbeddingService(BooleanSupplier enabled, Supplier<Path> directory, LongSupplier clock) {
    retry = new ModelRetry(clock);
    this.enabled = enabled;
    this.directory = directory;
  }

  public Optional<float[]> embedQuery(String query) {
    // Keep a trailing question mark from changing the vector of a free-text query.
    String text = query == null ? "" : query.stripTrailing();
    int end = text.length();
    while (end > 0 && (text.charAt(end - 1) == '?' || text.charAt(end - 1) == '？')) {
      end--;
    }
    return embed(E5Model.Input.QUERY, text.substring(0, end));
  }

  public Optional<float[]> embedPassage(String passage) {
    return embed(E5Model.Input.PASSAGE, passage);
  }

  private synchronized Optional<float[]> embed(E5Model.Input input, String text) {
    if (!enabled.getAsBoolean()) {
      close();
      return Optional.empty();
    }
    if (retry.waiting() || text == null || text.isBlank()) {
      return Optional.empty();
    }
    try {
      if (model == null) {
        model = new E5Model(directory.get());
      }
      return Optional.of(model.encode(input, text.strip()));
    } catch (IOException | OrtException | RuntimeException | LinkageError e) {
      close();
      retry.failed();
      SilverLogger.getLogger(this).warn(e);
      return Optional.empty();
    }
  }

  @Override
  @PreDestroy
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
