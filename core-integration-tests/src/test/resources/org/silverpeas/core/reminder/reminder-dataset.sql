INSERT INTO sb_reminder (id, reminderType, contrib_id, contrib_instanceId, contrib_type, userId,
                         triggered, trigger_dateTime, process_name)
VALUES ('Reminder#1ed074deee814b6a8035b9ced02ff56d', 'datetime', '42', 'myApp42', 'EventContrib',
        '2', TRUE, '2016-01-08T15:30:00Z', 'TestReminderProcess');

INSERT INTO sb_reminder (id, reminderType, contrib_id, contrib_instanceId, contrib_type, userId,
                         triggered, trigger_dateTime, process_name)
VALUES ('Reminder#1ed074deee814b6a8035b9ced02ff56e', 'duration', '42', 'myApp42', 'EventContrib',
        '3', TRUE, '2016-01-08T15:30:00Z', 'TestReminderProcess');

INSERT INTO sb_reminder (id, reminderType, contrib_id, contrib_instanceId, contrib_type, userId,
                         triggered, trigger_dateTime, process_name)
VALUES ('Reminder#1ed074deee814b6a8035b9ced02ff56f', 'datetime', '12', 'myApp42', 'EventContrib',
        '3', TRUE, '2016-01-08T15:30:00Z', 'TestReminderProcess');

/**
 * The preferences of the users receiving the reminders: French, in the UTC time zone.
 */
INSERT INTO Personalization (id, languages, zoneId, look, personalWSpace, thesaurusStatus,
                             dragAndDropStatus, webdavEditingStatus, menuDisplay)
VALUES ('1', 'fr', 'UTC', '', '', 0, 0, 0, 'DEFAULT'),
       ('2', 'fr', 'UTC', '', '', 0, 0, 0, 'DEFAULT'),
       ('3', 'fr', 'UTC', '', '', 0, 0, 0, 'DEFAULT');
