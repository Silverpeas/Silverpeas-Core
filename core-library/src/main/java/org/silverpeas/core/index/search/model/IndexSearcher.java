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
package org.silverpeas.core.index.search.model;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.index.MultiReader;
import org.apache.lucene.index.StoredFields;
import org.apache.lucene.index.Term;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.queryparser.classic.QueryParserBase;
import org.apache.lucene.search.*;
import org.apache.lucene.util.BytesRef;
import org.silverpeas.core.annotation.Service;
import org.silverpeas.core.i18n.I18n;
import org.silverpeas.core.index.indexing.IndexFileManager;
import org.silverpeas.core.index.indexing.model.*;
import org.silverpeas.core.index.search.SearchEnginePropertiesManager;
import org.silverpeas.core.util.DateUtil;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.kernel.annotation.Technical;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.StringUtil;

import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.apache.commons.lang3.time.DurationFormatUtils.formatDurationHMS;
import static org.silverpeas.core.index.indexing.model.IndexProcessor.doSearch;
import static org.silverpeas.core.index.indexing.model.IndexReadersCache.getIndexReader;
import static org.silverpeas.kernel.util.StringUtil.getBooleanValue;

/**
 * The IndexSearcher class implements search over all the indexes. A IndexSearcher
 * manages a set of cached lucene IndexSearcher.
 */
@Technical
@Service
public class IndexSearcher {

  private static final String INDEX_FILE_CORRUPTED = "Index file corrupted";
  private static final String INDEX_SEARCH_ERROR = "Index search failure";
  private static final int DEFAULT_MAX_RESULT = 100;
  private static final int DAY_LENGTH = 8;
  private static final int DEFAULT_FIELD_HEADER_BOOST = 3;

  private QueryParser.Operator defaultOperator;

  /**
   * The primary factor used with the secondary one to give a better score to entries whose title or
   * abstract match the query.
   */
  private int fieldHeaderBoost;

  @Inject
  private IndexManager indexManager;

  @Inject
  private I18n i18n;

  /**
   * indicates the number maximum of results returned by the search
   */
  private int maxNumberResult;

  /**
   * The no parameters constructor retrieves all the needed data from the IndexEngine.properties
   * file.
   */
  IndexSearcher() {
    indexManager = IndexManager.get();
  }

  public static IndexSearcher get() {
    return ServiceProvider.getService(IndexSearcher.class);
  }

  public QueryParser.Operator getDefaultOperator() {
    return defaultOperator;
  }

  @PostConstruct
  private void init() {
    SettingBundle settings =
        ResourceLocator.getSettingBundle("org.silverpeas.index.search.searchEngineSettings");
    int paramOperand = settings.getInteger("defaultOperand", 0);
    if (paramOperand == 0) {
      defaultOperator = QueryParserBase.OR_OPERATOR;
    } else {
      defaultOperator = QueryParserBase.AND_OPERATOR;
    }

    maxNumberResult = settings.getInteger("maxResults", DEFAULT_MAX_RESULT);

    fieldHeaderBoost = settings.getInteger("boost.field.header", DEFAULT_FIELD_HEADER_BOOST);
  }

  /**
   * Searches the Lucene index for a specific object, by giving the PK of the index entry
   *
   * @param component the unique identifier of the component instance within which the search has
   * to be scoped.
   * @param objectId the unique identifier of the contribution to which the search has to be scoped.
   * @param objectType the type of the contribution.
   * @return MatchingIndexEntry wrapping the result, else null.
   */
  public MatchingIndexEntry search(String component, String objectId, String objectType)
      throws ParseException {
    return doSearch(() -> {
      final Set<String> set = Collections.singleton(component);
      IndexEntryKey indexEntryKey = new IndexEntryKey(component, objectType, objectId);
      MatchingIndexEntry matchingIndexEntry = null;
      org.apache.lucene.search.IndexSearcher searcher = getSearcher(set);
      try {
        Term term = new Term(IndexManager.KEY, indexEntryKey.toString());
        TermQuery query = new TermQuery(term);
        TopDocs topDocs = searcher.search(query, maxNumberResult);
        ScoreDoc scoreDoc = topDocs.scoreDocs[0];
        matchingIndexEntry = createMatchingIndexEntry(scoreDoc, "*", searcher.storedFields());
      } catch (IOException ioe) {
        SilverLogger.getLogger(this).error(INDEX_FILE_CORRUPTED, ioe);
      }
      return matchingIndexEntry;
    }, () -> null);
  }

  /**
   * Search the documents of the given component's set. All entries found whose startDate is not
   * reached or whose endDate is passed are pruned from the results set.
   * @param query the query.
   * @return an array of index entries.
   * @throws org.silverpeas.core.index.search.model.ParseException on parse error
   */
  public MatchingIndexEntry[] search(QueryDescription query)
      throws org.silverpeas.core.index.search.model.ParseException {
    return doSearch(() -> {
      final long startTime = System.currentTimeMillis();
      List<MatchingIndexEntry> results;
      org.apache.lucene.search.IndexSearcher searcher = getSearcher(query);
      try {
        var builder = filters(query, query.getWhereToSearch(), List.of());
        addText(query, builder);
        var lexical = builder.build();
        SilverLogger.getLogger(this).info(lexical.toString());
        TopDocs topDocs = searcher.search(lexical, maxNumberResult);
        results = makeList(topDocs, query, searcher);
      } catch (IOException ioe) {
        SilverLogger.getLogger(this).error(INDEX_FILE_CORRUPTED, ioe);
        results = new ArrayList<>();
      }
      final long endTime = System.currentTimeMillis();
      final int nbResults = results.size();
      SilverLogger.getLogger(this).debug(() -> MessageFormat
          .format(" search index duration in {0} with {1} matching entries",
              formatDurationHMS(endTime - startTime), nbResults));
      return results.toArray(new MatchingIndexEntry[0]);
    }, () -> new MatchingIndexEntry[0]);
  }

  public record SearchWindow(int limit, int maximum) {
    public int nextLimit() {
      return (int) Math.min(maximum, 2L * limit);
    }
  }

  /**
   * Raw candidates for the search engine. The caller must enforce contribution permissions.
   */
  public record Candidates(List<MatchingIndexEntry> lexical, List<MatchingIndexEntry> semantic,
                           SearchWindow window, Set<IndexEntryKey> exact) {
    Candidates(List<MatchingIndexEntry> lexical, List<MatchingIndexEntry> semantic,
        SearchWindow window) {
      this(lexical, semantic, window, Set.of());
    }
  }

  public record SearchScope(Set<String> components, Set<String> semanticComponents,
                            List<SearchResult> taxonomy) {
  }

  public Candidates candidates(QueryDescription query, SearchScope scope,
      Optional<float[]> vector, int requested) throws ParseException {
    int limit = Math.min(requested, maxNumberResult);
    var window = new SearchWindow(limit, maxNumberResult);
    var empty = new Candidates(List.of(), List.of(), window);
    return doSearch(() -> {
      var searcher = getSearcher(scope.components());
      var builder = filters(query, scope.components(), scope.taxonomy());
      var filter = builder.build();
      addText(query, builder);
      TopDocs matches;
      List<MatchingIndexEntry> lexical;
      try {
        matches = searcher.search(builder.build(), maxNumberResult);
        lexical = makeList(matches, query, searcher);
      } catch (IOException e) {
        SilverLogger.getLogger(this).error(INDEX_FILE_CORRUPTED, e);
        return empty;
      }
      if (vector.isEmpty() || scope.semanticComponents().isEmpty()) {
        return new Candidates(lexical, List.of(), window);
      }
      try {
        var eligible = new BooleanQuery.Builder().add(filter, BooleanClause.Occur.FILTER)
            .add(getScopeQuery(scope.semanticComponents()), BooleanClause.Occur.FILTER).build();
        var nearest = new KnnFloatVectorQuery(IndexManager.EMBEDDING, vector.get(), limit, eligible);
        var semantic = makeList(searcher.search(nearest, limit), query, searcher);
        return new Candidates(lexical, semantic, window,
            exactMatches(query, filter, searcher, matches, lexical));
      } catch (IOException | IllegalArgumentException e) {
        SilverLogger.getLogger(this).warn(e);
        return new Candidates(lexical, List.of(), window);
      }
    }, () -> empty);
  }

  private BooleanQuery.Builder filters(QueryDescription query, Set<String> scopes,
      List<SearchResult> taxonomy) throws ParseException {
    var booleanQueryBuilder = new BooleanQuery.Builder();
    var rangeClausesBuilder = new BooleanQuery.Builder();
    rangeClausesBuilder.add(getVisibilityStartQuery(), BooleanClause.Occur.MUST);
    rangeClausesBuilder.add(getVisibilityEndQuery(), BooleanClause.Occur.MUST);
    booleanQueryBuilder.add(getScopeQuery(scopes), BooleanClause.Occur.FILTER);
    if (!taxonomy.isEmpty()) {
      var keys = taxonomy.stream().map(result -> new IndexEntryKey(result.getInstanceId(),
          result.getType(), result.getId(), result.getLinkedResourceId()))
          .map(key -> new BytesRef(key.toString())).toList();
      booleanQueryBuilder.add(new TermInSetQuery(IndexManager.KEY, keys), BooleanClause.Occur.FILTER);
    }
    if (query.getMultiFieldQuery() != null && !query.getMultiFieldQuery().isEmpty()) {
      booleanQueryBuilder.add(getMultiFieldQuery(query), BooleanClause.Occur.MUST);
    }
    query.getRequestedFormName()
        .map(f -> new TermQuery(new Term(IndexManager.FORM_NAME, f)))
        .ifPresent(q -> booleanQueryBuilder.add(q, BooleanClause.Occur.FILTER));
    parseRangeQuery(query, booleanQueryBuilder, rangeClausesBuilder);
    return booleanQueryBuilder.add(rangeClausesBuilder.build(), BooleanClause.Occur.FILTER);
  }

  private void parseRangeQuery(final QueryDescription query,
      final BooleanQuery.Builder booleanQueryBuilder,
      final BooleanQuery.Builder rangeClausesBuilder) {
    TermRangeQuery rangeQuery = getRangeQueryOnCreationDate(query);
    if (!StringUtil.isDefined(query.getQuery()) && !query.isPeriodDefined()) {
      rangeQuery = TermRangeQuery
          .newStringRange(IndexManager.CREATIONDATE, "1900/01/01", "2200/01/01", true, true);
    }
    if (rangeQuery != null) {
      rangeClausesBuilder.add(rangeQuery, BooleanClause.Occur.MUST);
    }
    TermRangeQuery rangeQueryOnLastUpdateDate = getRangeQueryOnLastUpdateDate(query);
    if (rangeQueryOnLastUpdateDate != null) {
      rangeClausesBuilder.add(rangeQueryOnLastUpdateDate, BooleanClause.Occur.MUST);
    }
    TermQuery termQueryOnAuthor = getTermQueryOnAuthor(query);
    if (termQueryOnAuthor != null) {
      booleanQueryBuilder.add(termQueryOnAuthor, BooleanClause.Occur.MUST);
    }
    PrefixQuery termQueryOnFolder = getTermQueryOnFolder(query);
    if (termQueryOnFolder != null) {
      booleanQueryBuilder.add(termQueryOnFolder, BooleanClause.Occur.MUST);
    }
  }

  private void addText(QueryDescription query, BooleanQuery.Builder booleanQueryBuilder)
      throws ParseException {
    try {
      Query plainTextQuery = getPlainTextQuery(query);
      if (plainTextQuery != null) {
        booleanQueryBuilder.add(plainTextQuery, BooleanClause.Occur.MUST);
      }
    } catch (ParseException e) {
      throw new ParseException(INDEX_SEARCH_ERROR, e);
    }
  }

  /**
   * Gets the query on the documents whose visibility has started.
   */
  private Query getVisibilityStartQuery() {
    final String now = IndexEntry.formatVisibilityDateTime(OffsetDateTime.now());
    return TermRangeQuery.newStringRange(IndexManager.STARTDATE, null, now, true, true);
  }

  /**
   * Gets the query on the documents whose visibility hasn't yet ended. The documents indexed
   * before their end of visibility was stored with the time are kept up to the end of their last
   * day: their stored end of visibility is just a day, and this day is lesser than any date time
   * of this day in a lexicographic order.
   */
  private Query getVisibilityEndQuery() {
    final String now = IndexEntry.formatVisibilityDateTime(OffsetDateTime.now());
    return new BooleanQuery.Builder()
        .add(TermRangeQuery.newStringRange(IndexManager.ENDDATE, now, null, false, true),
            BooleanClause.Occur.SHOULD)
        .add(new TermQuery(new Term(IndexManager.ENDDATE, formatDate(LocalDate.now()))),
            BooleanClause.Occur.SHOULD)
        .build();
  }

  // Keep evidence from non-stored fields without loading or storing document bodies.
  private Set<IndexEntryKey> exactMatches(QueryDescription query, Query filter,
      org.apache.lucene.search.IndexSearcher searcher, TopDocs matches,
      List<MatchingIndexEntry> lexical) throws IOException, ParseException {
    String text = query.getQuery().strip();
    if (lexical.isEmpty() || SearchEnginePropertiesManager.rerankingLimit() == 0 ||
        !text.matches("[\\p{L}\\p{N}]+(?:[ -][\\p{L}\\p{N}]+){0,2}")) {
      return Set.of();
    }
    if (!text.contains(" ") && !text.contains("-")) {
      return lexical.stream().map(MatchingIndexEntry::getPK).collect(Collectors.toSet());
    }
    var phrase = new BooleanQuery.Builder().add(filter, BooleanClause.Occur.FILTER)
        .add(getPlainTextQuery(query, "\"" + text + "\""), BooleanClause.Occur.MUST).build();
    var docs = Arrays.stream(searcher.search(phrase, maxNumberResult).scoreDocs)
        .map(hit -> hit.doc)
        .collect(Collectors.toSet());
    return IntStream.range(0, lexical.size())
        .filter(i -> docs.contains(matches.scoreDocs[i].doc))
        .mapToObj(i -> lexical.get(i).getPK())
        .collect(Collectors.toSet());
  }

  private Query getPlainTextQuery(QueryDescription query) throws ParseException {
    return getPlainTextQuery(query, query.getQuery());
  }

  private Query getPlainTextQuery(QueryDescription query, String text) throws ParseException {
    if (!StringUtil.isDefined(query.getQuery())) {
      return null;
    }
    final List<String> languages = getRequestedLanguages(query);
    final Query queryOnContent = getQuery(IndexManager.CONTENT, text, languages);
    final Query queryOnHeader = getQuery(IndexManager.HEADER, text, languages);
    final BoostQuery boostQuery = new BoostQuery(queryOnHeader, fieldHeaderBoost);
    final BooleanQuery.Builder booleanQuery = new BooleanQuery.Builder();
    booleanQuery.add(boostQuery, BooleanClause.Occur.SHOULD);
    booleanQuery.add(queryOnContent, BooleanClause.Occur.SHOULD);
    booleanQuery.setMinimumNumberShouldMatch(1);
    return booleanQuery.build();
  }

  private Query getMultiFieldQuery(QueryDescription query)
      throws org.silverpeas.core.index.search.model.ParseException {
    try {
      List<String> languages = getRequestedLanguages(query);
      BooleanQuery.Builder booleanQuery = new BooleanQuery.Builder();

      Query plainTextQuery = getPlainTextQuery(query);
      if (plainTextQuery != null) {
        booleanQuery.add(plainTextQuery, BooleanClause.Occur.MUST);
      }

      List<FieldDescription> fieldQueries = query.getMultiFieldQuery();
      for (FieldDescription fieldQuery : fieldQueries) {
        if (fieldQuery.isBasedOnDate()) {
          TermRangeQuery rangeQuery = getTermRangeQuery(fieldQuery.getFieldName(),
              fieldQuery.getStartDate(), fieldQuery.getEndDate());
          if (rangeQuery != null) {
            booleanQuery.add(rangeQuery, BooleanClause.Occur.MUST);
          }
        } else {
          if (StringUtil.isDefined(fieldQuery.getContent())) {
            Query fieldI18NQuery =
                getQuery(fieldQuery.getFieldName(), fieldQuery.getContent(), languages);
            booleanQuery.add(fieldI18NQuery, BooleanClause.Occur.MUST);
          }
        }
      }

      return booleanQuery.build();
    } catch (ParseException e) {
      throw new org.silverpeas.core.index.search.model.ParseException(INDEX_SEARCH_ERROR, e);
    }
  }

  private List<String> getRequestedLanguages(final QueryDescription query) {
    return query.getRequestedLanguage()
        .map(Collections::singletonList)
        .orElseGet(i18n::getSupportedLanguageCodes);
  }

  /**
   * Generates MultiFieldQuery about one field and all languages.
   * This generated the following query : (fieldName:queryStr fieldName_en:queryStr
   * fieldName_de:queryStr)
   * @param fieldName the name of an index field
   * @param queryStr the text of the query.
   * @param languages a set of ISO 631-1 language codes.
   * @return a Query limited to given fieldName
   * @throws ParseException if an error occurs while parsing the text of the query.
   */
  private Query getQuery(String fieldName, String queryStr, List<String> languages)
      throws ParseException {
    BooleanQuery.Builder booleanQueryBuilder = new BooleanQuery.Builder();
    for (String language : languages) {
      final Analyzer analyzer = indexManager.getAnalyzer(language);
      Query query;
      if (queryStr.startsWith("Regexp:")) {
        queryStr = queryStr.substring(7);
        query = new RegexpQuery(new Term(getFieldName(fieldName, language), queryStr));
      } else {
        QueryParser parser = new QueryParser(getFieldName(fieldName, language), analyzer);
        parser.setDefaultOperator(defaultOperator);
        query = parse(parser, "+" + queryStr);
      }
      if (query != null) {
        booleanQueryBuilder.add(query, BooleanClause.Occur.SHOULD);
      }
    }
    return booleanQueryBuilder.build();
  }

  private Query parse(QueryParser parser, String toParse) throws ParseException {
    Query query;
    try {
      query = parser.parse(toParse);
    } catch (org.apache.lucene.queryparser.classic.ParseException e) {
      try {
        query = parser.parse(QueryParserBase.escape(toParse));
      } catch (org.apache.lucene.queryparser.classic.ParseException pe) {
        throw new org.silverpeas.core.index.search.model.ParseException(INDEX_SEARCH_ERROR, e);
      }
    }
    return query;
  }

  private String getFieldName(String name, String language) {
    if (!i18n.isEnabled() || i18n.isDefaultLanguage(language)) {
      return name;
    }
    return name + "_" + language;
  }

  /**
   * @param scoreDoc occurrence of Lucene search result
   * @param requestedLanguage a language as short string
   * @param storedFields the stored fields of the index in which the search was performed. It has
   * to be used by a single thread only.
   * @return MatchingIndexEntry wraps the Lucene search result
   * @throws IOException if there is a problem when searching Lucene index
   */
  private MatchingIndexEntry createMatchingIndexEntry(ScoreDoc scoreDoc, String requestedLanguage,
      StoredFields storedFields) throws IOException {
    final Document doc = storedFields.document(scoreDoc.doc);
    final MatchingIndexEntry indexEntry = new MatchingIndexEntry(
        IndexEntryKey.create(doc.get(IndexManager.KEY)));

    setIndexEntryLanguageData(indexEntry, doc);
    setIndexEntryCommonData(indexEntry, doc, scoreDoc);
    setIndexEntryPublicationData(indexEntry, doc, requestedLanguage);
    setIndexEntryFacetData(indexEntry, doc);

    // Set server name
    indexEntry.setServerName(doc.get(IndexManager.SERVER_NAME));
    return indexEntry;
  }

  private void setIndexEntryFacetData(final MatchingIndexEntry indexEntry, final Document doc) {
    // adds fields and values used to generate facets
    String fieldsForFacets = doc.get(IndexManager.FIELDS_FOR_FACETS);
    if (StringUtil.isDefined(fieldsForFacets)) {
      Map<String, String> fieldsValueForFacets = new HashMap<>();
      StringTokenizer tokenizer = new StringTokenizer(fieldsForFacets, ",");
      while (tokenizer.hasMoreTokens()) {
        String fieldName = tokenizer.nextToken();
        fieldsValueForFacets.put(fieldName, doc.get(fieldName));
      }
      indexEntry.setXMLFormFieldsForFacets(fieldsValueForFacets);
    }
  }

  private void setIndexEntryPublicationData(final MatchingIndexEntry indexEntry, final Document doc,
      final String requestedLanguage) {
    // Checks the content to see if it contains sortable field
    // and puts them in MatchingIndexEntry object
    if ("Publication".equals(indexEntry.getObjectType())) {
      HashMap<String, String> sortableField = new HashMap<>();
      String fieldValue;

      for (String formXMLFieldName : SearchEnginePropertiesManager.getFieldsNameList()) {
        if ("*".equals(requestedLanguage) || i18n.isDefaultLanguage(requestedLanguage)) {
          fieldValue = doc.get(formXMLFieldName);
        } else {
          fieldValue = doc.get(formXMLFieldName + "_" + requestedLanguage);
        }
        if (fieldValue != null) {
          sortableField.put(formXMLFieldName, fieldValue);
        }
      }
      indexEntry.setSortableXMLFormFields(sortableField);
    }
  }

  private void setIndexEntryCommonData(final MatchingIndexEntry indexEntry, final Document doc,
      final ScoreDoc scoreDoc) {
    indexEntry.setCreationUser(doc.get(IndexManager.CREATIONUSER));
    indexEntry.setCreationDate(parseDate(doc.get(IndexManager.CREATIONDATE)));
    indexEntry.setLastModificationUser(doc.get(IndexManager.LASTUPDATEUSER));
    indexEntry.setLastModificationDate(parseDate(doc.get(IndexManager.LASTUPDATEDATE)));
    indexEntry.setThumbnail(doc.get(IndexManager.THUMBNAIL));
    indexEntry.setThumbnailMimeType(doc.get(IndexManager.THUMBNAIL_MIMETYPE));
    indexEntry.setThumbnailDirectory(doc.get(IndexManager.THUMBNAIL_DIRECTORY));
    indexEntry.setStartDate(parseVisibilityDate(doc.get(IndexManager.STARTDATE)));
    indexEntry.setEndDate(parseVisibilityDate(doc.get(IndexManager.ENDDATE)));
    indexEntry.setEmbeddedFileIds(doc.getValues(IndexManager.EMBEDDED_FILE_IDS));
    indexEntry.setAlias(getBooleanValue(doc.get(IndexManager.ALIAS)));
    indexEntry.setScore(scoreDoc.score);
    final String[] paths = doc.getValues(IndexManager.PATH);
    if (paths != null && paths.length > 0) {
      indexEntry.setPaths(Stream.of(paths).toList());
    }
  }

  private void setIndexEntryLanguageData(final MatchingIndexEntry indexEntry, final Document doc) {
    final Collection<String> languages = i18n.getSupportedLanguageCodes();
    for (final String language : languages) {
      indexEntry.setTitle(doc.get(getFieldName(IndexManager.TITLE, language)), language);
      indexEntry.setPreview(doc.get(getFieldName(IndexManager.PREVIEW, language)), language);
      indexEntry.setKeywords(doc.get(getFieldName(IndexManager.KEYWORDS, language)), language);
      String filename = doc.get(getFieldName(IndexManager.FILENAME, language));
      if (StringUtil.isDefined(filename)) {
        indexEntry.setFilename(filename);
      }
    }
  }

  /**
   * Makes a List of MatchingIndexEntry from a lucene hits. All entries found whose startDate is not
   * reached or whose endDate is passed are pruned from the results list.
   */
  private List<MatchingIndexEntry> makeList(TopDocs topDocs, QueryDescription query,
      org.apache.lucene.search.IndexSearcher searcher) throws IOException {
    final List<MatchingIndexEntry> results = new ArrayList<>();
    if (topDocs != null) {
      final StoredFields storedFields = searcher.storedFields();
      for (ScoreDoc scoreDoc : topDocs.scoreDocs) {
        final String requestedLanguage = query.getRequestedLanguage().orElse("*");
        results.add(createMatchingIndexEntry(scoreDoc, requestedLanguage, storedFields));
      }
    }
    return results;
  }

  /**
   * Return a multi-searcher built on the searchers list matching the (space, component) pair set.
   */
  private org.apache.lucene.search.IndexSearcher getSearcher(Set<String> componentIds)
      throws ParseException {
    Set<String> indexPathSet = getIndexPathSet(componentIds);

    List<IndexReader> readers = new ArrayList<>();
    for (String path : indexPathSet) {
      final IndexReader indexReader = getIndexReader(path);
      if (indexReader != null) {
        readers.add(indexReader);
      }
    }
    try {
      return new org.apache.lucene.search.IndexSearcher(
          new MultiReader(readers.toArray(new IndexReader[0])));
    } catch (IOException e) {
      throw new org.silverpeas.core.index.search.model.ParseException(INDEX_SEARCH_ERROR, e);
    }
  }

  /**
   * Return a multi-searcher built on the searchers list matching the (space, component) pair set.
   */
  private org.apache.lucene.search.IndexSearcher getSearcher(QueryDescription query)
      throws ParseException {
    Set<String> indexPathSet = getIndexPathSet(query.getWhereToSearch());
    List<IndexReader> readers = new ArrayList<>();
    for (String path : indexPathSet) {
      IndexReader indexReader = getIndexReader(path);
      if (indexReader != null) {
        readers.add(indexReader);
      }
    }

    // Add searcher from external silverpeas server
    Set<ExternalComponent> extSearchers = query.getExtComponents();
    for (ExternalComponent externalComponent : extSearchers) {
      String externalComponentPath = getExternalComponentPath(externalComponent);
      IndexReader searcher = getIndexReader(externalComponentPath);
      if (searcher != null) {
        readers.add(searcher);
      }
    }
    try {
      return new org.apache.lucene.search.IndexSearcher(
          new MultiReader(readers.toArray(new IndexReader[0])));
    } catch (IOException ioe) {
      throw new org.silverpeas.core.index.search.model.ParseException(INDEX_SEARCH_ERROR, ioe);
    }
  }

  private String getExternalComponentPath(ExternalComponent extComp) {
    final String externalComponentPathPart = IndexFileManager
        .extractComponentPath(extComp.getComponent());
    return extComp.getDataPath() + File.separator + "index" + File.separator +
        externalComponentPathPart + File.separator + "index";
  }

  /**
   * Build the set of all the path to the directories index corresponding the given (space,
   * component) pairs.
   */
  Set<String> getIndexPathSet(Set<String> componentIds) {
    return componentIds.stream()
        .map(componentId -> indexManager.getIndexDirectoryPath(componentId))
        .collect(Collectors.toSet());
  }

  private TermRangeQuery getRangeQueryOnCreationDate(QueryDescription query) {
    LocalDate beginDate = query.getRequestedCreatedAfter();
    LocalDate endDate = query.getRequestedCreatedBefore();
    return getTermRangeQuery(IndexManager.CREATIONDATE, beginDate, endDate);
  }

  private TermRangeQuery getRangeQueryOnLastUpdateDate(QueryDescription query) {
    LocalDate beginDate = query.getRequestedUpdatedAfter();
    LocalDate endDate = query.getRequestedUpdatedBefore();
    return getTermRangeQuery(IndexManager.LASTUPDATEDATE, beginDate, endDate);
  }

  private TermQuery getTermQueryOnAuthor(QueryDescription query) {
    if (!StringUtil.isDefined(query.getRequestedAuthor())) {
      return null;
    }
    Term authorTerm = new Term(IndexManager.CREATIONUSER, query.getRequestedAuthor());
    return new TermQuery(authorTerm);
  }

  private PrefixQuery getTermQueryOnFolder(QueryDescription query) {
    if (!StringUtil.isDefined(query.getRequestedFolder())) {
      return null;
    }
    Term term = new Term(IndexManager.PATH, query.getRequestedFolder());
    return new PrefixQuery(term);
  }

  private TermRangeQuery getTermRangeQuery(String fieldName, LocalDate beginDate,
      LocalDate endDate) {
    if (Objects.isNull(beginDate) && Objects.isNull(endDate)) {
      return null;
    }

    String start = IndexEntry.START_DATE_DEFAULT;
    if (Objects.nonNull(beginDate)) {
      start = DateUtil.formatAsLuceneDate(beginDate);
    }

    String end = IndexEntry.END_DATE_DEFAULT;
    if (Objects.nonNull(endDate)) {
      end = DateUtil.formatAsLuceneDate(endDate);
    }
    return TermRangeQuery.newStringRange(fieldName, start, end, true, true);
  }

  private String formatDate(LocalDate date) {
    return DateUtil.formatAsLuceneDate(date);
  }

  /**
   * Parses the day of a start or of an end of visibility stored in the index. It is stored either
   * with its time or, for the documents indexed before, without.
   */
  private LocalDate parseVisibilityDate(String date) {
    return parseDate(date == null || date.length() <= DAY_LENGTH ? date :
        date.substring(0, DAY_LENGTH));
  }

  private LocalDate parseDate(String date) {
    try {
      return DateUtil.parseFromLucene(date);
    } catch (Exception e) {
      SilverLogger.getLogger(this).warn(e);
    }
    return null;
  }

  private TermInSetQuery getScopeQuery(Set<String> scopes) {
    List<BytesRef> terms = scopes.stream()
        .map(BytesRef::new)
        .toList();
    return new TermInSetQuery(IndexManager.SCOPE, terms);
  }
}
