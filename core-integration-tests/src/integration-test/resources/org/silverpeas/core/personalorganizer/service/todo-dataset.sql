/*
 * The to-dos of Hetfield (2) and of Hammett (3) in the component instances kmelia1000 and
 * kmelia1001, with their attendees.
 */
INSERT INTO CalendarToDo (id, name, description, delegatorId, startDay, endDay, startHour, endHour,
                          classification, priority, lastModification, externalId, componentId)
VALUES (1001, 'ToDo1', 'bla blab', '2', '2011/07/08', '2011/07/08', '14:00', '', 'private', 2, '',
        '', 'kmelia1000'),
       (1002, 'ToDo2', 'bla blab', '3', '2011/07/08', '2011/07/08', '14:00', '', 'private', 2, '',
        '', 'kmelia1000'),
       (1003, 'ToDo3', 'bla2 blab2', '2', '2011/07/09', '2011/07/09', '15:00', '', 'public', 2, '',
        '', 'kmelia1000'),
       (1004, 'ToDo4', 'bla4 blab4', '2', '2011/07/09', '2011/07/09', '09:00', '', 'public', 2, '',
        '', 'kmelia1001');

INSERT INTO CalendarToDoAttendee (todoId, userId)
VALUES (1002, '3'),
       (1002, '4'),
       (1004, '3');
