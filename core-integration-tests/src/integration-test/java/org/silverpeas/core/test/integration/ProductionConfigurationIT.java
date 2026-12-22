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

package org.silverpeas.core.test.integration;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.template.SilverpeasTemplate;
import org.silverpeas.core.template.SilverpeasTemplates;
import org.silverpeas.kernel.bundle.ResourceLocator;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests on the access to the production configuration of Silverpeas: the settings,
 * the localization bundles and the templates provided by Silverpeas Core are used when the tests
 * don't provide their own.
 *
 * @author mmoquillon
 */
@IntegrationTest
class ProductionConfigurationIT {

  @Test
  void aLocalizationBundleProvidedOnlyByTheProductionIsFound() {
    String subject = ResourceLocator
        .getLocalizationBundle("org.silverpeas.social.multilang.socialNetworkBundle", "en")
        .getString("myProfile.twoFactor.keyReset.subject");
    assertThat(subject, is("Two-factor authentication disabled"));
  }

  @Test
  void aSettingBundleOfTheTestsReplacesTheProductionOne() {
    String ports = ResourceLocator.getSettingBundle("org.silverpeas.converter.openoffice")
        .getString("openoffice.port");
    assertThat(ports, is("8100,8110,8111"));
  }

  @Test
  void aTemplateProvidedOnlyByTheProductionIsUsed() {
    SilverpeasTemplate template = SilverpeasTemplates.createSilverpeasTemplateOnCore(
        "notification/user");
    template.setAttribute("message", "Hello");
    assertThat(template.applyFileTemplate("simple_en"), is("Hello"));
  }

  @Test
  void aTemplateOfTheTestsReplacesTheProductionOne() {
    SilverpeasTemplate template = SilverpeasTemplates.createSilverpeasTemplateOnCore("password");
    assertThat(template.applyFileTemplate("extraRules_fr").trim(),
        is("règles supplémentaires non vérifiables ..."));
  }
}
