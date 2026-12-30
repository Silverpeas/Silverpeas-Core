/*
 * A non-public application kmelia1000 in the space Espace 2, whose only reader is Homer (4):
 * Hammett (3), who manages Espace 1, has no access to it.
 */
INSERT INTO st_componentinstance (id, spaceId, name, componentName, orderNum, isPublic, isHidden,
                                  isInheritanceBlocked)
VALUES (1000, 3, 'A kmelia 1000', 'kmelia', 1, 0, 0, 1);

INSERT INTO st_userrole (id, instanceId, name, roleName, isInherited)
VALUES (1000, 1000, 'Readers', 'user', 0);
INSERT INTO st_userrole_user_rel (userRoleId, userId) VALUES (1000, 4);
