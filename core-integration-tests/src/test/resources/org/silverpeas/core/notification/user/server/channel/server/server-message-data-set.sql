/**
 * Server messages waiting to be read by the user 1000 in two of its sessions.
 */
INSERT INTO ST_ServerMessage (id, userId, header, subject, body, sessionId, type)
VALUES (1000, 1000, NULL, NULL, 'Toto chez les papoos', '1234', NULL),
       (1001, 1000, NULL, NULL, 'Lolo a des lolos', '1234', NULL),
       (1002, 1000, NULL, NULL, 'Bidule a faim', '30', NULL);
