/**
 * Calendars with their events and occurrences, on top of the common data set: the users 0 and 1
 * of the common data set create or attend some of these events.
 */

/*
  Some Calendars.
 */
/**
 * The component instances of the calendars, in a public space of the common data set.
 */
INSERT INTO st_componentinstance (id, spaceId, name, componentName, orderNum, isPublic, isHidden, isInheritanceBlocked)
VALUES (1001, 1, 'A calendar 1001', 'calendar', 1, 0, 0, 0),
       (1002, 1, 'A calendar 1002', 'calendar', 2, 0, 0, 0),
       (1003, 1, 'A calendar 1003', 'calendar', 3, 0, 0, 0),
       (1004, 1, 'A calendar 1004', 'calendar', 4, 0, 0, 0),
       (1005, 1, 'A calendar 1005', 'calendar', 5, 0, 0, 0);

INSERT INTO sb_cal_calendar
  (id, instanceId, title, zoneid, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version)
VALUES
  ('ID_CAL_WITHOUT_EVENT', 'calendar1004', 'title WE', 'UTC', '2016-07-28T16:50:00Z', '0', '2016-07-28T16:50:00Z', '0', 0),
  ('ID_4', 'calendar1003', 'title 4', 'UTC', '2016-07-28T16:50:00Z', '1', '2016-07-28T16:50:00Z', '1', 0),
  ('ID_3', 'calendar1001', 'title 3', 'UTC', '2016-07-28T16:50:00Z', '0', '2016-07-28T16:50:00Z', '0', 0),
  ('ID_2', 'calendar1002', 'title 2', 'UTC', '2016-07-28T16:50:00Z', '0', '2016-07-28T16:50:00Z','0', 0),
  ('ID_1', 'calendar1001', 'title 1', 'UTC', '2016-07-28T16:50:00Z', '0', '2016-07-28T16:55:00Z','1',
   1);

/*
  The events' recurrence.
 */
INSERT INTO sb_cal_recurrence (id, recur_periodInterval, recur_periodUnit, recur_count, recur_endDate)
VALUES
  ('ID_R_5', 1, 'WEEK', 8, NULL),
  ('ID_R_6', 1, 'DAY',  5, NULL);

INSERT INTO SB_Cal_Recurrence_DayOfWeek (recurrenceId, recur_nth, recur_dayOfWeek) VALUES
  ('ID_R_5', 1, 5);

INSERT INTO SB_Cal_Recurrence_Exception (recurrenceId, recur_exceptionDate) VALUES
  ('ID_R_5', '2016-01-16T00:00:00Z'),
  ('ID_R_5', '2016-01-30T00:00:00Z');

/*
  Some events.
 */
INSERT INTO sb_cal_components
  (id, calendarId, startDate, endDate, inDays, title, description, priority, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version)
VALUES
  ('ID_C_1',   'ID_3', '2016-01-08T00:00:00Z', '2016-01-21T00:00:00Z', TRUE,  'title A',   'description A',   0, '2016-07-29T16:50:00Z', '0', '2016-07-29T16:50:00Z', '0', 0),
  ('ID_C_2',   'ID_2', '2016-01-05T08:00:00Z', '2016-01-21T16:50:00Z', FALSE, 'title B',   'description B',   0, '2016-07-29T16:50:00Z', '0', '2016-07-29T16:50:00Z', '0', 0),
  ('ID_C_3',   'ID_1', '2016-01-08T18:30:00Z', '2016-01-22T13:38:00Z', FALSE, 'title C',   'description C',   1, '2016-07-29T16:50:00Z', '0', '2016-07-29T16:50:00Z', '0', 0),
  ('ID_C_4',   'ID_3', '2016-01-01T00:00:00Z', '2016-01-23T00:00:00Z', FALSE, 'title D',   'description D',   0, '2016-07-29T16:50:00Z', '1', '2016-07-29T16:50:00Z', '1', 0),
  ('ID_C_5',   'ID_1', '2016-01-09T00:00:00Z', '2016-01-10T00:00:00Z', TRUE,  'title E',   'description E',   1, '2016-07-29T16:50:00Z', '0', '2016-07-29T16:55:00Z', '1', 1),
  ('ID_C_6',   'ID_1', '2016-08-01T15:30:00Z', '2016-08-01T16:45:00Z', FALSE, 'title F',   'description F',   1, '2016-07-29T16:50:00Z', '0', '2016-07-29T16:55:00Z', '1', 1),
  ('ID_C_6-1', 'ID_1', '2016-08-02T15:30:00Z', '2016-08-02T16:45:00Z', FALSE, 'title F-1', 'description F-1', 0, '2016-07-29T16:55:00Z', '1', '2016-07-29T16:55:00Z', '1', 0);

INSERT INTO sb_cal_event
  (id, componentId, visibility, recurrenceId)
VALUES
  ('ID_E_1', 'ID_C_1', 'PUBLIC',  NULL),
  ('ID_E_2', 'ID_C_2', 'PUBLIC',  NULL),
  ('ID_E_3', 'ID_C_3', 'PUBLIC',  NULL),
  ('ID_E_4', 'ID_C_4', 'PRIVATE', NULL),
  ('ID_E_5', 'ID_C_5', 'PUBLIC',  'ID_R_5'),
  ('ID_E_6', 'ID_C_6', 'PRIVATE', 'ID_R_6');

INSERT INTO SB_Cal_Occurrences
  (id, eventid, componentid)
VALUES
  ('ID_E_6@2016-08-02T15:30Z', 'ID_E_6', 'ID_C_6-1');

INSERT INTO sb_cal_attributes (id, attrName, attrValue) VALUES
  ('ID_C_1', 'location', 'location A'),
  ('ID_C_2', 'location', 'location B'),
  ('ID_C_3', 'location', 'location C');

INSERT INTO sb_cal_attendees (id, attendeeId, componentId, type, participation, presence,
                              createDate, createdBy, lastUpdateDate, lastUpdatedBy, version)
VALUES
  ('ID_A_E1_1', '1', 'ID_C_1', 0, 'ACCEPTED', 'OPTIONAL',
                '2016-07-29T16:50:00Z', '0', '2016-07-29T16:50:00Z', '0', 0),
  ('ID_A_E1_2', 'john.doe@silverpeas.org', 'ID_C_1', 1, 'TENTATIVE', 'REQUIRED',
                '2016-07-29T16:50:00Z', '0', '2016-07-29T16:50:00Z', '0', 0),
  ('ID_A_E5_1', '1', 'ID_C_5', 0, 'AWAITING', 'OPTIONAL',
                '2016-07-29T16:50:00Z', '0', '2016-07-29T16:50:00Z', '0', 0);