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
package org.silverpeas.core.test.integration;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.silverpeas.kernel.logging.SilverLoggerProvider;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import java.util.logging.StreamHandler;
import java.util.stream.Stream;

/**
 * JUnit extension capturing the records written by the loggers of Silverpeas during a test, so
 * that the test can check them. It is registered as a field of the test class:
 * <pre>{@code
 *   @RegisterExtension
 *   final LoggerReader logs = new LoggerReader();
 * }</pre>
 * Only the records of the test running within the container are captured.
 *
 * @author mmoquillon
 */
public class LoggerReader implements BeforeEachCallback, AfterEachCallback {

  private final Level level;
  private Logger rootLogger;
  private StreamHandler handler;
  private ByteArrayOutputStream output;

  /**
   * Constructs a reader of the records of any level.
   */
  public LoggerReader() {
    this(Level.ALL);
  }

  /**
   * Constructs a reader of the records from the specified level.
   *
   * @param level the minimum level of the records to capture.
   */
  public LoggerReader(Level level) {
    this.level = level;
  }

  @Override
  public void beforeEach(ExtensionContext context) {
    if (TestExecution.isInContainer(context)) {
      rootLogger = Logger.getLogger(SilverLoggerProvider.ROOT_NAMESPACE);
      output = new ByteArrayOutputStream();
      handler = new StreamHandler(output, getFormatter(rootLogger));
      handler.setLevel(level);
      rootLogger.addHandler(handler);
    }
  }

  @Override
  public void afterEach(ExtensionContext context) {
    if (handler != null) {
      rootLogger.removeHandler(handler);
      handler.close();
      handler = null;
    }
  }

  /**
   * Gets the lines of the records captured so far during the current test.
   *
   * @return the captured lines, in the order they were written.
   * @throws IllegalStateException if no records are captured, that is to say out of a test run
   * within the container.
   */
  public List<String> getLines() {
    if (handler == null) {
      throw new IllegalStateException("No log records captured out of a test in the container");
    }
    handler.flush();
    return output.toString().lines().toList();
  }

  private static Formatter getFormatter(Logger logger) {
    return Stream.ofNullable(logger.getParent())
        .map(Logger::getHandlers)
        .flatMap(Stream::of)
        .map(Handler::getFormatter)
        .findFirst()
        .orElseGet(SimpleFormatter::new);
  }
}
