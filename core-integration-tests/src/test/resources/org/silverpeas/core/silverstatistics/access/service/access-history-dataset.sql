/*
 * The publication 42 of the component instance kmelia1000 has been read twice by Hetfield (2),
 * once by Hammett (3) and twice by Homer (4). The three last accesses are then the one of Hammett,
 * followed by the one of Hetfield and at last by the one of Homer. The three last rows are noise:
 * they are about another resource, another component instance and another action.
 */
INSERT INTO SB_Statistic_History (dateStat, heureStat, userId, resourceId, componentId, actionType,
                                  resourceType)
VALUES ('2026/09/19', '07:00', '4', '42', 'kmelia1000', 1, 'Publication'),
       ('2026/09/19', '08:00', '4', '42', 'kmelia1000', 1, 'Publication'),
       ('2026/09/19', '09:00', '2', '42', 'kmelia1000', 1, 'Publication'),
       ('2026/09/20', '10:00', '2', '42', 'kmelia1000', 1, 'Publication'),
       ('2026/09/21', '09:00', '3', '42', 'kmelia1000', 1, 'Publication'),
       ('2026/09/21', '23:00', '5', '43', 'kmelia1000', 1, 'Publication'),
       ('2026/09/21', '23:00', '6', '42', 'kmelia1001', 1, 'Publication'),
       ('2026/09/21', '23:00', '7', '42', 'kmelia1000', 2, 'Publication');
