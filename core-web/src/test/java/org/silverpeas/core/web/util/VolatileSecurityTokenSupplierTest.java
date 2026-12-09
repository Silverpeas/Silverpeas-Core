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
package org.silverpeas.core.web.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.security.authorization.ForbiddenRuntimeException;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.kernel.util.Pair;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests on the volatile security tokens: a token is valid only once, and only for the function
 * for which it was generated.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv
class VolatileSecurityTokenSupplierTest {

  private static final String WEB_PAGE_PROTECTION = "silverpeas-tkn.js";
  private static final String PASSWORD_RESET = "ChangePassword";

  private VolatileSecurityTokenSupplier tokenSupplier;

  @BeforeEach
  void createTheSupplier() {
    tokenSupplier = new VolatileSecurityTokenSupplier();
  }

  @Test
  void aTokenIsConsumedForTheFunctionForWhichItWasGenerated() {
    Pair<String, String> token = tokenSupplier.generate(PASSWORD_RESET);
    assertDoesNotThrow(
        () -> tokenSupplier.consume(PASSWORD_RESET, token.getFirst(), token.getSecond()));
  }

  @Test
  void aTokenCannotBeConsumedTwice() {
    Pair<String, String> token = tokenSupplier.generate(PASSWORD_RESET);
    tokenSupplier.consume(PASSWORD_RESET, token.getFirst(), token.getSecond());
    assertThrows(ForbiddenRuntimeException.class,
        () -> tokenSupplier.consume(PASSWORD_RESET, token.getFirst(), token.getSecond()));
  }

  @Test
  void aTokenGeneratedForAnotherFunctionIsRefused() {
    Pair<String, String> token = tokenSupplier.generate(WEB_PAGE_PROTECTION);
    assertThrows(ForbiddenRuntimeException.class,
        () -> tokenSupplier.consume(PASSWORD_RESET, token.getFirst(), token.getSecond()));
  }

  @Test
  void aTokenRefusedForAnotherFunctionIsStillValidForItsOwnFunction() {
    Pair<String, String> token = tokenSupplier.generate(WEB_PAGE_PROTECTION);
    assertThrows(ForbiddenRuntimeException.class,
        () -> tokenSupplier.consume(PASSWORD_RESET, token.getFirst(), token.getSecond()));
    assertDoesNotThrow(
        () -> tokenSupplier.consume(WEB_PAGE_PROTECTION, token.getFirst(), token.getSecond()));
  }

  @Test
  void aTokenWithAWrongValueIsRefused() {
    Pair<String, String> token = tokenSupplier.generate(PASSWORD_RESET);
    assertThrows(ForbiddenRuntimeException.class,
        () -> tokenSupplier.consume(PASSWORD_RESET, token.getFirst(), "wrong"));
  }

  @Test
  void anUnknownTokenIsRefused() {
    assertThrows(ForbiddenRuntimeException.class,
        () -> tokenSupplier.consume(PASSWORD_RESET, "unknown", "unknown"));
  }

  @Test
  void aMissingTokenIsRefused() {
    assertThrows(ForbiddenRuntimeException.class,
        () -> tokenSupplier.consume(PASSWORD_RESET, null, null));
  }
}
