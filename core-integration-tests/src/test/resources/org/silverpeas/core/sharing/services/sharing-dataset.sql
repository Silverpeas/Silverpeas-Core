/*
 * The tickets of share in the component instance kmelia2, created by the administrator (0) and
 * by Hammett (3), with the downloads of two of them. Three tickets share the attachment 5; the
 * other ones share a publication, a versioned document and a node.
 */
INSERT INTO uniqueId (maxId, tableName) VALUES (1001, 'sb_filesharing_history');
INSERT INTO sb_filesharing_history (id, keyfile, downloadDate, downloadIp)
VALUES (1000, '965e985d-c711-47b3-a467-62779505965e', 1330972518889, '127.0.0.1'),
       (1001, '9da7a83a-9c05-4692-8e46-a9c1234a9da7', 1330972808237, '192.168.5.10');

INSERT INTO sb_filesharing_ticket (shared_object, componentId, creatorId, creationDate, updateId,
                                   updateDate, endDate, nbAccessMax, nbAccess, keyfile,
                                   shared_object_type)
VALUES (5, 'kmelia2', '0', 1330971989028, NULL, NULL, NULL, -1, 1,
        '965e985d-c711-47b3-a467-62779505965e', 'Attachment'),
       (5, 'kmelia2', '0', 1330972778622, NULL, NULL, 1330988399000, -1, 1,
        '9da7a83a-9c05-4692-8e46-a9c1234a9da7', 'Attachment'),
       (5, 'kmelia2', '3', 1330972778622, NULL, NULL, 1330988399000, -1, 1,
        '2da7a83a-9c05-4692-8e46-a9c1234a9da7', 'Node'),
       (3, 'kmelia2', '0', 1330971989028, NULL, NULL, NULL, -1, 1,
        '965e985d-c711-47b3-a467-6277950123456', 'Publication'),
       (4, 'kmelia2', '0', 1330971989028, NULL, NULL, NULL, -1, 1,
        '965e985d-c711-47b3-a467-6277950654321', 'Versionned');
