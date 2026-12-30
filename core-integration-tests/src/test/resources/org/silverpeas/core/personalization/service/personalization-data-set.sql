/**
 * The preferences of some users, in the default domain.
 */
INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
VALUES (1000, 0, '1000', 'Preferences', 'user1000', 'U', 'VALID', '2013-02-11 00:00:00.000'),
       (1010, 0, '1010', 'Preferences', 'user1010', 'U', 'VALID', '2013-02-11 00:00:00.000'),
       (2020, 0, '2020', 'Preferences', 'user2020', 'U', 'VALID', '2013-02-11 00:00:00.000');

INSERT INTO Personalization (id, languages, zoneId, look, personalWSpace, thesaurusStatus,
                             dragAndDropStatus, webdavEditingStatus, menuDisplay)
VALUES ('1000', 'fr', 'Europe/Paris', 'Initial', '', 0, 1, 1, 'DISABLE'),
       ('1010', 'en', 'UTC', 'Silverpeas', 'WA26', 0, 1, 1, 'ALL'),
       ('2020', 'de', 'Europe/Berlin', 'Silverpeas_V6', 'WA26', 1, 0, 1, 'BOOKMARKS');
