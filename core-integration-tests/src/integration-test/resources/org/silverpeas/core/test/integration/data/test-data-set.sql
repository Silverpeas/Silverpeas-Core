/**
 * A user added to the common data set.
 */
INSERT INTO st_user (id, domainId, specificId, lastName, login, accessLevel, state, stateSaveDate)
    VALUES (1000, 0, '1000', 'Simpson', 'lisa', 'U', 'VALID', '2013-02-11 00:00:00.000');

/**
 * A user of the common data set modified for the test.
 */
UPDATE st_user SET lastName = 'Simpson' WHERE id = 5;

/**
 * The default domain of the reference data modified for the test.
 */
UPDATE st_domain SET silverpeasServerURL = 'https://www.silverpeas.org' WHERE id = 0;

/**
 * A table out of the production schema, as some tests need: it is dropped with the restoration of
 * the common data set.
 */
CREATE TABLE sb_test_own_table (id INT NOT NULL);
INSERT INTO sb_test_own_table (id) VALUES (1000);
