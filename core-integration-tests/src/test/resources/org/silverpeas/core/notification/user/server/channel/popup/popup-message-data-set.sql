/**
 * Popup messages waiting to be read by their recipients: the message 1000 is the oldest one of
 * the user 1000, the sender -1 being Silverpeas itself.
 */
INSERT INTO ST_PopupMessage (id, userId, body, senderId, senderName, answerAllowed, source, url,
                             msgDate, msgTime)
VALUES (1000, 1000, 'Toto chez les papoos', '42', 'Toto', '1', 'src', 'url', '2014/10/31',
        '10:30'),
       (1001, 1000, 'Bidule a faim', '-1', 'Silverpeas', '0', NULL, NULL, '2014/11/01', '09:30'),
       (1002, 1010, 'Machin a soif', '-1', 'Silverpeas', '0', NULL, NULL, '2014/11/01', '09:45');
