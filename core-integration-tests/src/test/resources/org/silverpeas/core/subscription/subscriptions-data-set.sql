/**
 * The data of the tests on the subscriptions. They replace all the data of the database: the
 * groups subscribed are empty, except the group 55 which has one user, and all the nodes of the
 * kmelia60 application are children of its root.
 */
INSERT INTO st_accesslevel (id, name)
VALUES ('U', 'User'),
       ('A', 'Administrator'),
       ('G', 'Guest'),
       ('K', 'KMManager'),
       ('D', 'DomainManager');

INSERT INTO st_domain (id, name, propFilename, className, authenticationServer, silverpeasServerURL)
VALUES (0, 'Silverpeas', 'org.silverpeas.domains.domainSP',
        'org.silverpeas.core.admin.domain.driver.SilverpeasDomainDriver', 'autDomainSP', '');

INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
VALUES (1055, 0, '1055', 'Group 55', 'userFromGroupOnly', 'U', 'VALID', '2012-01-01 00:00:00.000');

INSERT INTO st_group (id, domainId, specificId, name, state, stateSaveDate)
VALUES (1, 0, '1', 'Group 1', 'VALID', '2012-01-01 00:00:00.000'),
       (2, 0, '2', 'Group 2', 'VALID', '2012-01-01 00:00:00.000'),
       (3, 0, '3', 'Group 3', 'VALID', '2012-01-01 00:00:00.000'),
       (4, 0, '4', 'Group 4', 'VALID', '2012-01-01 00:00:00.000'),
       (11, 0, '11', 'Group 11', 'VALID', '2012-01-01 00:00:00.000'),
       (12, 0, '12', 'Group 12', 'VALID', '2012-01-01 00:00:00.000'),
       (13, 0, '13', 'Group 13', 'VALID', '2012-01-01 00:00:00.000'),
       (14, 0, '14', 'Group 14', 'VALID', '2012-01-01 00:00:00.000'),
       (15, 0, '15', 'Group 15', 'VALID', '2012-01-01 00:00:00.000'),
       (21, 0, '21', 'Group 21', 'VALID', '2012-01-01 00:00:00.000'),
       (22, 0, '22', 'Group 22', 'VALID', '2012-01-01 00:00:00.000'),
       (23, 0, '23', 'Group 23', 'VALID', '2012-01-01 00:00:00.000'),
       (24, 0, '24', 'Group 24', 'VALID', '2012-01-01 00:00:00.000'),
       (25, 0, '25', 'Group 25', 'VALID', '2012-01-01 00:00:00.000'),
       (55, 0, '55', 'Group 55', 'VALID', '2012-01-01 00:00:00.000');

INSERT INTO st_group_user_rel (groupId, userId) VALUES (55, 1055);

INSERT INTO st_space (id, domainFatherId, name, lang, firstPageType, isInheritanceBlocked)
VALUES (100, NULL, 'Space 100', 'fr', 0, 0);

INSERT INTO st_componentinstance (id, spaceId, name, componentName, orderNum, isPublic, isHidden, isInheritanceBlocked)
VALUES (20, 100, 'Kmelia 20', 'kmelia', 1, 0, 0, 0),
       (60, 100, 'Kmelia 60', 'kmelia', 2, 0, 0, 0);

INSERT INTO sb_node_node (nodeid, nodename, nodedescription, nodecreationdate, nodecreatorid, nodepath, nodelevelnumber, nodefatherid, modelid, nodestatus, instanceid, type, ordernumber, lang, rightsdependson)
VALUES (0, 'Accueil', '', '2016/01/14', '1', '/', 1, -1, '', 'Visible', 'kmelia20', NULL, 0, NULL, -1),
       (0, 'Accueil', '', '2016/01/14', '1', '/', 1, -1, '', 'Visible', 'kmelia60', NULL, 0, NULL, -1),
       (1, 'Node 1', '', '2016/01/14', '1', '/0/', 2, 0, '', 'Visible', 'kmelia60', NULL, 0, NULL, -1),
       (10, 'Node 10', '', '2016/01/14', '1', '/0/', 2, 0, '', 'Visible', 'kmelia60', NULL, 0, NULL, -1),
       (20, 'Node 20', '', '2016/01/14', '1', '/0/', 2, 0, '', 'Visible', 'kmelia60', NULL, 0, NULL, -1),
       (26, 'Node 26', '', '2016/01/14', '1', '/0/', 2, 0, '', 'Visible', 'kmelia60', NULL, 0, NULL, -1);

INSERT INTO subscribe (subscriberId, subscriberType, subscriptionMethod, resourceId, resourceType, space, instanceId, creatorId, creationDate)
VALUES ('1', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia60', '1', '1970-01-01 00:00:00.0'),
       ('2', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia60', '2', '2013-01-01 17:50:00.0'),
       ('3', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia60', '3', '1970-01-01 00:00:00.0'),
       ('4', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia60', '4', '2013-05-26 15:39:35.9'),
       ('5', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia60', '5', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'SELF_CREATION', '0', 'COMPONENT', '100', 'kmelia60', '1', '1970-01-01 00:00:00.0'),
       ('3', 'USER', 'SELF_CREATION', '0', 'COMPONENT', '100', 'kmelia60', '3', '1970-01-01 00:00:00.0'),
       ('5', 'USER', 'SELF_CREATION', '0', 'COMPONENT', '100', 'kmelia60', '5', '1970-01-01 00:00:00.0'),
       ('11', 'USER', 'SELF_CREATION', '1', 'NODE', '100', 'kmelia60', '11', '1970-01-01 00:00:00.0'),
       ('12', 'USER', 'SELF_CREATION', '1', 'NODE', '100', 'kmelia60', '12', '1970-01-01 00:00:00.0'),
       ('13', 'USER', 'SELF_CREATION', '1', 'NODE', '100', 'kmelia60', '13', '1970-01-01 00:00:00.0'),
       ('14', 'USER', 'SELF_CREATION', '1', 'NODE', '100', 'kmelia60', '14', '1970-01-01 00:00:00.0'),
       ('15', 'USER', 'SELF_CREATION', '1', 'NODE', '100', 'kmelia60', '15', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'SELF_CREATION', '10', 'NODE', '100', 'kmelia60', '1', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'SELF_CREATION', '20', 'NODE', '100', 'kmelia60', '1', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia20', '1', '1970-01-01 00:00:00.0'),
       ('21', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia20', '21', '1970-01-01 00:00:00.0'),
       ('22', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia20', '22', '1970-01-01 00:00:00.0'),
       ('23', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia20', '23', '1970-01-01 00:00:00.0'),
       ('24', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia20', '24', '1970-01-01 00:00:00.0'),
       ('25', 'USER', 'SELF_CREATION', '0', 'NODE', '100', 'kmelia20', '25', '1970-01-01 00:00:00.0'),
       ('25', 'USER', 'SELF_CREATION', '0', 'COMPONENT', '100', 'kmelia20', '25', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('2', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userA', '2013-01-01 17:50:00.0'),
       ('3', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userB', '1970-01-01 00:00:00.0'),
       ('4', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userA', '2013-05-26 15:39:35.9'),
       ('5', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userC', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'FORCED', '0', 'COMPONENT', '100', 'kmelia60', 'userB', '1970-01-01 00:00:00.0'),
       ('3', 'USER', 'FORCED', '0', 'COMPONENT', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('5', 'USER', 'FORCED', '0', 'COMPONENT', '100', 'kmelia60', 'userC', '1970-01-01 00:00:00.0'),
       ('11', 'USER', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userC', '1970-01-01 00:00:00.0'),
       ('12', 'USER', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('13', 'USER', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userB', '1970-01-01 00:00:00.0'),
       ('14', 'USER', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('15', 'USER', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userC', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'FORCED', '10', 'NODE', '100', 'kmelia60', 'userC', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'FORCED', '20', 'NODE', '100', 'kmelia60', 'userC', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userB', '1970-01-01 00:00:00.0'),
       ('21', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userA', '1970-01-01 00:00:00.0'),
       ('22', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userA', '1970-01-01 00:00:00.0'),
       ('23', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userC', '1970-01-01 00:00:00.0'),
       ('24', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userA', '1970-01-01 00:00:00.0'),
       ('25', 'USER', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userB', '1970-01-01 00:00:00.0'),
       ('25', 'USER', 'FORCED', '0', 'COMPONENT', '100', 'kmelia20', 'userA', '1970-01-01 00:00:00.0'),
       ('1', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('2', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userA', '2013-01-01 17:50:00.0'),
       ('3', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userB', '1970-01-01 00:00:00.0'),
       ('4', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userA', '2013-05-26 15:39:35.9'),
       ('55', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userC', '1970-01-01 00:00:00.0'),
       ('1', 'GROUP', 'FORCED', '0', 'COMPONENT', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('3', 'GROUP', 'FORCED', '0', 'COMPONENT', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('55', 'GROUP', 'FORCED', '0', 'COMPONENT', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('11', 'GROUP', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('12', 'GROUP', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userB', '1970-01-01 00:00:00.0'),
       ('13', 'GROUP', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userB', '1970-01-01 00:00:00.0'),
       ('14', 'GROUP', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userB', '1970-01-01 00:00:00.0'),
       ('15', 'GROUP', 'FORCED', '1', 'NODE', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('1', 'GROUP', 'FORCED', '10', 'NODE', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('1', 'GROUP', 'FORCED', '20', 'NODE', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0'),
       ('1', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userA', '1970-01-01 00:00:00.0'),
       ('21', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userC', '1970-01-01 00:00:00.0'),
       ('22', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userC', '1970-01-01 00:00:00.0'),
       ('23', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userA', '1970-01-01 00:00:00.0'),
       ('24', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userC', '1970-01-01 00:00:00.0'),
       ('25', 'GROUP', 'FORCED', '0', 'NODE', '100', 'kmelia20', 'userC', '1970-01-01 00:00:00.0'),
       ('25', 'GROUP', 'FORCED', '0', 'COMPONENT', '100', 'kmelia20', 'userC', '1970-01-01 00:00:00.0'),
       ('126', 'USER', 'SELF_CREATION', '26', 'FORUM', '-', 'forum60', '126', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'SELF_CREATION', '0', 'tata', '100', 'kmelia60', '1', '1970-01-01 00:00:00.0'),
       ('1', 'USER', 'toto', '0', 'NODE', '100', 'kmelia60', '1', '1970-01-01 00:00:00.0'),
       ('1', 'titi', 'FORCED', '0', 'NODE', '100', 'kmelia60', 'userA', '1970-01-01 00:00:00.0');
