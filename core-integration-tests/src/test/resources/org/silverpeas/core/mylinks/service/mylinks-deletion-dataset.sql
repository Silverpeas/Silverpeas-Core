/*
The links
 */
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1001, 'Name - 1001', '/Component/kmelia4', 1, 0, '0', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1003, 'Name - 1003', '/Publication/19', 1, 0, '0', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1004, 'Name - 1004', '/Topic/10514?ComponentId=gallery89', 1, 0, '56', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1006, 'Name - 1006', '/Publication/106', 1, 0, '3', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1007, 'Name - 1007', '/Publication/97', 1, 0, '3', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1021, 'Name - 1021', '/Component/suggestionBox269', 1, 0, '91', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1024, 'Name - 1024', '/Component/suggestionBox269', 1, 0, '91', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1032, 'Name - 1032', '/Component/kmelia188', 1, 0, '119', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1046, 'Name - 1046', '/Publication/381', 1, 0, '3', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1051, 'Name - 1051', '/Media/9e941fd2-40d3-42b8-8a83-90586b2d87f6', 1, 1, '3', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1069, 'Name - 1069', '/Component/suggestionBox279', 1, 0, '3', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1078, 'Name - 1078', '/Topic/10784?ComponentId=kmelia4', 1, 0, '2', NULL);
INSERT INTO SB_MyLinks_Link (linkid, name, url, visible, popup, userid, instanceid)
VALUES (1079, 'Name - 1079', '/Publication/26', 1, 0, '2', 'kmelia4');

INSERT INTO SB_MyLinks_Cat (catId, name, description, userId, position)
VALUES (1001, 'catName_1001', 'catDesc_1001', '2', NULL),
       (1002, 'catName_1002', 'catDesc_1002', '2', NULL),
       (1003, 'catName_1003', 'catDesc_1003', '0', NULL),
       (1004, 'catName_1004', 'catDesc_1004', '91', NULL),
       (1005, 'catName_1005', 'catDesc_1005', '26', NULL);

INSERT INTO SB_MyLinks_LinkCat (catId, linkid)
VALUES (1002, 1078),
       (1004, 1024),
       (1004, 1021)
