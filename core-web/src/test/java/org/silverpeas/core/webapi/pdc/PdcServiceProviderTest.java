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
package org.silverpeas.core.webapi.pdc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.contribution.contentcontainer.content.ContentManagementEngine;
import org.silverpeas.core.pdc.pdc.model.ClassifyPosition;
import org.silverpeas.core.pdc.pdc.model.ClassifyValue;
import org.silverpeas.core.pdc.pdc.service.PdcClassificationService;
import org.silverpeas.core.pdc.pdc.service.PdcManager;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the changes of the positions of a content on the PdC: only the positions of the
 * content can be changed through it.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class PdcServiceProviderTest {

  private static final String COMPONENT_ID = "toolbox15";
  private static final String CONTENT_ID = "17";
  private static final int SILVER_CONTENT_ID = 20;
  private static final int POSITION_OF_THE_CONTENT = 6;
  private static final int POSITION_OF_ANOTHER_CONTENT = 8;

  @TestManagedMock
  private PdcManager pdcManager;
  @TestManagedMock
  private ContentManagementEngine contentManagementEngine;
  @TestManagedMock
  private PdcClassificationService classificationService;
  @TestManagedMock
  private OrganizationController organizationController;
  @TestedBean
  private PdcServiceProvider provider;

  @BeforeEach
  void setUpTheClassificationOfTheContent() throws Exception {
    when(contentManagementEngine.getSilverContentId(CONTENT_ID, COMPONENT_ID))
        .thenReturn(SILVER_CONTENT_ID);
    List<ClassifyPosition> positions = new ArrayList<>();
    positions.add(new ClassifyPosition(POSITION_OF_THE_CONTENT, new ArrayList<>()));
    when(pdcManager.getPositions(SILVER_CONTENT_ID, COMPONENT_ID)).thenReturn(positions);
    when(pdcManager.getUsedAxisToClassify(COMPONENT_ID, -1)).thenReturn(new ArrayList<>());
  }

  @Test
  void aPositionOfTheContentIsDeleted() throws Exception {
    provider.deletePosition(POSITION_OF_THE_CONTENT, CONTENT_ID, COMPONENT_ID);
    verify(pdcManager).deletePosition(POSITION_OF_THE_CONTENT, COMPONENT_ID);
  }

  @Test
  void aPositionOfAnotherContentIsNotDeleted() throws Exception {
    provider.deletePosition(POSITION_OF_ANOTHER_CONTENT, CONTENT_ID, COMPONENT_ID);
    verify(pdcManager, never()).deletePosition(anyInt(), anyString());
  }

  @Test
  void aPositionOfTheContentIsUpdated() throws Exception {
    ClassifyPosition position = aPositionOfId(POSITION_OF_THE_CONTENT);
    provider.updatePosition(position, CONTENT_ID, COMPONENT_ID);
    verify(pdcManager).updatePosition(position, COMPONENT_ID, SILVER_CONTENT_ID);
  }

  @Test
  void aPositionOfAnotherContentIsNotUpdated() throws Exception {
    ClassifyPosition position = aPositionOfId(POSITION_OF_ANOTHER_CONTENT);
    assertThrows(PdcPositionNotFoundException.class,
        () -> provider.updatePosition(position, CONTENT_ID, COMPONENT_ID));
    verify(pdcManager, never()).updatePosition(any(ClassifyPosition.class), anyString(), anyInt());
  }

  private static ClassifyPosition aPositionOfId(final int positionId) {
    List<ClassifyValue> values = new ArrayList<>();
    ClassifyValue value = new ClassifyValue(1, "/0/2/");
    values.add(value);
    return new ClassifyPosition(positionId, values);
  }
}
