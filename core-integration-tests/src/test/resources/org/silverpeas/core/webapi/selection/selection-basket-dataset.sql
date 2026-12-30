/*
 * The contributions to put into the selection basket of the common user Homer (4):
 * - the publications 1001 and 1004 in the public application toto1000,
 * - the events of the calendar CAL_ID_1 in the public application calendar1000.
 * Homer gets the password 'sasa' to open a session in Silverpeas.
 */
UPDATE domainsp_user
SET password = '$6$MmC1LOXhFD19S$ilZaW83RoStfehIgNRLuAFETXiHYs5/Y8qCmpvFp8xkLRkikXAA10WfaWn.2h9IsQHcKrLYdRu/4UDlbaROBp1'
WHERE id = 4;

INSERT INTO st_componentinstance (id, spaceId, name, componentName, orderNum, isPublic, isHidden,
                                  isInheritanceBlocked)
VALUES (1000, 1, 'Documentation', 'toto', 1, 1, 0, 0),
       (1001, 1, 'Agenda', 'calendar', 2, 1, 0, 0);

INSERT INTO sb_node_node (nodeId, nodeName, nodeDescription, nodeCreationDate, nodeCreatorId,
                          nodePath, nodeLevelNumber, nodeFatherId, modelId, nodeStatus,
                          instanceId, type, orderNumber, lang, rightsDependsOn)
VALUES (0, 'Accueil', 'La Racine', '2020/09/14', '0', '/', 1, -1, NULL, 'Visible', 'toto1000',
        'default', 1, 'fr', -1),
       (1004, 'Informatique', '', '2020/10/12', '0', '/0/', 2, 0, NULL, 'Invisible', 'toto1000',
        'default', 3, 'fr', -1),
       (1005, 'Magazines', '', '2020/10/12', '0', '/0/1004/', 3, 1004, NULL, 'Invisible',
        'toto1000', 'default', 1, 'fr', -1);

INSERT INTO sb_publication_publi (pubId, infoId, pubName, pubDescription, pubCreationDate,
                                  pubBeginDate, pubEndDate, pubCreatorId, pubImportance,
                                  pubVersion, pubKeywords, pubContent, pubStatus, pubUpdateDate,
                                  instanceId, pubUpdaterId, pubBeginHour, pubEndHour, pubCloneId,
                                  lang)
VALUES (1001, '0', 'Java Magazine MarchApril 2019', '', '2020/10/23', '2020/10/23', '9999/99/99',
        '2', 1, NULL, '', '', 'Valid', '2020/10/23', 'toto1000', '2', '00:00', '23:59', -1, 'en'),
       (1004, '0', 'Smalltalk Forever', 'All about this powerful language', '2020/10/23',
        '2020/10/23', '9999/99/99', '2', 1, NULL, '', '', 'Valid', '2020/11/27', 'toto1000', '2',
        '00:00', '23:59', -1, 'en');

INSERT INTO sb_publication_publifather (pubId, nodeId, instanceId, aliasUserId, aliasDate,
                                        pubOrder)
VALUES (1001, 1005, 'toto1000', NULL, NULL, 1),
       (1004, 1004, 'toto1000', NULL, NULL, 0);

INSERT INTO sb_thumbnail_thumbnail (instanceId, objectId, objectType, originalAttachmentName,
                                    mimeType)
VALUES ('toto1000', 1004, 1, '1603468931595.png', 'image/png');

INSERT INTO sb_cal_calendar (id, instanceId, title, zoneId, createDate, createdBy,
                             lastUpdateDate, lastUpdatedBy, version)
VALUES ('CAL_ID_1', 'calendar1001', 'Calendar 1', 'UTC', '2010-07-28T16:50:00Z', '4',
        '2010-07-28T16:50:00Z', '4', 0);

INSERT INTO sb_cal_components (id, calendarId, startDate, endDate, inDays, title, description,
                               priority, createDate, createdBy, lastUpdateDate, lastUpdatedBy,
                               version)
VALUES ('ID_CMP_1', 'CAL_ID_1', '2011-07-08T12:00:00Z', '2011-07-08T13:00:00Z', FALSE, 'RDV1',
        'bla blab', 0, '2011-07-01T16:50:00Z', '4', '2011-07-01T16:50:00Z', '4', 0),
       ('ID_CMP_3', 'CAL_ID_1', '2011-07-09T13:00:00Z', '2011-07-09T14:00:00Z', FALSE, 'RDV3',
        'bla2 blab2', 1, '2011-07-01T16:50:00Z', '4', '2011-07-01T16:50:00Z', '4', 0),
       ('ID_CMP_4', 'CAL_ID_1', '2011-07-09T07:00:00Z', '2011-07-09T08:00:00Z', FALSE, 'RDV4',
        'bla4 blab4', 0, '2011-07-01T16:50:00Z', '4', '2011-07-01T16:50:00Z', '4', 0);

INSERT INTO sb_cal_event (id, componentId, visibility, recurrenceId)
VALUES ('ID_E_1', 'ID_CMP_1', 'PRIVATE', NULL),
       ('ID_E_3', 'ID_CMP_3', 'PUBLIC', NULL),
       ('ID_E_4', 'ID_CMP_4', 'PUBLIC', NULL);
