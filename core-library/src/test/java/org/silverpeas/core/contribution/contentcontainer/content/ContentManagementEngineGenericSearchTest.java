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
package org.silverpeas.core.contribution.contentcontainer.content;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.util.JoinStatement;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.sql.Date;
import java.time.LocalDate;
import java.time.Month;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests on the statement used to search the contents classified on the PdC: the author and
 * the dates are never written into the statement but are passed as parameters of it.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class ContentManagementEngineGenericSearchTest {

  @TestedBean
  private ContentManagementEngine engine;

  @Test
  void theAuthorAndTheDatesAreParametersOfTheSearch() {
    JoinStatement statement =
        engine.getPositionsByGenericSearch("2", "2026/01/01", "2026/12/31");
    assertThat(statement.getWhere(),
        is(" CMC.authorId = ? AND  CMC.creationDate < ?  AND  CMC.creationDate > ? "));
    assertThat(statement.getWhereParameters(), contains(2,
        Date.valueOf(LocalDate.of(2026, Month.DECEMBER, 31)),
        Date.valueOf(LocalDate.of(2026, Month.JANUARY, 1))));
  }

  @Test
  void noCriterionMeansNoParameter() {
    JoinStatement statement = engine.getPositionsByGenericSearch(null, null, "");
    assertThat(statement.getWhere(), is(emptyString()));
    assertThat(statement.getWhereParameters(), empty());
  }

  @Test
  void anAuthorThatIsNotAnIdentifierIsRejected() {
    assertThrows(IllegalArgumentException.class,
        () -> engine.getPositionsByGenericSearch("jdoe", null, null));
  }
}
