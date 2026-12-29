/**
 * The inboxes of the users 2 and 3 of the common data set: the body of a message is a long text.
 */
INSERT INTO ST_LongText (id, orderNum, bodyContent)
VALUES (1000, 0, 'A new publication'),
       (1001, 0, 'Another publication'),
       (1002, 0, 'An idea to validate'),
       (1003, 0, 'An idea for another user');

INSERT INTO ST_SilverMailMessage (id, userId, folderId, header, senderName, subject, body, source,
                                  url, dateMsg, readen)
VALUES (1000, 2, 0, NULL, 'Toto Loufoc', 'Abonnement', '1000', 'Documentation',
        '/Publication/379', '2014/05/27', 0),
       (1001, 2, 0, NULL, 'Administrateur', 'Abonnement', '1001', 'Documentation',
        '/Publication/385', '2014/05/28', 1),
       (1002, 2, 0, NULL, 'Toto Loufoc', 'Validation', '1002', 'Boite à idées',
        '/autoRedirect.jsp?goto=idea', '2014/06/06', 0),
       (1003, 3, 0, NULL, 'Toto Loufoc', 'Validation', '1003', 'Boite à idées',
        '/autoRedirect.jsp?goto=idea', '2014/06/06', 0);
