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
package org.silverpeas.core.notification.user.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.notification.user.client.constant.BuiltInNotifAddress;
import org.silverpeas.core.notification.user.client.model.NotifAddressRow;
import org.silverpeas.core.notification.user.client.model.NotifAddressTable;
import org.silverpeas.core.notification.user.client.model.NotifDefaultAddressRow;
import org.silverpeas.core.notification.user.client.model.NotifDefaultAddressTable;
import org.silverpeas.core.notification.user.client.model.NotifPreferenceRow;
import org.silverpeas.core.notification.user.client.model.NotifPreferenceTable;
import org.silverpeas.core.notification.user.client.model.NotificationSchema;
import org.silverpeas.core.notification.user.server.NotificationServer;
import org.silverpeas.core.security.authorization.ForbiddenRuntimeException;
import org.silverpeas.core.test.unit.extention.FieldMocker;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * Unit tests on the checks the notification manager performs to ensure a user can act only on
 * his own notification addresses and on his own notification preferences.
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class NotificationSettingsOwnershipTest {

  private static final String OWNER_ID = "2005";
  private static final String OTHER_USER_ID = "2009";
  private static final String OWNER_ADDRESS_ID = "1";
  private static final String UNKNOWN_ADDRESS_ID = "666";
  private static final String OWNER_PREFERENCE_ID = "10";
  private static final String UNKNOWN_PREFERENCE_ID = "999";
  private static final String BUILT_IN_ADDRESS_ID =
      String.valueOf(BuiltInNotifAddress.BASIC_SILVERMAIL.getId());

  @RegisterExtension
  FieldMocker mocker = new FieldMocker();

  @TestManagedMock
  NotificationSchema schema;

  @TestManagedMock
  NotificationServer server;

  @TestedBean
  DefaultNotificationManager manager;

  private NotifAddressTable addressTable;
  private NotifDefaultAddressTable defaultAddressTable;
  private NotifPreferenceTable preferenceTable;

  @BeforeEach
  void setUpTables() throws Exception {
    SettingBundle settings =
        mocker.mockField(NotificationManagerSettings.class, SettingBundle.class, "settings");
    when(settings.getString("notif.defaultChannels", "")).thenReturn("");

    addressTable = mock(NotifAddressTable.class);
    defaultAddressTable = mock(NotifDefaultAddressTable.class);
    preferenceTable = mock(NotifPreferenceTable.class);
    when(schema.notifAddress()).thenReturn(addressTable);
    when(schema.notifDefaultAddress()).thenReturn(defaultAddressTable);
    when(schema.notifPreference()).thenReturn(preferenceTable);

    when(addressTable.getNotifAddress(Integer.parseInt(OWNER_ADDRESS_ID))).thenReturn(
        new NotifAddressRow(Integer.parseInt(OWNER_ADDRESS_ID), OWNER_ID, "office", 1,
            "owner@example.invalid", null, 0));
    when(defaultAddressTable.getAllByUserId(anyInt())).thenReturn(new NotifDefaultAddressRow[0]);
    when(preferenceTable.getNotifPreference(Integer.parseInt(OWNER_PREFERENCE_ID))).thenReturn(
        new NotifPreferenceRow(Integer.parseInt(OWNER_PREFERENCE_ID),
            Integer.parseInt(OWNER_ADDRESS_ID), 1, Integer.parseInt(OWNER_ID), 0));
  }

  @Test
  @DisplayName("A user cannot delete the notification address of another user")
  void deleteOfAnotherUserAddressIsForbidden() throws Exception {
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.deleteNotifAddress(OWNER_ADDRESS_ID, OTHER_USER_ID));
    verify(addressTable, never()).deleteAndPropagate(anyInt(), anyInt());
  }

  @Test
  @DisplayName("Neither an unknown address nor a built-in one can be deleted")
  void deleteOfUnknownOrBuiltInAddressIsForbidden() throws Exception {
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.deleteNotifAddress(UNKNOWN_ADDRESS_ID, OWNER_ID));
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.deleteNotifAddress(BUILT_IN_ADDRESS_ID, OWNER_ID));
    verify(addressTable, never()).deleteAndPropagate(anyInt(), anyInt());
  }

  @Test
  @DisplayName("A user can delete his own notification address")
  void deleteOfOwnAddressIsDone() throws Exception {
    manager.deleteNotifAddress(OWNER_ADDRESS_ID, OWNER_ID);
    verify(addressTable).deleteAndPropagate(eq(Integer.parseInt(OWNER_ADDRESS_ID)), anyInt());
  }

  @Test
  @DisplayName("A user cannot overwrite the notification address of another user")
  void updateOfAnotherUserAddressIsForbidden() throws Exception {
    NotificationAddress address = anAddress(OWNER_ADDRESS_ID, OTHER_USER_ID);
    assertThrows(ForbiddenRuntimeException.class, () -> manager.saveNotifAddress(address));
    verify(addressTable, never()).save(any());
  }

  @Test
  @DisplayName("A user can update his own notification address and create a new one")
  void updateOfOwnAddressAndCreationAreDone() throws Exception {
    manager.saveNotifAddress(anAddress(OWNER_ADDRESS_ID, OWNER_ID));
    manager.saveNotifAddress(anAddress("-1", OTHER_USER_ID));
    verify(addressTable, times(2)).save(any());
  }

  @Test
  @DisplayName("A user cannot set as default the notification address of another user")
  void defaultOnAnotherUserAddressIsForbidden() throws Exception {
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.setDefaultAddress(OWNER_ADDRESS_ID, OTHER_USER_ID));
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.addDefaultAddress(OWNER_ADDRESS_ID, OTHER_USER_ID));
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.setDefaultAddress(UNKNOWN_ADDRESS_ID, OTHER_USER_ID));
    verify(defaultAddressTable, never()).create(any());
    verify(defaultAddressTable, never()).update(any());
  }

  @Test
  @DisplayName("A user can set as default a built-in address or his own address")
  void defaultOnBuiltInOrOwnAddressIsDone() throws Exception {
    manager.setDefaultAddress(BUILT_IN_ADDRESS_ID, OTHER_USER_ID);
    manager.setDefaultAddress(OWNER_ADDRESS_ID, OWNER_ID);
    manager.addDefaultAddress(BUILT_IN_ADDRESS_ID, OTHER_USER_ID);
    manager.addDefaultAddress(OWNER_ADDRESS_ID, OWNER_ID);
    verify(defaultAddressTable, times(4)).create(any());
  }

  @Test
  @DisplayName("A user cannot send a test message to the notification address of another user")
  void testOfAnotherUserAddressIsForbidden() throws Exception {
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.testNotifAddress(OWNER_ADDRESS_ID, OTHER_USER_ID));
    verify(server, never()).addNotification(any());
  }

  @Test
  @DisplayName("A user cannot direct his notification rules to the address of another user")
  void preferenceOnAnotherUserAddressIsForbidden() throws Exception {
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.savePreferences(OTHER_USER_ID, 1, -1, OWNER_ADDRESS_ID));
    verify(preferenceTable, never()).save(any());
  }

  @Test
  @DisplayName("A user can direct his notification rules to a built-in address or his own address")
  void preferenceOnBuiltInOrOwnAddressIsDone() throws Exception {
    manager.savePreferences(OTHER_USER_ID, 1, -1, BUILT_IN_ADDRESS_ID);
    manager.savePreferences(OWNER_ID, 1, -1, OWNER_ADDRESS_ID);
    verify(preferenceTable, times(2)).save(any());
    assertDoesNotThrow(() -> manager.savePreferences(OTHER_USER_ID, 1, -1,
        String.valueOf(BuiltInNotifAddress.DEFAULT.getId())));
  }

  @Test
  @DisplayName("A user can neither read nor delete the notification rule of another user")
  void accessToAnotherUserPreferenceIsForbidden() throws Exception {
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.deletePreference(OWNER_PREFERENCE_ID, OTHER_USER_ID));
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.deletePreference(UNKNOWN_PREFERENCE_ID, OWNER_ID));
    assertThrows(ForbiddenRuntimeException.class,
        () -> manager.getNotifPreference(OWNER_PREFERENCE_ID, OTHER_USER_ID));
    verify(preferenceTable, never()).delete(anyInt());
  }

  @Test
  @DisplayName("A user can delete his own notification rule")
  void deleteOfOwnPreferenceIsDone() throws Exception {
    manager.deletePreference(OWNER_PREFERENCE_ID, OWNER_ID);
    verify(preferenceTable).delete(Integer.parseInt(OWNER_PREFERENCE_ID));
  }

  private static NotificationAddress anAddress(final String id, final String userId) {
    return new NotificationAddress()
        .setId(id)
        .setUserId(userId)
        .setName("pwned")
        .setChannelId("1")
        .setAddress("attacker@example.invalid");
  }
}
