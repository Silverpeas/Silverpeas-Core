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
package org.silverpeas.core.util;

import jakarta.enterprise.util.AnnotationLiteral;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.kernel.SilverpeasRuntimeException;

import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Integration test on the access of beans managed by CDI.
 * @author mmoquillon
 */
@IntegrationTest
class ServiceProviderIT {

  @Test
  void emptyTest() {
    // just to test the deployment into wildfly works fine.
    assertThat(true, is(true));
  }

  @Test
  void fetchAManagedBeanByTheServiceProviderShouldSucceed() {
    TestManagedBean bean = ServiceProvider.getService(TestManagedBean.class);
    assertThat(bean, notNullValue());
  }

  @Test
  void fetchAManagedBeanByItsNameByTheServiceProviderShouldSucceed() {
    assertThrows(SilverpeasRuntimeException.class,
        () -> ServiceProvider.getService("testManagedBean"));
  }

  @Test
  void fetchAManagedBeanTypeByTheServiceProviderShouldSucceed() {
    org.silverpeas.core.util.Test bean = ServiceProvider.getService(org.silverpeas.core.util.Test.class);
    assertThat(bean, instanceOf(TestManagedBean.class));
  }

  @Test
  void fetchAManagedAndQualifiedBeanTypeByTheServiceProviderShouldSucceed() {
    org.silverpeas.core.util.Test bean = ServiceProvider
        .getService(org.silverpeas.core.util.Test.class, new AnnotationLiteral<TestQualifier>() {
        });
    assertThat(bean, instanceOf(TestManagedAndQualifiedBean.class));
  }

  @Test
  void fetchAManagedBeanByNameByTheServiceProviderShouldSucceed() {
    AnotherTest bean1 = ServiceProvider.getService("name1ManagedBean");
    assertThat(bean1, instanceOf(AnotherTest.class));
    assertThat(bean1, instanceOf(TestAnotherManagedBean1.class));
    AnotherTest bean2 = ServiceProvider.getService("name2ManagedBean");
    assertThat(bean2, instanceOf(AnotherTest.class));
    assertThat(bean2, instanceOf(TestAnotherManagedBean2.class));
  }

  @Test
  void fetchAnApplicationScopedBeanByTheServiceProviderShouldSucceed() {
    TestApplicationScopedBean bean1 = ServiceProvider.getService(TestApplicationScopedBean.class);
    assertThat(bean1, notNullValue());
    bean1.setName("coucou");

    TestApplicationScopedBean bean2 = ServiceProvider.getService(TestApplicationScopedBean.class);
    assertThat(bean2, notNullValue());
    assertThat(bean2.getName(), is(bean1.getName()));
  }

  @Test
  void fetchAnAnInheritedApplicationScopedBeanByTheServiceProviderShouldSucceed() {
    final String prefix1 = "first";
    TestNamedAndScopedManagedBean bean1 =
        ServiceProvider.getService(prefix1 + TestNamedAndScopedManagedBean.NAME_SUFFIX);
    assertThat(bean1, notNullValue());
    assertThat(bean1, instanceOf(TestFirstNamedAndScopedManagedBean.class));

    final String prefix2 = "second";
    TestNamedAndScopedManagedBean bean2 =
        ServiceProvider.getService(prefix2 + TestNamedAndScopedManagedBean.NAME_SUFFIX);
    assertThat(bean2, notNullValue());
    assertThat(bean2, instanceOf(TestSecondNamedAndScopedManagedBean.class));
  }
}
