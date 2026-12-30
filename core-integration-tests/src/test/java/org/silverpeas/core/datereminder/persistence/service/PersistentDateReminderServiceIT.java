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
package org.silverpeas.core.datereminder.persistence.service;

import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.datereminder.exception.DateReminderValidationException;
import org.silverpeas.core.datereminder.persistence.DateReminderDetail;
import org.silverpeas.core.datereminder.persistence.MyEntityReference;
import org.silverpeas.core.datereminder.persistence.MyUnknownEntityReference;
import org.silverpeas.core.datereminder.persistence.PersistentResourceDateReminder;
import org.silverpeas.core.persistence.EntityReference;
import org.silverpeas.core.persistence.datasource.OperationContext;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.util.Date;
import java.util.Objects;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * @author Cécile Bonin
 */
@IntegrationTest
@ModifiesData("dateReminder_dataset.sql")
class PersistentDateReminderServiceIT {

  private final EntityReference<String> dummyRef = new MyEntityReference("dummy");
  private final EntityReference<String> existingRef = new MyEntityReference("38");
  private final EntityReference<String> newRef = new MyEntityReference("26");

  @Inject
  private PersistentDateReminderService dateReminderService;

  @BeforeEach
  void setUpTestContext() {
    OperationContext.fromUser("0");
  }

  @Test
  void testGetNullDateReminder() {
    assertThrows(NullPointerException.class, () -> {

      // Testing getting a null resource
      dateReminderService.get(null);
    });
  }

  @Test
  void testGetDummyDateReminder() {

    // Testing from a dummy key (doesn't exist in database)
    PersistentResourceDateReminder dateReminder = dateReminderService.get(dummyRef);
    assertThat(dateReminder, notNullValue());
    assertThat(dateReminder.exists(), is(false));
    assertThat(dateReminder.notExists(), is(true));
    assertThat(dateReminder.getResource(MyEntityReference.class), nullValue());
  }

  @Test
  void testGetExistingDateReminder() {

    // Testing from an existing key
    PersistentResourceDateReminder dateReminder = dateReminderService.get(existingRef);
    final Date currentDate = new Date();
    assertThat(dateReminder, notNullValue());
    assertThat(dateReminder.exists(), is(true));
    assertThat(dateReminder.notExists(), is(false));
    assertThat(dateReminder.getResource(MyEntityReference.class), is(existingRef));
    assertThat(dateReminder.getResource(MyUnknownEntityReference.class), nullValue());
    assertThat(dateReminder.getDateReminder(), notNullValue());
    assertThat(dateReminder.getDateReminder().getDateReminder().getTime(), lessThan(currentDate.getTime()));
    assertThat(dateReminder.getDateReminder().getMessage(), is("Modifier le contenu de la publication"));

  }

  @Test
  void testCreateFromNewKey() throws Exception {
    createNewDateReminder();
  }

  /**
   * Centralization create new Date Reminder
   */
  private DateReminderDetail createNewDateReminderDetail() {
    final Date currentDate = new Date();
    return new DateReminderDetail(currentDate, "Rappel", DateReminderDetail.REMINDER_NOT_PROCESSED,
        "0", "0");
  }

  /**
   * Centralization test
   */
  private void createNewDateReminder() throws Exception {

    // Verifying dateReminder before set
    PersistentResourceDateReminder dateReminder = dateReminderService.get(newRef);
    assertThat(dateReminder, notNullValue());
    assertThat(dateReminder.exists(), is(false));
    assertThat(dateReminder.notExists(), is(true));
    assertThat(dateReminder.getResource(MyEntityReference.class), nullValue());

    // create
    DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
    dateReminderService.create(newRef, dateReminderDetail);

    // Verifying dateReminder after initializing
    dateReminder = dateReminderService.get(newRef);
    assertThat(dateReminder, notNullValue());
    assertThat(dateReminder.exists(), is(true));
    assertThat(dateReminder.notExists(), is(false));
    assertThat(dateReminder.getResource(MyEntityReference.class), is(newRef));
    assertThat(dateReminder.getResource(MyUnknownEntityReference.class), nullValue());
    assertThat(dateReminder.getDateReminder(), notNullValue());
    assertThat(dateReminder.getDateReminder().getDateReminder().getTime(), greaterThanOrEqualTo(
        dateReminderDetail.getDateReminder().getTime()));
    assertThat(dateReminder.getDateReminder().getMessage(), is("Rappel"));
  }

  @Test
  void testCreateNullNull() {
    assertThrows(DateReminderValidationException.class, () -> {
      dateReminderService.create(null, null);
    });
  }

  @Test
  void testCreateNullResource() {
    assertThrows(DateReminderValidationException.class, () -> {
      DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
      dateReminderService.create(null, dateReminderDetail);
    });
  }

  @Test
  void testCreateNullDateReminder() {
    assertThrows(DateReminderValidationException.class, () -> {
      dateReminderService.create(newRef, null);
    });
  }

  @Test
  void testCreateNotValidResourceAndDateReminder() {
    assertThrows(DateReminderValidationException.class, () -> {
      DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
      dateReminderDetail.setDateReminder(null);
      dateReminderService.create(new MyEntityReference(null), dateReminderDetail);
    });
  }

  @Test
  void testCreateNotValidResource() {
    assertThrows(DateReminderValidationException.class, () -> {
      DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
      dateReminderService.create(new MyEntityReference(null), dateReminderDetail);
    });
  }

  @Test
  void testCreateNotValidDateReminder() {
    assertThrows(DateReminderValidationException.class, () -> {
      DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
      dateReminderDetail.setDateReminder(null);
      dateReminderService.create(newRef, dateReminderDetail);
    });
  }

  @Test
  void testSetNullNull() {
    assertThrows(NullPointerException.class, () -> dateReminderService.set(null, null));
  }

  @Test
  void testSetNullResource() {
    assertThrows(NullPointerException.class, () -> {
      DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
      dateReminderService.set(null, dateReminderDetail);
    });
  }

  @Test
  void testSetNullDateReminder() {
    assertThrows(DateReminderValidationException.class, () -> {
      dateReminderService.set(newRef, null);
    });
  }

  @Test
  void testSetNotValidResourceAndDateReminder() {
    assertThrows(DateReminderValidationException.class, () -> {
      DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
      dateReminderDetail.setDateReminder(null);
      dateReminderService.set(new MyEntityReference(null), dateReminderDetail);
    });
  }

  @Test
  void testSetNotValidResource() {
    assertThrows(DateReminderValidationException.class, () -> {
      DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
      dateReminderService.set(new MyEntityReference(null), dateReminderDetail);
    });
  }

  @Test
  void testSetNotValidDateReminder() {
    assertThrows(DateReminderValidationException.class, () -> {
      DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
      dateReminderDetail.setDateReminder(null);
      dateReminderService.set(newRef, dateReminderDetail);
    });
  }

  @Test
  void testSetFromExistingKey() throws Exception {

    // Verifying DateReminder before updating
    final Date currentDate = new Date();
    PersistentResourceDateReminder dateReminder = dateReminderService.get(existingRef);
    assertThat(dateReminder, notNullValue());
    assertThat(dateReminder.exists(), is(true));
    assertThat(dateReminder.notExists(), is(false));
    assertThat(dateReminder.getResource(MyEntityReference.class), is(existingRef));
    assertThat(dateReminder.getResource(MyUnknownEntityReference.class), nullValue());
    assertThat(Objects.requireNonNull(dateReminder.getResource(MyEntityReference.class)).getId(),
        is("38"));
    assertThat(Objects.requireNonNull(dateReminder.getResource(MyEntityReference.class)).getType(),
        is("STRING"));
    assertThat(dateReminder.getDateReminder(), notNullValue());
    assertThat(dateReminder.getDateReminder().getDateReminder().getTime(), lessThan(
        currentDate.getTime()));
    assertThat(dateReminder.getDateReminder().getMessage(), is("Modifier le contenu de la publication"));

    // Update
    DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
    PersistentResourceDateReminder updatedDateReminder = dateReminderService.set(
        dateReminder.getResource(MyEntityReference.class), dateReminderDetail);

    // Verifying dateReminder after set
    assertThat(updatedDateReminder, notNullValue());
    assertThat(updatedDateReminder.exists(), is(true));
    assertThat(updatedDateReminder.notExists(), is(false));
    assertThat(updatedDateReminder.getResource(MyEntityReference.class), is(existingRef));
    assertThat(updatedDateReminder.getResource(MyUnknownEntityReference.class), nullValue());
    assertThat(updatedDateReminder.getDateReminder(), notNullValue());
    assertThat(updatedDateReminder.getDateReminder().getDateReminder().getTime(),
        is(dateReminderDetail.getDateReminder().getTime()));
    assertThat(updatedDateReminder.getDateReminder().getMessage(), is(
        "Rappel"));
  }

  @Test
  void testSetProcessStatus() throws Exception {

    // Verifying DateReminder before updating
    final Date currentDate = new Date();
    PersistentResourceDateReminder dateReminder = dateReminderService.get(existingRef);
    assertThat(dateReminder, notNullValue());
    assertThat(dateReminder.exists(), is(true));
    assertThat(dateReminder.notExists(), is(false));
    assertThat(dateReminder.getResource(MyEntityReference.class), is(existingRef));
    assertThat(dateReminder.getResource(MyUnknownEntityReference.class), nullValue());
    assertThat(Objects.requireNonNull(dateReminder.getResource(MyEntityReference.class)).getId(),
        is("38"));
    assertThat(Objects.requireNonNull(dateReminder.getResource(MyEntityReference.class)).getType(),
        is("STRING"));
    assertThat(dateReminder.getDateReminder(), notNullValue());
    assertThat(dateReminder.getDateReminder().getDateReminder().getTime(),
        lessThan(currentDate.getTime()));
    assertThat(dateReminder.getDateReminder().getMessage(),
        is("Modifier le contenu de la publication"));
    assertThat(Integer.toString(dateReminder.getDateReminder().getProcessStatus()), is("0"));

    // Update
    DateReminderDetail dateReminderDetail = createNewDateReminderDetail();
    dateReminderDetail.setProcessStatus(DateReminderDetail.REMINDER_PROCESSED);
    PersistentResourceDateReminder updatedDateReminder = dateReminderService
        .set(dateReminder.getResource(MyEntityReference.class), dateReminderDetail);

    // Verifying dateReminder after set
    assertThat(updatedDateReminder, notNullValue());
    assertThat(updatedDateReminder.exists(), is(true));
    assertThat(updatedDateReminder.notExists(), is(false));
    assertThat(updatedDateReminder.getResource(MyEntityReference.class), is(existingRef));
    assertThat(updatedDateReminder.getResource(MyUnknownEntityReference.class), nullValue());
    assertThat(updatedDateReminder.getDateReminder(), notNullValue());
    assertThat(updatedDateReminder.getDateReminder().getDateReminder().getTime(),
        is(dateReminderDetail.getDateReminder().getTime()));
    assertThat(updatedDateReminder.getDateReminder().getMessage(), is("Rappel"));
    assertThat(Integer.toString(updatedDateReminder.getDateReminder().getProcessStatus()), is("1"));

  }

  @Test
  void testRemoveFromExistingKey() {

    // Verifying DateReminder before updating
    final Date currentDate = new Date();
    PersistentResourceDateReminder dateReminder = dateReminderService.get(existingRef);
    assertThat(dateReminder, notNullValue());
    assertThat(dateReminder.exists(), is(true));
    assertThat(dateReminder.notExists(), is(false));
    assertThat(dateReminder.getResource(MyEntityReference.class), is(existingRef));
    assertThat(dateReminder.getResource(MyUnknownEntityReference.class), nullValue());
    assertThat(Objects.requireNonNull(dateReminder.getResource(MyEntityReference.class)).getId(),
        is("38"));
    assertThat(Objects.requireNonNull(dateReminder.getResource(MyEntityReference.class)).getType(),
        is("STRING"));
    assertThat(dateReminder.getDateReminder(), notNullValue());
    assertThat(dateReminder.getDateReminder().getDateReminder().getTime(), lessThan(
        currentDate.getTime()));
    assertThat(dateReminder.getDateReminder().getMessage(), is("Modifier le contenu de la publication"));

    //Remove
    dateReminderService.remove(existingRef);

    //Verifying dateReminder after remove
    PersistentResourceDateReminder removedDateReminder = dateReminderService.get(existingRef);
    assertThat(removedDateReminder, notNullValue());
    assertThat(removedDateReminder.exists(), is(false));
    assertThat(removedDateReminder.notExists(), is(true));
  }
}