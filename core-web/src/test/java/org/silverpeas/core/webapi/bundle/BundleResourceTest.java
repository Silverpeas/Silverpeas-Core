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
package org.silverpeas.core.webapi.bundle;

import org.junit.jupiter.api.Test;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import java.lang.reflect.Method;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;

/**
 * Unit tests on the routes exposed by the bundle REST resource. As it is accessible without any
 * authentication (the i18n bundles are required by the login page), it must serve only the
 * localized bundles: the settings bundles carry the configuration of the platform with its
 * secrets (passwords, keys, internal paths) and they must never be served by it.
 *
 * @author mmoquillon
 */
class BundleResourceTest {

  @Test
  void noSettingsBundleIsServed() {
    assertThat(routes(), everyItem(not(startsWith("settings"))));
  }

  @Test
  void onlyTheLocalizedBundlesAreServed() {
    assertThat(routes(), containsInAnyOrder("just/{bundle: org/silverpeas/[a-zA-Z0-9/._$]+}",
        "{bundle: org/silverpeas/[a-zA-Z0-9/._$]+}"));
  }

  private static List<String> routes() {
    return Stream.of(BundleResource.class.getDeclaredMethods())
        .filter(m -> m.isAnnotationPresent(GET.class))
        .map(BundleResourceTest::pathOf)
        .collect(Collectors.toList());
  }

  private static String pathOf(final Method method) {
    Path path = method.getAnnotation(Path.class);
    return path == null ? "" : path.value();
  }
}
