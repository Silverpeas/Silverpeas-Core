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
package org.silverpeas.core.contribution.publication.service;

import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.annotation.Service;
import org.silverpeas.core.contribution.ContributionModification;
import org.silverpeas.core.contribution.ContributionMove;
import org.silverpeas.core.contribution.model.Contribution;
import org.silverpeas.core.admin.PaginationPage;
import org.silverpeas.core.contribution.publication.dao.PublicationCriteria;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.model.PublicationPK;
import org.silverpeas.core.contribution.publication.model.PublicationRuntimeException;
import org.silverpeas.core.contribution.publication.social.SocialInformationPublication;
import org.silverpeas.core.node.model.NodePK;
import org.silverpeas.core.notification.system.ResourceEvent;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.test.util.RandomGenerator;
import org.silverpeas.core.util.DateUtil;
import org.silverpeas.core.util.ServiceProvider;

import java.text.ParseException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests on the publications, from the service down to their persistence: the getting
 * of the publications by different criteria, their creation, update and move, and the data of a
 * publication before its update as received by the listeners of the update events.
 * @author Yohann Chastagnier
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData(value = "test-publication-dao-dataset.sql", emptyDatabase = true)
class PublicationServiceIT {

  private static final PublicationPK PUBLICATION_1 = new PublicationPK("100", "kmelia200");
  private static final PublicationPK PUBLICATION_2 = new PublicationPK("101", "kmelia200");
  private static final List<String> LAST_PUBLICATION_INSTANCES =
      List.of("kmelia1100", "kmelia1200");

  @Inject
  private PublicationService publicationService;

  @Inject
  private DataBeforeUpdate dataBeforeUpdate;

  @BeforeEach
  void setup() {
    dataBeforeUpdate.clear();
  }

  @DisplayName("Default update of a publication")
  @Test
  void defaultUpdate() {
    PublicationPK pk = new PublicationPK("100", "kmelia200");
    final PublicationDetail before = publicationService.getDetail(pk);
    assertBeforeUpdateData(before);
    new UpdateTreatment(publicationService).execute(pk);
    assertThat(dataBeforeUpdate.getPublicationsBeforeUpdate(), hasSize(1));
    dataBeforeUpdate.getPublicationsBeforeUpdate().forEach(this::assertBeforeUpdateData);
  }

  @DisplayName("Simulating two updates into a same transaction and verifying that publication " +
      "data before the two update are the one before the transaction, and not those just after " +
      "the first update")
  @Test
  void twoUpdatesIntoSameTransaction() {
    PublicationPK pk = new PublicationPK("100", "kmelia200");
    final PublicationDetail before = publicationService.getDetail(pk);
    assertBeforeUpdateData(before);
    final UpdateTreatment updateTreatment = new UpdateTreatment(publicationService);
    Transaction.getTransaction().perform(() -> {
      updateTreatment.execute(pk);
      updateTreatment.execute(pk);
      return null;
    });
    assertThat(dataBeforeUpdate.getPublicationsBeforeUpdate(), hasSize(2));
    dataBeforeUpdate.getPublicationsBeforeUpdate().forEach(this::assertBeforeUpdateData);
  }

  @DisplayName("Update publication by forcing last update data")
  @Test
  void updateByForcingLastUpdateData() {
    PublicationPK pk = new PublicationPK("100", "kmelia200");
    final PublicationDetail before = publicationService.getDetail(pk);
    assertBeforeUpdateData(before);
    new UpdateTreatment(publicationService).withLastUpdateDateForcedWith(
        java.sql.Date.valueOf("2050-01-01")).execute(pk);
    assertThat(dataBeforeUpdate.getPublicationsBeforeUpdate(), hasSize(1));
    dataBeforeUpdate.getPublicationsBeforeUpdate().forEach(this::assertBeforeUpdateData);
  }

  @DisplayName("Update publication by forcing last update data and indicating also no update of " +
      "last update data")
  @Test
  void updateByForcingLastUpdateDataAndIndicatingAlsoNoUpdateOfLastUpdateData() {
    PublicationPK pk = new PublicationPK("100", "kmelia200");
    final PublicationDetail before = publicationService.getDetail(pk);
    assertBeforeUpdateData(before);
    new UpdateTreatment(publicationService).withLastUpdateDateForcedWith(
        java.sql.Date.valueOf("2050-01-01")).noUpdateOfLastUpdateData().execute(pk);
    assertThat(dataBeforeUpdate.getPublicationsBeforeUpdate(), hasSize(1));
    dataBeforeUpdate.getPublicationsBeforeUpdate().forEach(this::assertBeforeUpdateData);
  }

  @DisplayName("Update publication by indicating also no update of last update data")
  @Test
  void updateByIndicatingAlsoNoUpdateOfLastUpdateData() {
    PublicationPK pk = new PublicationPK("100", "kmelia200");
    final PublicationDetail before = publicationService.getDetail(pk);
    assertBeforeUpdateData(before);
    new UpdateTreatment(publicationService).noUpdateOfLastUpdateData().execute(pk);
    assertThat(dataBeforeUpdate.getPublicationsBeforeUpdate(), hasSize(1));
    dataBeforeUpdate.getPublicationsBeforeUpdate().forEach(this::assertBeforeUpdateData);
  }

  @DisplayName("Update publication by simulating a move operation")
  @Test
  void updateBySimulatingMoveOperation() {
    PublicationPK pk = new PublicationPK("100", "kmelia200");
    final PublicationDetail before = publicationService.getDetail(pk);
    assertBeforeUpdateData(before);
    new UpdateTreatment(publicationService).simulatingMoveOperation().execute(pk);
    assertThat(dataBeforeUpdate.getPublicationsBeforeUpdate(), hasSize(1));
    dataBeforeUpdate.getPublicationsBeforeUpdate().forEach(this::assertBeforeUpdateData);
  }

  @Test
  void getAPublication() {
    PublicationDetail publication = publicationService.getDetail(PUBLICATION_1);

    assertBeforeUpdateData(publication);
    assertThat(publicationService.getDetail(new PublicationPK("999", "kmelia200")), nullValue());
  }

  @Test
  void getAPublicationByItsName() {
    PublicationPK inInstance = new PublicationPK(null, "kmelia200");

    assertThat(publicationService.getDetailByName(inInstance, "Publication 1").getPK(),
        is(PUBLICATION_1));
    assertThat(publicationService.getDetailByNameAndNodeId(inInstance, "Publication 2", 110)
        .getPK(), is(PUBLICATION_2));
    assertThrows(PublicationRuntimeException.class,
        () -> publicationService.getDetailByNameAndNodeId(inInstance, "Publication 1", 999));
  }

  @Test
  void getThePublicationsOfANode() {
    NodePK node = new NodePK("110", "kmelia200");

    assertThat(pksOf(publicationService.getDetailsByFatherPK(node)),
        contains(PUBLICATION_1, PUBLICATION_2));
    assertThat(pksOf(publicationService.getDetailsByFatherPK(node, null, false, "100")),
        contains(PUBLICATION_1));
    assertThat(pksOf(publicationService.getDetailsByFatherPK(node, null, true, "100")),
        contains(PUBLICATION_1));
    assertThat(publicationService.getDetailsByFatherPK(new NodePK("999", "kmelia200")), empty());
  }

  @Test
  void getThePublicationsOfNodesWithAGivenStatus() {
    List<String> valid = List.of(PublicationDetail.VALID_STATUS);

    assertThat(pksOf(publicationService.getDetailsByFatherIdsAndStatusList(List.of("110"),
        "kmelia200", "P.pubName", valid, true)), contains(PUBLICATION_1, PUBLICATION_2));
    assertThat(publicationService.getDetailsByFatherIdsAndStatusList(List.of("999"), "kmelia200",
        "P.pubName", valid, true), empty());
  }

  @Test
  void getThePublicationsOfComponentInstancesWithAGivenStatus() {
    assertThat(pksOf(publicationService.getPublicationsByCriteria(PublicationCriteria
        .excludingTrashNodeOnComponentInstanceIds("kmelia200")
        .ofStatus(PublicationDetail.VALID_STATUS))),
        containsInAnyOrder(PUBLICATION_1, PUBLICATION_2));
    assertThat(publicationService.getPublicationsByCriteria(PublicationCriteria
        .excludingTrashNodeOnComponentInstanceIds(List.of("kmelia200", "kmelia201"))
        .ofStatus(PublicationDetail.DRAFT_STATUS)), empty());
    assertThat(publicationService.getPublicationsByCriteria(PublicationCriteria
        .excludingTrashNodeOnComponentInstanceIds(List.of("kmelia201"))
        .ofStatus(PublicationDetail.VALID_STATUS)), empty());
  }

  @Test
  void createAPublication() {
    Date today = java.sql.Date.valueOf(LocalDate.now());
    Date beginDate = java.sql.Date.valueOf(LocalDate.now().plusDays(1));
    Date endDate = java.sql.Date.valueOf(LocalDate.now().plusDays(10));
    PublicationDetail publication = PublicationDetail.builder()
        .setPk(new PublicationPK(null, "kmelia200"))
        .setNameAndDescription("Une publication", "Une nouvelle publication")
        .created(today, "100")
        .setBeginDateTime(beginDate, "08:00")
        .setEndDateTime(endDate, "18:30")
        .setImportance(3)
        .setVersion("1.0")
        .setKeywords("nouvelle publication")
        .setContentPagePath("Contenu")
        .build();

    PublicationPK pk = publicationService.createPublication(publication);

    assertThat(Integer.parseInt(pk.getId()), greaterThan(101));
    PublicationDetail created = publicationService.getDetail(pk);
    assertThat(created.getName(), is("Une publication"));
    assertThat(created.getDescription(), is("Une nouvelle publication"));
    assertThat(created.getCreationDate(), is(today));
    assertThat(created.getCreatorId(), is("100"));
    assertThat(created.getBeginDate(), is(beginDate));
    assertThat(created.getBeginHour(), is("08:00"));
    assertThat(created.getEndDate(), is(endDate));
    assertThat(created.getEndHour(), is("18:30"));
    assertThat(created.getImportance(), is(3));
    assertThat(created.getVersion(), is("1.0"));
    assertThat(created.getKeywords(), is("nouvelle publication"));
    assertThat(created.getContentPagePath(), is("Contenu"));
    assertThat(created.getInstanceId(), is("kmelia200"));
  }

  @Test
  void updateAPublication() {
    PublicationDetail publication = publicationService.getDetail(PUBLICATION_1);
    publication.setName("Publication renommée");
    publication.setDescription("Une autre description");
    publication.setImportance(4);
    publication.setKeywords("autre");
    publication.setContentPagePath("Autre contenu");
    publication.setUpdaterId("101");

    publicationService.setDetail(publication);

    PublicationDetail updated = publicationService.getDetail(PUBLICATION_1);
    assertThat(updated.getName(), is("Publication renommée"));
    assertThat(updated.getDescription(), is("Une autre description"));
    assertThat(updated.getImportance(), is(4));
    assertThat(updated.getKeywords(), is("autre"));
    assertThat(updated.getContentPagePath(), is("Autre contenu"));
    assertThat(updated.getUpdaterId(), is("101"));
    assertThat(updated.getCreatorId(), is("100"));
    assertThat(DateUtil.formatDate(updated.getCreationDate()), is("2008/11/18"));
  }

  @Test
  void moveAPublicationToANodeOfAnotherComponentInstance() {
    NodePK target = new NodePK("0", "kmelia300");

    publicationService.movePublication(new PublicationPK("100", "kmelia200"), target, false);

    PublicationPK moved = new PublicationPK("100", "kmelia300");
    assertThat(publicationService.getDetail(moved).getName(), is("Publication 1"));
    assertThat(publicationService.getAllFatherPK(moved), contains(target));
    assertThat(pksOf(publicationService.getDetailsByFatherPK(new NodePK("110", "kmelia200"))),
        contains(PUBLICATION_2));
  }

  @Test
  void getThePublicationsCreatedOrUpdatedByAUserInAPeriod() throws ParseException {
    List<SocialInformationPublication> created = publicationService
        .getAllPublicationsWithStatusbyUserid("100", DateUtil.parse("2008/11/01"),
            DateUtil.parse("2008/11/30"));
    assertThat(created.stream().map(s -> s.getPublication().getPK()).toList(),
        contains(PUBLICATION_1));
    assertThat(created.get(0).isUpdated(), is(false));

    List<SocialInformationPublication> updated = publicationService
        .getAllPublicationsWithStatusbyUserid("200", DateUtil.parse("2009/11/01"),
            DateUtil.parse("2009/11/30"));
    assertThat(updated.stream().map(s -> s.getPublication().getPK()).toList(),
        contains(PUBLICATION_2, PUBLICATION_1));
    assertThat(updated.stream().allMatch(SocialInformationPublication::isUpdated), is(true));
  }

  @Test
  void getThePublicationsOfTheContactsOfAUserInAPeriod() throws ParseException {
    List<SocialInformationPublication> publications = publicationService
        .getSocialInformationsListOfMyContacts(List.of("100", "200"), List.of("kmelia200"),
            DateUtil.parse("2009/11/01"), DateUtil.parse("2009/11/30"));

    assertThat(publications.stream().map(s -> s.getPublication().getPK()).toList(),
        hasItems(PUBLICATION_1, PUBLICATION_2));
  }

  @Test
  @ModifiesData("last-publications-dataset.sql")
  void getTheLastValidPublicationsInANode() {
    assertThat(pksOf(publicationService.getPublicationsByCriteria(PublicationCriteria
            .onComponentInstanceIds(LAST_PUBLICATION_INSTANCES)
            .ofStatus(PublicationDetail.VALID_STATUS)
            .mustHaveAtLeastOneNodeFather()
            .orderByDescendingLastUpdateDate())),
        contains(lastPublication("1200", "kmelia1200"), lastPublication("1101", "kmelia1100"),
            lastPublication("1100", "kmelia1100"), lastPublication("1202", "kmelia1200")));
  }

  @Test
  @ModifiesData("last-publications-dataset.sql")
  void getTheLastValidPublicationsOutsideTheBin() {
    assertThat(pksOf(publicationService.getPublicationsByCriteria(PublicationCriteria
            .excludingTrashNodeOnComponentInstanceIds(LAST_PUBLICATION_INSTANCES)
            .ofStatus(PublicationDetail.VALID_STATUS)
            .orderByDescendingLastUpdateDate())),
        contains(lastPublication("1200", "kmelia1200"), lastPublication("1101", "kmelia1100"),
            lastPublication("1100", "kmelia1100"), lastPublication("1202", "kmelia1200")));
  }

  @Test
  @ModifiesData("last-publications-dataset.sql")
  void getTheLastValidPublicationsWhateverTheirNodes() {
    assertThat(pksOf(publicationService.getPublicationsByCriteria(PublicationCriteria
            .onComponentInstanceIds(LAST_PUBLICATION_INSTANCES)
            .ofStatus(PublicationDetail.VALID_STATUS)
            .orderByDescendingLastUpdateDate())),
        contains(lastPublication("1200", "kmelia1200"), lastPublication("1103", "kmelia1100"),
            lastPublication("1101", "kmelia1100"), lastPublication("1100", "kmelia1100"),
            lastPublication("1202", "kmelia1200")));
  }

  @Test
  @ModifiesData("last-publications-dataset.sql")
  void getTheLastValidPublicationsPageByPage() {
    PublicationCriteria lastValidPublications = PublicationCriteria
        .excludingTrashNodeOnComponentInstanceIds(LAST_PUBLICATION_INSTANCES)
        .ofStatus(PublicationDetail.VALID_STATUS)
        .orderByDescendingLastUpdateDate();

    assertThat(pksOf(publicationService.getPublicationsByCriteria(
            lastValidPublications.paginateBy(new PaginationPage(1, 2)))),
        contains(lastPublication("1200", "kmelia1200"), lastPublication("1101", "kmelia1100")));
    assertThat(pksOf(publicationService.getPublicationsByCriteria(
            lastValidPublications.paginateBy(new PaginationPage(2, 3)))),
        contains(lastPublication("1202", "kmelia1200")));
  }

  @Test
  @ModifiesData("last-publications-dataset.sql")
  void getTheValidPublicationsUpdatedSinceAGivenDate() {
    OffsetDateTime since =
        LocalDateTime.of(2009, 11, 15, 10, 15).atZone(ZoneId.systemDefault()).toOffsetDateTime();
    PublicationCriteria lastUpdated = PublicationCriteria
        .excludingTrashNodeOnComponentInstanceIds(LAST_PUBLICATION_INSTANCES)
        .ofStatus(PublicationDetail.VALID_STATUS)
        .lastUpdatedSince(since)
        .orderByDescendingLastUpdateDate();

    assertThat(pksOf(publicationService.getPublicationsByCriteria(lastUpdated)),
        contains(lastPublication("1200", "kmelia1200"), lastPublication("1101", "kmelia1100"),
            lastPublication("1100", "kmelia1100")));
    assertThat(pksOf(publicationService.getPublicationsByCriteria(
            lastUpdated.paginateBy(new PaginationPage(3, 1)))),
        contains(lastPublication("1100", "kmelia1100")));
  }

  private static PublicationPK lastPublication(String id, String instanceId) {
    return new PublicationPK(id, instanceId);
  }

  private static List<PublicationPK> pksOf(Collection<PublicationDetail> publications) {
    return publications.stream().map(PublicationDetail::getPK).toList();
  }

  private static class UpdateTreatment {
    private final PublicationService service;
    private boolean noUpdateDataModification = false;
    private Date lastUpdateDateForced = null;
    private ResourceEvent.Type eventType = ResourceEvent.Type.UPDATE;
    private String moveOnInstanceId = null;

    private UpdateTreatment(final PublicationService service) {
      this.service = service;
    }

    UpdateTreatment withLastUpdateDateForcedWith(Date lastUpdateDate) {
      lastUpdateDateForced = lastUpdateDate;
      return this;
    }

    UpdateTreatment noUpdateOfLastUpdateData() {
      noUpdateDataModification = true;
      return this;
    }

    UpdateTreatment simulatingMoveOperation() {
      moveOnInstanceId = "kmelia300";
      eventType = ResourceEvent.Type.MOVE;
      return this;
    }

    void execute(final PublicationPK pk) {
      Transaction.getTransaction().perform(() -> {
        perform(pk);
        return null;
      });
    }

    private void perform(final PublicationPK pk) {
      final PublicationDetail detail = service.getDetail(pk);
      Calendar now = Calendar.getInstance();
      now.set(Calendar.SECOND, 0);
      now.set(Calendar.MILLISECOND, 0);
      now.set(Calendar.MINUTE, 0);
      now.set(Calendar.HOUR_OF_DAY, 0);
      Calendar lastUpdateDate = RandomGenerator.getCalendarAfter(now);
      Calendar beginDate = RandomGenerator.getCalendarAfter(now);
      Calendar endDate = RandomGenerator.getCalendarAfter(beginDate);
      String name = RandomGenerator.getRandomString();
      String description = RandomGenerator.getRandomString();
      String creatorId = "" + RandomGenerator.getRandomInt();
      int importance = RandomGenerator.getRandomInt(5);
      String version = RandomGenerator.getRandomString();
      String contenu = RandomGenerator.getRandomString();
      StringBuilder buffer = new StringBuilder();
      int nbKeywords = RandomGenerator.getRandomInt(5) + 2;
      for (int i = 0; i < nbKeywords; i++) {
        buffer.append(RandomGenerator.getRandomString());
        if (i < (nbKeywords - 1)) {
          buffer.append(' ');
        }
      }
      String keywords = buffer.toString();
      detail.setUpdateDataMustBeSet(!noUpdateDataModification);
      detail.setName(name);
      detail.setDescription(description);
      detail.setCreationDate(now.getTime());
      detail.setUpdateDate(
          Objects.requireNonNullElseGet(lastUpdateDateForced, lastUpdateDate::getTime));
      detail.setUpdaterId("3");
      detail.setBeginDate(beginDate.getTime());
      detail.setEndDate(endDate.getTime());
      detail.setCreatorId(creatorId);
      final int oldImportance = detail.getImportance();
      detail.setImportance(importance);
      detail.setVersion(version);
      detail.setKeywords(keywords);
      detail.setContentPagePath(contenu);
      detail.setBeginHour(DateUtil.formatTime(beginDate));
      detail.setEndHour(DateUtil.formatTime(endDate));
      if (moveOnInstanceId != null) {
        detail.getPK().setComponentName(moveOnInstanceId);
      }
      service.setDetail(detail, lastUpdateDateForced != null, eventType);
      PublicationDetail result = service.getDetail(pk);
      detail.setInfoId("0");
      assertEquals("100", result.getPK().getId());
      if (moveOnInstanceId != null) {
        assertNotSame("kmelia200", moveOnInstanceId);
        assertEquals(moveOnInstanceId, result.getPK().getInstanceId());
      } else {
        assertEquals("kmelia200", result.getPK().getInstanceId());
      }
      assertEquals(detail.getAuthor(), result.getAuthor());
      assertEquals(detail.getBeginDate(), result.getBeginDate());
      assertEquals(detail.getBeginHour(), result.getBeginHour());
      assertEquals(detail.getContentPagePath(), result.getContentPagePath());
      assertEquals(detail.getCreationDate(), result.getCreationDate());
      assertEquals(detail.getCreatorId(), result.getCreatorId());
      if (noUpdateDataModification) {
        assertEquals("2009/11/18", DateUtil.formatDate(result.getLastUpdateDate()));
        assertEquals("200", result.getUpdaterId());
      } else {
        if (lastUpdateDateForced != null) {
          assertEquals(detail.getLastUpdateDate(), result.getLastUpdateDate());
          assertEquals(lastUpdateDateForced, result.getLastUpdateDate());
        } else {
          assertEquals(detail.getCreationDate(), result.getLastUpdateDate());
        }
        assertEquals("3", result.getUpdaterId());
      }
      assertEquals(detail.getDescription(), result.getDescription());
      assertEquals(detail.getEndDate(), result.getEndDate());
      assertEquals(detail.getEndHour(), result.getEndHour());
      if (detail.getImportance() == 0) {
        assertEquals(oldImportance, result.getImportance());
      } else {
        assertEquals(detail.getImportance(), result.getImportance());
      }
      assertEquals(detail.getInfoId(), result.getInfoId());
      assertEquals(detail.getKeywords(), result.getKeywords());
      assertEquals(detail.getName(), result.getName());
      assertEquals(detail.getStatus(), result.getStatus());
      assertEquals(detail.getTitle(), result.getTitle());
    }
  }

  private void assertBeforeUpdateData(final PublicationDetail data) {
    assertEquals("100", data.getPK().getId());
    assertEquals("kmelia200", data.getPK().getInstanceId());
    assertEquals("Homer Simpson", data.getAuthor());
    assertEquals("2009/10/18", DateUtil.formatDate(data.getBeginDate()));
    assertEquals("00:00", data.getBeginHour());
    assertEquals("Contenu de la publication 1", data.getContentPagePath());
    assertEquals("2008/11/18", DateUtil.formatDate(data.getCreationDate()));
    assertEquals("100", data.getCreatorId());
    assertEquals("2009/11/18", DateUtil.formatDate(data.getLastUpdateDate()));
    assertEquals("200", data.getUpdaterId());
    assertEquals("Première publication de test", data.getDescription());
    assertEquals("2120/12/18", DateUtil.formatDate(data.getEndDate()));
    assertEquals("23:59", data.getEndHour());
    assertEquals(1, data.getImportance());
    assertEquals("0", data.getInfoId());
    assertEquals("kmelia200", data.getInstanceId());
    assertEquals("test", data.getKeywords());
    assertEquals("Publication 1", data.getName());
    assertEquals("Valid", data.getStatus());
    assertEquals("300", data.getValidatorId());
    assertEquals("Publication 1", data.getTitle());
  }

  @Service
  public static class DataBeforeUpdate {

    private final List<PublicationDetail> pubs = new ArrayList<>();

    public static DataBeforeUpdate get() {
      return ServiceProvider.getService(DataBeforeUpdate.class);
    }

    public void clear() {
      pubs.clear();
    }

    public List<PublicationDetail> getPublicationsBeforeUpdate() {
      return pubs;
    }

    public void addPublicationBeforeUpdate(final PublicationDetail publication) {
      this.pubs.add(publication);
    }
  }

  @Service
  public static class PublicationEvents implements ContributionModification, ContributionMove {

    @Inject
    private DataBeforeUpdate dataBeforeUpdate;

    @Override
    public void update(final Contribution before, final Contribution after) {
      before(before);
    }

    @Override
    public void move(final Contribution before, final Contribution after) {
      before(before);
    }

    private void before(final Contribution before) {
      dataBeforeUpdate
          .addPublicationBeforeUpdate(Optional.of(before)
              .filter(PublicationDetail.class::isInstance)
              .map(PublicationDetail.class::cast)
              .orElse(null));
    }
  }
}