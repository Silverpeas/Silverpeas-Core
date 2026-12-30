/*
 * The replacements between the common users Hetfield (2), Hammett (3) and Homer (4) in the
 * workflow instances workflow1042 and workflow1024.
 */
INSERT INTO sb_workflow_replacements (id, incumbentId, substituteId, workflowId, startDate,
                                      endDate, createDate, createdBy, lastUpdateDate,
                                      lastUpdatedBy, version)
VALUES ('c550ffb1-6e76-4947-9fe3-b69777d758b6', '2', '3', 'workflow1042', '2018-04-09',
        '2018-04-13', '2018-03-23 10:43:00.000', '2', '2018-03-23 10:43:00.000', '2', 0),
       ('92b0fa2f-3287-4f99-a9b7-16424f82d607', '2', '3', 'workflow1024', '2018-04-09',
        '2018-04-13', '2018-03-23 10:43:00.000', '2', '2018-03-23 10:43:00.000', '2', 0),
       ('64c8e712-e48a-4c63-b768-a5385f30a1ae', '2', '4', 'workflow1042', '2018-04-09',
        '2018-04-13', '2018-03-09 10:43:00.000', '2', '2018-03-23 10:43:00.000', '2', 0),
       ('62c4e5e4-73bc-47de-8e32-2717386b0278', '3', '2', 'workflow1042', '2018-07-05',
        '2018-07-25', '2018-03-23 10:43:00.000', '2', '2018-03-23 10:43:00.000', '2', 0),
       ('dfbd67fa-6ee7-477f-ab52-8d973d3c8c60', '4', '3', 'workflow1042', '2018-07-05',
        '2018-07-25', '2018-05-18 18:30:00.000', '2', '2018-05-18 18:30:00.000', '2', 0);
