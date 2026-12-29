/*
 * Publications of the component instances kmelia1100 and kmelia1200, last updated at different
 * dates, valid or not, in a node or not, and of the component instance kmelia1300 that is out of
 * the scope of the searches.
 */
INSERT INTO st_componentinstance (id, spaceId, name, componentName, orderNum, isPublic, isHidden,
                                  isInheritanceBlocked)
VALUES (1100, 1, 'A kmelia 1100', 'kmelia', 1, 0, 0, 1),
       (1200, 1, 'A kmelia 1200', 'kmelia', 2, 1, 0, 0),
       (1300, 1, 'A kmelia 1300', 'kmelia', 3, 0, 1, 0);

INSERT INTO sb_publication_publifather (pubid, nodeid, instanceid, aliasuserid, aliasdate, puborder)
VALUES (1100, 1110, 'kmelia1100', NULL, NULL, 0),
       (1101, 1110, 'kmelia1100', NULL, NULL, 5),
       (1200, 1210, 'kmelia1200', NULL, NULL, 0),
       (1201, 1210, 'kmelia1200', NULL, NULL, 5),
       (1202, 1210, 'kmelia1300', NULL, NULL, 5),
       (1301, 1310, 'kmelia1300', NULL, NULL, 5);

INSERT INTO sb_publication_publi (pubid, infoid, pubname, pubdescription, pubcreationdate,
                                  pubbegindate, pubenddate, pubcreatorid, pubimportance,
                                  pubversion, pubkeywords, pubcontent, pubstatus, pubupdatedate,
                                  instanceid, pubupdaterid, pubvalidatedate, pubvalidatorid,
                                  pubbeginhour, pubendhour, pubauthor, pubtargetvalidatorid,
                                  pubcloneid, pubclonestatus, lang)
VALUES (1100, '0', 'Publication 1', 'Valid, in a node', '2008/11/18', '2009/10/18', '2120/12/18',
        '2', 1, NULL, 'test', 'Contenu de la publication 1', 'Valid', '2010/10/25', 'kmelia1100',
        '3', '2008/11/18', '3', '00:00', '23:59', 'Homer Simpson', NULL, -1, NULL, 'fr'),
       (1101, '0', 'Publication 2', 'Valid, in a node', '2008/11/18', '2009/10/18', '2120/12/18',
        '3', 5, NULL, 'test', 'Contenu de la publication 2', 'Valid', '2010/10/26', 'kmelia1100',
        '3', '2008/11/18', '3', '01:10', '20:35', 'Bart Simpson', NULL, -1, NULL, 'fr'),
       (1103, '0', 'Publication 3', 'Valid, in no node', '2008/11/18', '2009/10/18', '2009/12/18',
        '3', 5, NULL, 'test', 'Contenu de la publication 3', 'Valid', '2010/10/27', 'kmelia1100',
        '3', '2008/11/18', '3', '01:10', '20:35', 'Bart Simpson', NULL, -1, NULL, 'fr'),
       (1200, '0', 'Publication 4', 'Valid, in a node', '2008/11/18', '2009/10/18', '2120/12/18',
        '2', 1, NULL, 'test', 'Contenu de la publication 4', 'Valid', '2010/10/28', 'kmelia1200',
        '3', '2008/11/18', '3', '00:00', '23:59', 'Homer Simpson', NULL, -1, NULL, 'fr'),
       (1201, '0', 'Publication 5', 'Draft, in a node', '2008/11/18', '2009/10/18', '2120/12/18',
        '3', 5, NULL, 'test', 'Contenu de la publication 5', 'Draft', '2010/10/29', 'kmelia1200',
        '3', '2008/11/18', '3', '01:10', '20:35', 'Bart Simpson', NULL, -1, NULL, 'fr'),
       (1202, '0', 'Publication 6', 'Valid, updated a long time ago', '2008/11/18', '2009/10/18',
        '2120/12/18', '2', 1, NULL, 'test', 'Contenu de la publication 6', 'Valid', '2009/11/15',
        'kmelia1200', '3', '2008/11/18', '3', '01:10', '20:35', 'Bart Simpson', NULL, -1, NULL,
        'fr'),
       (1301, '0', 'Publication 7', 'Valid, out of the scope', '2008/11/18', '2009/10/18',
        '2120/12/18', '3', 5, NULL, 'test', 'Contenu de la publication 7', 'Valid', '2009/11/30',
        'kmelia1300', '3', '2008/11/18', '3', '01:10', '20:35', 'Bart Simpson', NULL, -1, NULL,
        'fr');
