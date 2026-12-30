/*
 * Two public workflow instances, workflow1024 and workflow1042, with the replacements between the
 * common users Homer (4), Hetfield (2) and Hammett (3):
 * - Marge (7) supervises both of them,
 * - Hammett is a requester in workflow1024.
 * Hetfield and Marge get an API token to call the web services.
 */
INSERT INTO st_token (id, tokenType, resourceId, token, saveCount, saveDate)
VALUES (1000, 'USER', '2', '2b9e6f3c7d1a4e8f9a0b1c2d3e4f5a6b', 1, '2013-02-11 00:00:00.000'),
       (1001, 'USER', '7', '7c3d9e1f2a4b4c6d8e0f1a2b3c4d5e6f', 1, '2013-02-11 00:00:00.000');

INSERT INTO st_componentinstance (id, spaceId, name, componentName, orderNum, isPublic, isHidden,
                                  isInheritanceBlocked)
VALUES (1024, 1, 'Workflow 1024', 'workflow', 1, 1, 0, 0),
       (1042, 1, 'Workflow 1042', 'workflow', 2, 1, 0, 0);

INSERT INTO st_userrole (id, instanceId, name, roleName, isInherited)
VALUES (1000, 1024, '', 'supervisor', 0),
       (1001, 1042, '', 'supervisor', 0),
       (1002, 1024, '', 'requester', 0);

INSERT INTO st_userrole_user_rel (userRoleId, userId)
VALUES (1000, 7),
       (1002, 3),
       (1001, 7);

INSERT INTO sb_workflow_replacements (id, incumbentId, substituteId, workflowId, startDate,
                                      endDate, createDate, createdBy, lastUpdateDate,
                                      lastUpdatedBy, version)
VALUES ('c550ffb1-6e76-4947-9fe3-b69777d758b6', '4', '2', 'workflow1042', '2018-04-09',
        '2018-04-13', '2018-03-23 10:43:00.000', '4', '2018-03-23 10:43:00.000', '4', 0),
       ('92b0fa2f-3287-4f99-a9b7-16424f82d607', '4', '2', 'workflow1024', '2018-04-09',
        '2018-04-13', '2018-03-23 10:43:00.000', '4', '2018-03-23 10:43:00.000', '4', 0),
       ('64c8e712-e48a-4c63-b768-a5385f30a1ae', '4', '3', 'workflow1042', '2018-04-09',
        '2018-04-13', '2018-03-09 10:43:00.000', '4', '2018-03-23 10:43:00.000', '4', 0),
       ('62c4e5e4-73bc-47de-8e32-2717386b0278', '2', '4', 'workflow1042', '2018-07-05',
        '2018-07-25', '2018-03-23 10:43:00.000', '4', '2018-03-23 10:43:00.000', '4', 0),
       ('dfbd67fa-6ee7-477f-ab52-8d973d3c8c60', '3', '2', 'workflow1042', '2018-07-05',
        '2018-07-25', '2018-05-18 18:30:00.000', '4', '2018-05-18 18:30:00.000', '4', 0);
