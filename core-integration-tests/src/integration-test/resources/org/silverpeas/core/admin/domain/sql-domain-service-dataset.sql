/**
 * A data set replacing all the data of the database: two domains, so that the next domain to
 * create gets the identifier 3, and one of them with the name of a domain to create.
 */
INSERT INTO st_domain (id, name, description, propFilename, className, authenticationServer,
                       theTimeStamp, silverpeasServerURL)
VALUES (1, 'domainSilverpeas', 'default domain for Silverpeas', 'org.silverpeas.domains.domainSP',
        'org.silverpeas.core.admin.domain.driver.SilverpeasDomainDriver', 'autDomainSP', '0',
        'autDomainSP'),
       (2, 'Customers', 'Customers active directory', 'org.silverpeas.domains.domainSP',
        'org.silverpeas.core.admin.domain.driver.SilverpeasDomainDriver', 'autDomainCustomers',
        '0', 'autDomainCustomers');
