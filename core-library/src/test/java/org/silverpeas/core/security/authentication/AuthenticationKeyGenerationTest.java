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
 * FLOSS exception. You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "http://www.silverpeas.org/docs/core/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package org.silverpeas.core.security.authentication;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Unit tests on the generation of the authentication keys. A key identifies, among the keys
 * stored by the authentication, the user that has just been authenticated: two authentications
 * done at the same time, even for the same user, must get distinct keys, otherwise the first one
 * to consume its key removes also the key of the other one.
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class AuthenticationKeyGenerationTest {

  private static final int THREADS = 8;
  private static final int KEYS_PER_THREAD = 50;

  @Test
  void keysGeneratedAtTheSameTimeForTheSameUserAreDistinct() throws Exception {
    final Set<String> keys = ConcurrentHashMap.newKeySet();
    final CountDownLatch start = new CountDownLatch(1);
    final ExecutorService executor = Executors.newFixedThreadPool(THREADS);
    try {
      final List<Future<?>> tasks = IntStream.range(0, THREADS)
          .mapToObj(t -> executor.submit(() -> {
            start.await();
            for (int i = 0; i < KEYS_PER_THREAD; i++) {
              keys.add(AuthenticationService.generateToken());
            }
            return null;
          }))
          .collect(Collectors.toList());
      start.countDown();
      for (Future<?> task : tasks) {
        task.get();
      }
    } finally {
      executor.shutdownNow();
    }
    assertThat(keys.size(), is(THREADS * KEYS_PER_THREAD));
  }
}
