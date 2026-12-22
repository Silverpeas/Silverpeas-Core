/**
 * The data shared by all the integration tests, on top of the reference data inserted by the
 * scripts creating the database of Silverpeas: the access levels, the domains -1 (internal) and
 * 0 (Silverpeas), the administrator 0 (login admin), the notification channels, ...
 *
 * The identifiers of the common data are lower than 1000. The ones of the data sets dedicated to
 * a test start at 1000. The objects created by the tests get the next identifiers, beyond both.
 */

/**
 * users
 */
INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
    VALUES (1, 0, '1', 'Administrateur', 'SilverAdmin', 'A', 'VALID', '2012-01-01 00:00:00.000');

INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
    VALUES (2, 0, '2', 'Hetfield', 'jhetfield', 'U', 'VALID', '2013-02-11 00:00:00.000');

INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
    VALUES (3, 0, '3', 'Hammett', 'khammett', 'U', 'VALID', '2013-02-11 00:00:00.000');

INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
    VALUES (4, 0, '4', 'Homer', 'homer', 'U', 'VALID', '2013-02-11 00:00:00.000');

INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
    VALUES (5, 0, '5', 'Bart', 'bart', 'D', 'VALID', '2013-02-11 00:00:00.000');

INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
    VALUES (6, 0, '6', 'Guest', 'guest', 'G', 'VALID', '2013-02-11 00:00:00.000');

INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
    VALUES (7, 0, '7', 'Marge', 'marge', 'K', 'VALID', '2013-02-11 00:00:00.000');

INSERT INTO domainsp_user (id, lastName, login) VALUES (1, 'Administrateur', 'SilverAdmin');
INSERT INTO domainsp_user (id, lastName, login) VALUES (2, 'Hetfield', 'jhetfield');
INSERT INTO domainsp_user (id, lastName, login) VALUES (3, 'Hammett', 'khammett');
INSERT INTO domainsp_user (id, lastName, login) VALUES (4, 'Homer', 'homer');
INSERT INTO domainsp_user (id, lastName, login) VALUES (5, 'Bart', 'bart');
INSERT INTO domainsp_user (id, lastName, login) VALUES (6, 'Guest', 'guest');
INSERT INTO domainsp_user (id, lastName, login) VALUES (7, 'Marge', 'marge');

/**
 * user groups: Groupe 1.1 is a subgroup of Groupe 1
 */
INSERT INTO st_group (id, domainId, specificId, name, state, stateSaveDate)
    VALUES (1, 0, '1', 'Groupe 1', 'VALID', '2012-01-01 00:00:00.000');
INSERT INTO st_group (id, domainId, specificId, superGroupId, name, state, stateSaveDate)
    VALUES (2, 0, '2', 1, 'Groupe 1.1', 'VALID', '2012-01-01 00:00:00.000');
INSERT INTO st_group_user_rel (groupId, userId) VALUES (1, 2);
INSERT INTO st_group_user_rel (groupId, userId) VALUES (1, 3);
INSERT INTO st_group_user_rel (groupId, userId) VALUES (2, 4);

INSERT INTO domainsp_group (id, name) VALUES (1, 'Groupe 1');
INSERT INTO domainsp_group (id, superGroupId, name) VALUES (2, 1, 'Groupe 1.1');
INSERT INTO domainsp_group_user_rel (groupId, userId) VALUES (1, 2);
INSERT INTO domainsp_group_user_rel (groupId, userId) VALUES (1, 3);
INSERT INTO domainsp_group_user_rel (groupId, userId) VALUES (2, 4);

/**
 * spaces: Espace 1 with its subspace Espace 1.1, and Espace 2 with its subspace Espace 2.1 that
 * doesn't inherit the profiles of its parent
 */
INSERT INTO st_space (id, domainFatherId, name, lang, createdBy, firstPageType, orderNum,
                      isInheritanceBlocked)
    VALUES (1, NULL, 'Espace 1', 'fr', 1, 0, 1, 0);
INSERT INTO st_space (id, domainFatherId, name, lang, createdBy, firstPageType, orderNum,
                      isInheritanceBlocked)
    VALUES (2, 1, 'Espace 1.1', 'fr', 1, 0, 1, 0);
INSERT INTO st_space (id, domainFatherId, name, lang, createdBy, firstPageType, orderNum,
                      isInheritanceBlocked)
    VALUES (3, NULL, 'Espace 2', 'fr', 1, 0, 2, 0);
INSERT INTO st_space (id, domainFatherId, name, lang, createdBy, firstPageType, orderNum,
                      isInheritanceBlocked)
    VALUES (4, 3, 'Espace 2.1', 'fr', 1, 0, 1, 1);

/**
 * space profiles: Hammett manages Espace 1, the members of Groupe 1 publish in it and Homer reads
 * it; the publishers and the readers are inherited by Espace 1.1
 */
INSERT INTO st_spaceuserrole (id, spaceId, roleName, isInherited) VALUES (1, 1, 'Manager', 0);
INSERT INTO st_spaceuserrole (id, spaceId, roleName, isInherited) VALUES (2, 1, 'publisher', 0);
INSERT INTO st_spaceuserrole (id, spaceId, roleName, isInherited) VALUES (3, 1, 'reader', 0);
INSERT INTO st_spaceuserrole (id, spaceId, roleName, isInherited) VALUES (4, 2, 'publisher', 1);
INSERT INTO st_spaceuserrole (id, spaceId, roleName, isInherited) VALUES (5, 2, 'reader', 1);
INSERT INTO st_spaceuserrole_user_rel (spaceUserRoleId, userId) VALUES (1, 3);
INSERT INTO st_spaceuserrole_group_rel (spaceUserRoleId, groupId) VALUES (2, 1);
INSERT INTO st_spaceuserrole_user_rel (spaceUserRoleId, userId) VALUES (3, 4);
INSERT INTO st_spaceuserrole_group_rel (spaceUserRoleId, groupId) VALUES (4, 1);
INSERT INTO st_spaceuserrole_user_rel (spaceUserRoleId, userId) VALUES (5, 4);

/**
 * API tokens of some users, to call the REST web services (see CommonDataSet)
 */
INSERT INTO st_token (id, tokenType, resourceId, token, saveCount, saveDate)
    VALUES (1, 'USER', '4', 'cf2c6a0a4cbb4bb4a1d4a6d1e8f5b4c4', 1, '2013-02-11 00:00:00.000');
INSERT INTO st_token (id, tokenType, resourceId, token, saveCount, saveDate)
    VALUES (2, 'USER', '3', '5d1f3b5e8a0c4e2f9b7d6c4a2e0f8b6d', 1, '2013-02-11 00:00:00.000');

/**
 * Last Unique Id for tables used in tests
 */
INSERT INTO uniqueid (maxid, tableName) VALUES (2, 'domainsp_group');
INSERT INTO uniqueid (maxid, tableName) VALUES (2, 'st_group');
INSERT INTO uniqueid (maxid, tableName) VALUES (7, 'domainsp_user');
INSERT INTO uniqueid (maxid, tableName) VALUES (7, 'st_user');
INSERT INTO uniqueid (maxid, tableName) VALUES (4, 'st_space');
INSERT INTO uniqueid (maxid, tableName) VALUES (5, 'st_spaceuserrole');
INSERT INTO uniqueid (maxid, tableName) VALUES (2, 'st_token');
