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
package org.silverpeas.core.contribution.publication.service;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.admin.PaginationPage;
import org.silverpeas.core.admin.component.ComponentInstanceDeletion;
import org.silverpeas.core.admin.component.model.WAComponent;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.annotation.Service;
import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.content.form.FormException;
import org.silverpeas.core.contribution.content.form.RecordSet;
import org.silverpeas.core.contribution.content.wysiwyg.service.WysiwygController;
import org.silverpeas.core.contribution.model.Thumbnail;
import org.silverpeas.core.contribution.publication.dao.*;
import org.silverpeas.core.contribution.publication.model.*;
import org.silverpeas.core.contribution.publication.notification.PublicationEventNotifier;
import org.silverpeas.core.contribution.publication.social.SocialInformationPublication;
import org.silverpeas.core.contribution.rating.model.ContributionRatingPK;
import org.silverpeas.core.contribution.rating.service.RatingService;
import org.silverpeas.core.contribution.template.publication.PublicationTemplate;
import org.silverpeas.core.contribution.template.publication.PublicationTemplateException;
import org.silverpeas.core.contribution.template.publication.PublicationTemplateManager;
import org.silverpeas.core.i18n.I18n;
import org.silverpeas.core.index.indexing.model.FullIndexEntry;
import org.silverpeas.core.index.indexing.model.IndexEngineProxy;
import org.silverpeas.core.index.indexing.model.IndexEntryKey;
import org.silverpeas.core.index.indexing.model.IndexManager;
import org.silverpeas.core.io.media.image.thumbnail.control.ThumbnailController;
import org.silverpeas.core.io.media.image.thumbnail.model.ThumbnailDetail;
import org.silverpeas.core.node.coordinates.model.Coordinate;
import org.silverpeas.core.node.coordinates.model.CoordinatePK;
import org.silverpeas.core.node.coordinates.model.CoordinatePoint;
import org.silverpeas.core.node.coordinates.service.CoordinatesService;
import org.silverpeas.core.node.model.NodeDetail;
import org.silverpeas.core.node.model.NodePK;
import org.silverpeas.core.node.service.NodeService;
import org.silverpeas.core.notification.system.ResourceEvent;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.DBUtil;
import org.silverpeas.core.security.authorization.NodeAccessControl;
import org.silverpeas.core.security.authorization.PublicationAccessControl;
import org.silverpeas.core.util.ArrayUtil;
import org.silverpeas.core.util.Pagination;
import org.silverpeas.core.util.SilverpeasArrayList;
import org.silverpeas.core.util.SilverpeasList;
import org.silverpeas.kernel.SilverpeasRuntimeException;
import org.silverpeas.kernel.annotation.Cacheable;
import org.silverpeas.kernel.annotation.NonNull;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.Pair;
import org.silverpeas.kernel.util.StringUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.text.MessageFormat;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

import static java.util.Collections.singletonList;
import static java.util.Comparator.comparing;
import static java.util.stream.Collectors.toMap;
import static org.apache.commons.lang3.time.DurationFormatUtils.formatDurationHMS;
import static org.silverpeas.core.SilverpeasExceptionMessages.failureOnGetting;

/**
 * Default implementation of {@code PublicationService} to manage the publications in Silverpeas.
 */
@Service
@Cacheable
public class DefaultPublicationService implements PublicationService, ComponentInstanceDeletion {

  @Inject
  private NodeService nodeService;
  @Inject
  private CoordinatesService coordinatesService;
  @Inject
  private RatingService ratingService;
  @Inject
  private PublicationEventNotifier notifier;
  @Inject
  private PublicationDAO publicationDAO;
  @Inject
  private PublicationFatherDAO fatherDAO;
  @Inject
  private PublicationI18NDAO i18nDAO;
  @Inject
  private ValidationStepsDAO validationStepsDAO;
  @Inject
  private SeeAlsoDAO seeAlsoDAO;
  /**
   * The attachment service is only required to index the aliases of a publication in other
   * component instances; it is resolved lazily as it isn't available in all the contexts in
   * which the publications are managed.
   */
  @Inject
  private Instance<AttachmentService> attachmentService;

  @Override
  @Transactional
  public void delete(final String componentInstanceId) {
    try {
      validationStepsDAO.deleteComponentInstanceData(componentInstanceId);
      i18nDAO.deleteComponentInstanceData(componentInstanceId);
      fatherDAO.deleteComponentInstanceData(componentInstanceId);
      seeAlsoDAO.deleteComponentInstanceData(componentInstanceId);
      publicationDAO.deleteComponentInstanceData(componentInstanceId);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public PublicationDetail getDetail(PublicationPK pubPK) {
    try (Connection con = getConnection()) {
      PublicationDetail publicationDetail = publicationDAO.selectByPrimaryKey(con, pubPK);
      if (publicationDetail != null) {
        return loadTranslations(con, publicationDetail);
      }
      return null;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  private void setTranslations(Connection con, Collection<PublicationDetail> publications) {
    if (publications != null && !publications.isEmpty()) {
      long startTime = System.currentTimeMillis();
      final List<String> publicationIds =
          publications.stream()
              .map(PublicationDetail::getId)
              .toList();
      try {
        final Map<String, List<PublicationI18N>> translations =
            i18nDAO.getIndexedTranslations(con, publicationIds);
        publications.forEach(p -> {
          PublicationI18N translation = new PublicationI18N(p.getLanguage(), p.getName(),
              p.getDescription(), p.getKeywords());
          p.addTranslation(translation);
          p.setTranslations(translations.get(p.getId()));
        });
      } catch (SQLException e) {
        throw new PublicationRuntimeException(e);
      } finally {
        long endTime = System.currentTimeMillis();
        SilverLogger.getLogger(PublicationService.class).debug(() -> MessageFormat
            .format(" search publication translations in {0} with {1} publications",
                formatDurationHMS(endTime - startTime), publications.size()));
      }
    }
  }

  @Override
  @Transactional
  public PublicationPK createPublication(PublicationDetail detail) {
    try (Connection con = getConnection()) {
      int indexOperation = detail.getIndexOperation();
      int id = DBUtil.getNextId(detail.getPK().getTableName(), "pubId");
      detail.getPK().setId(String.valueOf(id));
      publicationDAO.insertRow(con, detail);
      if (i18nEnabled) {
        createTranslations(con, detail);
      }
      loadTranslations(con, detail);
      detail.setIndexOperation(indexOperation);
      createIndex(detail, false);
      notifier.notifyEventOn(ResourceEvent.Type.CREATION, detail);
      return detail.getPK();
    } catch (Exception re) {
      throw new PublicationRuntimeException(re);
    }

  }

  private void createTranslations(Connection con, PublicationDetail publication)
      throws SQLException {
    if (publication.getTranslations() != null) {
      for (final PublicationI18N translation : publication.getTranslations().values()) {
        if (publication.getLanguage() != null &&
            !publication.getLanguage().equals(translation.getLanguage())) {
          translation.setObjectId(publication.getPK().getId());
          i18nDAO.addTranslation(con, translation);
        }
      }
    }
  }

  @Override
  @Transactional
  public void movePublication(PublicationPK pk, NodePK toFatherPK, boolean indexIt) {
    try (Connection con = getConnection()) {
      deleteIndex(pk);
      if (!toFatherPK.getInstanceId().equals(pk.getInstanceId())) {
        // move to another component instance
        publicationDAO.changeInstanceId(con, pk, toFatherPK.getInstanceId());
        moveRating(pk, toFatherPK.getInstanceId());
        pk.setComponentName(toFatherPK.getInstanceId());
      }
      fatherDAO.removeAllFathers(con, pk);
      fatherDAO.addFather(con, pk, toFatherPK);
      if (indexIt) {
        createIndex(pk);
      }
    } catch (SQLException re) {
      throw new PublicationRuntimeException(re);
    }
  }

  @Override
  @Transactional
  public void changePublicationsOrder(List<String> ids, NodePK nodePK) {
    if (ids == null || ids.isEmpty()) {
      return;
    }
    try (Connection con = getConnection()) {
      PublicationPK pubPK = new PublicationPK("unknown", nodePK.getInstanceId());
      for (int i = 0; i < ids.size(); i++) {
        String id = ids.get(i);
        pubPK.setId(id);
        fatherDAO.updateOrder(con, pubPK, nodePK, i);
      }
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @Transactional
  public void resetPublicationsOrder(NodePK nodePK) {
    try (Connection con = getConnection()) {
      fatherDAO.resetOrder(con, nodePK);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @Transactional
  public void changePublicationOrder(PublicationPK pubPK, NodePK fatherPK, int direction) {
    // get all publications in given node
    List<PublicationDetail> publications =
        (List<PublicationDetail>) getDetailsByFatherPK(fatherPK, "P.pubUpdateDate desc");
    // find given publication
    int index = getIndexOfPublication(pubPK.getId(), publications);
    // remove publication in list
    PublicationDetail publication = publications.remove(index);
    index = index + direction;
    // prevent indexOutOfBound
    if (index < 0) {
      index = 0;
    } else if (index > publications.size()) {
      index = publications.size();
    }
    // insert publication at the right place
    publications.add(index, publication);
    // change all publications order
    try (Connection con = getConnection()) {
      for (int p = 0; p < publications.size(); p++) {
        PublicationDetail publiToOrder = publications.get(p);
        fatherDAO.updateOrder(con, publiToOrder.getPK(), fatherPK, p);
      }
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  private int getIndexOfPublication(String pubId, List<PublicationDetail> publications) {
    int index = 0;
    if (publications != null) {
      for (PublicationDetail publi : publications) {
        if (pubId.equals(publi.getPK().getId())) {
          return index;
        }
        index++;
      }
    }
    return index;
  }

  @Override
  @Transactional
  public void deletePublication(PublicationPK pk) {
    try (Connection con = getConnection()) {
      PublicationDetail publi = publicationDAO.loadRow(con, pk);
      // delete links from another publication to removed publication
      seeAlsoDAO.deleteLinksByObjectId(con, pk);
      seeAlsoDAO.deleteLinksByTargetId(con, new ResourceReference(pk.getId(), pk.getInstanceId()));
      // delete translations
      i18nDAO.removeTranslations(con, pk);

      deleteRating(pk);

      deleteIndex(pk);

      notifier.notifyEventOn(ResourceEvent.Type.DELETION, publi);

      // delete publication from database
      publicationDAO.deleteRow(con, pk);
    } catch (java.sql.SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @Transactional
  public void removePublication(PublicationPK pubPk) {
    try (Connection con = getConnection()) {
      publicationDAO.removePubByPk(con, pubPk, User.getCurrentUser().getId());
      PublicationDetail publication = publicationDAO.loadRow(con, pubPk);
      notifier.notifyEventOn(ResourceEvent.Type.REMOVING, publication);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @Transactional
  public void restorePublication(PublicationPK pubPk) {
    try (Connection con = getConnection()) {
      publicationDAO.restorePubByPk(con, pubPk);
      PublicationDetail publication = publicationDAO.loadRow(con, pubPk);
      notifier.notifyEventOn(ResourceEvent.Type.RECOVERY, publication);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @Transactional
  public void setDetail(PublicationDetail detail) {
    setDetail(detail, false);
  }

  @Override
  @Transactional
  public void setDetail(PublicationDetail detail, boolean forceUpdateDate) {
    setDetail(detail, forceUpdateDate, ResourceEvent.Type.UPDATE);
  }

  @Override
  @Transactional
  public void setDetail(PublicationDetail detail, boolean forceUpdateDate,
      ResourceEvent.Type evenType) {
    try {
      int indexOperation = detail.getIndexOperation();
      updateDetail(detail, forceUpdateDate, evenType);
      if (detail.isRemoveTranslation()) {
        WysiwygController.deleteFile(detail.getPK().getInstanceId(), detail.getPK().getId(),
            detail.getLanguage());
        // remove XML content
        String infoId = detail.getInfoId();

        if (StringUtil.isDefined(infoId) && !StringUtil.isInteger(infoId)) {
          PublicationTemplate pubTemplate = PublicationTemplateManager.getInstance()
              .getPublicationTemplate(detail.getPK().getInstanceId() + ':' + infoId);
          RecordSet set = pubTemplate.getRecordSet();
          set.delete(detail.getPK().getId(), detail.getLanguage());
        }
      }

      if (indexOperation == IndexManager.ADD || indexOperation == IndexManager.ADD_AGAIN) {
        createIndex(detail.getPK(), indexOperation);
      } else if (indexOperation == IndexManager.REMOVE) {
        deleteIndex(detail.getPK());
      }
    } catch (FormException | PublicationTemplateException re) {
      throw new PublicationRuntimeException(re);
    }
  }

  private void updateDetail(PublicationDetail pubDetail, boolean forceUpdateDate,
      ResourceEvent.Type eventType) {
    try (Connection con = getConnection()) {
      final PublicationPK newPK = pubDetail.getPK();
      // to ensure to get the original publication data whatever the modifications have been
      // done on this publication within the current running transaction
      PublicationDetail publi = Transaction.performInNew(() -> {
        try (Connection subCon = DBUtil.openConnection()) {
          return publicationDAO.loadRow(subCon, newPK);
        }
      });
      PublicationDetail before = publi.copy();
      Optional.of(eventType)
          .filter(ResourceEvent.Type.MOVE::equals)
          .ifPresent(t -> publi.setPk(newPK));
      String oldName = publi.getName();
      String oldDesc = publi.getDescription();
      String oldKeywords = publi.getKeywords();
      String oldLang = publi.getLanguage();
      copyPublicationDetail(pubDetail, publi, forceUpdateDate);

      if (pubDetail.isRemoveTranslation()) {
        // Remove of a translation is required
        if (oldLang.equalsIgnoreCase(pubDetail.getLanguage())) {
          // Default language = translation
          loadTranslation(con, publi);
        } else {
          i18nDAO.removeTranslation(con, pubDetail.getTranslationId());
          publi.setName(oldName);
          publi.setDescription(oldDesc);
          publi.setKeywords(oldKeywords);
          publi.setLanguage(oldLang);
        }
      } else {
        // Add or update a translation
        if (pubDetail.getLanguage() != null) {
          if (oldLang == null) {
            // translation for the first time
            publi.setLanguage(defaultLanguage);
          }
          if (oldLang != null && !oldLang.equalsIgnoreCase(pubDetail.getLanguage())) {
            addOrUpdateTranslation(con, pubDetail);
            publi.setName(oldName);
            publi.setDescription(oldDesc);
            publi.setKeywords(oldKeywords);
            publi.setLanguage(oldLang);
          }
        }
      }
      loadTranslations(con, publi);
      publicationDAO.storeRow(con, publi);
      notifier.notifyEventOn(eventType, before, publi);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  private void loadTranslation(final Connection con, final PublicationDetail publi)
      throws SQLException {
    PublicationI18NDAO i18nDao = i18nDAO;
    List<PublicationI18N> translations = i18nDao.getTranslations(con, publi.getPK());
    if (!translations.isEmpty()) {
      PublicationI18N translation = translations.get(0);
      publi.setLanguage(translation.getLanguage());
      publi.setName(translation.getName());
      publi.setDescription(translation.getDescription());
      publi.setKeywords(translation.getKeywords());
      i18nDao.removeTranslation(con, translation.getId());
    }
  }

  private void addOrUpdateTranslation(final Connection con, final PublicationDetail pubDetail) {
    PublicationI18N translation = new PublicationI18N(pubDetail);
    String translationId = pubDetail.getTranslationId();
    try {
      if (translationId != null && !translationId.equals("-1")) {
        i18nDAO.updateTranslation(con, translation);
      } else {
        i18nDAO.addTranslation(con, translation);
      }
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @SuppressWarnings("DuplicatedCode")
  private void copyPublicationDetail(final PublicationDetail pubDetail,
      final PublicationDetail publi, final boolean forceUpdateDate) {
    if (pubDetail.getName() != null) {
      publi.setName(pubDetail.getName());
    }
    if (pubDetail.getDescription() != null) {
      publi.setDescription(pubDetail.getDescription());
    }
    if (pubDetail.getCreationDate() != null) {
      publi.setCreationDate(pubDetail.getCreationDate());
    }
    publi.setBeginDate(pubDetail.getBeginDate());
    publi.setEndDate(pubDetail.getEndDate());
    if (pubDetail.getCreatorId() != null) {
      publi.setCreatorId(pubDetail.getCreatorId());
    }
    if (pubDetail.getImportance() != 0) {
      publi.setImportance(pubDetail.getImportance());
    }
    if (pubDetail.getVersion() != null) {
      publi.setVersion(pubDetail.getVersion());
    }
    if (pubDetail.getKeywords() != null) {
      publi.setKeywords(pubDetail.getKeywords());
    }
    if (pubDetail.getContentPagePath() != null) {
      publi.setContentPagePath(pubDetail.getContentPagePath());
    }
    if (pubDetail.getStatus() != null) {
      publi.setStatus(pubDetail.getStatus());
    }
    if (pubDetail.isUpdateDataMustBeSet()) {
      publi.setUpdaterId(pubDetail.getUpdaterId());
      copyUpdateDate(pubDetail, publi, forceUpdateDate);
    }
    if (pubDetail.getValidatorId() != null) {
      publi.setValidatorId(pubDetail.getValidatorId());
    }

    if (pubDetail.getValidateDate() != null) {
      publi.setValidateDate(new Date());
    }
    publi.setBeginHour(pubDetail.getBeginHour());
    publi.setEndHour(pubDetail.getEndHour());
    if (pubDetail.getAuthor() != null) {
      publi.setAuthor(pubDetail.getAuthor());
    }
    publi.setTargetValidatorId(pubDetail.getTargetValidatorId());

    if (pubDetail.getInfoId() != null) {
      publi.setInfoId(pubDetail.getInfoId());
    }

    publi.setCloneId(pubDetail.getCloneId());
    publi.setCloneStatus(pubDetail.getCloneStatus());

    if (pubDetail.getLanguage() != null) {
      publi.setLanguage(pubDetail.getLanguage());
    }
  }

  private void copyUpdateDate(final PublicationDetail pubDetail, final PublicationDetail publi,
      final boolean forceUpdateDate) {
    if (forceUpdateDate) {
      // In import case, we can force the update date to an old value
      if (pubDetail.getLastUpdateDate() != null) {
        publi.setUpdateDate(pubDetail.getLastUpdateDate());
      } else {
        publi.setUpdateDate(new Date());
      }
    } else {
      publi.setUpdateDate(new Date());
    }
  }

  @Override
  public List<ValidationStep> getValidationSteps(PublicationPK pubPK) {
    try (Connection con = getConnection()) {
      return validationStepsDAO.getSteps(con, pubPK);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public ValidationStep getValidationStepByUser(PublicationPK pubPK, String userId) {
    try (Connection con = getConnection()) {
      return validationStepsDAO.getStepByUser(con, pubPK, userId);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public void addValidationStep(ValidationStep step) {
    try (Connection con = getConnection()) {
      validationStepsDAO.addStep(con, step);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public void removeValidationSteps(PublicationPK pubPK) {
    try (Connection con = getConnection()) {
      validationStepsDAO.removeSteps(con, pubPK);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @Transactional
  public void addFather(PublicationPK pubPK, NodePK fatherPK) {
    try (Connection con = getConnection()) {
      fatherDAO.addFather(con, pubPK, fatherPK);
    } catch (SQLException re) {
      throw new PublicationRuntimeException(re);
    }
  }

  @Override
  @Transactional
  public void removeFather(PublicationPK pubPK, NodePK fatherPK) {
    try (Connection con = getConnection()) {
      fatherDAO.removeFather(con, pubPK, fatherPK);
    } catch (SQLException re) {
      throw new PublicationRuntimeException(re);
    }
  }

  @Override
  @Transactional
  public void removeFathers(PublicationPK pubPK, Collection<String> fatherIds) {
    try (Connection con = getConnection()) {
      fatherDAO.removeFathersToPublications(con, pubPK, fatherIds);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @Transactional
  public void removeAllFathers(PublicationPK pubPK) {
    try (Connection con = getConnection()) {
      deleteIndex(pubPK);
      fatherDAO.removeAllFathers(con, pubPK);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Collection<PublicationDetail> getOrphanPublications(final String componentId) {
    try (Connection con = getConnection()) {
      Collection<PublicationDetail> pubDetails =
          publicationDAO.getOrphanPublications(con, componentId);
      if (i18nEnabled) {
        setTranslations(con, pubDetails);
      }
      return pubDetails;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Collection<NodePK> getAllFatherPK(final PublicationPK pubPK) {
    return getAllFatherPKInSamePublicationComponentInstance(pubPK);
  }

  @Override
  public List<NodePK> getAllFatherPKInSamePublicationComponentInstance(PublicationPK pubPK) {
    try (Connection con = getConnection()) {
      return fatherDAO.getAllFatherPKInSamePublicationComponentInstance(con, pubPK);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Map<String, List<Location>> getAllLocationsByPublicationIds(final Collection<String> ids) {
    try (Connection con = getConnection()) {
      return fatherDAO.getAllLocationsByPublicationIds(con, ids);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public List<Location> getAllLocations(PublicationPK pubPK) {
    try (Connection con = getConnection()) {
      return fatherDAO.getLocations(con, pubPK);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public List<Location> getLocationsInComponentInstance(final PublicationPK pubPK,
      final String instanceId) {
    try (Connection con = getConnection()) {
      return fatherDAO.getLocations(con, pubPK, instanceId);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Optional<Location> getMainLocation(final PublicationPK pubPK) {
    try (Connection con = getConnection()) {
      return Optional.ofNullable(fatherDAO.getMainLocation(con, pubPK));
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public List<Location> getAllAliases(PublicationPK pubPK) {
    try (Connection con = getConnection()) {
      return fatherDAO.getAliases(con, pubPK);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @Transactional
  public Pair<Collection<Location>, Collection<Location>> setAliases(PublicationPK pubPK,
      List<Location> aliases) {
    Collection<Location> previousAliases = getAllAliases(pubPK);
    Collection<Location> removedAliases = previousAliases.stream()
        .filter(l -> !aliases.contains(l))
        .toList();
    Collection<Location> newAliases =
        aliases.stream()
            .filter(l -> !previousAliases.contains(l))
            .toList();

    try (final Connection connection = getConnection()) {
      addAlias(connection, pubPK, newAliases);
      removeAndUnindexAlias(connection, pubPK, removedAliases);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }

    if (!newAliases.isEmpty() || !removedAliases.isEmpty()) {
      // aliases have changed... index it
      indexAllAliases(pubPK, null);
    }

    return Pair.of(newAliases, removedAliases);
  }

  private void addAlias(final Connection connection, final PublicationPK pubPK,
      final Collection<Location> aliases) throws SQLException {
    for (Location location : aliases) {
      fatherDAO.addAlias(connection, pubPK, location);
    }
  }

  @Override
  @Transactional
  public void addAliases(PublicationPK pubPK, List<Location> aliases) {
    if (aliases != null && !aliases.isEmpty()) {
      try (Connection con = getConnection()) {
        addAlias(con, pubPK, aliases);
      } catch (SQLException e) {
        throw new PublicationRuntimeException(e);
      }
      indexAllAliases(pubPK, null);
    }
  }

  private void removeAndUnindexAlias(final Connection connection, final PublicationPK pubPK,
      final Collection<Location> aliases) throws SQLException {
    for (Location location : aliases) {
      fatherDAO.removeAlias(connection, pubPK, location);
      // update the index in which the alias is referenced by removing within it any reference to
      // the alias (if there is no more aliases referenced in the index, remove it)
      updateAliasesIndex(pubPK, location.getInstanceId());
    }
  }

  @Override
  @Transactional
  public void removeAliases(PublicationPK pubPK, Collection<Location> aliases) {
    try (final Connection con = getConnection()) {
      if (aliases != null && !aliases.isEmpty()) {
        removeAndUnindexAlias(con, pubPK, aliases);
      }
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Collection<PublicationDetail> getDetailsByFatherPK(NodePK fatherPK) {
    return getDetailsByFatherPK(fatherPK, null);
  }

  @Override
  public Collection<PublicationDetail> getDetailsByFatherPK(NodePK fatherPK, String sorting) {
    return getDetailsByFatherPK(fatherPK, sorting, true);
  }

  @Override
  public Collection<PublicationDetail> getDetailsByFatherPK(NodePK fatherPK, String sorting,
      boolean filterOnVisibilityPeriod) {
    try (Connection con = getConnection()) {
      Collection<PublicationDetail> publications =
          publicationDAO.selectByFatherPK(con, fatherPK, sorting, filterOnVisibilityPeriod);
      if (i18nEnabled) {
        setTranslations(con, publications);
      }
      return publications;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Collection<PublicationDetail> getVisiblePublicationsIn(NodePK fatherPK) {
    Collection<PublicationDetail> publications = getDetailsByFatherPK(fatherPK, null, true);
    for (PublicationDetail publication : publications) {
      var aliases = getAllAliases(publication.getPK());
      //noinspection SuspiciousMethodCalls
      publication.setAlias(aliases.contains(fatherPK));
    }
    return publications;
  }

  @Override
  public Collection<PublicationDetail> getDetailsByFatherPK(NodePK fatherPK, String sorting,
      boolean filterOnVisibilityPeriod, String userId) {

    try (Connection con = getConnection()) {
      Collection<PublicationDetail> publications =
          publicationDAO.selectByFatherPK(con, fatherPK, sorting, filterOnVisibilityPeriod, userId);
      if (i18nEnabled) {
        setTranslations(con, publications);
      }
      return publications;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Collection<PublicationDetail> getDetailsNotInFatherPK(NodePK fatherPK) {
    return getDetailsNotInFatherPK(fatherPK, null);
  }

  @Override
  public Collection<PublicationDetail> getDetailsNotInFatherPK(NodePK fatherPK, String sorting) {
    try (Connection con = getConnection()) {
      Collection<PublicationDetail> detailList =
          publicationDAO.selectNotInFatherPK(con, fatherPK, sorting);
      if (i18nEnabled) {
        setTranslations(con, detailList);
      }
      return detailList;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @Transactional
  public void deleteLink(String id) {
    try {
      seeAlsoDAO.deleteLink(id);
    } catch (Exception e) {
      throw new SilverpeasRuntimeException("Can't delete seeAlso " + id, e);
    }
  }

  @Override
  public CompletePublication getCompletePublication(PublicationPK pubPK) {
    try (Connection con = getConnection()) {
      PublicationDetail detail = publicationDAO.loadRow(con, pubPK);
      if (i18nEnabled) {
        setTranslations(con, singletonList(detail));
      }
      List<PublicationLink> links = seeAlsoDAO.getLinks(con, pubPK);
      List<PublicationLink> reverseLinks = seeAlsoDAO.getReverseLinks(con, pubPK);
      CompletePublication cp = new CompletePublication(detail, links, reverseLinks);
      cp.setValidationSteps(getValidationSteps(pubPK));
      return cp;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public List<PublicationDetail> getPublications(Collection<PublicationPK> publicationPKs) {
    final Set<PublicationPK> indexedPks = HashSet.newHashSet(publicationPKs.size());
    final List<String> pubIds = publicationPKs.stream().map(pk -> {
      indexedPks.add(pk);
      return pk.getId();
    }).toList();
    return getByIds(pubIds, indexedPks);
  }

  @Override
  public List<PublicationDetail> getByIds(final Collection<String> publicationIds) {
    return getByIds(publicationIds, null);
  }

  private List<PublicationDetail> getByIds(final Collection<String> publicationIds,
      final Set<PublicationPK> indexedPks) {
    try (Connection con = getConnection()) {
      final List<PublicationDetail> publications = publicationDAO.getByIds(con, publicationIds,
          indexedPks);
      if (i18nEnabled) {
        setTranslations(con, publications);
      }
      return publications;
    } catch (Exception e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public SilverpeasList<PublicationDetail> getPublicationsByCriteria(final PublicationCriteria criteria) {
    long startTime = System.currentTimeMillis();
    try (Connection con = getConnection()) {
      final SilverpeasList<PublicationDetail> publications =
          publicationDAO.selectPublicationsByCriteria(con, criteria);
      if (i18nEnabled) {
        setTranslations(con, publications);
      }
      return publications;
    } catch (Exception e) {
      throw new PublicationRuntimeException(e);
    } finally {
      long endTime = System.currentTimeMillis();
      SilverLogger.getLogger(PublicationService.class).debug(() -> MessageFormat
          .format(" search publications by criteria in {0} with {1}",
              formatDurationHMS(endTime - startTime), criteria));
    }
  }

  @Override
  public Map<String, Integer> getDistributionTree(DistributionTreeCriteria criteria) {
    try (Connection con = getConnection()) {
      return publicationDAO.getDistributionTree(con, criteria);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public int getNbPubByFatherPath(NodePK fatherPK, String fatherPath) {
    try (Connection con = getConnection()) {
      return publicationDAO.getNbPubByFatherPath(con, fatherPK, fatherPath);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Collection<PublicationDetail> getDetailsByFatherIds(List<String> fatherIds,
      String instanceId, boolean filterOnVisibilityPeriod) {
    return getDetailsByFatherIdsAndStatusList(fatherIds, instanceId, null, null,
        filterOnVisibilityPeriod);
  }

  @Override
  public Collection<PublicationDetail> getDetailsByFatherIdsAndStatus(List<String> fatherIds,
      String instanceId, String sorting, String status) {
    ArrayList<String> statusList = null;
    if (status != null) {
      statusList = new ArrayList<>(1);
      statusList.add(status);
    }
    return getDetailsByFatherIdsAndStatusList(fatherIds, instanceId, sorting, statusList);
  }

  @Override
  public Collection<PublicationDetail> getDetailsByFatherIdsAndStatusList(List<String> fatherIds,
      String instanceId, String sorting, List<String> status) {
    return getDetailsByFatherIdsAndStatusList(fatherIds, instanceId, sorting, status, true);
  }

  @Override
  public Collection<PublicationDetail> getDetailsByFatherIdsAndStatusList(List<String> fatherIds,
      String instanceId, String sorting, List<String> status, boolean filterOnVisibilityPeriod) {
    try (Connection con = getConnection()) {
      Collection<PublicationDetail> detailList = publicationDAO
          .selectByFatherIds(con, fatherIds, instanceId, sorting, status, filterOnVisibilityPeriod);
      if (i18nEnabled) {
        setTranslations(con, detailList);
      }
      return detailList;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Collection<PublicationPK> getPubPKsInFatherPK(NodePK fatherPK) {
    try (Connection con = getConnection()) {
      return fatherDAO.getPubPKsInFatherPK(con, fatherPK);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  /**
   * Method declaration
   *
   * @return a connection
   */
  private Connection getConnection() {
    try {
      return DBUtil.openConnection();
    } catch (Exception e) {
      throw new PublicationRuntimeException(e);
    }
  }

  private void updateIndexEntryWithWysiwygContent(FullIndexEntry indexEntry,
      PublicationDetail pubDetail) {
    PublicationPK pubPK = pubDetail.getPK();
    try {
      if (pubPK != null) {

        Collection<String> languages = pubDetail.getLanguages();
        languages.forEach(l ->
            WysiwygController.addToIndex(indexEntry, new ResourceReference(pubPK), l));
      }
    } catch (Exception e) {
      SilverLogger.getLogger(this).error(e);
    }
  }

  private void updateIndexEntryWithXMLFormContent(FullIndexEntry indexEntry,
      PublicationDetail pubDetail) {
    if (!StringUtil.isInteger(pubDetail.getInfoId())) {
      try {
        PublicationTemplate pub = PublicationTemplateManager.getInstance().getPublicationTemplate(
            pubDetail.getPK().getInstanceId() + ':' + pubDetail.getInfoId());
        RecordSet set = pub.getRecordSet();
        set.indexRecord(pubDetail.getPK().getId(), pubDetail.getInfoId(), indexEntry);
      } catch (FormException | PublicationTemplateException e) {
        SilverLogger.getLogger(this).error(e);
      }
    }
  }

  @Override
  public void createIndex(PublicationDetail pubDetail) {
    createIndex(pubDetail, true);
  }

  private void createIndex(PublicationDetail pubDetail, boolean processContent) {
    if (pubDetail.isIndexable() && (pubDetail.getIndexOperation() == IndexManager.ADD ||
        pubDetail.getIndexOperation() == IndexManager.ADD_AGAIN)) {
      try {
        FullIndexEntry indexEntry = getFullIndexEntry(pubDetail, processContent);
        IndexEngineProxy.addIndexEntry(indexEntry);
      } catch (Exception e) {
        SilverLogger.getLogger(this).error(e);
      }
    }
  }

  @Override
  public void createIndex(PublicationPK pubPK) {
    createIndex(pubPK, IndexManager.ADD);
  }

  private FullIndexEntry getFullIndexEntry(@NonNull PublicationDetail publi,
      boolean processContent) {
    // Index the Publication Header
    FullIndexEntry indexEntry = getFullIndexEntry(publi);
    // Index the Publication Content
    if (processContent) {
      updateIndexEntryWithWysiwygContent(indexEntry, publi);
      updateIndexEntryWithXMLFormContent(indexEntry, publi);
    }
    return indexEntry;
  }

  private void createIndex(PublicationPK pubPK, int indexOperation) {
    if (indexOperation == IndexManager.ADD || indexOperation == IndexManager.ADD_AGAIN) {

      try {
        PublicationDetail pubDetail = getDetail(pubPK);
        if (pubDetail != null && pubDetail.isIndexable()) {
          // Index the Publication Header
          FullIndexEntry indexEntry = getFullIndexEntry(pubDetail, true);
          IndexEngineProxy.addIndexEntry(indexEntry);

          // process aliases
          indexAllAliases(pubPK, indexEntry);
        }
      } catch (Exception e) {
        SilverLogger.getLogger(this).error(e);
      }
    }
  }

  private FullIndexEntry getFullIndexEntry(PublicationDetail pubDetail) {
    final FullIndexEntry indexEntry;
    if (pubDetail != null) {
      // Index the Publication Header
      indexEntry = new FullIndexEntry(
          getIndexEntryPK(pubDetail.getPK().getComponentName(), pubDetail.getPK().getId()));
      indexEntry.setIndexId(true);

      fillIndexEntryWithTranslations(indexEntry, pubDetail);
      setIndexEntryFromPubDetail(indexEntry, pubDetail);
      // index creator's full name
      if (indexAuthorName) {
        setIndexEntryWithAuthorName(indexEntry, pubDetail);
      }
      setIndexEntryWithPubPath(indexEntry, pubDetail);

      setIndexEntryWithThumbnail(indexEntry, pubDetail);
    } else {
      indexEntry = null;
    }

    return indexEntry;
  }

  private void setIndexEntryWithThumbnail(final FullIndexEntry indexEntry,
      final PublicationDetail pubDetail) {
    try {
      Thumbnail thumbnail = pubDetail.getThumbnail();
      if (thumbnail instanceof ThumbnailDetail detail) {
        String[] imageProps = ThumbnailController.getImageAndMimeType(detail);
        indexEntry.setThumbnail(imageProps[0]);
        indexEntry.setThumbnailMimeType(imageProps[1]);
      }
    } catch (Exception e) {
      throw new PublicationRuntimeException(e);
    }
    indexEntry.setThumbnailDirectory(thumbnailDirectory);
  }

  private void setIndexEntryWithPubPath(final FullIndexEntry indexEntry,
      final PublicationDetail pubDetail) {
    // set path(s) to publication into the index
    if (!pubDetail.getPK().getInstanceId().startsWith("kmax")) {
      final List<String> mainLocations = getAllLocations(pubDetail.getPK()).stream()
          .filter(l -> !l.isAlias())
          .sorted(comparing((Location l) -> !l.getInstanceId().equals(pubDetail.getInstanceId()))
              .thenComparing(Location::getInstanceId))
          .map(l -> nodeService.getDetail(l).getFullPath())
          .toList();
      indexEntry.setPaths(mainLocations.isEmpty() ? null : mainLocations);
    }
  }

  private void setIndexEntryWithAuthorName(final FullIndexEntry indexEntry,
      final PublicationDetail pubDetail) {
    User ud = User.getById(pubDetail.getCreatorId());
    if (ud != null) {
      indexEntry.addTextContent(ud.getDisplayedName());
    }
  }

  /**
   * Sets the given index entry with the properties of the specified publication. The visibility
   * period of the publication is indexed with the time it starts and ends, so that the
   * publication isn't found anymore as soon as its visibility has ended (or isn't found yet up to
   * the time its visibility starts).
   * @param indexEntry the index entry to set.
   * @param pubDetail the publication to index.
   */
  static void setIndexEntryFromPubDetail(final FullIndexEntry indexEntry,
      final PublicationDetail pubDetail) {
    indexEntry.setLang(pubDetail.getLanguage());
    indexEntry.setCreationDate(pubDetail.getCreationDate());
    indexEntry.setLastModificationDate(pubDetail.getLastUpdateDate());
    final Date startOfVisibility = pubDetail.getBeginDateAndHour();
    if (startOfVisibility != null) {
      indexEntry.setStartDateTime(
          OffsetDateTime.ofInstant(startOfVisibility.toInstant(), ZoneId.systemDefault()));
    }
    final Date endOfVisibility = pubDetail.getEndDateAndHour();
    if (endOfVisibility != null) {
      indexEntry.setEndDateTime(
          OffsetDateTime.ofInstant(endOfVisibility.toInstant(), ZoneId.systemDefault()));
    }
    indexEntry.setCreationUser(pubDetail.getCreatorId());
    indexEntry.setLastModificationUser(pubDetail.getUpdaterId());
  }

  private void fillIndexEntryWithTranslations(final FullIndexEntry indexEntry,
      final PublicationDetail pubDetail) {
    for (final Map.Entry<String, PublicationI18N> l10n : pubDetail.getTranslations().entrySet()) {
      String language = l10n.getKey();
      PublicationI18N translation = l10n.getValue();
      indexEntry.setTitle(translation.getName(), language);
      indexEntry.setPreview(translation.getDescription(), language);
      indexEntry.setKeywords(translation.getKeywords() + " " + pubDetail.getAuthor(), language);
    }
  }

  /**
   * Called on : - deletePublication()
   */
  @Override
  public void deleteIndex(PublicationPK pubPK) {
    IndexEntryKey indexEntry = getIndexEntryPK(pubPK.getComponentName(), pubPK.getId());
    IndexEngineProxy.removeIndexEntry(indexEntry);
    // get all apps where the aliases are and remove publication index in these apps
    Collection<Location> aliases = getAllAliases(pubPK);
    for (Location alias : aliases) {
      IndexEngineProxy.removeIndexEntry(getIndexEntryPK(alias.getInstanceId(), pubPK.getId()));
    }
  }

  private IndexEntryKey getIndexEntryPK(String instanceId, String publiId) {
    return new IndexEntryKey(instanceId, "Publication", publiId);
  }

  private void updateAliasesIndex(PublicationPK pubPK, String instanceId) {
    final PublicationDetail publication = getDetail(pubPK);
    Objects.requireNonNull(publication, "The publication " + pubPK.getId() + " does not exist!");
    FullIndexEntry mainIndexEntry = getFullIndexEntry(publication, true);
    IndexEntryKey currentIndexEntry = getIndexEntryPK(instanceId, pubPK.getId());
    boolean isMainIndex = currentIndexEntry.equals(mainIndexEntry.getPK());
    List<String> paths = isMainIndex && mainIndexEntry.getPaths() != null
        ? new ArrayList<>(mainIndexEntry.getPaths())
        : new ArrayList<>();
    getLocationsInComponentInstance(pubPK, instanceId).stream()
        .filter(Location::isAlias)
        .forEach(l -> {
          try {
            NodeDetail node = nodeService.getDetail(new NodePK(l.getId(), l.getInstanceId()));
            paths.add(node.getFullPath());
          } catch (Exception e) {
            SilverLogger.getLogger(this).warn("Alias target {0} in component {1} no more exists",
                l.getId(), l.getInstanceId());
          }
        });
    if (paths.isEmpty()) {
      IndexEngineProxy.removeIndexEntry(getIndexEntryPK(instanceId, pubPK.getId()));
    } else {
      indexPublicationLocations(pubPK, mainIndexEntry, currentIndexEntry, paths);
    }
  }

  /**
   * Indexes the specified locations of the given publication by a copy of its main index entry
   * identified by the given key. If the key is scoped to another component instance than the
   * one hosting the publication, then the locations are aliases and the index entry is marked as
   * such. In this case, the index entry is also enriched with the documents attached to the
   * publication as the indexing engine would look for them in the component instance of the
   * index entry whereas they are hosted by the component instance of the publication.
   * @param pubPK the identifier of the publication.
   * @param mainIndexEntry the index entry of the publication in its main location.
   * @param key the key of the index entry to add.
   * @param paths the paths of the locations to index.
   */
  private void indexPublicationLocations(final PublicationPK pubPK,
      final FullIndexEntry mainIndexEntry, final IndexEntryKey key, final List<String> paths) {
    final FullIndexEntry indexEntry = mainIndexEntry.getCopy();
    indexEntry.setPK(key);
    indexEntry.setPaths(paths);
    final boolean alias = !key.getComponentId().equals(pubPK.getInstanceId());
    indexEntry.setAlias(alias);
    if (alias) {
      attachmentService.get()
          .updateIndexEntryWithDocuments(indexEntry, new ResourceReference(pubPK));
    }
    IndexEngineProxy.addIndexEntry(indexEntry);
  }

  /**
   * Indexes all the alias of the publication identified by the given {@link PublicationPK}.
   * <p>
   * If given {@link FullIndexEntry} is null, the index of aimed publication is fully processed and
   * indexes of aliases on other component instances are also processed.
   * </p>
   * <p>
   * If given {@link FullIndexEntry} is already initialized (which MUST concern the main one of the
   * publication), only indexes of aliases on other component instances are processed.
   * </p>
   * <p>
   * Into context of indexation, an index concerning the component instance host MUST NEVER be
   * checked as an alias one.
   * </p>
   *
   * @param pubPK the identifier of the publication.
   * @param addedMainIndexEntry the optionally initialized and registered index of publication.
   */
  private void indexAllAliases(PublicationPK pubPK, FullIndexEntry addedMainIndexEntry) {
    Objects.requireNonNull(pubPK);
    final FullIndexEntry index;
    final boolean indexMainAndAliases = addedMainIndexEntry == null;
    if (indexMainAndAliases) {
      final PublicationDetail publi = getDetail(pubPK);
      Objects.requireNonNull(publi, "The publication " + pubPK.getId() + " does not exist!");
      index = getFullIndexEntry(publi, true);
    } else {
      index = addedMainIndexEntry;
    }

    Objects.requireNonNull(index);
    final Map<IndexEntryKey, List<String>> pathsByIndex = new HashMap<>();
    if (indexMainAndAliases) {
      // case where index of main location has not been yet updated, it MUST be
      pathsByIndex.put(index.getPK(), index.getPaths() != null
          ? new ArrayList<>(index.getPaths())
          : new ArrayList<>());
    }
    getAllAliases(pubPK).forEach(l -> {
      final IndexEntryKey pk = getIndexEntryPK(l.getInstanceId(), pubPK.getId());
      final List<String> paths = pathsByIndex.computeIfAbsent(pk, k ->
          // case where index of main location has been already indexed, on same index key
          // main path MUST be kept
          k.equals(index.getPK()) && index.getPaths() != null
              ? new ArrayList<>(index.getPaths())
              : new ArrayList<>());
      try {
        final NodeDetail node = nodeService.getDetail(new NodePK(l.getId(), l.getInstanceId()));
        paths.add(node.getFullPath());
      } catch (Exception e) {
        SilverLogger.getLogger(this)
            .warn("Alias target {0} in component {1} no more exists", l.getId(), l.getInstanceId());
      }
    });

    for (Map.Entry<IndexEntryKey, List<String>> entry : pathsByIndex.entrySet()) {
      indexPublicationLocations(pubPK, index, entry.getKey(), entry.getValue());
    }
  }

  @Override
  public Collection<PublicationDetail> getAllPublications(String instanceId, String sorting) {
    try (Connection con = getConnection()) {
      return publicationDAO.selectAllPublications(con, instanceId, sorting);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Collection<PublicationDetail> getAllPublications(String instanceId) {
    return getAllPublications(instanceId, null);
  }

  @Override
  public List<PublicationDetail> getMinimalDataByIds(final Collection<PublicationPK> ids) {
    try (final Connection con = getConnection()) {
      return publicationDAO.getMinimalDataByIds(con, ids);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public PublicationDetail getDetailByName(PublicationPK pubPK, String pubName) {
    try (Connection con = getConnection()) {
      PublicationDetail publicationDetail =
          publicationDAO.selectByPublicationName(con, pubPK, pubName);
      if (publicationDetail != null) {
        return publicationDetail;
      } else {
        throw new PublicationRuntimeException(failureOnGetting("publication", pubPK.getId()));
      }
    } catch (PublicationRuntimeException | SQLException re) {
      throw new PublicationRuntimeException(re);
    }
  }

  @Override
  public PublicationDetail getDetailByNameAndNodeId(PublicationPK pubPK, String pubName,
      int nodeId) {
    try (Connection con = getConnection()) {
      PublicationDetail publicationDetail =
          publicationDAO.selectByPublicationNameAndNodeId(con, pubPK, pubName, nodeId);
      if (publicationDetail != null) {
        return publicationDetail;
      } else {
        throw new PublicationRuntimeException(
            failureOnGetting("publication", pubPK.getId()) + " on node " + nodeId);
      }
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public Collection<PublicationDetail> getDetailBetweenDate(String beginDate, String endDate,
      String instanceId) {
    try (Connection con = getConnection()) {

      Collection<PublicationDetail> detailList =
          publicationDAO.selectBetweenDate(con, beginDate, endDate, instanceId);
      List<PublicationDetail> result = new ArrayList<>(detailList);
      if (i18nEnabled) {
        setTranslations(con, result);
      }
      return result;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  private PublicationDetail loadTranslations(Connection con, PublicationDetail detail) {
    PublicationI18N translation =
        new PublicationI18N(detail.getLanguage(), detail.getName(), detail.getDescription(),
            detail.getKeywords());
    List<PublicationI18N> translations = new ArrayList<>();
    translations.add(translation);
    if (i18nEnabled) {
      try {
        var i18nPubs = i18nDAO.getTranslations(con, detail.getPK());
        translations.addAll(i18nPubs);
      } catch (SQLException e) {
        throw new PublicationRuntimeException(e);
      }
    }
    detail.setTranslations(translations);
    return detail;
  }

  private void moveRating(PublicationPK pubPK, String componentInstanceId) {
    if (isRatingEnabled(pubPK)) {
      ratingService.moveRating(
          new ContributionRatingPK(pubPK.getId(), pubPK.getInstanceId(), PublicationDetail.TYPE),
          componentInstanceId);
    }
  }

  private void deleteRating(PublicationPK pubPK) {
    if (isRatingEnabled(pubPK)) {
      ratingService.deleteRating(
          new ContributionRatingPK(pubPK.getId(), pubPK.getInstanceId(), PublicationDetail.TYPE));
    }
  }

  private boolean isRatingEnabled(PublicationPK pk) {
    WAComponent componentDefinition = WAComponent.getByInstanceId(pk.getInstanceId())
        .orElseThrow(() -> new SilverpeasRuntimeException(
            "The component instance '" + pk.getInstanceId() + " doesn't exit!"));
    return componentDefinition.hasParameterDefined("publicationRating");
  }

  /**
   * Gets the coordinates of the specified publication in the PdC.
   *
   * @param pubId a publication identifier
   * @param componentId a component instance identifier
   * @return a collection of coordinates of the publication in a tree of classification
   */
  @Override
  @SuppressWarnings("unchecked")
  public Collection<Coordinate> getCoordinates(String pubId, String componentId) {
    PublicationPK pubPK = new PublicationPK(pubId, componentId);
    Collection<NodePK> fatherPKs = getAllFatherPKInSamePublicationComponentInstance(pubPK);
    Iterator<NodePK> it = fatherPKs.iterator();
    List<String> coordinateIds = new ArrayList<>();
    CoordinatePK coordinatePK = new CoordinatePK("unknown", pubPK);
    while (it.hasNext()) {
      String coordinateId = it.next().getId();
      coordinateIds.add(coordinateId);
    }
    Collection<Coordinate> coordinates =
        coordinatesService.getCoordinatesByCoordinateIds(coordinateIds, coordinatePK);
    // Enrich the coordinates with the node name
    Iterator<Coordinate> itCoordinates = coordinates.iterator();
    Iterator<CoordinatePoint> pointsIt;
    while (itCoordinates.hasNext()) {
      Coordinate coordinate = itCoordinates.next();
      Collection<CoordinatePoint> points = coordinate.getCoordinatePoints();
      Collection<CoordinatePoint> surePoints = new ArrayList<>();
      pointsIt = points.iterator();
      while (pointsIt.hasNext()) {
        CoordinatePoint point = pointsIt.next();
        try {
          NodeDetail node = nodeService.getHeader(new NodePK(String.valueOf(point.getNodeId()),
              componentId));
          point.setName(node.getName());
          point.setLevel(node.getLevel());
          point.setPath(node.getPath());
          surePoints.add(point);
        } catch (Exception e) {
          SilverLogger.getLogger(this).error(e);
        }
      }
      coordinate.setCoordinatePoints(surePoints);
    }

    return coordinates;
  }

  /**
   * Updates the publication links
   *
   * @param pubPK publication identifier which you want to update links
   * @param links list of publication to link with current.
   */
  @Override
  public void addLinks(PublicationPK pubPK, List<ResourceReference> links) {
    try (Connection con = getConnection()) {
      if (links != null) {
        // deletes existing links
        seeAlsoDAO.deleteLinksByObjectId(con, pubPK);
        for (ResourceReference link : links) {
          seeAlsoDAO.addLink(con, pubPK, link);
        }
      }
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  /**
   * Constructor declaration
   */
  protected DefaultPublicationService() {
  }

  /**
   * Gets all the social information about publications between the specified start and end date
   * and for the given user.
   *
   * @param userId a user identifier
   * @param begin start date since the social information has been published
   * @param end end date until which the social information has been published
   * @return a list of social information about publications.
   */
  @Override
  public List<SocialInformationPublication> getAllPublicationsWithStatusbyUserid(String userId,
      Date begin,
      Date end) {
    try (Connection con = getConnection()) {
      return publicationDAO.getAllPublicationsIDbyUserid(con, userId, begin, end);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  /**
   * Get list of SocialInformationPublication of my contacts according to options and number of Item
   * and the first Index.
   *
   * @param myContactsIds a list of unique identifiers of my contacts.
   * @param options a list of options to apply when filtering the information to get.
   * @param begin the date at which the temporal interval starts.
   * @param end the date at which the temporal interval ends.
   * @return a list of publications on which my contacts have worked.
   */
  @Override
  public List<SocialInformationPublication> getSocialInformationsListOfMyContacts(
      List<String> myContactsIds, List<String> options, Date begin, Date end) {
    try (Connection con = getConnection()) {
      return publicationDAO
          .getSocialInformationsListOfMyContacts(con, myContactsIds, options, begin, end);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  @NonNull
  public SilverpeasList<PublicationDetail> getAuthorizedPublicationsForUserByCriteria(
      final String userId, final PublicationCriteria criteria) {
    long startTime = System.currentTimeMillis();
    SilverpeasList<PublicationDetail> authorizedPublications = null;
    try (final Connection con = getConnection()) {
      final PaginationPage pagination = criteria.getPagination();
      if (pagination != null) {
        if (pagination.getPageNumber() != 1) {
          throw new IllegalArgumentException(
              "Searching for PAGINATED authorized publications is not yet implemented. It is only" +
                  " possible to get a limited search");
        }
        for (Pair<Integer, Integer> window : Arrays
            .asList(Pair.of(200, 10), Pair.of(1000, 5), Pair.of(100000, 2))) {
          final Pagination<PublicationDetail> filteredPagination =
              getAuthorizedPaginatedPublicationsForUserByCriteria(
                  con, userId, criteria.paginateBy(pagination), window.getFirst(),
                  window.getSecond());
          final SilverpeasList<PublicationDetail> filteredPubs = filteredPagination.execute();
          if (!filteredPagination.isNbMaxDataSourceCallLimitReached()) {
            authorizedPublications = filteredPubs;
            break;
          }
          SilverLogger.getLogger(PublicationService.class).debug(() -> MessageFormat.format(
              " trying {0} times to retrieve {1} authorized publications without success (for " +
                  "requested {2})",
              window.getSecond(), window.getFirst(), pagination));
        }
        if (authorizedPublications == null) {
          SilverLogger.getLogger(PublicationService.class).debug(() -> MessageFormat.format(
              " retrieving paginated authorized publications failed with {0} directive, searching" +
                  " on all data",
              pagination));
        }
      }
      if (authorizedPublications == null) {
        final SilverpeasList<PublicationDetail> publications =
            publicationDAO.selectPublicationsByCriteria(con, criteria.paginateBy(null));
        authorizedPublications = PublicationAccessControl.get()
            .filterAuthorizedByUser(userId, publications)
            .collect(SilverpeasList.collector(publications));
        if (pagination != null) {
          authorizedPublications = authorizedPublications.stream()
              .limit(pagination.getPageSize())
              .collect(SilverpeasList.collector(publications));
        }
      }
      if (i18nEnabled) {
        setTranslations(con, authorizedPublications);
      }
      return authorizedPublications;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    } finally {
      long endTime = System.currentTimeMillis();
      SilverLogger.getLogger(PublicationService.class).debug(() -> MessageFormat
          .format(" search authorized publications by criteria in {0} with {1}",
              formatDurationHMS(endTime - startTime), criteria));
    }
  }

  private Pagination<PublicationDetail> getAuthorizedPaginatedPublicationsForUserByCriteria(
      final Connection con, final String userId, final PublicationCriteria criteria,
      final int minimumPerPage, final int nbMaxSqlQueryPerforming) {
    return new Pagination<PublicationDetail>(criteria.getPagination())
        .withMinPerPage(minimumPerPage)
        .limitDataSourceCallsTo(nbMaxSqlQueryPerforming)
        .paginatedDataSource(p -> {
          try {
            final SilverpeasList<PublicationPK> pubPks = publicationDAO.selectPksByCriteria(con,
                criteria.paginateBy(p));
            final Set<PublicationPK> indexedPks = HashSet.newHashSet(pubPks.size());
            final List<String> pubIds = pubPks.stream().map(pk -> {
              indexedPks.add(pk);
              return pk.getId();
            }).toList();
            return publicationDAO.getByIds(con, pubIds, indexedPks).stream().collect(SilverpeasList.collector(pubPks));
          } catch (Exception e) {
            SilverLogger.getLogger(this).error(failureOnGetting("publications of with ", criteria));
            return new SilverpeasArrayList<>(0);
          }
        })
        .filter(p -> PublicationAccessControl.get()
            .filterAuthorizedByUser(userId, performAuthorizedLocation(con, userId, criteria, p))
            .collect(SilverpeasList.collector(p)));
  }

  private SilverpeasList<PublicationDetail> performAuthorizedLocation(final Connection con,
      final String userId, final PublicationCriteria criteria,
      final SilverpeasList<PublicationDetail> publications) {
    if (!criteria.isAliasesTakenIntoAccount()) {
      return publications;
    }
    long startTime = System.currentTimeMillis();
    try {
      final Map<String, List<Location>> indexedLocations =
          fatherDAO.getAllLocationsByPublicationIds(con, publications.stream()
              .map(PublicationDetail::getId)
              .collect(Collectors.toSet()));
      final Set<String> instanceIds = new HashSet<>(criteria.getComponentInstanceIds());
      final Map<NodePK, Location> locationsAsNodePKs = indexedLocations.entrySet().stream()
          .flatMap(e -> e.getValue().stream())
          .filter(l -> instanceIds.isEmpty() || instanceIds.contains(l.getInstanceId()))
          .collect(toMap(l -> l, l -> l, (l1, l2) -> l1));
      final Set<Location> authorizedLocations = NodeAccessControl.get()
          .filterAuthorizedByUser(locationsAsNodePKs.keySet(), userId)
          .map(locationsAsNodePKs::get)
          .collect(Collectors.toSet());
      return publications.stream()
          .filter(p -> {
            final Optional<Location> result = indexedLocations.get(p.getId()).stream()
                .filter(authorizedLocations::contains)
                .min(comparing((Location l) -> !l.getInstanceId()
                    .equals(p.getInstanceId())).thenComparing(Location::isAlias)
                    .thenComparing(Location::getInstanceId));
            if (result.isPresent()) {
              p.setAuthorizedLocation(result.get());
              return true;
            }
            return false;
          })
          .collect(SilverpeasList.collector(publications));
    } catch (Exception e) {
      SilverLogger.getLogger(this).error(failureOnGetting("publications alias", "adjustments"));
      return new SilverpeasArrayList<>(0);
    } finally {
      long endTime = System.currentTimeMillis();
      SilverLogger.getLogger(PublicationService.class).debug(() -> MessageFormat
          .format(" setting authorized locations in {0} with {1} publications",
              formatDurationHMS(endTime - startTime), publications.size()));
    }
  }

  @Override
  public Collection<PublicationDetail> getDraftsByUser(String userId) {
    try (Connection con = getConnection()) {
      return publicationDAO.getDraftsByUser(con, userId);
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  @Override
  public List<PublicationDetail> removeUserFromTargetValidators(String userId) {
    try (Connection con = getConnection()) {
      List<PublicationDetail> publications = publicationDAO.getByTargetValidatorId(con, userId);
      for (PublicationDetail publication : publications) {
        // remove given user to users list
        String[] userIds = StringUtil.split(publication.getTargetValidatorId(), ',');
        String[] newUserIds = ArrayUtil.removeElement(userIds, userId);
        if (newUserIds != null && !ArrayUtil.isEmpty(newUserIds)) {
          publication.setTargetValidatorId(String.join(",", newUserIds));
        } else {
          publication.setTargetValidatorId(null);
        }

        // store updated data (without given user)
        publicationDAO.updateTargetValidatorIds(con, publication);
      }

      return publications;
    } catch (SQLException e) {
      throw new PublicationRuntimeException(e);
    }
  }

  private boolean indexAuthorName;
  private String thumbnailDirectory;
  private boolean i18nEnabled;
  private String defaultLanguage;

  @PostConstruct
  protected void init() {
    SettingBundle publicationSettings =
        ResourceLocator.getSettingBundle("org.silverpeas.publication.publicationSettings");
    indexAuthorName = publicationSettings.getBoolean("indexAuthorName", false);
    thumbnailDirectory = publicationSettings.getString("imagesSubDirectory");
    I18n i18n = I18n.get();
    i18nEnabled = i18n.isEnabled();
    defaultLanguage = i18n.getDefaultLanguage();
  }

}
