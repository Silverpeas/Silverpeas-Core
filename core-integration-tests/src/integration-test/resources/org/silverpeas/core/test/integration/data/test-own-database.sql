/**
 * A data set replacing all the data of the database, the reference data included: only the
 * administrator 1, under another name, in the default domain.
 */
INSERT INTO st_accesslevel (id, name) VALUES ('A', 'Administrator');

INSERT INTO st_domain (id, name, propFilename, className, authenticationServer, silverpeasServerURL)
VALUES (0, 'Silverpeas', 'org.silverpeas.domains.domainSP',
        'org.silverpeas.core.admin.domain.driver.SilverpeasDomainDriver', 'autDomainSP', '');

INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
VALUES (1, 0, '1', 'Flanders', 'ned', 'A', 'VALID', '2012-01-01 00:00:00.000');
