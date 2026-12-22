/**
 * A table out of the production schema with 100 rows, from 0 to 99.
 */
CREATE TABLE a_table (id INT8 PRIMARY KEY NOT NULL, val VARCHAR(50) NOT NULL);
INSERT INTO a_table (id, val) SELECT x, 'value_' || x FROM SYSTEM_RANGE(0, 99);
