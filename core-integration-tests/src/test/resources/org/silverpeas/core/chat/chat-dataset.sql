/*
 * The users and the groups of the chat tests, out of the common ones. The chat is enabled by
 * the tests for the groups 1000 and 1002 only.
 * - John Doo1 (1000) and John Doo2 (1001) are members of the group 1000 and they are in
 *   relationship;
 * - Tom Bombadil1 (1002) and Tom Bombadil2 (1003) aren't members of any group.
 */
INSERT INTO st_user (id, domainId, specificId, firstName, lastName, login, accessLevel, state,
                     stateSaveDate)
VALUES (1000, 0, '1000', 'John', 'Doo1', 'jdoo1', 'U', 'VALID', '2013-01-01 00:00:00.000'),
       (1001, 0, '1001', 'John', 'Doo2', 'jdoo2', 'U', 'VALID', '2013-02-11 00:00:00.000'),
       (1002, 0, '1002', 'Tom', 'Bombadil1', 'tbombadil1', 'U', 'VALID',
        '2014-02-11 00:00:00.000'),
       (1003, 0, '1003', 'Tom', 'Bombadil2', 'tbombadil2', 'U', 'VALID',
        '2014-02-11 00:00:00.000');
INSERT INTO domainsp_user (id, firstName, lastName, login)
VALUES (1000, 'John', 'Doo1', 'jdoo1'),
       (1001, 'John', 'Doo2', 'jdoo2'),
       (1002, 'Tom', 'Bombadil1', 'tbombadil1'),
       (1003, 'Tom', 'Bombadil2', 'tbombadil2');

INSERT INTO st_group (id, domainId, specificId, name, state, stateSaveDate)
VALUES (1000, 0, '1000', 'Chat group 1', 'VALID', '2012-01-01 00:00:00.000'),
       (1001, 0, '1001', 'Group without chat 1', 'VALID', '2012-01-01 00:00:00.000'),
       (1002, 0, '1002', 'Chat group 2', 'VALID', '2012-01-01 00:00:00.000'),
       (1003, 0, '1003', 'Group without chat 2', 'VALID', '2012-01-01 00:00:00.000');
INSERT INTO domainsp_group (id, name)
VALUES (1000, 'Chat group 1'),
       (1001, 'Group without chat 1'),
       (1002, 'Chat group 2'),
       (1003, 'Group without chat 2');
INSERT INTO st_group_user_rel (groupId, userId) VALUES (1000, 1000), (1000, 1001);
INSERT INTO domainsp_group_user_rel (groupId, userId) VALUES (1000, 1000), (1000, 1001);

INSERT INTO sb_sn_relationship (id, user1id, user2id, typerelationshipid, acceptancedate,
                                inviterid)
VALUES (1000, 1000, 1001, 0, '2020-10-21 16:07:24.528', 1000);
