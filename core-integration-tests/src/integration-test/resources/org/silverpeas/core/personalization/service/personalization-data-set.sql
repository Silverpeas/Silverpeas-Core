/**
 * The preferences of some users.
 */
INSERT INTO Personalization (id, languages, zoneId, look, personalWSpace, thesaurusStatus,
                             dragAndDropStatus, webdavEditingStatus, menuDisplay)
VALUES ('1000', 'fr', 'Europe/Paris', 'Initial', '', 0, 1, 1, 'DISABLE'),
       ('1010', 'en', 'UTC', 'Silverpeas', 'WA26', 0, 1, 1, 'ALL'),
       ('2020', 'de', 'Europe/Berlin', 'Silverpeas_V6', 'WA26', 1, 0, 1, 'BOOKMARKS');
