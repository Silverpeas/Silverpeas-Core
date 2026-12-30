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
package org.silverpeas.core.util.logging;

import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.LoggerReader;
import org.silverpeas.core.test.integration.MavenBuild;
import org.silverpeas.core.test.integration.SystemEnvironmentStub;
import org.silverpeas.kernel.logging.Level;

import java.text.MessageFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static java.text.MessageFormat.format;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.silverpeas.core.test.util.TestRuntime.awaitUntil;

/**
 * Integration test on the use of the Log annotation.
 * @author mmoquillon
 */
@IntegrationTest
class LogAnnotationIT {

  @RegisterExtension
  final LoggerReader logs = new LoggerReader();

  @RegisterExtension
  final SystemEnvironmentStub environment = new SystemEnvironmentStub()
      .setVariable("SILVERPEAS_HOME", MavenBuild.getBuildDirectory().toString());

  @Inject
  private AnAnnotatedObject anAnnotatedObject;
  @Inject
  private AnAnnotatedObjectWithAMessage anAnnotatedObjectWithAMessage;
  @Inject
  private AnObjectWithAnnotatedMethods anObjectWithAnnotatedMethods;

  TestContext context = new TestContext();

  @BeforeEach
  void SetUpTestContext() {
    context.setLoggerLevel(Level.DEBUG);
  }

  @Test
  void invokeMethodOfALogAnnotatedObject() {
    anAnnotatedObject.doSomething();
    assertThatLogContainsTheDefaultRecordsFor("AnAnnotatedObject", "doSomething()");
  }

  @Test
  void invokeMethodWithParametersOfALogAnnotatedObject() {
    Date today = new Date();
    anAnnotatedObject.doSomething("foo", 42.0, today);
    String msg = "doSomething(foo, 42.0, " + today + ")";
    assertThatLogContainsTheDefaultRecordsFor("AnAnnotatedObject", msg);
  }

  @Test
  void invokeMethodOfALogAnnotatedObjectWithAMessage() {
    anAnnotatedObjectWithAMessage.doSomething();
    assertThatLogContainsTheExpectedRecordWith("I love to do anything for you", 1);
  }

  @Test
  void invokeALogAnnotatedMethod() {
    anObjectWithAnnotatedMethods.doSomething();
    assertThatLogContainsTheDefaultRecordsFor("AnObjectWithAnnotatedMethods", "doSomething()");
  }

  @Test
  void invokeALogAnnotatedMethodWithParameters() {
    Date today = new Date();
    anObjectWithAnnotatedMethods.doSomething("foo", 42.0, today);
    String msg = "doSomething(foo, 42.0, " + today + ")";
    assertThatLogContainsTheDefaultRecordsFor("AnObjectWithAnnotatedMethods", msg);
  }

  @Test
  void invokeALogAnnotatedMethodWithAMessage() {
    anObjectWithAnnotatedMethods.doAnotherThing();
    assertThatLogContainsTheExpectedRecordWith("I love to do anything for you", 1);
  }

  @Test
  void invokeALogAnnotatedMethodWithAMessageExpectingParameters() {
    Date today = new Date();
    anObjectWithAnnotatedMethods.doAnotherThing("foo", 42.0, today);
    String msg = "I'd like to do foo 42.0 times for you at " + today;
    assertThatLogContainsTheExpectedRecordWith(msg, 2);
  }

  private void assertThatLogContainsTheDefaultRecordsFor(String clazz, String method) {
    String record1 =
        MessageFormat.format(LogAnnotationProcessor.SYSTEM_DEFAULT_BEFORE_PATTERN, clazz, method);
    String record2 =
        MessageFormat.format(LogAnnotationProcessor.USER_DEFAULT_BEFORE_PATTERN, "Toto Rabbit",
            100, clazz, method);
    // the log file can contain more than these two records as the tests can be running several
    // times.
    awaitUntil(2, TimeUnit.SECONDS);
    final List<String> lines = logs.getLines();
    assertThat(format("Searching {0} or {1} into \n{2}", record1, record2, lines),
        lines.stream().filter(line -> line.contains(record1) || line.contains(record2)).count(),
        is(greaterThanOrEqualTo(2L)));
  }

  private void assertThatLogContainsTheExpectedRecordWith(String message, long recordsCount) {
    String record = format(LogAnnotationProcessor.SYSTEM_BEFORE_PATTERN, message);
    // the log file can contain more than this record as the tests can be running several
    // times.
    awaitUntil(2, TimeUnit.SECONDS);
    final List<String> lines = logs.getLines();
    assertThat(format("Searching {0} into \n{1}", record, lines),
        lines.stream().filter(line -> line.contains(record)).count(),
        is(greaterThanOrEqualTo(recordsCount)));
  }
}
