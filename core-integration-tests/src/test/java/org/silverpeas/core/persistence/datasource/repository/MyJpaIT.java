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
 * "http://www.silverpeas.com/legal/licensing"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.silverpeas.core.persistence.datasource.repository;

import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

@IntegrationTest
@ModifiesData({"/org/silverpeas/core/persistence/datasource/create_table.sql",
    "my-jpa-data-set.sql"})
class MyJpaIT {

  @Inject
  private MyPersonRepository repository;

  @Test
  void findAnExistingPerson() {
    var mayBePerson = repository.findById(1L);
    assertThat(mayBePerson.isPresent(), is(true));

    var person = mayBePerson.get();
    assertThat(person.getFirstName(), is("Hugo"));
    assertThat(person.getLastName(), is("Lambert"));
  }

  @Test
  void saveANewPerson() {
    MyPerson person = new MyPerson("Emma", "Girard");
    var saved = repository.save(person);
    assertThat(saved.isPersisted(), is(true));
    assertThat(saved.getId(), is(person.getId()));
    assertThat(saved.getFirstName(), is(person.getFirstName()));
    assertThat(saved.getLastName(), is(person.getLastName()));
  }

  @Test
  void updateExistingPerson() {
    Transaction.performInOne(() -> {
      var mayBePerson = repository.findById(3L);
      assertThat(mayBePerson.isPresent(), is(true));
      var person = mayBePerson.get();
      person.setFirstName("Laurence");
      return repository.save(person);
    });

    var mayBePerson = repository.findById(3L);
    assertThat(mayBePerson.isPresent(), is(true));
    var person = mayBePerson.get();
    assertThat(person.getFirstName(), is("Laurence"));
    assertThat(person.getLastName(), is("Martin"));
  }
}
  