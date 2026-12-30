/*
 * The links and the link categories of Hetfield (2), of Hammett (3) and of Homer (4):
 * - Hetfield has positioned links and two of them in a category without position,
 * - Hammett has links and categories without position,
 * - Homer has positioned categories, except one, and positioned links, all of them in a category.
 * Hetfield has also links about the component instance kmelia1000 and on one of its objects, and
 * on an object of the component instance kmelia1001: they aren't personal links.
 */
INSERT INTO uniqueId (maxId, tableName)
VALUES (1032, 'sb_mylinks_link'),
       (1025, 'sb_mylinks_cat');

INSERT INTO SB_MyLinks_Cat (catId, name, description, userId, position)
VALUES (1001, 'catName1', NULL, '2', NULL),
       (1003, 'catName3', NULL, '3', 5),
       (1004, 'catName4', 'catDesc4', '3', 2),
       (1010, 'catName5', 'catDesc10', '4', 1),
       (1013, 'catName5', 'catDesc13', '4', NULL),
       (1025, 'catName5', 'catDesc25', '4', 2);

INSERT INTO SB_MyLinks_Link (linkId, name, url, visible, popup, userId, instanceId, objectId,
                             position)
VALUES (1001, 'name1', 'name1Url', 0, 0, '2', NULL, NULL, 0),
       (1002, 'name2', 'name2Url', 0, 0, '2', NULL, NULL, 3),
       (1003, 'name3', 'name3Url', 0, 0, '2', NULL, NULL, 4),
       (1004, 'name4', 'name4Url', 0, 0, '2', NULL, NULL, 2),
       (1005, 'name5', 'name1Url', 0, 0, '2', NULL, NULL, 1),
       (1011, 'name1', 'name1Url', 0, 0, '3', NULL, NULL, NULL),
       (1012, 'name2', 'name2Url', 0, 0, '3', NULL, NULL, NULL),
       (1013, 'name3', 'name3Url', 0, 0, '3', NULL, NULL, NULL),
       (1014, 'name4', 'name4Url', 0, 0, '3', NULL, NULL, NULL),
       (1015, 'name5', 'name1Url', 0, 0, '3', NULL, NULL, NULL),
       (1021, 'name1', 'name1Url', 0, 0, '4', NULL, NULL, 10),
       (1022, 'name2', 'name2Url', 0, 0, '4', NULL, NULL, 13),
       (1023, 'name3', 'name3Url', 0, 0, '4', NULL, NULL, 14),
       (1024, 'name4', 'name4Url', 0, 0, '4', NULL, NULL, 12),
       (1025, 'name5', 'name1Url', 0, 0, '4', NULL, NULL, 11),
       (1030, 'kmelia', '/Component/kmelia1000', 1, 0, '2', 'kmelia1000', NULL, NULL),
       (1031, 'publication', '/Publication/100', 1, 0, '2', 'kmelia1000', '100', NULL),
       (1032, 'publication', '/Publication/101', 1, 0, '2', 'kmelia1001', '100', NULL);

INSERT INTO SB_MyLinks_LinkCat (linkId, catId)
VALUES (1002, 1001),
       (1004, 1001),
       (1012, 1003),
       (1015, 1003),
       (1014, 1004),
       (1021, 1010),
       (1022, 1013),
       (1023, 1025),
       (1024, 1025);
