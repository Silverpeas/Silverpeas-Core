/*
 * The personal calendars of the common users Homer (4) and Hetfield (2), both in the time zone
 * Europe/Paris. Their events are planned by the tests relatively to today.
 */
INSERT INTO personalization (id, languages, zoneId, look, personalWSpace, thesaurusStatus)
VALUES ('2', 'fr', 'Europe/Paris', 'Initial', '', 0),
       ('4', 'fr', 'Europe/Paris', 'Initial', '', 0);

INSERT INTO sb_cal_calendar (id, instanceId, title, zoneId, createDate, createdBy,
                             lastUpdateDate, lastUpdatedBy, version)
VALUES ('CAL_ID_1', 'userCalendar4_PCI', 'Calendar of Homer', 'UTC', '2010-07-28T16:50:00Z', '4',
        '2010-07-28T16:50:00Z', '4', 0),
       ('CAL_ID_2', 'userCalendar2_PCI', 'Calendar of Hetfield', 'UTC', '2010-07-28T16:50:00Z',
        '2', '2010-07-28T16:55:00Z', '2', 1);
