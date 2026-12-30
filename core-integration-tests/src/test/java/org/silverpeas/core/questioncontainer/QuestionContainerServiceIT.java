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
package org.silverpeas.core.questioncontainer;

import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.admin.component.ComponentInstanceDeletion;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.questioncontainer.answer.model.Answer;
import org.silverpeas.core.questioncontainer.answer.model.AnswerPK;
import org.silverpeas.core.questioncontainer.container.model.QuestionContainerDetail;
import org.silverpeas.core.questioncontainer.container.model.QuestionContainerHeader;
import org.silverpeas.core.questioncontainer.container.model.QuestionContainerPK;
import org.silverpeas.core.questioncontainer.container.service.DefaultQuestionContainerService;
import org.silverpeas.core.questioncontainer.container.service.QuestionContainerService;
import org.silverpeas.core.questioncontainer.question.model.Question;
import org.silverpeas.core.questioncontainer.question.model.QuestionPK;
import org.silverpeas.core.questioncontainer.score.model.ScoreDetail;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests on the management of the question containers (quizzes, surveys and polls)
 * by the {@link QuestionContainerService}, with their questions, their answers, the replies of
 * the users and their scores, down to their persistence.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("questioncontainer-dataset.sql")
class QuestionContainerServiceIT {

  private static final String INSTANCE_ID = "quizz1000";
  private static final String HETFIELD = "2";
  private static final String HAMMETT = "3";

  @Inject
  private QuestionContainerService service;

  @Inject
  private DefaultQuestionContainerService deletion;

  @Test
  void getTheHeaderOfAQuestionContainer() {
    QuestionContainerHeader header = service.getQuestionContainerHeader(pk("1000"));
    assertEquals("Quiz express", header.getTitle());
    assertEquals("Description express du quiz", header.getDescription());
    assertEquals("Remarque express", header.getComment());
    assertEquals("0", header.getCreatorId());
    assertEquals("2012/01/13", header.getBeginDate());
    assertNull(header.getEndDate());
    assertFalse(header.isClosed());
    assertEquals(1, header.getNbVoters());
    assertEquals(1, header.getNbQuestionsPerPage());
    assertEquals(10, header.getNbMaxParticipations());
    assertEquals(2, header.getNbParticipationsBeforeSolution());
    assertEquals(0, header.getMaxTime());
    assertFalse(header.isAnonymous());
    assertEquals(1, header.getResultMode());
    assertEquals(4, header.getResultView());
    assertEquals(INSTANCE_ID, header.getInstanceId());
  }

  @Test
  void getAQuestionContainerWithItsQuestionsInTheirDisplayOrder() {
    QuestionContainerDetail detail = service.getQuestionContainer(pk("1000"), HAMMETT);
    assertEquals(6, detail.getHeader().getNbMaxPoints());

    List<Question> questions = List.copyOf(detail.getQuestions());
    assertEquals(List.of("1000", "1001"), questions.stream().map(q -> q.getPK().getId()).toList());
    assertEquals(List.of("Poire", "Choux", "Prune"), labelsOf(questions.get(0).getAnswers()));
    assertEquals(List.of("Pêche", "Pomme", "Fraise"), labelsOf(questions.get(1).getAnswers()));

    assertEquals(1, detail.getComments().size());
    assertEquals("Trop facile", detail.getComments().iterator().next().getComment());
    assertTrue(detail.getCurrentUserVotes().isEmpty());
  }

  @Test
  void getAQuestionContainerWithTheVotesOfTheUser() {
    QuestionContainerDetail detail = service.getQuestionContainer(pk("1000"), HETFIELD);
    assertFalse(detail.getCurrentUserVotes().isEmpty());
  }

  @Test
  void getTheQuestionContainersAccordingToTheirState() {
    assertEquals(List.of("1000"), idsOf(service.getOpenedQuestionContainers(pk(null))));
    assertEquals(List.of("1001", "1003"), sortedIdsOf(service.getClosedQuestionContainers(pk(null))));
    assertEquals(List.of("1002"), idsOf(service.getInWaitQuestionContainers(pk(null))));
    assertEquals(List.of("1000", "1002", "1003"),
        sortedIdsOf(service.getNotClosedQuestionContainers(pk(null))));
    assertTrue(service.getOpenedQuestionContainers(
        new QuestionContainerPK(null, "", "quizz1001")).isEmpty());
  }

  @Test
  void getSomeQuestionContainers() {
    assertEquals(List.of("1000", "1002"), sortedIdsOf(
        service.getQuestionContainerHeaders(List.of(pk("1000"), pk("1002")))));
  }

  @Test
  void closeAQuestionContainer() {
    service.closeQuestionContainer(pk("1000"));

    assertTrue(service.getQuestionContainerHeader(pk("1000")).isClosed());
    assertTrue(service.getOpenedQuestionContainers(pk(null)).isEmpty());
    assertNotEquals(-1, service.getSilverObjectId(pk("1000")));
  }

  @Test
  void openAQuestionContainer() {
    service.openQuestionContainer(pk("1001"));

    assertFalse(service.getQuestionContainerHeader(pk("1001")).isClosed());
    assertEquals(List.of("1000", "1001"), sortedIdsOf(service.getOpenedQuestionContainers(pk(null))));
  }

  @Test
  void theScoresOfTheUsers() {
    assertEquals(1, service.getNbVotersByQuestionContainer(pk("1000")));
    assertEquals(1, service.getUserNbParticipationsByFatherId(pk("1000"), HETFIELD));
    assertEquals(0, service.getUserNbParticipationsByFatherId(pk("1000"), HAMMETT));
    ScoreDetail score = service.getUserScoreByFatherIdAndParticipationId(pk("1000"), HETFIELD, 1);
    assertEquals(3, score.getScore());
    assertEquals(3f, service.getAverageScoreByFatherId(pk("1000")));
  }

  @Test
  void recordTheReplyOfAUser() throws SQLException {
    service.recordReplyToQuestionContainerByUser(pk("1000"), HAMMETT,
        Map.of("1000", List.of("1000"), "1001", List.of("1004")), "Bof", true);

    assertEquals(2, service.getQuestionContainerHeader(pk("1000")).getNbVoters());
    assertEquals(2, service.getNbVotersByQuestionContainer(pk("1000")));
    assertEquals(1, service.getUserNbParticipationsByFatherId(pk("1000"), HAMMETT));
    ScoreDetail score = service.getUserScoreByFatherIdAndParticipationId(pk("1000"), HAMMETT, 1);
    assertEquals(6, score.getScore());
    assertEquals(4.5f, service.getAverageScoreByFatherId(pk("1000")));
    assertEquals(List.of(HAMMETT, HETFIELD), service.getBestScoresByFatherId(pk("1000"), 2)
        .stream().map(ScoreDetail::getUserId).toList());

    QuestionContainerDetail detail = service.getQuestionContainer(pk("1000"), HAMMETT);
    assertFalse(detail.getCurrentUserVotes().isEmpty());
    assertEquals(2, detail.getComments().size());
    assertEquals(List.of(2, 0, 0), votersOf(detail, 0));
    assertEquals(List.of(1, 1, 0), votersOf(detail, 1));
    assertEquals(4, count("SB_Question_QuestionResult"));
  }

  @Test
  void recordASecondParticipationOfAUser() {
    service.recordReplyToQuestionContainerByUser(pk("1000"), HETFIELD,
        Map.of("1000", List.of("1001"), "1001", List.of("1004")));

    assertEquals(2, service.getUserNbParticipationsByFatherId(pk("1000"), HETFIELD));
    assertEquals(3,
        service.getUserScoreByFatherIdAndParticipationId(pk("1000"), HETFIELD, 2).getScore());
  }

  @Test
  void createAQuestionContainer() {
    QuestionContainerHeader header = new QuestionContainerHeader(null, "Nouveau quiz",
        "Description du nouveau quiz", HETFIELD, null, "2026/01/01", null, false, 0, 1, false, 1,
        4);
    Question question = new Question(null, null, "Quelle est la couleur du ciel ?", null, null,
        null, false, 0, false, 0, 0, 1, 0, 2, "radio");
    question.setAnswers(List.of(
        new Answer(new AnswerPK(null), null, "Bleu", 2, true, "", 0, false, null, null),
        new Answer(new AnswerPK(null), null, "Vert", 0, false, "", 0, false, null, null)));
    QuestionContainerDetail detail =
        new QuestionContainerDetail(header, List.of(question), List.of(), List.of());

    QuestionContainerPK created =
        service.createQuestionContainer(pk(null), detail, HETFIELD);
    assertEquals("1004", created.getId());

    QuestionContainerDetail actual = service.getQuestionContainer(pk("1004"), HETFIELD);
    assertEquals("Nouveau quiz", actual.getHeader().getTitle());
    assertEquals(HETFIELD, actual.getHeader().getCreatorId());
    assertEquals(2, actual.getHeader().getNbMaxPoints());
    Question actualQuestion = actual.getFirstQuestion();
    assertEquals("Quelle est la couleur du ciel ?", actualQuestion.getLabel());
    assertEquals(List.of("Bleu", "Vert"), labelsOf(actualQuestion.getAnswers()));
    assertNotEquals(-1, service.getSilverObjectId(pk("1004")));
  }

  @Test
  void replaceTheQuestionsOfAQuestionContainer() {
    Question question = new Question(null, null, "Une seule question ?", null, null, null, false,
        0, false, 0, 0, 1, 0, 1, "radio");
    question.setAnswers(
        List.of(new Answer(new AnswerPK(null), null, "Oui", 1, true, "", 0, false, null, null)));
    service.updateQuestions(pk("1002"), List.of(question));

    Question actual = service.getQuestionContainer(pk("1002"), HETFIELD).getFirstQuestion();
    assertEquals("Une seule question ?", actual.getLabel());
    assertEquals(List.of("Oui"), labelsOf(actual.getAnswers()));
  }

  @Test
  void deleteTheVotesOfAQuestionContainer() throws SQLException {
    service.deleteVotes(pk("1000"));

    assertEquals(0, service.getQuestionContainerHeader(pk("1000")).getNbVoters());
    assertTrue(service.getScoresByFatherId(pk("1000")).isEmpty());
    assertEquals(0, count("SB_Question_QuestionResult"));
    assertEquals(0, count("SB_QuestionContainer_Comment"));
    QuestionContainerDetail detail = service.getQuestionContainer(pk("1000"), HETFIELD);
    assertEquals(List.of(0, 0, 0), votersOf(detail, 0));
    assertEquals(List.of(0, 0, 0), votersOf(detail, 1));
  }

  @Test
  void deleteAQuestionContainer() throws SQLException {
    service.deleteQuestionContainer(pk("1000"));

    assertNull(service.getQuestionContainerHeader(pk("1000")));
    assertEquals(0, count("SB_Question_Question"));
    assertEquals(0, count("SB_Question_Score"));
    assertEquals(0, count("SB_QuestionContainer_Comment"));
    assertEquals(List.of("1001", "1002", "1003"),
        sortedIdsOf(service.getQuestionContainerHeaders(
            List.of(pk("1000"), pk("1001"), pk("1002"), pk("1003")))));
  }

  @Test
  void deleteTheQuestionContainersOfAComponentInstance() throws SQLException {
    ComponentInstanceDeletion instanceDeletion = deletion;
    instanceDeletion.delete(INSTANCE_ID);

    assertEquals(0, count("SB_QuestionContainer_QC"));
    assertEquals(0, count("SB_Question_Question"));
    assertEquals(0, count("SB_Question_Answer"));
    assertEquals(0, count("SB_Question_QuestionResult"));
    assertEquals(0, count("SB_Question_Score"));
  }

  private static QuestionContainerPK pk(final String id) {
    return new QuestionContainerPK(id, "", INSTANCE_ID);
  }

  private static List<String> idsOf(final Collection<QuestionContainerHeader> headers) {
    return headers.stream().map(h -> h.getPK().getId()).toList();
  }

  private static List<String> sortedIdsOf(final Collection<QuestionContainerHeader> headers) {
    return idsOf(headers).stream().sorted().toList();
  }

  private static List<String> labelsOf(final Collection<Answer> answers) {
    return answers.stream().map(Answer::getLabel).toList();
  }

  private static List<Integer> votersOf(final QuestionContainerDetail detail, final int index) {
    return List.copyOf(detail.getQuestions()).get(index).getAnswers().stream()
        .map(Answer::getNbVoters)
        .toList();
  }

  private static long count(final String table) throws SQLException {
    return JdbcSqlQuery.countAll().from(table).execute();
  }
}
