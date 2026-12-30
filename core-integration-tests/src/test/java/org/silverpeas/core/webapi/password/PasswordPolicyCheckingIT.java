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
package org.silverpeas.core.webapi.password;

import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.security.authentication.password.constant.PasswordRuleType;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.web.WebClient;
import org.silverpeas.core.test.integration.web.WebResourceCreationTest;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.silverpeas.core.test.integration.data.CommonDataSet.HOMER_API_TOKEN;

/**
 * Tests on the checking of a password against the password policy by the PasswordResource web
 * service.
 * @author Yohann Chastagnier
 */
@IntegrationTest
class PasswordPolicyCheckingIT implements WebResourceCreationTest {

  @RegisterExtension
  final WebClient webClient = new WebClient();

  @Test
  void checking() {
    try (Response response = post(PasswordEntity.createFrom("aA0$1234"), aResourceURI())) {
      PasswordCheckEntity passwordCheck = response.readEntity(PasswordCheckEntity.class);
      assertThat(passwordCheck, notNullValue());
      assertThat(passwordCheck.isCorrect(), is(true));
    }
  }

  @Test
  void checkingWithErrors() {
    try (Response response = post(PasswordEntity.createFrom("AA0ç123"), aResourceURI())) {
      PasswordCheckEntity passwordCheck = response.readEntity(PasswordCheckEntity.class);
      assertThat(passwordCheck, notNullValue());
      assertThat(passwordCheck.getRequiredRuleIdsInError(),
          contains(PasswordRuleType.MIN_LENGTH.name(), PasswordRuleType.SEQUENTIAL_FORBIDDEN.name(),
              PasswordRuleType.AT_LEAST_X_LOWERCASE.name(),
              PasswordRuleType.AT_LEAST_X_SPECIAL_CHAR.name()));
    }
  }

  @Disabled("The checking of a password is open to any user, even a non authenticated one")
  @Test
  @Override
  public void creationOfANewResourceByANonAuthenticatedUser() {
    // the checking of a password is public
  }

  @Disabled("The checking of a password is open to any user, even a non authenticated one")
  @Test
  @Override
  public void creationOfANewResourceWithAnUnknownToken() {
    // the checking of a password is public
  }

  @Override
  public WebClient webClient() {
    return webClient;
  }

  @Override
  public String aResourceURI() {
    return "password/policy/checking";
  }

  @Override
  public PasswordEntity aResource() {
    return PasswordEntity.createFrom("");
  }

  @Override
  public String apiToken() {
    return HOMER_API_TOKEN;
  }
}
