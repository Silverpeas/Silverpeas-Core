/**
 * The publications, as managed by the tests of the tracking of the contributions.
 */
CREATE TABLE SB_Publications
(
    id           INT          NOT NULL,
    title        VARCHAR(400) NOT NULL,
    description  VARCHAR(2000) NULL,
    creationDate TIMESTAMP  NOT NULL,
    creatorId    VARCHAR(100) NOT NULL,
    version      VARCHAR(100) NULL,
    keywords     VARCHAR(1000) NULL,
    content      VARCHAR(2000) NULL,
    updateDate   TIMESTAMP NOT NULL,
    updaterId    VARCHAR(100) NOT NULL,
    instanceId   VARCHAR(50)  NOT NULL,
    CONSTRAINT PK_Publication PRIMARY KEY (id)
);

/**
 * the users, in addition to the ones of the common data set
 */
INSERT INTO st_user (id, domainId, specificId, lastName, firstName, login, accessLevel, state, stateSaveDate)
VALUES (100, 0, '100', 'Simpson', 'Bart', 'bsimpson', 'U', 'VALID', '2013-02-11 00:00:00.000'),
       (101, 0, '101', 'Simpson', 'Emma', 'esimpson','U', 'VALID', '2013-02-11 00:00:00.000'),
       (200, 0, '200', 'Dalton', 'Joe', 'jdalton','U', 'VALID', '2013-02-11 00:00:00.000');

/**
 * Component instances
 */
INSERT INTO st_componentinstance (id, spaceId, name, componentName, orderNum, isPublic, isHidden, isInheritanceBlocked)
VALUES (100, 1, 'A kmelia 100', 'kmelia', 1, 0, 0, 1),
       (200, 1, 'A kmelia 200', 'kmelia', 2, 1, 0, 0),
       (300, 1, 'A kmelia 300', 'kmelia', 3, 0, 1, 0);

/**
 * Publications in Kmelia instances
 */
INSERT INTO sb_publications (id, title, description, creationdate,
                                  creatorid, version, keywords, content,
                                  updatedate, instanceid, updaterid)
VALUES (100, 'Publication 1', 'Première publication de test', '2008-11-18T09:46:34.00',
        '100', '1.0', 'test', 'Contenu de la publication 1',
        '2009-11-18T14:09:12.00', 'kmelia200', '200'),
       (101, 'Publication 2', '2ème publication de test', '2008-11-18T15:23:04.00',
        '101', '5.0', 'test', 'Contenu de la publication 2',
        '2009-11-18T09:12:31.00', 'kmelia200', '200');