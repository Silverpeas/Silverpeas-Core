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
package org.silverpeas.core.subscription;

import org.apache.commons.lang3.reflect.FieldUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.subscription.constant.SubscriberType;
import org.silverpeas.core.subscription.service.*;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.util.HashMap;
import java.util.Map;

@IntegrationTest
@ModifiesData(value = "/org/silverpeas/core/subscription/subscriptions-data-set.sql",
    emptyDatabase = true)
public abstract class AbstractCommonSubscriptionIntegrationTest {

  public static final String GROUPID_WITH_ONE_USER = "55";
  public static final String USERID_OF_GROUP_WITH_ONE_USER = "1055";
  protected static final String INSTANCE_ID = "kmelia60";

  protected final static SubscriberType[] validSubscriberTypes = SubscriberType.getValidValues()
      .toArray(new SubscriberType[0]);

  /**
   * The resource is a forum. Used by component instances handling forums.
   */
  protected static final SubscriptionContributionType FORUM = new SubscriptionContributionType() {
    private static final long serialVersionUID = -1130015664194572265L;

    @Override
    public int priority() {
      return 100;
    }

    @Override
    public String getName() {
      return "FORUM";
    }
  };

  /**
   * The resource is a message in a given forum. Used by component instances handling forums.
   */
  protected static final SubscriptionContributionType FORUM_MESSAGE = new SubscriptionContributionType() {
    private static final long serialVersionUID = 6385822460694305970L;

    @Override
    public int priority() {
      return 101;
    }

    @Override
    public String getName() {
      return "FORUM_MESSAGE";
    }
  };

  private final Map<String, ResourceSubscriptionService> registeredServices = new HashMap<>();

  @BeforeEach
  void setup() {
    registeredServices.putAll(getRegisteredServices());
    ServiceProvider.getService(DefaultResourceSubscriptionService.class).init();
    SubscriptionFactory.get().register(FORUM,
        (r, s, i) -> new TestForumSubscriptionResource(new ResourceReference(r, i)),
        (s, r, c) -> new TestForumSubscription(s, (TestForumSubscriptionResource) r, c));
    SubscriptionFactory.get().register(FORUM_MESSAGE,
        (r, s, i) -> new TestForumMessageSubscriptionResource(new ResourceReference(r, i)),
        (s, r, c) -> new TestForumMessageSubscription(s, (TestForumMessageSubscriptionResource) r, c));
  }

  /**
   * Restores the subscription services registered before the test: the test can register its
   * own ones, and the services of the applications are registered once for all the tests.
   */
  @AfterEach
  void restoreRegisteredServices() {
    Map<String, ResourceSubscriptionService> services = getRegisteredServices();
    services.clear();
    services.putAll(registeredServices);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, ResourceSubscriptionService> getRegisteredServices() {
    try {
      return (Map<String, ResourceSubscriptionService>) FieldUtils.readDeclaredStaticField(
          ResourceSubscriptionProvider.class, "componentImplementations", true);
    } catch (IllegalAccessException e) {
      throw new IllegalStateException(e);
    }
  }

  public static class TestForumSubscriptionResource extends PKSubscriptionResource {
    public TestForumSubscriptionResource(final ResourceReference pk) {
      super(pk, FORUM);
    }
  }
  public static class TestForumSubscription extends PKSubscription<TestForumSubscriptionResource> {
    public TestForumSubscription(final String subscriberId,
        final TestForumSubscriptionResource resource) {
      super(subscriberId, resource);
    }
    public TestForumSubscription(final SubscriptionSubscriber subscriber,
        final TestForumSubscriptionResource resource, final String creatorId) {
      super(subscriber, resource, creatorId);
    }
  }

  public static class TestForumMessageSubscriptionResource extends PKSubscriptionResource {
    public TestForumMessageSubscriptionResource(final ResourceReference pk) {
      super(pk, FORUM_MESSAGE);
    }
  }
  public static class TestForumMessageSubscription extends PKSubscription<TestForumMessageSubscriptionResource> {
    public TestForumMessageSubscription(final SubscriptionSubscriber subscriber,
        final TestForumMessageSubscriptionResource resource, final String creatorId) {
      super(subscriber, resource, creatorId);
    }
  }

  protected static SubscriptionSubscriber toValidSubscriber(final SubscriptionSubscriber subscriber) {
    return new SubscriptionSubscriber() {
      @Override
      public String getId() {
        return subscriber.getId();
      }

      @Override
      public SubscriberType getType() {
        return subscriber.getType();
      }

      @Override
      public void checkValid() throws SubscribeRuntimeException {
        // valid
      }
    };
  }
}
