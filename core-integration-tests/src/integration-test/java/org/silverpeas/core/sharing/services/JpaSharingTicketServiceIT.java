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
package org.silverpeas.core.sharing.services;

import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.backgroundprocess.BackgroundProcessTask;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.sharing.model.DownloadDetail;
import org.silverpeas.core.sharing.model.NodeTicket;
import org.silverpeas.core.sharing.model.PublicationTicket;
import org.silverpeas.core.sharing.model.SimpleFileTicket;
import org.silverpeas.core.sharing.model.Ticket;
import org.silverpeas.core.sharing.model.VersionFileTicket;
import org.silverpeas.core.thread.task.RequestTaskManager;
import org.silverpeas.core.util.CollectionUtil;

import jakarta.inject.Inject;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static java.util.Collections.emptyList;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * @author ehugonnet
 */
@IntegrationTest
@ModifiesData("sharing-dataset.sql")
class JpaSharingTicketServiceIT {

  @Inject
  private SharingTicketService service;

  @Inject
  private RequestTaskManager requestTaskManager;

  private static UserDetail creator;


  @BeforeEach
  void generalSetUp() {
    creator = new UserDetail();
    creator.setId("0");
  }

  @AfterEach
  void clean() {
    await().pollInterval(1, TimeUnit.SECONDS)
        .until(() -> requestTaskManager.isTaskNotRunning(BackgroundProcessTask.class));
  }

  /**
   * Test of getTicketsByUser method, of class JpaSharingTicketService.
   */
  @Test
  void getTicketsByUser() {
    String userId = "0";
    List<Ticket> result = service.getTicketsByUser(userId, null, null);
    assertThat(result, is(notNullValue()));
    assertThat(result, hasSize(4));
    userId = "3";
    result = service.getTicketsByUser(userId, null, null);
    assertThat(result, is(notNullValue()));
    assertThat(result, hasSize(1));
    userId = "5";
    result = service.getTicketsByUser(userId, null, null);
    assertThat(result, is(notNullValue()));
    assertThat(result, hasSize(0));
  }

  /**
   * Test of deleteTicketsByFile method, of class JpaSharingTicketService.
   */
  @Test
  void deleteTicketsForSharedObject() {
    String key = "965e985d-c711-47b3-a467-62779505965e";
    Ticket expResult = SimpleFileTicket.builder()
          .setToken(key)
          .setSharedObjectId(5)
          .setComponentId("kmelia2")
          .setCreatorId(creator.getId())
          .setCreationDate(new Date(1330972778622L))
          .setEndDate(new Date(1330988399000L))
          .setNbAccessMax(-1)
          .build();
    expResult.setNbAccess(1);
    Ticket result = service.getTicket(key);
    assertThat(result, is(expResult));
    assertThat(service.getTicketDownloads(result, null, null), hasSize(1));
    service.deleteTicketsForSharedObject(5L, "Attachment");
    result = service.getTicket(key);
    assertThat(result, is(nullValue()));
    result = service.getTicket("9da7a83a-9c05-4692-8e46-a9c1234a9da7");
    assertThat(result, is(nullValue()));
    result = service.getTicket("2da7a83a-9c05-4692-8e46-a9c1234a9da7");
    assertThat(result, is(notNullValue()));
  }

  /**
   * Test of getTicket method, of class JpaSharingTicketService.
   */
  @Test
  void getTicket() {
    Pair<Ticket, List<DownloadDetail>> expResult = createExpectedTicketWithOneDownload();
    Ticket result = service.getTicket(expResult.getLeft().getToken());
    assertEquals(result, expResult);
  }

  @Test
  void getAPublicationTicket() {
    assertThat(service.getTicket("965e985d-c711-47b3-a467-6277950123456"),
        instanceOf(PublicationTicket.class));
  }

  @Test
  void getAVersionedFileTicket() {
    assertThat(service.getTicket("965e985d-c711-47b3-a467-6277950654321"),
        instanceOf(VersionFileTicket.class));
  }

  @Test
  void getANodeTicket() {
    assertThat(service.getTicket("2da7a83a-9c05-4692-8e46-a9c1234a9da7"),
        instanceOf(NodeTicket.class));
  }

  /**
   * Test of createTicket method, of class JpaSharingTicketService.
   */
  @Test
  void createTicket() {
    Ticket ticket = SimpleFileTicket.builder()
          .setSharedObjectId(5)
          .setComponentId("kmelia2")
          .setCreatorId(creator.getId())
          .setCreationDate(new Date(1330972778622L))
          .setEndDate(new Date(1330988399000L))
          .setNbAccessMax(-1)
          .build();
    String key = service.createTicket(ticket);
    assertThat(key, is(notNullValue()));
    ticket.setToken(key);
    Ticket result = service.getTicket(key);
    assertEquals(result, Pair.of(ticket, emptyList()));
  }

  /**
   * Test of addDownload method, of class JpaSharingTicketService.
   */
  @Test
  void addDownload() {
    Pair<Ticket, List<DownloadDetail>> expResult = createExpectedTicketWithOneDownload();
    Ticket result = service.getTicket(expResult.getLeft().getToken());
    assertEquals(result, expResult);
    Date now = new Date();
    DownloadDetail download = new DownloadDetail(result, now, "192.168.0.1");
    service.addDownload(download);
    expResult.getRight().add(download);
    expResult.getLeft().addDownload();
    result = service.getTicket(expResult.getLeft().getToken());
    assertEquals(result, expResult);
  }

  /**
   * Test of updateTicket method, of class JpaSharingTicketService.
   */
  @Test
  void updateTicket() {
    String key = "965e985d-c711-47b3-a467-62779505965e";
    final Ticket result = Transaction.performInOne(() -> {
      Ticket expResult = SimpleFileTicket.builder()
          .setToken(key)
          .setSharedObjectId(5)
          .setComponentId("kmelia2")
          .setCreatorId(creator.getId())
          .setCreationDate(new Date(1330972778622L))
          .setEndDate(new Date(1330988399000L))
          .setNbAccessMax(-1)
          .build();
      expResult.setNbAccess(1);
      Ticket ticketToUpdate = service.getTicket(key);
      assertThat(ticketToUpdate, is(expResult));
      ticketToUpdate.setNbAccess(5);
      ticketToUpdate.setEndDate(null);
      ticketToUpdate.setUpdateDate(new Date());
      ticketToUpdate.setLastModifier(creator);
      ticketToUpdate.setNbAccessMax(10);
      service.updateTicket(ticketToUpdate);
      return ticketToUpdate;
    });
    Ticket expResult = service.getTicket(key);
    List<DownloadDetail> expResultDownloads = service.getTicketDownloads(expResult, null, null);
    assertEquals(result, Pair.of(expResult, expResultDownloads));
  }

  /**
   * Test of deleteTicket method, of class JpaSharingTicketService.
   */
  @Test
  void deleteTicket() {
    Transaction.performInOne(() -> {
      String key = "965e985d-c711-47b3-a467-62779505965e";
      Ticket expResult = SimpleFileTicket.builder()
          .setToken(key)
          .setSharedObjectId(5)
          .setComponentId("kmelia2")
          .setCreatorId(creator.getId())
          .setCreationDate(new Date(1330972778622L))
          .setEndDate(new Date(1330988399000L))
          .setNbAccessMax(-1)
          .build();
      expResult.setNbAccess(1);
      Ticket result = service.getTicket(key);
      assertThat(result, is(expResult));
      service.deleteTicket(key);
      result = service.getTicket(key);
      assertThat(result, is(nullValue()));
      return null;
    });
  }

  private Pair<Ticket, List<DownloadDetail>> createExpectedTicketWithOneDownload() {
    String key = "965e985d-c711-47b3-a467-62779505965e";
    Ticket existingTicket =
        SimpleFileTicket.builder()
        .setToken(key)
        .setSharedObjectId(5)
        .setComponentId("kmelia2")
        .setCreatorId(creator.getId())
        .setCreationDate(new Date(1330971989028L))
        .setNbAccessMax(-1)
        .build();
    existingTicket.setNbAccess(1);
    DownloadDetail downloadDetail =
        new DownloadDetail(existingTicket, new Date(1330972518889L), "127.0.0.1");
    downloadDetail.setId(1000L);
    return Pair.of(existingTicket, CollectionUtil.asList(downloadDetail));
  }

  private void assertEquals(Ticket ticket, Pair<Ticket, List<DownloadDetail>> expectedTicketDownload) {
    Ticket expected = expectedTicketDownload.getLeft();
    List<DownloadDetail> expectedDownloads = expectedTicketDownload.getRight();
    List<DownloadDetail> ticketDownloads = service.getTicketDownloads(ticket, null, null);
    try {
      assertThat(ticket, not(sameInstance(expected)));
      assertThat(ticket, is(expected));

      if (expected.getSharedObjectType() != null) {
        assertThat(ticket.getSharedObjectType(), is(expected.getSharedObjectType()));
      }
      assertThat(ticket.getSharedObjectId(), is(expected.getSharedObjectId()));
      assertThat(ticket.getComponentId(), is(expected.getComponentId()));
      assertThat(ticket.getCreatorId(), is(expected.getCreatorId()));
      assertThat(ticket.getCreationDate(), is(expected.getCreationDate()));
      assertThat(ticket.getLastModifier(), is(expected.getLastModifier()));
      assertThat(ticket.getUpdateDate(), is(expected.getUpdateDate()));
      assertThat(ticket.getEndDate(), is(expected.getEndDate()));
      assertThat(ticket.getNbAccessMax(), is(expected.getNbAccessMax()));
      assertThat(ticket.getNbAccess(), is(expected.getNbAccess()));
      assertThat(ticket.getToken(), is(expected.getToken()));
      assertThat(ticketDownloads.size(), is(expectedDownloads.size()));
      Iterator<DownloadDetail> expectedIt = expectedDownloads.iterator();
      for (DownloadDetail downloadDetail : ticketDownloads) {
        DownloadDetail expectedDownloadDetail = expectedIt.next();
        assertThat(downloadDetail.getId(), is(expectedDownloadDetail.getId()));
        assertThat(downloadDetail.getDownloadDate(), is(expectedDownloadDetail.getDownloadDate()));
        assertThat(downloadDetail.getKeyFile(), is(expectedDownloadDetail.getKeyFile()));
        assertThat(downloadDetail.getUserIP(), is(expectedDownloadDetail.getUserIP()));
      }

    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }
}
