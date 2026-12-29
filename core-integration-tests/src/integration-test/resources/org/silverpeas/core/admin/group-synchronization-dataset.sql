/**
 * Complement of test-usersandgroups-dataset.sql for the synchronization of groups by rule: the
 * company and the phone of some users of the Silverpeas domain, the user 4 being removed.
 */
UPDATE domainsp_user SET phone = '0607080910' WHERE id = 1;
UPDATE domainsp_user SET company = 'Metallica', phone = '0102030405' WHERE id = 2;
UPDATE domainsp_user SET company = 'Metallica', phone = '0607080910' WHERE id = 3;
UPDATE domainsp_user SET company = 'Elsewhere', phone = '0607080910' WHERE id = 4;
