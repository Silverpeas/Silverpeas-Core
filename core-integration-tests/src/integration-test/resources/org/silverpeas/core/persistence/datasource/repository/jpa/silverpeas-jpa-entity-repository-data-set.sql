INSERT INTO test_persons (id, firstName, lastName, birthday, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES ('person_1', 'Hugo', 'Lambert', '1980-01-01', '2013-11-21 09:57:30.003', '1', '2013-11-21 09:57:30.003', '1', 0);
INSERT INTO test_persons (id, firstName, lastName, birthday, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES ('person_2', 'Thibaut', 'Vasseron', '1980-01-01', '2013-11-21 09:57:30.003', '1', '2013-11-21 09:57:30.003', '1', 0);
INSERT INTO test_persons (id, firstName, lastName, birthday, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES ('person_3', 'Paul', 'Martin', '1985-06-15', '2013-11-21 09:57:30.003', '2', '2013-11-22 22:00:50.006', '3', 3);
INSERT INTO test_persons (id, firstName, lastName, birthday, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES ('person_1000', 'firstName', 'lastName', '1980-01-01', '2013-11-21 09:57:30.003', '1', '2013-11-21 09:57:30.003', '1', 0);
INSERT INTO test_persons (id, firstName, lastName, birthday, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES ('person_1001', 'firstName', 'lastName', '1980-01-01', '2013-11-21 09:57:30.003', '1', '2013-11-21 09:57:30.003', '1', 0);
INSERT INTO test_animals (id, type, name, personId, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES (1, 'cat', 'Blacky', 'person_1', '2013-11-21 09:57:30.003', '1', '2013-11-22 22:00:50.006', '2', 2);
INSERT INTO test_animals (id, type, name, personId, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES (2, 'dog', 'Bagels', 'person_2', '2013-11-21 09:57:30.003', '3', '2013-11-21 09:57:30.003', '3', 0);
INSERT INTO test_animals (id, type, name, personId, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES (3, 'bird', 'Titi', 'person_2', '2013-11-21 09:57:30.003', '3', '2013-11-21 09:57:30.003', '3', 0);
INSERT INTO test_animals (id, type, name, personId, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES (1000, 'cat', 'name', 'person_1000', '2013-11-21 09:57:30.003', '3', '2013-11-21 09:57:30.003', '3', 0);
INSERT INTO test_animals (id, type, name, personId, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES (1001, 'dog', 'name', 'person_1001', '2013-11-21 09:57:30.003', '3', '2013-11-21 09:57:30.003', '3', 0);
/**
 * The rent period of the equipment is indefinite: any start up to the minimal date written by
 * Silverpeas (SQLDateTimeConstants.MIN_TIMESTAMP, the 0001-01-01) is read as the start of time.
 * A SQL literal of this date differs from the Java timestamp, whose year 1 is in the Julian calendar,
 * hence an earlier date.
 */
INSERT INTO test_equipments (id, name, animalId, startDate, endDate, inDays, createDate, createdBy, lastUpdateDate, lastUpdatedBy, version) VALUES ('equipment_1', 'necklace', 2, '0000-01-01 00:00:00.000', '9999-12-31 00:00:00.000', 1, '2013-11-21 09:57:30.003', '1', '2013-11-22 22:00:50.006', '2', 10);
INSERT INTO UniqueId (maxId, tableName) VALUES (9, 'test_animals');
