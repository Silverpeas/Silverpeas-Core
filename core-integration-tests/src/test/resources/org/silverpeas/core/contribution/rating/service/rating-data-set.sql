/**
 * Ratings of publications and of a suggestion by the users 2 and 3 of the common data set.
 */
INSERT INTO SB_Notation_Notation (id, instanceId, externalId, externalType, author, note)
VALUES (1000, 'kmelia12', '365', 'Publication', '2', 4),
       (1001, 'kmelia12', '365', 'Publication', '3', 2),
       (1002, 'suggestionBox2', '12', 'Suggestion', '2', 5),
       (1003, 'kmelia12', '122', 'Publication', '3', 4);

INSERT INTO UniqueId (maxId, tableName) VALUES (1003, 'sb_notation_notation');
