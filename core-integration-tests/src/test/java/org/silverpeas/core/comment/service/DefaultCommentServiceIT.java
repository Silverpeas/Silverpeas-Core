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
package org.silverpeas.core.comment.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.cache.service.CacheAccessorProvider;
import org.silverpeas.core.comment.model.Comment;
import org.silverpeas.core.comment.model.CommentId;
import org.silverpeas.core.comment.model.CommentedPublicationInfo;
import org.silverpeas.core.comment.socialnetwork.SocialInformationComment;
import org.silverpeas.core.comment.test.CommentBuilder;
import org.silverpeas.core.comment.test.MyCommentActionListener;
import org.silverpeas.core.date.Period;
import org.silverpeas.core.socialnetwork.model.SocialInformationType;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.kernel.SilverpeasRuntimeException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests on the DefaultCommentService behaviour: the persistence of the comments, the
 * queries on them, the feed of the social network and the notification of the listeners.
 */
@IntegrationTest
@ModifiesData("comment-dataset.sql")
class DefaultCommentServiceIT {

  private static final String RESOURCE_TYPE = "RtypeTest";
  private static final String OTHER_RESOURCE_TYPE = "RtypeTestAutre";
  private static final String TOOL_RESOURCE_TYPE = "RtypeUniqueTest";
  private static final String INSTANCE_ID = "instanceId10";
  private static final String OTHER_INSTANCE_ID = "instanceId20";
  private static final String HETFIELD = "2";
  private static final String HAMMETT = "3";

  private MyCommentActionListener listener;
  private CommentService commentService;

  @BeforeEach
  void setUp() {
    listener = ServiceProvider.getService(MyCommentActionListener.class);
    commentService = ServiceProvider.getService(CommentService.class);
    listener.reset();
    CacheAccessorProvider.getSessionCacheAccessor().newSessionCache(User.getById(HETFIELD));
  }

  @AfterEach
  void tearDown() {
    listener.reset();
  }

  /**
   * When a comment is added, then any listeners subscribed for a such events should be invoked.
   */
  @Test
  void subscribersShouldBeInvokedAtCommentAdding() {
    commentService.createComment(CommentBuilder.getBuilder().buildWith(HETFIELD, "Vu à la télé"));
    assertTrue(listener.isInvoked());
    assertEquals(1, listener.getInvocationCount());
    assertTrue(listener.isCommentAdded());
    assertFalse(listener.isCommentRemoved());
  }

  /**
   * When a comment is deleted, then any listeners subscribed for a such events should be invoked.
   */
  @Test
  void subscribersShouldBeInvokedAtCommentDeletion() {
    List<Comment> allComments = commentService.getAllCommentsOnResource(RESOURCE_TYPE,
        CommentBuilder.getResourceReference());
    commentService.deleteComment(allComments.getFirst().getIdentifier());
    assertTrue(listener.isInvoked());
    assertEquals(1, listener.getInvocationCount());
    assertFalse(listener.isCommentAdded());
    assertTrue(listener.isCommentRemoved());
  }

  /**
   * When several comments are deleted, then any listeners subscribed for a such events should be
   * invoked.
   */
  @Test
  void subscribersShouldBeInvokedAtSeveralCommentsDeletion() {
    List<Comment> allComments = commentService.getAllCommentsOnResource(RESOURCE_TYPE,
        CommentBuilder.getResourceReference());
    commentService.deleteAllCommentsOnResource(RESOURCE_TYPE,
        CommentBuilder.getResourceReference());
    assertTrue(listener.isInvoked());
    assertEquals(allComments.size(), listener.getInvocationCount());
    assertFalse(listener.isCommentAdded());
    assertTrue(listener.isCommentRemoved());
  }

  @Test
  void createAComment() {
    ResourceReference resource = new ResourceReference("200", "kmelia18");
    Comment comment = new Comment(new CommentId("kmelia18", null), HETFIELD, RESOURCE_TYPE,
        resource, new Date());
    comment.setMessage("A dummy message");

    Comment created = commentService.createComment(comment);
    assertEquals("kmelia18", created.getComponentInstanceId());
    assertEquals("1022", created.getIdentifier().getLocalId());

    Comment saved = commentService.getComment(created.getIdentifier());
    assertEquals(RESOURCE_TYPE, saved.getResourceType());
    assertEquals(HETFIELD, saved.getCreatorId());
    assertEquals("A dummy message", saved.getMessage());
    assertEquals(LocalDate.now(), toLocalDate(saved.getCreationDate()));
    assertEquals(LocalDate.now(), toLocalDate(saved.getLastUpdateDate()));
  }

  @Test
  void getACommentNeverModified() {
    Comment comment = commentService.getComment(new CommentId(INSTANCE_ID, "1000"));
    assertEquals(HETFIELD, comment.getCreatorId());
    assertEquals("Hetfield", comment.getCreator().getDisplayedName());
    assertEquals("my comments", comment.getMessage());
    assertEquals(dateOf("2019-10-15"), comment.getCreationDate());
    assertEquals(comment.getCreationDate(), comment.getLastUpdateDate());
  }

  @Test
  void updateAComment() {
    CommentId id = new CommentId(INSTANCE_ID, "1000");
    Comment comment = commentService.getComment(id);
    Date modificationDate = java.sql.Date.valueOf("2021-01-01");
    comment.setMessage("A dummy message");
    comment.setLastUpdateDate(modificationDate);

    commentService.updateComment(comment);

    Comment updated = commentService.getComment(id);
    assertEquals("Hetfield", updated.getCreator().getDisplayedName());
    assertEquals("A dummy message", updated.getMessage());
    assertEquals(dateOf("2019-10-15"), updated.getCreationDate());
    assertEquals(modificationDate, updated.getLastUpdateDate());
    assertEquals(id, updated.getIdentifier());
  }

  @Test
  void aDeletedCommentDoesNotExistAnymore() {
    CommentId id = new CommentId(INSTANCE_ID, "1000");
    commentService.deleteComment(id);
    assertThrows(SilverpeasRuntimeException.class, () -> commentService.getComment(id));
  }

  @Test
  void moveTheCommentsOfAResourceToAnotherOne() {
    ResourceReference source = new ResourceReference("500", INSTANCE_ID);
    ResourceReference target = new ResourceReference("newResourceId", "newInstanceId");

    commentService.moveComments(RESOURCE_TYPE, source, target);

    assertTrue(commentService.getAllCommentsOnResource(RESOURCE_TYPE, source).isEmpty());
    assertThrows(SilverpeasRuntimeException.class,
        () -> commentService.getComment(new CommentId(INSTANCE_ID, "1000")));
    Comment moved = commentService.getComment(new CommentId("newInstanceId", "1000"));
    assertEquals(HETFIELD, moved.getCreatorId());
    assertEquals("my comments", moved.getMessage());
    assertEquals(RESOURCE_TYPE, moved.getResourceType());
    assertEquals(dateOf("2019-10-15"), moved.getCreationDate());
    assertEquals(target, moved.getResourceReference());
    moved = commentService.getComment(new CommentId("newInstanceId", "1001"));
    assertEquals(HAMMETT, moved.getCreatorId());
    assertEquals(dateOf("2020-06-16"), moved.getLastUpdateDate());
    assertEquals(target, moved.getResourceReference());
    // the comment of another type on the same resource isn't moved
    assertEquals(1, commentService.getCommentsCountOnResource(OTHER_RESOURCE_TYPE, source));
  }

  @Test
  void theLastCommentsOfAComponentInstanceAreTheMostRecentOnes() {
    List<Comment> comments = commentService.getLastComments(INSTANCE_ID, 2);
    assertEquals(List.of("1002", "1001"), idsOf(comments));
    Comment last = comments.getFirst();
    assertEquals(HAMMETT, last.getCreatorId());
    assertEquals("500", last.getResourceReference().getLocalId());
    assertEquals("my comments are good", last.getMessage());
    assertEquals(dateOf("2019-10-18"), last.getCreationDate());
  }

  @Test
  void allTheLastCommentsOfAComponentInstanceAreGotWithoutLimit() {
    assertEquals(List.of("1002", "1001", "1000"),
        idsOf(commentService.getLastComments(INSTANCE_ID, 0)));
  }

  @Test
  void noLastCommentsForAComponentInstanceWithoutAnyComment() {
    assertTrue(commentService.getLastComments("instanceId1000", 0).isEmpty());
  }

  @Test
  void theMostCommentedResources() {
    List<CommentedPublicationInfo> all = commentService.getAllMostCommentedPublicationsInfo();
    assertEquals(6, all.size());
    assertEquals(2, all.get(0).getCommentCount());
    assertEquals(1, all.get(1).getCommentCount());

    List<CommentedPublicationInfo> ofTool =
        commentService.getMostCommentedPublicationsInfo(TOOL_RESOURCE_TYPE);
    assertEquals(2, ofTool.size());
    assertEquals(1, ofTool.get(0).getCommentCount());
    assertEquals(1, ofTool.get(1).getCommentCount());
  }

  @Test
  void theMostCommentedResourcesOfAComponentInstance() {
    List<CommentedPublicationInfo> commented =
        commentService.getMostCommentedPublicationsInfo(RESOURCE_TYPE,
            List.of(new ResourceReference(null, INSTANCE_ID)));
    assertEquals(2, commented.size());
    assertEquals("500", commented.getFirst().getPublicationId());
    assertEquals(RESOURCE_TYPE, commented.getFirst().getPublicationType());
    assertEquals(2, commented.getFirst().getCommentCount());
    assertTrue(commentService.getMostCommentedPublicationsInfo(RESOURCE_TYPE, List.of()).isEmpty());
  }

  @Test
  void countTheCommentsOnAResource() {
    ResourceReference resource = new ResourceReference("500", INSTANCE_ID);
    assertEquals(2, commentService.getCommentsCountOnResource(RESOURCE_TYPE, resource));
    assertEquals(1, commentService.getCommentsCountOnResource(OTHER_RESOURCE_TYPE, resource));
    assertEquals(0, commentService.getCommentsCountOnResource("RtypeTestNull", resource));
    assertEquals(0, commentService.getCommentsCountOnResource(OTHER_RESOURCE_TYPE,
        new ResourceReference("500", "instanceId1")));
    assertEquals(0, commentService.getCommentsCountOnResource(OTHER_RESOURCE_TYPE,
        new ResourceReference("50", INSTANCE_ID)));
    assertEquals(1, commentService.getCommentsCountOnResource(OTHER_RESOURCE_TYPE,
        new ResourceReference(null, INSTANCE_ID)));
  }

  @Test
  void countTheCommentsByResourceOfAComponentInstance() {
    Map<ResourceReference, Integer> counts =
        commentService.getCommentCountIndexedByResource(RESOURCE_TYPE, INSTANCE_ID);
    assertEquals(1, counts.size());
    assertEquals(2, counts.values().iterator().next());
  }

  @Test
  void getTheCommentsOnAResource() {
    ResourceReference resource = new ResourceReference("500", INSTANCE_ID);
    assertEquals(2, commentService.getAllCommentsOnResource(RESOURCE_TYPE, resource).size());
    assertEquals(1,
        commentService.getAllCommentsOnResource(OTHER_RESOURCE_TYPE, resource).size());
    assertEquals(0, commentService.getAllCommentsOnResource("RtypeTestNull", resource).size());
    assertEquals(0, commentService.getAllCommentsOnResource(OTHER_RESOURCE_TYPE,
        new ResourceReference("500", "instanceId1")).size());
    assertEquals(0, commentService.getAllCommentsOnResource(OTHER_RESOURCE_TYPE,
        new ResourceReference("50", INSTANCE_ID)).size());
  }

  @Test
  void getTheCommentsMatchingAPartialReference() {
    assertEquals(1, commentService.getAllCommentsOnResource(OTHER_RESOURCE_TYPE,
        new ResourceReference(null, INSTANCE_ID)).size());
    assertEquals(2, commentService.getAllCommentsOnResource(OTHER_RESOURCE_TYPE,
        new ResourceReference(null, null)).size());
    assertEquals(3, commentService.getAllCommentsOnResource(null,
        new ResourceReference("500", INSTANCE_ID)).size());
    assertEquals(3, commentService.getAllCommentsOnResource(null,
        new ResourceReference(null, INSTANCE_ID)).size());
    assertEquals(3, commentService.getAllCommentsOnResource(null,
        new ResourceReference("500", null)).size());
  }

  @Test
  void deleteTheCommentsOfAResource() {
    ResourceReference resource = new ResourceReference("500", INSTANCE_ID);
    commentService.deleteAllCommentsOnResource(RESOURCE_TYPE, resource);
    assertTrue(commentService.getAllCommentsOnResource(RESOURCE_TYPE, resource).isEmpty());
    assertEquals(1, commentService.getCommentsCountOnResource(OTHER_RESOURCE_TYPE, resource));
  }

  @Test
  void deleteAllTheCommentsOfAType() {
    commentService.deleteAllCommentsOnResource(RESOURCE_TYPE, new ResourceReference(null, null));
    assertEquals(3, listener.getInvocationCount());
    assertTrue(commentService.getAllCommentsOnResource(RESOURCE_TYPE,
        new ResourceReference(null, null)).isEmpty());
  }

  @Test
  void deleteAllTheCommentsOfAResourceWhateverTheirType() {
    commentService.deleteAllCommentsOnResource(null, new ResourceReference("500"));
    assertEquals(3, listener.getInvocationCount());
    assertTrue(commentService.getAllCommentsOnResource(null,
        new ResourceReference("500", null)).isEmpty());
  }

  @Test
  void theFeedOfAUserHasItsCommentsCreated() {
    List<SocialInformationComment> feed =
        commentService.getSocialInformationCommentsListByUserId(null, HETFIELD, null);
    assertEquals(1, feed.size());
    SocialInformationComment creation = feed.getFirst();
    assertNull(creation.getTitle());
    assertEquals("my comments", creation.getDescription());
    assertEquals(HETFIELD, creation.getAuthor());
    assertNull(creation.getUrl());
    assertEquals(java.sql.Date.valueOf("2019-10-15"), creation.getDate());
    assertEquals(SocialInformationType.COMMENTPUBLICATION.name(), creation.getType());
    assertEquals("COMMENTPUBLICATION_new.gif", creation.getIcon());
    assertFalse(creation.isUpdated());
  }

  @Test
  void theFeedOfAUserHasItsCommentsModified() {
    List<SocialInformationComment> feed =
        commentService.getSocialInformationCommentsListByUserId(null, HAMMETT, null);
    assertEquals(6, feed.size());
    SocialInformationComment update = feed.getFirst();
    assertNull(update.getTitle());
    assertNotNull(update.getDescription());
    assertEquals(HAMMETT, update.getAuthor());
    assertEquals(java.sql.Date.valueOf("2020-06-16"), update.getDate());
    assertEquals("COMMENTPUBLICATION_update.gif", update.getIcon());
    assertTrue(update.isUpdated());
  }

  @Test
  void theFeedOfTheContactsOfAUser() {
    assertEquals(7, commentService.getSocialInformationCommentsListOfMyContacts(null,
        List.of(HETFIELD, HAMMETT), null, null).size());
  }

  @Test
  void theFeedIsFilteredByResourceTypes() {
    assertEquals(3, commentService.getSocialInformationCommentsListOfMyContacts(
        List.of(RESOURCE_TYPE), null, null, null).size());
    assertEquals(5, commentService.getSocialInformationCommentsListOfMyContacts(
        List.of(RESOURCE_TYPE, OTHER_RESOURCE_TYPE), null, null, null).size());
  }

  @Test
  void theFeedIsFilteredByComponentInstances() {
    assertEquals(3, commentService.getSocialInformationCommentsListOfMyContacts(null, null,
        List.of(INSTANCE_ID), null).size());
    assertEquals(2, commentService.getSocialInformationCommentsListOfMyContacts(null, null,
        List.of(OTHER_INSTANCE_ID), null).size());
    assertEquals(5, commentService.getSocialInformationCommentsListOfMyContacts(null, null,
        List.of(INSTANCE_ID, OTHER_INSTANCE_ID), null).size());
  }

  @Test
  void theFeedIsFilteredByPeriod() {
    assertEquals(7, feedIn("2019-10-15", "2020-06-16").size());
    assertEquals(1, feedIn("2019-10-15", "2019-10-15").size());
    assertEquals(6, feedIn("2019-10-18", "2019-10-18").size());
    assertEquals(6, feedIn("2020-06-16", "2020-06-16").size());
    assertTrue(feedIn("2020-06-17", "2020-06-17").isEmpty());
  }

  @Test
  void theFeedIsFilteredOnAllTheCriteria() {
    Period lastUpdate = Period.between(LocalDate.parse("2020-06-16"), LocalDate.parse("2020-06-16"));
    assertEquals(2, commentService.getSocialInformationCommentsListByUserId(
        List.of(RESOURCE_TYPE), HAMMETT, lastUpdate).size());
    assertEquals(4, commentService.getSocialInformationCommentsListByUserId(
        List.of(RESOURCE_TYPE, OTHER_RESOURCE_TYPE), HAMMETT, lastUpdate).size());
    assertTrue(commentService.getSocialInformationCommentsListByUserId(
        List.of(RESOURCE_TYPE, OTHER_RESOURCE_TYPE), HAMMETT,
        Period.between(LocalDate.parse("2020-06-17"), LocalDate.parse("2020-06-17"))).isEmpty());
  }

  private List<SocialInformationComment> feedIn(String start, String end) {
    return commentService.getSocialInformationCommentsListOfMyContacts(null, null, null,
        Period.between(LocalDate.parse(start), LocalDate.parse(end)));
  }

  private static List<String> idsOf(List<Comment> comments) {
    return comments.stream().map(Comment::getId).toList();
  }

  private static Date dateOf(String date) {
    return java.sql.Date.valueOf(date);
  }

  private static LocalDate toLocalDate(Date date) {
    return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
  }
}
