/*
 * Four quizzes in the component instance quizz1000, created by the administrator (0):
 * - 1000 is opened and Hetfield (2) has already answered once its two questions,
 *   scoring 3 points out of 6, and has left a comment,
 * - 1001 is closed,
 * - 1002 is waiting for its opening,
 * - 1003 is ended but it isn't explicitly closed.
 * The dates are written in the format yyyy/MM/dd and the undefined end date is 9999/99/99.
 */
INSERT INTO uniqueId (maxId, tableName)
VALUES (1003, 'sb_questioncontainer_qc'),
       (1000, 'sb_questioncontainer_comment'),
       (1001, 'sb_question_question'),
       (1005, 'sb_question_answer'),
       (1001, 'sb_question_questionresult'),
       (1000, 'sb_question_score');

INSERT INTO SB_QuestionContainer_QC (qcId, qcTitle, qcDescription, qcComment, qcCreatorId,
                                     qcCreationDate, qcBeginDate, qcEndDate, qcIsClosed,
                                     qcNbVoters, qcNbQuestionsPage, qcNbMaxParticipations,
                                     qcNbTriesBeforeSolution, qcMaxTime, instanceId, anonymous,
                                     resultMode, resultView)
VALUES (1000, 'Quiz express', 'Description express du quiz', 'Remarque express', '0',
        '2012/01/13', '2012/01/13', '9999/99/99', 0, 1, 1, 10, 2, 0, 'quizz1000', 0, 1, 4),
       (1001, 'Quiz clos', 'Description d''un quiz clos', 'RAS', '0', '2012/01/12',
        '2012/01/12', '9999/99/99', 1, 0, 1, 1, 1, 0, 'quizz1000', 0, 1, 4),
       (1002, 'Quiz à venir', 'Description d''un quiz à venir', 'RAS', '0', '2012/01/12',
        '9998/01/01', '9999/99/99', 0, 0, 1, 1, 1, 0, 'quizz1000', 0, 1, 4),
       (1003, 'Quiz échu', 'Description d''un quiz échu', 'RAS', '0', '2012/01/12',
        '2012/01/12', '2013/01/12', 0, 0, 1, 1, 1, 0, 'quizz1000', 1, 1, 4);

INSERT INTO SB_QuestionContainer_Comment (commentId, commentFatherId, userId, commentComment,
                                          commentIsAnonymous, commentDate)
VALUES (1000, 1000, '2', 'Trop facile', 0, '2012/01/14');

INSERT INTO SB_Question_Question (questionId, qcId, questionLabel, questionDescription,
                                  questionClue, questionImage, questionIsQCM, questionType,
                                  questionIsOpen, questionCluePenalty, questionMaxTime,
                                  questionDisplayOrder, questionNbPointsMin, questionNbPointsMax,
                                  instanceId, style)
VALUES (1001, 1000, 'Quel est le fruit du pommier ?', NULL, NULL, NULL, 0, 0, 0, 0, 0, 2, 0, 3,
        'quizz1000', 'radio'),
       (1000, 1000, 'Quel est le fruit du poirier ?', NULL, NULL, NULL, 0, 0, 0, 0, 0, 1, 0, 3,
        'quizz1000', 'radio');

INSERT INTO SB_Question_Answer (answerId, questionId, answerLabel, answerNbPoints,
                                answerIsSolution, answerComment, answerNbVoters, answerIsOpened,
                                answerImage, answerQuestionLink)
VALUES (1000, 1000, 'Poire', 3, 1, '', 1, 0, NULL, NULL),
       (1001, 1000, 'Choux', 0, 0, '', 0, 0, NULL, NULL),
       (1002, 1000, 'Prune', 0, 0, '', 0, 0, NULL, NULL),
       (1003, 1001, 'Pêche', 0, 0, '', 1, 0, NULL, NULL),
       (1004, 1001, 'Pomme', 3, 1, '', 0, 0, NULL, NULL),
       (1005, 1001, 'Fraise', 0, 0, '', 0, 0, NULL, NULL);

INSERT INTO SB_Question_QuestionResult (qrId, questionId, userId, answerId, qrOpenAnswer,
                                        qrNbPoints, qrPollDate, qrElapsedTime, qrParticipationId)
VALUES (1000, 1000, '2', 1000, NULL, 3, '2012/01/14', NULL, 1),
       (1001, 1001, '2', 1003, NULL, 0, '2012/01/14', NULL, 1);

INSERT INTO SB_Question_Score (scoreId, qcId, userId, scoreParticipationId, scoreScore,
                               scoreElapsedTime, scoreParticipationDate, scoreSuggestion)
VALUES (1000, 1000, '2', 1, 3, NULL, '2012/01/14', '');
