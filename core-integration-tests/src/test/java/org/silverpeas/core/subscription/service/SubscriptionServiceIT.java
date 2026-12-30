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
package org.silverpeas.core.subscription.service;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.node.model.NodePK;
import org.silverpeas.core.subscription.AbstractCommonSubscriptionIntegrationTest;
import org.silverpeas.core.subscription.Subscription;
import org.silverpeas.core.subscription.SubscriptionResource;
import org.silverpeas.core.subscription.SubscriptionResourceType;
import org.silverpeas.core.subscription.SubscriptionService;
import org.silverpeas.core.subscription.SubscriptionSubscriber;
import org.silverpeas.core.subscription.constant.SubscriberType;
import org.silverpeas.core.subscription.constant.SubscriptionMethod;
import org.silverpeas.core.test.integration.IntegrationTest;

import jakarta.inject.Inject;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.BiFunction;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.silverpeas.core.subscription.constant.CommonSubscriptionResourceConstants.COMPONENT;
import static org.silverpeas.core.subscription.constant.CommonSubscriptionResourceConstants.NODE;

/**
 * Same database environment as DAO tests. User: Yohann Chastagnier Date: 24/02/13
 */
@IntegrationTest
class SubscriptionServiceIT extends AbstractCommonSubscriptionIntegrationTest {

  private static final String FORUM_INSTANCE_ID = "forum60";

  @Inject
  private SubscriptionService subscriptionService;

  /**
   * Test of subscribe method, of interface SubscriptionService.
   */
  @Test
  void testSubscribeInError() {
    assertThrows(AssertionError.class, () -> {
      NodePK nodePk = new NodePK("26", INSTANCE_ID);
      nodePk.setSpace("100");
      subscriptionService.subscribe(new NodeSubscription(new SubscriptionSubscriber() {
        @Override
        public String getId() {
          return "100";
        }

        @Override
        public SubscriberType getType() {
          return SubscriberType.UNKNOWN;
        }

        @Override
        public void checkValid() throws SubscribeRuntimeException {
          // valid
        }
      }, nodePk));
    });
  }

  /**
   * Test of subscribe method, of interface SubscriptionService.
   */
  @Test
  void testSubscribe() {
    NodePK nodePk = new NodePK("26", INSTANCE_ID);
    nodePk.setSpace("100");
    Subscription subscription = new NodeSubscription(UserSubscriptionSubscriber.from("100"), nodePk);

    // Verifying that subscription doesn't exist
    Collection<Subscription> result = subscriptionService.
        getBySubscriberAndResource(subscription.getSubscriber(), subscription.getResource());
    assertThat(result, hasSize(0));

    final SubscriptionSubscriber validSubscriber = toValidSubscriber(subscription.getSubscriber());
    Subscription validSubscription = new NodeSubscription(validSubscriber, nodePk);
    subscriptionService.subscribe(validSubscription);
    subscriptionService.subscribe(validSubscription);
    subscriptionService.subscribe(validSubscription);
    subscriptionService.subscribe(validSubscription);
    subscriptionService.subscribe(validSubscription);

    // Verifying that subscription exists
    result = subscriptionService.
        getBySubscriberAndResource(subscription.getSubscriber(), subscription.getResource());
    assertThat(result, hasSize(1));
    assertThat(result, hasItem(subscription));
    assertThat(result.iterator().next(), not(sameInstance(subscription)));
    assertThat(result.iterator().next(), equalTo(subscription));
  }

  /**
   * Test of unsubscribe method, of interface SubscriptionService.
   */
  @Test
  void testUnsubscribe() {
    String userId = "2";
    NodePK nodePk = new NodePK("0", INSTANCE_ID);
    Subscription subscription = new NodeSubscription(userId, nodePk);

    // Verifying that subscription exists
    Collection<Subscription> result = subscriptionService.
        getBySubscriberAndResource(subscription.getSubscriber(), subscription.getResource());
    assertThat(result, hasSize(2));
    assertThat(result, hasItem(subscription));

    subscriptionService.unsubscribe(subscription);

    // Verifying that subscription doesn't exist
    result = subscriptionService.
        getBySubscriberAndResource(subscription.getSubscriber(), subscription.getResource());
    assertThat(result, hasSize(1));
  }

  /**
   * Test of unsubscribe method, of interface SubscriptionService.
   */
  @Test
  void testSubscriberUnsubscribe() {
    String userId = "1";
    SubscriptionSubscriber userSubscriber = UserSubscriptionSubscriber.from(userId);

    // Verifying that subscription exists
    Collection<Subscription> result = subscriptionService.getBySubscriber(userSubscriber);
    assertThat(result, hasSize(10));

    subscriptionService.unsubscribeBySubscriber(userSubscriber);

    // Verifying that subscription doesn't exist
    result = subscriptionService.getBySubscriber(userSubscriber);
    assertThat(result, hasSize(0));
  }

  /**
   * Test of unsubscribe method, of interface SubscriptionService.
   */
  @Test
  void testUnsubscribeByResource() {
    String userId = "1";
    SubscriptionSubscriber userSubscriber = UserSubscriptionSubscriber.from(userId);
    SubscriptionSubscriber user11Subscriber = UserSubscriptionSubscriber.from("11");

    // Verifying state of subscription before removing
    Collection<Subscription> result = subscriptionService
        .getBySubscriberAndComponent(userSubscriber, INSTANCE_ID);
    assertThat(result, hasSize(8));
    result = subscriptionService.getBySubscriberAndComponent(user11Subscriber, INSTANCE_ID);
    assertThat(result, hasSize(2));

    subscriptionService.unsubscribeByResource(
        NodeSubscriptionResource.from(new NodePK("0", INSTANCE_ID)));

    // Verifying the deleted subscriptions
    result = subscriptionService.getBySubscriberAndComponent(userSubscriber, INSTANCE_ID);
    assertThat(result, hasSize(6));
    result = subscriptionService.getBySubscriberAndComponent(user11Subscriber, INSTANCE_ID);
    assertThat(result, hasSize(2));

    subscriptionService.unsubscribeByResources(Arrays
        .asList(NodeSubscriptionResource.from(new NodePK("0", INSTANCE_ID)),
            NodeSubscriptionResource.from(new NodePK("1", INSTANCE_ID)),
            NodeSubscriptionResource.from(new NodePK("10", INSTANCE_ID)),
            NodeSubscriptionResource.from(new NodePK("20", INSTANCE_ID))));

    // Verifying the deleted subscriptions
    result = subscriptionService.getBySubscriberAndComponent(userSubscriber, INSTANCE_ID);
    assertThat(result, hasSize(2));
    result = subscriptionService.getBySubscriberAndComponent(user11Subscriber, INSTANCE_ID);
    assertThat(result, hasSize(0));
  }

  /**
   * Test of existsSubscription method, of interface SubscriptionService.
   */
  @Test
  void testExistsSubscription() {
    SubscriptionSubscriber subscriber = UserSubscriptionSubscriber.from("2");

    // Node - User 2 - Self creation method
    assertThat(subscriptionService.
        existsSubscription(new NodeSubscription("2", new NodePK("0", INSTANCE_ID))), is(true));

    // Node - User 2 - Self creation method
    assertThat(subscriptionService.
        existsSubscription(
        new NodeSubscription(subscriber, new NodePK("0", INSTANCE_ID), "unknownUser")),
        is(true));

    // Node - User 2 - Self creation method
    assertThat(subscriptionService.
        existsSubscription(new NodeSubscription(subscriber, new NodePK("0", INSTANCE_ID), "userA")),
        is(true));

    // Component - User 2 - Self creation method
    assertThat(subscriptionService.
        existsSubscription(new ComponentSubscription("2", INSTANCE_ID)), is(false));
  }

  /**
   * Test of getByResource method, of interface SubscriptionService.
   */
  @Test
  void testGetSubscriptionsByNodeResource() {
    SubscriptionResource resource = NodeSubscriptionResource.from(new NodePK("0", INSTANCE_ID));
    Collection<Subscription> subscriptions = subscriptionService.getByResource(resource);
    assertThat(subscriptions, hasSize(15));

    subscriptions = subscriptionService.getByResource(resource, SubscriptionMethod.SELF_CREATION);
    assertThat(subscriptions, hasSize(5));

    resource = NodeSubscriptionResource.from(new NodePK("10", INSTANCE_ID));
    subscriptions = subscriptionService.getByResource(resource);
    assertThat(subscriptions, hasSize(3));
  }

  /**
   * Test of getByResource method, of interface SubscriptionService.
   */
  @Test
  void testGetSubscriptionsByComponentResource() {
    SubscriptionResource resource = ComponentSubscriptionResource.from(INSTANCE_ID);
    Collection<Subscription> subscriptions = subscriptionService.getByResource(resource);
    assertThat(subscriptions, hasSize(9));

    resource = NodeSubscriptionResource.from(new NodePK("10", INSTANCE_ID));
    subscriptions = subscriptionService.getByResource(resource);
    assertThat(subscriptions, hasSize(3));
  }

  /**
   * Test of getByUserSubscriber method, of interface SubscriptionService.
   */
  @Test
  void testGetByUserSubscriber() {

    // User that is not in a group
    Collection<Subscription> result = subscriptionService.getByUserSubscriber("1");
    assertThat(result, hasSize(10));

    // User that is in a group
    result = subscriptionService.getByUserSubscriber(USERID_OF_GROUP_WITH_ONE_USER);
    assertThat(result, hasSize(2));
    assertThat(result, hasItem(
        new NodeSubscription(GroupSubscriptionSubscriber.from(GROUPID_WITH_ONE_USER),
            new NodePK("0", INSTANCE_ID))));
    assertThat(result, hasItem(
        new ComponentSubscription(GroupSubscriptionSubscriber.from(GROUPID_WITH_ONE_USER),
            INSTANCE_ID)));
  }

  /**
   * Test of getBySubscriber method, of interface SubscriptionService.
   */
  @Test
  void testGetBySubscriber() {
    // User
    Collection<Subscription> result = subscriptionService.
        getBySubscriber(UserSubscriptionSubscriber.from("1"));
    assertThat(result, hasSize(10));

    // Group
    result = subscriptionService.
        getBySubscriber(GroupSubscriptionSubscriber.from("1"));
    assertThat(result, hasSize(5));
  }

  /**
   * Test of getBySubscriberAndComponent method, of interface SubscriptionService.
   */
  @Test
  void testGetByUserSubscriberAndComponent() {
    Collection<Subscription> result = subscriptionService.
        getBySubscriberAndComponent(UserSubscriptionSubscriber.from("1"), INSTANCE_ID);
    assertThat(result, hasSize(8));

    String userId = "1";
    SubscriptionSubscriber user = UserSubscriptionSubscriber.from(userId);
    assertThat(result, hasItems(
        // self creation
        new NodeSubscription(userId, new NodePK("0", null, INSTANCE_ID)),
        new NodeSubscription(userId, new NodePK("10", null, INSTANCE_ID)),
        new NodeSubscription(userId, new NodePK("20", null, INSTANCE_ID)),
        new ComponentSubscription(userId, INSTANCE_ID),
        // forced
        new NodeSubscription(user, new NodePK("0", null, INSTANCE_ID), "userA"),
        new NodeSubscription(user, new NodePK("10", null, INSTANCE_ID), "userC"),
        new NodeSubscription(user, new NodePK("20", null, INSTANCE_ID), "userC"),
        new ComponentSubscription(user, INSTANCE_ID, "userB")));
  }

  /**
   * Test of getBySubscriberAndComponent method, of interface SubscriptionService.
   */
  @Test
  void testGetByGroupSubscriberAndComponent() {
    Collection<Subscription> result = subscriptionService.
        getBySubscriberAndComponent(GroupSubscriptionSubscriber.from("1"), INSTANCE_ID);
    assertThat(result, hasSize(4));

    SubscriptionSubscriber group = GroupSubscriptionSubscriber.from("1");
    assertThat(result, hasItems(
        new NodeSubscription(group, new NodePK("0", null, INSTANCE_ID), "userA"),
        new NodeSubscription(group, new NodePK("10", null, INSTANCE_ID), "userA"),
        new NodeSubscription(group, new NodePK("20", null, INSTANCE_ID), "userA"),
        new ComponentSubscription(group, INSTANCE_ID, "userA")));
  }

  /**
   * Test of getSubscribers method, of interface SubscriptionService.
   */
  @Test
  void testGetSubscribersForNodeResource() {
    Collection<SubscriptionSubscriber> result = subscriptionService
        .getSubscribers(NodeSubscriptionResource.from(new NodePK("0", "100", INSTANCE_ID)));
    assertThat(result, hasSize(10));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("1")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("2")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("3")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("4")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("5")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("1")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("2")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("3")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("4")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from(GROUPID_WITH_ONE_USER)));

    result = subscriptionService
        .getSubscribers(NodeSubscriptionResource.from(new NodePK("0", "100", INSTANCE_ID)),
        SubscriptionMethod.SELF_CREATION);
    assertThat(result, hasSize(5));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("1")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("2")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("3")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("4")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("5")));
  }

  /**
   * Test of getSubscribers method, of interface SubscriptionService.
   */
  @Test
  void testGetSubscribersForComponentResource() {
    Collection<SubscriptionSubscriber> result = subscriptionService.getSubscribers(
        ComponentSubscriptionResource.from(INSTANCE_ID));
    assertThat(result, hasSize(6));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("1")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("3")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("5")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("1")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("3")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from(GROUPID_WITH_ONE_USER)));
  }

  /**
   * Test of getUserSubscribers method, of interface SubscriptionService.
   */
  @Test
  void testGetUserSubscribersForNodeResource() {
    Collection<String> result = subscriptionService
        .getSubscribers(NodeSubscriptionResource.from(new NodePK("0", "100", INSTANCE_ID)))
        .getAllUserIds();
    assertThat(result, hasSize(6));
    assertThat(result, hasItem("1"));
    assertThat(result, hasItem("2"));
    assertThat(result, hasItem("3"));
    assertThat(result, hasItem("4"));
    assertThat(result, hasItem("5"));
    assertThat(result, hasItem(USERID_OF_GROUP_WITH_ONE_USER));

    result = subscriptionService
        .getSubscribers(NodeSubscriptionResource.from(new NodePK("0", "100", INSTANCE_ID)),
            SubscriptionMethod.SELF_CREATION).getAllUserIds();
    assertThat(result, hasSize(5));
    assertThat(result, hasItem("1"));
    assertThat(result, hasItem("2"));
    assertThat(result, hasItem("3"));
    assertThat(result, hasItem("4"));
    assertThat(result, hasItem("5"));
  }

  /**
   * Test of getUserSubscribers method, of interface SubscriptionService.
   */
  @Test
  void testGetUserSubscribersForComponentResource() {
    Collection<String> result =
        subscriptionService.getSubscribers(ComponentSubscriptionResource.from(INSTANCE_ID))
            .getAllUserIds();
    assertThat(result, hasSize(4));
    assertThat(result, hasItem("1"));
    assertThat(result, hasItem("3"));
    assertThat(result, hasItem("5"));
    assertThat(result, hasItem(USERID_OF_GROUP_WITH_ONE_USER));
  }

  /**
   * Test of getSubscribers method, of interface SubscriptionService.
   */
  @Test
  void testGetSubscribersForNodeResources() {
    List<NodeSubscriptionResource> resources = Arrays.asList(NodeSubscriptionResource.from(
        new NodePK("0", "100", INSTANCE_ID)), NodeSubscriptionResource.from(new NodePK("10",
        "100", INSTANCE_ID)));
    Collection<SubscriptionSubscriber> result = subscriptionService.getSubscribers(resources);
    assertThat(result, hasSize(10));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("1")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("2")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("3")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("4")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("5")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("1")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("2")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("3")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from("4")));
    assertThat(result, hasItem(GroupSubscriptionSubscriber.from(GROUPID_WITH_ONE_USER)));

    result = subscriptionService.getSubscribers(resources, SubscriptionMethod.SELF_CREATION);
    assertThat(result, hasSize(5));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("1")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("2")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("3")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("4")));
    assertThat(result, hasItem(UserSubscriptionSubscriber.from("5")));
  }

  /**
   * Test of isSubscriberSubscribedToResource method, of interface SubscriptionService.
   */
  @Test
  void testIsSubscriberSubscribedToNodeResource() {
    // User is subscribed
    assertThat(subscriptionService
        .isSubscriberSubscribedToResource(UserSubscriptionSubscriber.from("1"),
        NodeSubscriptionResource.from(new NodePK("0", INSTANCE_ID))), is(true));

    // User is subscribed through a group
    assertThat(subscriptionService.isSubscriberSubscribedToResource(
        UserSubscriptionSubscriber.from(USERID_OF_GROUP_WITH_ONE_USER),
        NodeSubscriptionResource.from(new NodePK("0", INSTANCE_ID))), is(false));

    // User is not subscribed
    assertThat(subscriptionService
        .isSubscriberSubscribedToResource(UserSubscriptionSubscriber.from("2563"),
        NodeSubscriptionResource.from(new NodePK("0", INSTANCE_ID))), is(false));
  }

  /**
   * Test of isSubscriberSubscribedToResource method, of interface SubscriptionService.
   */
  @Test
  void testIsSubscriberSubscribedToComponentResource() {
    // User is subscribed
    assertThat(subscriptionService
        .isSubscriberSubscribedToResource(UserSubscriptionSubscriber.from("1"),
            ComponentSubscriptionResource.from(INSTANCE_ID)), is(true));

    // User is subscribed through a group
    assertThat(subscriptionService.isSubscriberSubscribedToResource(
        UserSubscriptionSubscriber.from(USERID_OF_GROUP_WITH_ONE_USER),
        ComponentSubscriptionResource.from(INSTANCE_ID)), is(false));

    // User is not subscribed
    assertThat(subscriptionService
        .isSubscriberSubscribedToResource(UserSubscriptionSubscriber.from("2563"),
            ComponentSubscriptionResource.from(INSTANCE_ID)), is(false));
  }

  /**
   * Test of isUserSubscribedToResource method, of interface SubscriptionService.
   */
  @Test
  void testIsUserSubscribedToNodeResource() {
    // User is subscribed
    assertThat(subscriptionService.isUserSubscribedToResource("1",
        NodeSubscriptionResource.from(new NodePK("0", INSTANCE_ID))), is(true));

    // User is subscribed through a group
    assertThat(subscriptionService.isUserSubscribedToResource(USERID_OF_GROUP_WITH_ONE_USER,
        NodeSubscriptionResource.from(new NodePK("0", INSTANCE_ID))), is(true));

    // User is not subscribed
    assertThat(subscriptionService.isUserSubscribedToResource("2563",
        NodeSubscriptionResource.from(new NodePK("0", INSTANCE_ID))), is(false));
  }

  /**
   * Test of isUserSubscribedToResource method, of interface SubscriptionService.
   */
  @Test
  void testIsUserSubscribedToComponentResource() {
    // User is subscribed
    assertThat(subscriptionService
        .isUserSubscribedToResource("1", ComponentSubscriptionResource.from(INSTANCE_ID)),
        is(true));

    // User is subscribed through a group
    assertThat(subscriptionService.isUserSubscribedToResource(USERID_OF_GROUP_WITH_ONE_USER,
        ComponentSubscriptionResource.from(INSTANCE_ID)), is(true));

    // User is not subscribed
    assertThat(subscriptionService
            .isUserSubscribedToResource("2563", ComponentSubscriptionResource.from(INSTANCE_ID)),
        is(false));
  }

  /**
   * The subscription method and the creator of a subscription depend on who creates it: the
   * subscriber himself, or another user for him or for a group.
   */
  @Test
  void subscribeToANodeBySelfCreationOrForcedForAUserOrAGroup() {
    NodePK nodePk = new NodePK("26", "100", INSTANCE_ID);
    assertSubscriptionCreations((subscriber, creator) -> creator == null ?
            new NodeSubscription(subscriber, nodePk) :
            new NodeSubscription(subscriber, nodePk, creator),
        NODE, "26");
  }

  @Test
  void subscribeToAComponentBySelfCreationOrForcedForAUserOrAGroup() {
    assertSubscriptionCreations((subscriber, creator) -> creator == null ?
            new ComponentSubscription(subscriber, INSTANCE_ID) :
            new ComponentSubscription(subscriber, INSTANCE_ID, creator),
        COMPONENT, "0");
  }

  @Test
  void subscribeToASimpleResource() {
    ResourceReference pk = new ResourceReference("26", FORUM_INSTANCE_ID);
    TestForumSubscriptionResource resource = new TestForumSubscriptionResource(pk);
    SubscriptionSubscriber subscriber = toValidSubscriber(UserSubscriptionSubscriber.from("200"));

    subscriptionService.subscribe(new TestForumSubscription(subscriber, resource, "200"));

    Collection<Subscription> result =
        subscriptionService.getBySubscriberAndResource(subscriber, resource);
    assertThat(result, hasSize(1));
    Subscription subscription = result.iterator().next();
    assertThat(subscription.getSubscriber().getId(), is("200"));
    assertThat(subscription.getSubscriber().getType(), is(SubscriberType.USER));
    assertThat(subscription.getResource().getId(), is("26"));
    assertThat(subscription.getResource().getType(), is(FORUM));
    assertThat(subscription.getResource().getInstanceId(), is(FORUM_INSTANCE_ID));
    assertThat(subscription.getSubscriptionMethod(), is(SubscriptionMethod.SELF_CREATION));
    assertThat(subscription.getCreatorId(), is("200"));
  }

  @Test
  void getTheSubscribersOfASimpleResource() {
    ResourceReference pk = new ResourceReference("26", FORUM_INSTANCE_ID);
    assertThat(subscriptionService.getSubscribers(new TestForumMessageSubscriptionResource(pk)),
        empty());
    assertThat(subscriptionService.getSubscribers(new TestForumSubscriptionResource(pk)),
        contains(UserSubscriptionSubscriber.from("126")));
  }

  @Test
  void unsubscribeFromASimpleResource() {
    TestForumSubscriptionResource resource =
        new TestForumSubscriptionResource(new ResourceReference("26", FORUM_INSTANCE_ID));
    Subscription subscription = new TestForumSubscription("126", resource);
    assertThat(subscriptionService.getBySubscriberAndResource(subscription.getSubscriber(),
        resource), hasItem(subscription));

    subscriptionService.unsubscribe(subscription);

    assertThat(subscriptionService.getBySubscriberAndResource(subscription.getSubscriber(),
        resource), empty());
  }

  @Test
  void unsubscribeAGroupFromANode() {
    assertUnsubscription(new NodeSubscription(GroupSubscriptionSubscriber.from("2"),
        new NodePK("0", INSTANCE_ID), "userA"));
  }

  @Test
  void unsubscribeAGroupFromAComponent() {
    assertUnsubscription(new ComponentSubscription(GroupSubscriptionSubscriber.from("55"),
        INSTANCE_ID, "userA"));
  }

  private void assertUnsubscription(Subscription subscription) {
    Collection<Subscription> result = subscriptionService.getBySubscriberAndResource(
        subscription.getSubscriber(), subscription.getResource());
    assertThat(result, contains(subscription));

    subscriptionService.unsubscribe(subscription);

    assertThat(subscriptionService.getBySubscriberAndResource(subscription.getSubscriber(),
        subscription.getResource()), empty());
  }

  /**
   * Creates with the specified factory the subscriptions of a user and of a group, in the name of
   * the subscriber or of another user, and checks the method and the creator of the stored
   * subscriptions.
   * @param subscription a factory of a subscription for the given subscriber and the given
   * creator; without creator, the subscription is created by the subscriber himself.
   */
  private void assertSubscriptionCreations(
      BiFunction<SubscriptionSubscriber, String, Subscription> subscription,
      SubscriptionResourceType resourceType, String resourceId) {
    SubscriptionSubscriber user = toValidSubscriber(UserSubscriptionSubscriber.from("100"));
    SubscriptionSubscriber group = toValidSubscriber(GroupSubscriptionSubscriber.from("100"));
    SubscriptionSubscriber otherUser = toValidSubscriber(UserSubscriptionSubscriber.from("101"));
    SubscriptionSubscriber otherGroup = toValidSubscriber(GroupSubscriptionSubscriber.from("101"));

    assertCreatedSubscription(subscription.apply(user, null), SubscriptionMethod.SELF_CREATION,
        "100", resourceType, resourceId);
    assertCreatedSubscription(subscription.apply(otherUser, "101"),
        SubscriptionMethod.SELF_CREATION, "101", resourceType, resourceId);
    assertCreatedSubscription(subscription.apply(toValidSubscriber(
            UserSubscriptionSubscriber.from("102")), "200"), SubscriptionMethod.FORCED, "200",
        resourceType, resourceId);
    assertCreatedSubscription(subscription.apply(group, "100"), SubscriptionMethod.FORCED, "100",
        resourceType, resourceId);
    assertCreatedSubscription(subscription.apply(otherGroup, "200"), SubscriptionMethod.FORCED,
        "200", resourceType, resourceId);
  }

  private void assertCreatedSubscription(Subscription subscription, SubscriptionMethod method,
      String creatorId, SubscriptionResourceType resourceType, String resourceId) {
    assertThat(subscriptionService.getBySubscriberAndResource(subscription.getSubscriber(),
        subscription.getResource()), empty());

    subscriptionService.subscribe(subscription);

    Collection<Subscription> result = subscriptionService.getBySubscriberAndResource(
        subscription.getSubscriber(), subscription.getResource());
    assertThat(result, hasSize(1));
    Subscription stored = result.iterator().next();
    assertThat(stored.getSubscriber().getId(), is(subscription.getSubscriber().getId()));
    assertThat(stored.getSubscriber().getType(), is(subscription.getSubscriber().getType()));
    assertThat(stored.getResource().getType(), is(resourceType));
    assertThat(stored.getResource().getId(), is(resourceId));
    assertThat(stored.getResource().getInstanceId(), is(INSTANCE_ID));
    assertThat(stored.getSubscriptionMethod(), is(method));
    assertThat(stored.getCreatorId(), is(creatorId));
  }
}
