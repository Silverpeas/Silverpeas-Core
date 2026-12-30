/*
 * The tree of nodes of the component instance kmelia1000: the root, the bin, the unclassified
 * node and a theme with a sub-theme. The component instance kmelia1001 has nodes bearing the same
 * identifiers than those of kmelia1000, as node identifiers are unique only by component instance.
 */
INSERT INTO sb_node_node (nodeid, nodename, nodedescription, nodecreationdate, nodecreatorid,
                          nodepath, nodelevelnumber, nodefatherid, modelid, nodestatus,
                          instanceid, type, ordernumber, lang, rightsdependson)
VALUES (0, 'Accueil', 'La Racine', '2008/04/23', '0', '/', 1, -1, NULL, 'Visible', 'kmelia1000',
        NULL, 0, 'fr', -1),
       (1, 'Corbeille', 'Vous trouvez ici les publications que vous avez supprimées',
        '2008/04/23', '0', '/0/', 2, 0, NULL, 'Invisible', 'kmelia1000', NULL, 2, 'fr', -1),
       (2, 'Déclassées', 'Vos publications inaccessibles se retrouvent ici', '2008/04/23', '0',
        '/0/', 2, 0, NULL, 'Invisible', 'kmelia1000', NULL, 1, 'fr', -1),
       (1003, 'Theme de Test', 'Vos publications de test se retrouvent ici', '2008/04/30', '7',
        '/0/', 2, 0, NULL, 'Visible', 'kmelia1000', 'default', 3, 'fr', -1),
       (1004, 'Sous Theme de Test', 'Vos publications peuvent se retrouver ici', '2008/05/10',
        '7', '/0/1003/', 3, 1003, NULL, 'Visible', 'kmelia1000', 'default', 1, 'fr', -1),
       (0, 'Accueil', 'La Racine', '2026/09/22', '7', '/', 1, -1, NULL, 'Visible', 'kmelia1001',
        'default', 0, 'fr', -1),
       (1, 'Corbeille', '', '2026/09/22', '7', '/0/', 2, 0, NULL, 'Invisible', 'kmelia1001',
        'default', 7, 'fr', -1),
       (2, 'Déclassées', '', '2026/09/22', '7', '/0/', 2, 0, NULL, 'Invisible', 'kmelia1001',
        'default', 8, 'fr', -1);

INSERT INTO sb_node_nodei18n (id, nodeId, lang, nodeName, nodeDescription)
VALUES (1000, 1003, 'en', 'Test theme', 'Your test publications are here');

INSERT INTO uniqueid (maxid, tablename) VALUES (1004, 'sb_node_node');
INSERT INTO uniqueid (maxid, tablename) VALUES (1000, 'sb_node_nodei18n');
