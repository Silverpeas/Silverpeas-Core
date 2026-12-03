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
package org.silverpeas.core.web.util.viewgenerator.html.window;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.space.SpaceInst;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.web.look.proxy.SpaceHomepageProxy;
import org.silverpeas.core.web.look.proxy.SpaceHomepageProxyManager;
import org.silverpeas.core.web.mvc.controller.MainSessionController;
import org.silverpeas.core.web.util.viewgenerator.html.GraphicElementFactory;
import org.silverpeas.core.web.util.viewgenerator.html.operationpanes.OperationPane;
import org.silverpeas.core.web.util.viewgenerator.html.operationpanes.OperationPaneType;
import org.silverpeas.kernel.bundle.LocalizationBundle;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.util.Locale;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@EnableSilverTestEnv(context = JEETestContext.class)
class AbstractWindowTest {
  private final GraphicElementFactory gef = mock(GraphicElementFactory.class);
  private final OperationPane pane = mock(OperationPane.class);
  private final AbstractWindow window = spy(new WindowWeb20V5());

  @BeforeEach
  void setUp() {
    var localization = mock(LocalizationBundle.class);
    when(localization.getLocale()).thenReturn(Locale.FRENCH);
    when(gef.getMultilang()).thenReturn(localization);

    var session = mock(MainSessionController.class);
    when(session.getUserId()).thenReturn("42");
    when(session.getCurrentUserDetail()).thenReturn(mock(UserDetail.class));
    when(session.getUserManageableSpaceIds()).thenReturn(new String[0]);
    when(gef.getMainSessionController()).thenReturn(session);

    window.init(gef);
    doReturn(pane).when(window).getOperationPane();
  }

  @Test
  void spaceOffersItsPermalinkToARegularUser() {
    when(pane.getType()).thenReturn(OperationPaneType.space);
    when(gef.getSpaceIdOfCurrentRequest()).thenReturn("WA12");

    window.addSpaceOrComponentOperations();

    verify(pane).addOperation("", "Copier le lien de l'espace",
        "javascript:sp.copyPermalink('\\/silverpeas\\/Space\\/WA12');", "copy-space-permalink");
    verify(pane, never()).addOperation(anyString(), anyString(), anyString(),
        eq("copy-application-permalink"));
  }

  @Test
  void applicationOffersItsPermalinkFromAnInternalPage() {
    when(pane.getType()).thenReturn(OperationPaneType.component);
    when(gef.getSpaceIdOfCurrentRequest()).thenReturn("WA12");
    when(gef.getComponentIdOfCurrentRequest()).thenReturn("kmelia42");

    window.addSpaceOrComponentOperations();

    verify(pane).addOperation("", "Copier le lien de l'application",
        "javascript:sp.copyPermalink('\\/silverpeas\\/Component\\/kmelia42');",
        "copy-application-permalink");
    verify(pane, never()).addOperation(anyString(), anyString(), anyString(),
        eq("copy-space-permalink"));
  }

  @Test
  void applicationUsedAsTheSpaceHomepageOffersBothPermalinks() {
    when(pane.getType()).thenReturn(OperationPaneType.component, OperationPaneType.space);
    when(gef.getSpaceIdOfCurrentRequest()).thenReturn("WA12");
    when(gef.getComponentIdOfCurrentRequest()).thenReturn("kmelia42");
    when(gef.isCurrentRequestFromSpaceHomepage()).thenReturn(true);

    var organization = mock(OrganizationController.class);
    var space = mock(SpaceInst.class);
    when(organization.getSpaceInstById("WA12")).thenReturn(space);
    var manager = mock(SpaceHomepageProxyManager.class);
    var proxy = mock(SpaceHomepageProxy.class);
    when(manager.getProxyOf(space)).thenReturn(proxy);
    when(proxy.getFirstPageType()).thenReturn(SpaceInst.FP_TYPE_COMPONENT_INST);
    when(proxy.getFirstPageExtraParam()).thenReturn("kmelia42");

    try (var organizations = mockStatic(OrganizationController.class);
         var managers = mockStatic(SpaceHomepageProxyManager.class)) {
      organizations.when(OrganizationController::get).thenReturn(organization);
      managers.when(SpaceHomepageProxyManager::get).thenReturn(manager);

      window.addSpaceOrComponentOperations();
    }

    verify(pane).setType(OperationPaneType.space);
    verify(pane).addOperation("", "Copier le lien de l'espace",
        "javascript:sp.copyPermalink('\\/silverpeas\\/Space\\/WA12');", "copy-space-permalink");
    verify(pane).addOperation("", "Copier le lien de l'application",
        "javascript:sp.copyPermalink('\\/silverpeas\\/Component\\/kmelia42');",
        "copy-application-permalink");
  }
}
