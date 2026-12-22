/**
 * Two spaces, one of them being a favorite space of the administrator (user 1 of the common data
 * set).
 */
INSERT INTO st_space (id, name, description, createdBy, firstPageType, firstPageExtraParam,
                      orderNum, createTime, updateTime, spaceStatus, domainFatherId, updatedBy,
                      lang, isInheritanceBlocked, look)
    VALUES (1, 'Espace de Tests', '', 1, 1, 'indicateurs16', 1, '1194276699849', '1205750893265',
            NULL, NULL, 1, 'fr', 0, '');
INSERT INTO st_space (id, name, description, createdBy, firstPageType, firstPageExtraParam,
                      orderNum, createTime, updateTime, spaceStatus, domainFatherId, updatedBy,
                      lang, isInheritanceBlocked, look)
    VALUES (2, 'Espace de Tests 2', '', 1, 1, 'indicateurs32', 2, '1194276000000', '1205750000000',
            NULL, NULL, 1, 'fr', 0, '');
INSERT INTO ST_UserFavoriteSpaces (id, userid, spaceid) VALUES (0, 1, 1);
