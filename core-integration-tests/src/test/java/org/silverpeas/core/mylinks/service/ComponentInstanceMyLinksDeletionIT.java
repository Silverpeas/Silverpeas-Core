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
package org.silverpeas.core.mylinks.service;

import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.component.ComponentInstanceDeletion;
import org.silverpeas.core.util.ServiceProvider;

import jakarta.inject.Inject;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.sameInstance;
import static org.silverpeas.core.mylinks.service.MyLinksServiceITUtil.*;

/**
 * @author Yohann Chastagnier
 */
@IntegrationTest
@ModifiesData("mylinks-deletion-dataset.sql")
class ComponentInstanceMyLinksDeletionIT {

  @Inject
  private MyLinksService linkServiceByInjection;

  private ComponentInstanceDeletion linkService;

  @BeforeEach
  void setup() {
    linkService = ServiceProvider.getService(DefaultMyLinksService.class);
    assertThat(linkService, sameInstance(linkServiceByInjection));
  }

  @Test
  void verifyingSqlTestData() throws Exception {
    // linkid | url | instanceid | userid
    assertThat("Links", getLinks(), contains(
        "1001 | /Component/kmelia4 | null | 0",
        "1003 | /Publication/19 | null | 0",
        "1004 | /Topic/10514?ComponentId=gallery89 | null | 56",
        "1006 | /Publication/106 | null | 3",
        "1007 | /Publication/97 | null | 3",
        "1021 | /Component/suggestionBox269 | null | 91",
        "1024 | /Component/suggestionBox269 | null | 91",
        "1032 | /Component/kmelia188 | null | 119",
        "1046 | /Publication/381 | null | 3",
        "1051 | /Media/9e941fd2-40d3-42b8-8a83-90586b2d87f6 | null | 3",
        "1069 | /Component/suggestionBox279 | null | 3",
        "1078 | /Topic/10784?ComponentId=kmelia4 | null | 2",
        "1079 | /Publication/26 | kmelia4 | 2"));
    // catid | userid
    assertThat("Categories", getCategoryIds(), contains(
        "1001 | 2",
        "1002 | 2",
        "1003 | 0",
        "1004 | 91",
        "1005 | 26"));
    // catid | linkid
    assertThat("LinkCategoryCouples", getLinkCategoryCouples(),contains(
        "1002 | 1078",
        "1004 | 1021",
        "1004 | 1024"));
  }

  @Test
  void dataAboutKmelia4ShouldBeDeleted() throws Exception {
    linkService.delete("kmelia4");

    // linkid | url | instanceid | userid
    assertThat("Links", getLinks(), contains(
        "1003 | /Publication/19 | null | 0",
        "1004 | /Topic/10514?ComponentId=gallery89 | null | 56",
        "1006 | /Publication/106 | null | 3",
        "1007 | /Publication/97 | null | 3",
        "1021 | /Component/suggestionBox269 | null | 91",
        "1024 | /Component/suggestionBox269 | null | 91",
        "1032 | /Component/kmelia188 | null | 119",
        "1046 | /Publication/381 | null | 3",
        "1051 | /Media/9e941fd2-40d3-42b8-8a83-90586b2d87f6 | null | 3",
        "1069 | /Component/suggestionBox279 | null | 3"));
    // catid | userid
    assertThat("Categories", getCategoryIds(), contains(
        "1001 | 2",
        "1002 | 2",
        "1003 | 0",
        "1004 | 91",
        "1005 | 26"));
    // catid | linkid
    assertThat("LinkCategoryCouples", getLinkCategoryCouples(),contains(
        "1004 | 1021",
        "1004 | 1024"));
  }

  @Test
  void nothingShouldBeDeletedOnDeletionOfUnknownComponentInstanceId() throws Exception {
    linkService.delete("kmeliaUnknown");
    verifyingSqlTestData();
  }
}