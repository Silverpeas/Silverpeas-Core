/**
 * Tables out of the production schema, the unique identifiers of the one of users included.
 */
CREATE TABLE Users (id INT PRIMARY KEY, firstName VARCHAR(20) NOT NULL,
  lastName VARCHAR(20) NOT NULL);
CREATE TABLE Toto (id INT PRIMARY KEY);
INSERT INTO Users (id, firstName, lastName) VALUES (0, 'Edouard', 'Lafortin');
INSERT INTO Users (id, firstName, lastName) VALUES (1, 'Rohan', 'Lapointe');
INSERT INTO UniqueId (maxId, tableName) VALUES (1, 'users');
