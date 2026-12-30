/*
 * Copyright (C) 2000 - 2026 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package org.silverpeas.core.test.integration.data;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a test method, or all the test methods of a class, as modifying the persistent data. The
 * data sets given by this annotation are loaded before each of these test methods, on top of the
 * common data set, with the caches cleared so that they don't serve the data the data sets have
 * changed. The state of Silverpeas is restored after each of these test methods: the database is
 * set back to the common data set and the caches are cleared. A data set can create the tables
 * a test needs out of the production schema: they are dropped after the test.
 * <p>
 * The annotation of a method takes precedence over the one of its class.
 * </p>
 *
 * @author mmoquillon
 */
@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface ModifiesData {

  /**
   * The SQL scripts of the data sets dedicated to the test, loaded in the given order. A relative
   * path is resolved against the package of the test class, an absolute one against the root of
   * the classpath.
   *
   * @return the paths of the SQL scripts to load before the test. None by default.
   */
  String[] value() default {};

  /**
   * Are all the data of the database, the reference data included, removed before loading the
   * data sets dedicated to the test? It is for the tests counting the users, the groups, the
   * spaces, ...: their data sets then bring all the data they need, in place of the common ones.
   *
   * @return true if the database is emptied before loading the data sets. False by default.
   */
  boolean emptyDatabase() default false;
}
