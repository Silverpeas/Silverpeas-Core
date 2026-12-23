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
package org.silverpeas.core.contribution.template.publication;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.component.ComponentInstanceDeletion;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * @author Yohann Chastagnier
 */
@IntegrationTest
@ModifiesData("test-publicationTemplate-componentInstanceDeletion.sql")
class ComponentInstancePublicationTemplateDeletionIT {

  private ComponentInstanceDeletion manager;

  @BeforeEach
  void setup() {
    manager = ServiceProvider.getService(PublicationTemplateManager.class);
    assertThat(manager, sameInstance(PublicationTemplateManager.getInstance()));
  }

  @Test
  void verifyingSqlTestData() throws Exception {
    assertThat("Templates", getTemplates(), contains(
        "1 - demandeCongesSimple8:folder - null",
        "5 - demandeCongesSimple8:form:acceptation - null",
        "6 - demandeCongesSimple8:form:refus - null",
        "9 - classifieds18:classifieds - classifieds.xml",
        "14 - gallery65:classifieds - classifieds.xml",
        "15 - gallery65:model1 - model1.xml"));
    assertThat("Records", getRecords(), is(63L));
    assertThat("TemplateFields", getTemplateFields(), is(11L));
    assertThat("TextField", getTextFields(), is(240L));
  }

  @Test
  void nothingShouldBeDeleted() throws Exception {
    manager.delete("demandeCongesSimple26");
    verifyingSqlTestData();
  }

  @Test
  void allDataAboutDemandeCongesSimple8ShouldBeDeleted() throws Exception {
    manager.delete("demandeCongesSimple8");

    assertThat("Templates", getTemplates(), contains(
        "9 - classifieds18:classifieds - classifieds.xml",
        "14 - gallery65:classifieds - classifieds.xml",
        "15 - gallery65:model1 - model1.xml"));
    assertThat("Records", getRecords(), is(61L));
    assertThat("TemplateFields", getTemplateFields(), is(0L));
    assertThat("TextField", getTextFields(), is(230L));
  }

  @Test
  void allDataAboutClassifieds18ShouldBeDeleted() throws Exception {
    manager.delete("classifieds18");

    assertThat("Templates", getTemplates(), contains(
        "1 - demandeCongesSimple8:folder - null",
        "5 - demandeCongesSimple8:form:acceptation - null",
        "6 - demandeCongesSimple8:form:refus - null",
        "14 - gallery65:classifieds - classifieds.xml",
        "15 - gallery65:model1 - model1.xml"));
    assertThat("Records", getRecords(), is(56L));
    assertThat("TemplateFields", getTemplateFields(), is(11L));
    assertThat("TextField", getTextFields(), is(226L));
  }

  @Test
  void allDataAboutGallery65ShouldBeDeleted() throws Exception {
    manager.delete("gallery65");

    assertThat("Templates", getTemplates(), contains(
        "1 - demandeCongesSimple8:folder - null",
        "5 - demandeCongesSimple8:form:acceptation - null",
        "6 - demandeCongesSimple8:form:refus - null",
        "9 - classifieds18:classifieds - classifieds.xml"));
    assertThat("Records", getRecords(), is(9L));
    assertThat("TemplateFields", getTemplateFields(), is(11L));
    assertThat("TextField", getTextFields(), is(24L));
  }

  private List<String> getTemplates() throws Exception {
    return JdbcSqlQuery
        .select("templateid,externalid,templatename from sb_formtemplate_template")
        .addSqlPart("order by templateid")
        .execute(row -> row.getInt(1) + " - " + row.getString(2) + " - " + row.getString(3));
  }

  private long getRecords() throws Exception {
    return JdbcSqlQuery.countAll().from("sb_formtemplate_record").execute();
  }

  private long getTemplateFields() throws Exception {
    return JdbcSqlQuery.countAll().from("sb_formtemplate_templatefield").execute();
  }

  private long getTextFields() throws Exception {
    return JdbcSqlQuery.countAll().from("sb_formtemplate_textfield").execute();
  }
}