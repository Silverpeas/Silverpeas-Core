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

import jakarta.ws.rs.core.MediaType;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.security.authentication.password.constant.PasswordRuleType;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.web.Authentication;
import org.silverpeas.core.test.integration.web.WebClient;
import org.silverpeas.core.test.integration.web.WebResourceGettingTest;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.silverpeas.core.test.integration.data.CommonDataSet.HOMER_API_TOKEN;

/**
 * Tests on the getting of the password policy by the PasswordResource web service.
 * @author Yohann Chastagnier
 */
@IntegrationTest
class PasswordPolicyGettingIT implements WebResourceGettingTest {

  @RegisterExtension
  final WebClient webClient = new WebClient();

  @Test
  void getPolicyInJSON() {
    assertEntity(getAt(aResourceURI(), PasswordPolicyEntity.class));
  }

  @Test
  void getPolicyInXML() {
    assertEntity(getAt(aResourceURI(), MediaType.APPLICATION_XML_TYPE,
        Authentication.apiToken(apiToken()), PasswordPolicyEntity.class));
  }

  /**
   * The password policy is public: it is given to any user, even a non authenticated one.
   */
  @Test
  @Override
  public void gettingAResourceByANonAuthenticatedUser() {
    assertEntity(getAt(aResourceURI(), MediaType.APPLICATION_JSON_TYPE, Authentication.NONE,
        PasswordPolicyEntity.class));
  }

  @Disabled("The password policy is public")
  @Test
  @Override
  public void gettingAResourceWithAnUnknownToken() {
    // the password policy is public
  }

  private void assertEntity(PasswordPolicyEntity entity) {
    assertThat(entity, notNullValue());
    assertThat(entity.getRules().size(), is(8));
    assertThat(entity.getRules().get(PasswordRuleType.MIN_LENGTH.name()).getDescription(),
        is("au moins 8 caractères"));
    assertThat(entity.getRules().get(PasswordRuleType.AT_LEAST_X_UPPERCASE.name()).getDescription(),
        is("au moins 1 majuscule(s)"));
    assertThat(
        entity.getRules().get(PasswordRuleType.AT_LEAST_X_SPECIAL_CHAR.name()).getDescription(),
        is("au moins 1 caractère(s) spécial(aux) (%*!?$-+#&amp;=.,;)"));
    assertThat(entity.getExtraRuleMessage(), is("règles supplémentaires non vérifiables ..."));
  }

  @Override
  public WebClient webClient() {
    return webClient;
  }

  @Override
  public String aResourceURI() {
    return "password/policy";
  }

  @Override
  public String anUnexistingResourceURI() {
    return "password/policies";
  }

  @Override
  public String apiToken() {
    return HOMER_API_TOKEN;
  }
}
