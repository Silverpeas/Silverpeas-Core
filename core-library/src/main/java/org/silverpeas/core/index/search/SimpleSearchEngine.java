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
package org.silverpeas.core.index.search;

import jakarta.annotation.Nonnull;
import jakarta.inject.Inject;
import org.silverpeas.core.admin.domain.model.DomainProperties;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.UserIndexation;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.annotation.Service;
import org.silverpeas.core.index.indexing.model.IndexEntryKey;
import org.silverpeas.core.index.search.model.*;
import org.silverpeas.core.security.authorization.ComponentAuthorization;
import org.silverpeas.core.security.authorization.ComponentAuthorization.ComponentResourceReference;
import org.silverpeas.core.util.CollectionUtil;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.StringUtil;

import java.io.IOException;
import java.text.MessageFormat;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.Collections.emptySet;
import static org.apache.commons.lang3.time.DurationFormatUtils.formatDurationHMS;
import static org.silverpeas.core.security.authorization.AccessControlOperation.SEARCH;
import static org.silverpeas.kernel.util.StringUtil.isDefined;

/**
 * A SimpleSearchEngine search Silverpeas indexes index and give access to the retrieved index
 * entries.
 */
@Service
public class SimpleSearchEngine implements SearchEngine {

  private static final List<String> EXTERNAL_CONTRIBUTION_TYPE = List.of("Versioning",
      "Publication", "Node");
  private static final Function<FilterMatchingIndexEntryItem, ComponentResourceReference>
      itemAsContributionIdentifier = i -> {
    // Currently, there is no authorization rules on objects that are linked to another object.
    // Their access control is in this case performed by the authorization rules on the linked
    // object in the same component (objects that are linked are handled by the same component).
    final MatchingIndexEntry mie = i.getEntry();
    final String id = mie.isLinkedObject() ? mie.getLinkedObjectId() : mie.getObjectId();
    return new ComponentResourceReference(id, mie.getObjectType(), mie.getComponent());
  };
  @Inject
  private DidYouMeanSearcher didYouMeanSearcher;
  @Inject
  private IndexSearcher indexSearcher;
  @Inject
  private LocalEmbeddingService embeddings;
  @Inject
  private LocalReranker reranker;
  private final ProgressiveRanking progressive = new ProgressiveRanking();
  @Inject
  private OrganizationController organization;
  private final SettingBundle pdcSettings =
      ResourceLocator.getSettingBundle("org.silverpeas.pdcPeas.settings.pdcPeasSettings");
  private final float minScore = pdcSettings.getFloat("wordSpellingMinScore", 0.5f);
  private final boolean enableWordSpelling = pdcSettings.getBoolean("enableWordSpelling", false);
  private final String localServerName = pdcSettings.getString("server.name");

  /**
   * Hide constructor.
   */
  private SimpleSearchEngine() {
  }

  @Override
  public PlainSearchResult searchContributions(QueryDescription query, List<SearchResult> taxonomy)
      throws ParseException {
    query.setRerankingProgress(null, query.getRerankingCursor() != null);
    if (query.isTaxonomyUsed() && taxonomy.isEmpty()) {
      return new PlainSearchResult(List.of(), List.of());
    }
    if (query.isAdminScope() || !isDefined(query.getSearchingUser())) {
      return search(query);
    }
    String user = query.getSearchingUser();
    var available = new HashSet<>(Arrays.asList(organization.getAvailCompoIds(user)));
    var scopes = new HashSet<>(available);
    Collections.addAll(scopes, "Spaces", "Components", UserIndexation.COMPONENT_ID,
        "user@" + user + "_todo", "pdc");
    scopes.retainAll(query.getWhereToSearch());
    if (scopes.isEmpty() && query.getExtComponents().isEmpty()) {
      return new PlainSearchResult(List.of(), List.of());
    }
    // Saved queries may still refer to components whose access has since been revoked.
    if (!SearchEnginePropertiesManager.isHybridSearchEnabled() || !query.getExtComponents().isEmpty() ||
        (query.getMultiFieldQuery() != null && !query.getMultiFieldQuery().isEmpty()) ||
        !HybridRanking.isFreeText(query.getQuery())) {
      return search(query.restrictedTo(scopes));
    }
    // Special indexes and components without a resource authorizer remain lexical only.
    var rules = ComponentAuthorization.getAll();
    var semanticScopes = scopes.stream().filter(available::contains)
        .filter(scope -> rules.stream().anyMatch(rule -> rule.isRelatedTo(scope)))
        .collect(Collectors.toSet());
    var scope = new IndexSearcher.SearchScope(scopes, semanticScopes, taxonomy);
    Optional<float[]> vector = semanticScopes.isEmpty()
        ? Optional.empty() : embeddings.embedQuery(query.getQuery());
    return rankedResults(query, scope, vector, new Permissions(available, rules));
  }

  private record Permissions(Set<String> components, Set<ComponentAuthorization> rules) {
  }

  private PlainSearchResult rankedResults(QueryDescription query, IndexSearcher.SearchScope scope,
      Optional<float[]> vector, Permissions permissions) throws ParseException {
    int batchSize = SearchEnginePropertiesManager.progressiveBatchSize();
    int maximum = batchSize > 0 ? SearchEnginePropertiesManager.progressiveCandidateLimit() : 0;
    int target = Math.max(HybridRanking.WINDOW, maximum);
    int window = target;
    while (true) {
      var hits = indexSearcher.candidates(query, scope, vector, window);
      var unique = new LinkedHashMap<IndexEntryKey, MatchingIndexEntry>();
      Stream.concat(hits.lexical().stream(), hits.semantic().stream())
          .filter(entry -> !HybridRanking.isExcludedFolder(entry))
          .filter(entry -> !isExternalComponent(entry.getServerName()))
          .forEach(entry -> unique.putIfAbsent(entry.getPK(), entry));
      var allowed = filterMatchingIndexEntries(new ArrayList<>(unique.values()),
          query.getSearchingUser(), permissions);
      if (hits.semantic().isEmpty()) {
        return new PlainSearchResult(List.of(), allowed);
      }
      if (allowed.size() >= target || hits.semantic().size() < hits.window().limit() ||
          hits.window().limit() >= hits.window().maximum()) {
        var ranked = HybridRanking.merge(hits, allowed);
        var options = new ProgressiveRanking.Options(scope.semanticComponents(), batchSize, maximum,
            SearchEnginePropertiesManager.rerankingMinimumScore());
        return rerank(query, hits, ranked, options);
      }
      window = hits.window().nextLimit();
    }
  }

  private PlainSearchResult rerank(QueryDescription query, IndexSearcher.Candidates hits,
      List<MatchingIndexEntry> ranked, ProgressiveRanking.Options options) {
    boolean filtering = Float.isFinite(options.minimum());
    boolean preserveLexical = options.batchSize() > 0 ||
        (filtering && SearchEnginePropertiesManager.rerankingLimit() > 0);
    var preserved = preserveLexical
        ? HybridRanking.lexicalResults(query.getQuery(), hits, ranked, options.components())
        : List.<MatchingIndexEntry>of();
    var slots = preserved.isEmpty() ? List.<Float>of() :
        ranked.stream().map(MatchingIndexEntry::getScore).toList();
    if (!preserved.isEmpty()) {
      var keys = preserved.stream().map(MatchingIndexEntry::getPK).collect(Collectors.toSet());
      ranked.removeIf(entry -> keys.contains(entry.getPK()));
    }
    if (options.batchSize() > 0) {
      progressive.rank(query, ranked, preserved, reranker, options);
    } else {
      HybridRanking.rerank(query.getQuery(), ranked, options.components(), reranker);
    }
    if (!preserved.isEmpty()) {
      ranked.addAll(0, preserved);
      // Keep the lexical prefix stable across cumulative pages and relevance sorts.
      for (int i = 0; i < ranked.size(); i++) {
        ranked.get(i).setScore(slots.get(i));
      }
    }
    return new PlainSearchResult(List.of(), ranked);
  }

  @Override
  public PlainSearchResult search(QueryDescription query) throws ParseException {
    try {
      List<MatchingIndexEntry> results = Arrays.asList(indexSearcher.search(query));
      if (!query.isAdminScope()) {
        final long startTime = System.currentTimeMillis();
        // filter results to checkout specific rights
        results = filterMatchingIndexEntries(results, query.getSearchingUser());
        final long endTime = System.currentTimeMillis();
        final int nbResultItemsAfterFiltering = results.size();
        SilverLogger.getLogger(this).debug(() -> MessageFormat
            .format(" search index filtering duration in {0} and keeping {1} entries",
                formatDurationHMS(endTime - startTime), nbResultItemsAfterFiltering));
      }
      Set<String> spellingWords = emptySet();
      if (enableWordSpelling && isSpellingNeeded(results)) {
        String[] suggestions = didYouMeanSearcher.suggest(query);
        if (suggestions != null && suggestions.length > 0) {
          spellingWords = HashSet.newHashSet(suggestions.length);
          Collections.addAll(spellingWords, suggestions);
        }
      }
      return new PlainSearchResult(new ArrayList<>(spellingWords), results);
    } catch (IOException ioex) {
      throw new ParseException("SimpleSearchEngine.search", ioex);
    }
  }

  /**
   * check if the results score is low enough to suggest spelling words
   *
   * @return true if the max results score is under the defined threshold
   */
  private boolean isSpellingNeeded(List<MatchingIndexEntry> results) {
    for (MatchingIndexEntry match : results) {
      if (minScore < match.getScore()) {
        return false;
      }
    }
    return true;
  }

  /**
   * gets a list of suggestion from a partial String
   *
   * @param keywordFragment string to execute the search
   * @return a set of result sorted by alphabetic order
   */
  @Override
  public Set<String> suggestKeywords(String keywordFragment) {
    SearchCompletion completion = new SearchCompletion();
    return completion.getSuggestions(keywordFragment);
  }

  private List<MatchingIndexEntry> filterMatchingIndexEntries(
      List<MatchingIndexEntry> matchingIndexEntries, String userId) {
    if (matchingIndexEntries == null || matchingIndexEntries.isEmpty()) {
      return new ArrayList<>();
    }
    // This allows to optimize search (instead of requesting the organization on each result of
    // type 'Component')
    final Set<String> allowedComponentIds = isDefined(userId)
        ? Stream.of(organization.getAvailCompoIds(userId)).collect(Collectors.toSet())
        : emptySet();
    return filterMatchingIndexEntries(matchingIndexEntries, userId,
        new Permissions(allowedComponentIds, ComponentAuthorization.getAll()));
  }

  private List<MatchingIndexEntry> filterMatchingIndexEntries(
      List<MatchingIndexEntry> matchingIndexEntries, String userId, Permissions permissions) {
    // Convert into items
    final List<FilterMatchingIndexEntryItem> filterItems = matchingIndexEntries.stream()
        .map(FilterMatchingIndexEntryItem::new)
        .toList();
    // Filtering external entries: we remove them and get only the non external entries (hence
    // those not yet processed)
    final boolean enableExternalSearch = pdcSettings.getBoolean("external.search.enable", false);
    List<FilterMatchingIndexEntryItem> nonProcessedItems =
        removeExternalEntries(filterItems, enableExternalSearch);
    // Filtering by all existing implementations of ComponentAuthorization interface
    final Iterator<ComponentAuthorization> it = permissions.rules().iterator();
    while (it.hasNext() && !nonProcessedItems.isEmpty()) {
      final ComponentAuthorization componentAuthorization = it.next();
      nonProcessedItems = checkAccessAuthorization(userId, nonProcessedItems, componentAuthorization);
    }
    // Finalizing the filtering
    return filterItems.stream()
        .filter(r -> isMatchingIndexEntryAvailable(r, userId, permissions.components()))
        .map(FilterMatchingIndexEntryItem::getEntry)
        .collect(Collectors.toCollection(ArrayList::new));
  }

  @Nonnull
  private List<FilterMatchingIndexEntryItem> checkAccessAuthorization(final String userId,
      final List<FilterMatchingIndexEntryItem> items,
      final ComponentAuthorization componentAuthorization) {
    final List<FilterMatchingIndexEntryItem> processedItems = new ArrayList<>(items.size());
    var nonRelatedItems = items.stream()
        .filter(i -> {
          final boolean relatedTo = componentAuthorization.isRelatedTo(i.getEntry().getComponent());
          if (relatedTo) {
            i.processed();
            processedItems.add(i);
          }
          return !relatedTo;
        })
        .toList();
    if (CollectionUtil.isNotEmpty(processedItems)) {
      componentAuthorization
          .filter(processedItems, itemAsContributionIdentifier, userId, SEARCH)
          .forEach(FilterMatchingIndexEntryItem::keep);
    }
    return nonRelatedItems;
  }

  @Nonnull
  private List<FilterMatchingIndexEntryItem> removeExternalEntries(
      final List<FilterMatchingIndexEntryItem> filterItems, final boolean enableExternalSearch) {
    return filterItems.stream()
        .map(i ->
            Optional.of(i.getEntry())
                .filter(e -> enableExternalSearch
                    && isExternalComponent(e.getServerName()))
                .map(e -> {
                  i.processed();
                  e.setExternalResult(true);
                  // Filter only Publication and Node data
                  final String objectType = e.getObjectType();
                  if (EXTERNAL_CONTRIBUTION_TYPE.contains(objectType)) {
                    i.keep();
                  }
                  return i;
                })
                .orElse(i))
        .filter(Predicate.not(FilterMatchingIndexEntryItem::isProcessed))
        .toList();
  }

  private boolean isMatchingIndexEntryAvailable(final FilterMatchingIndexEntryItem item,
      final String userId, final Set<String> allowedComponentIds) {
    if (item.isProcessed()) {
      // Item has been already processed
      return item.isToKeep();
    }
    // verify rights onto others items type
    return isOtherItemAvailable(item.getEntry(), userId, allowedComponentIds);
  }

  private boolean isOtherItemAvailable(MatchingIndexEntry mie, String userId,
      Set<String> allowedComponentIds) {
    String objectType = mie.getObjectType();
    if ("Space".equals(objectType)) {
      // check if space is allowed to current user
      return isSpaceVisible(mie.getObjectId(), userId);
    }
    if ("Component".equals(objectType)) {
      // check if component is allowed to current user
      return isComponentVisible(mie.getComponent(), allowedComponentIds);
    }
    if (UserIndexation.OBJECT_TYPE.equals(objectType)) {
      return isUserVisible(mie.getObjectId(), userId);
    }
    return true;
  }

  private boolean isSpaceVisible(String spaceId, String userId) {
    // check if space is allowed to current user
    try {
      return Administration.get().isSpaceAvailable(userId, spaceId);
    } catch (Exception e) {
      SilverLogger.getLogger(this).warn("Can't test if space {0} is available for user {1}",
          new String[]{spaceId, userId}, e);
      return false;
    }
  }

  private boolean isComponentVisible(String appId, Set<String> allowedComponentIds) {
    return allowedComponentIds.contains(appId);
  }

  /**
   * Visibility between domains is limited, check found user domain against current user domain
   */
  private boolean isUserVisible(String targetId, String searchingUserId) {
    boolean defaultDomainOnly = DomainProperties.areDomainsVisibleOnlyToDefaultOne();
    if (!defaultDomainOnly && !DomainProperties.areDomainsNonVisibleToOthers()) {
      return true;
    }
    if (!isDefined(searchingUserId)) {
      return false;
    }
    User viewer = User.getById(searchingUserId);
    User target = User.getById(targetId);
    return viewer != null && target != null && isDefined(viewer.getDomainId()) &&
        ((defaultDomainOnly && "0".equals(viewer.getDomainId())) ||
            viewer.getDomainId().equals(target.getDomainId()));
  }

  private boolean isExternalComponent(String serverName) {
    return StringUtil.isDefined(localServerName) && !localServerName.equalsIgnoreCase(serverName);
  }

  private static class FilterMatchingIndexEntryItem {
    private final MatchingIndexEntry entry;
    private boolean processed = false;
    private boolean toKeep = false;

    private FilterMatchingIndexEntryItem(final MatchingIndexEntry entry) {
      this.entry = entry;
    }

    MatchingIndexEntry getEntry() {
      return entry;
    }

    void processed() {
      this.processed = true;
    }

    boolean isProcessed() {
      return processed;
    }

    public void keep() {
      this.toKeep = true;
    }

    boolean isToKeep() {
      return toKeep;
    }
  }
}
