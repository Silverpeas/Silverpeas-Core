/*
 * Comments written by Hetfield (2) and Hammett (3) on resources of two component instances,
 * instanceId10 and instanceId20, and on resources of a tool, out of any component instance (NONE).
 * The resource 500 of instanceId10 has two comments of type RtypeTest and one of type
 * RtypeTestAutre.
 */
INSERT INTO uniqueId (maxId, tablename) VALUES (1021, 'sb_comment_comment');

INSERT INTO sb_comment_comment (commentId, commentOwnerId, commentCreationDate,
                                commentModificationDate, commentComment, instanceId, resourceType,
                                resourceId)
VALUES (1000, 2, '2019/10/15', NULL, 'my comments', 'instanceId10', 'RtypeTest', '500'),
       (1001, 3, '2019/10/18', '2020/06/16', 'my comments are good', 'instanceId10', 'RtypeTest',
        '500'),
       (1002, 3, '2019/10/18', '2020/06/16', 'my comments are good', 'instanceId10',
        'RtypeTestAutre', '500'),
       (1010, 3, '2019/10/18', '2020/06/16', 'my comments are good', 'instanceId20', 'RtypeTest',
        '610'),
       (1011, 3, '2019/10/18', '2020/06/16', 'my comments are good', 'instanceId20',
        'RtypeTestAutre', '610'),
       (1020, 3, '2019/10/18', '2020/06/16', 'comment inside a tool', 'NONE', 'RtypeUniqueTest',
        '700'),
       (1021, 3, '2019/10/18', '2020/06/16', 'comment inside a tool', 'NONE', 'RtypeUniqueTest',
        '710');
