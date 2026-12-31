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

import org.silverpeas.core.index.indexing.model.IndexEntryKey;
import org.silverpeas.core.index.search.model.IndexSearcher.Candidates;
import org.silverpeas.core.index.search.model.MatchingIndexEntry;
import org.silverpeas.core.node.model.NodePK;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Reciprocal rank fusion over authorized results only. Ties favor lexical order. */
final class HybridRanking {
  static final int WINDOW = 50;
  private static final int OFFSET = 60;
  private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");
  private static final Pattern REFERENCE = Pattern.compile("\\p{L}+(?:\\d*-)?\\d+");

  private static final Pattern SYNTAX = Pattern.compile(
      "(?i)(?:^|\\s)(?:AND|OR|NOT)(?:\\s|$)|[\\\"()*+:~^{}\\[\\]\\\\/!&|]|(?:^|\\s)-|\\?(?=\\S)");

  private HybridRanking() {
  }

  static boolean isExcludedFolder(MatchingIndexEntry entry) {
    if (!"Node".equals(entry.getObjectType())) {
      return false;
    }
    var node = new NodePK(entry.getObjectId());
    return node.isTrash() || node.isUnclassed() ||
        (node.isRoot() && SearchEnginePropertiesManager.isHybridRootFolderExcluded());
  }

  static boolean isFreeText(String text) {
    var words = text.strip();
    if (words.endsWith("?") && words.contains(" ")) {
      words = words.substring(0, words.length() - 1).stripTrailing();
    }
    return !words.isBlank() && !words.contains("?") && !SYNTAX.matcher(words).find();
  }

  static List<MatchingIndexEntry> merge(Candidates hits, List<MatchingIndexEntry> allowed) {
    var scores = new HashMap<IndexEntryKey, Float>();
    var keys = new HashSet<IndexEntryKey>();
    allowed.forEach(entry -> keys.add(entry.getPK()));
    addRanks(hits.lexical(), keys, scores);
    addRanks(hits.semantic(), keys, scores);
    var result = new ArrayList<>(allowed);
    result.forEach(entry -> entry.setScore(scores.get(entry.getPK())));
    result.sort(Comparator.comparingDouble(MatchingIndexEntry::getScore).reversed());
    return new ArrayList<>(result.subList(0, Math.min(result.size(), hits.window().maximum())));
  }

  static List<MatchingIndexEntry> lexicalResults(String query, Candidates hits,
      List<MatchingIndexEntry> ranked, Set<String> components) {
    var lexical = hits.lexical().stream().map(MatchingIndexEntry::getPK).collect(Collectors.toSet());
    var terms = words(query);
    var preserved = new ArrayList<MatchingIndexEntry>();
    for (var entry : ranked) {
      if (!lexical.contains(entry.getPK())) {
        continue;
      }
      String text = passage(entry);
      if (!components.contains(entry.getComponent()) || entry.isLinkedObject() || text.isBlank() ||
          (hits.exact().contains(entry.getPK()) &&
              (terms.size() == 1 || Collections.indexOfSubList(words(text), terms) < 0))) {
        preserved.add(entry);
      }
    }
    return preserved;
  }

  static void rerank(String query, List<MatchingIndexEntry> ranked, Set<String> components,
      LocalReranker reranker) {
    int limit = Math.min(ranked.size(), SearchEnginePropertiesManager.rerankingLimit());
    float minimum = SearchEnginePropertiesManager.rerankingMinimumScore();
    boolean filtering = Float.isFinite(minimum);
    if (limit == 0 || (limit == 1 && !filtering)) {
      return;
    }
    var passages = IntStream.range(0, ranked.size())
        .filter(i -> components.contains(ranked.get(i).getComponent()))
        .filter(i -> !ranked.get(i).isLinkedObject())
        .mapToObj(i -> new RankedPassage(i, passage(ranked.get(i))))
        .filter(candidate -> !candidate.text().isBlank())
        .limit(limit)
        .toList();
    if (passages.size() < (filtering ? 1 : 2)) {
      return;
    }
    var positions = passages.stream().map(RankedPassage::position).toList();
    var documents = passages.stream().map(RankedPassage::text).toList();
    reranker.score(query, documents).ifPresent(scores -> {
      var retained = filtering
          ? relevantKeys(query, ranked, positions, documents, scores, minimum) : null;
      reorder(ranked, positions, scores);
      if (retained != null) {
        ranked.removeIf(entry -> !retained.contains(entry.getPK()));
      }
    });
  }

  private record RankedPassage(int position, String text) {
  }

  private static List<String> words(String text) {
    return text == null ? List.of() : WORD.matcher(text.toLowerCase(Locale.ROOT))
        .results().map(m -> m.group()).toList();
  }

  static String passage(MatchingIndexEntry entry) {
    return Stream.of(entry.getTitle(), entry.getPreview(), entry.getKeywords())
        .filter(value -> value != null && !value.isBlank()).distinct()
        .collect(Collectors.joining("\n"));
  }

  static Set<IndexEntryKey> relevantKeys(String query, List<MatchingIndexEntry> ranked,
      List<Integer> positions, List<String> documents, float[] scores, float minimum) {
    // Start empty so lexical matches outside the scored window cannot bypass the threshold.
    var matches = new RelevanceMatches(query);
    for (int i = 0; i < scores.length; i++) {
      if (scores[i] >= minimum) {
        matches.add(ranked.get(positions.get(i)), words(documents.get(i)));
      }
    }
    return matches.preferredKeys();
  }

  private static final class RelevanceMatches {
    private final List<String> terms;
    private final List<String> significant;
    private final boolean reference;
    private final Set<IndexEntryKey> retained = new HashSet<>();
    private final Set<IndexEntryKey> exact = new HashSet<>();
    private final Set<IndexEntryKey> local = new HashSet<>();
    private final Set<IndexEntryKey> topical = new HashSet<>();

    RelevanceMatches(String query) {
      terms = words(query);
      significant = terms.stream().filter(word -> word.length() >= 4).distinct().toList();
      reference = REFERENCE.matcher(query.strip()).matches();
    }

    void add(MatchingIndexEntry entry, List<String> tokens) {
      if (prefixOnly(tokens)) {
        return;
      }
      var key = entry.getPK();
      retained.add(key);
      boolean shortPhrase = terms.size() >= 2 && terms.size() <= 3;
      if ((reference || shortPhrase) && Collections.indexOfSubList(tokens, terms) >= 0) {
        exact.add(key);
      }
      if (matchesLocation(entry)) {
        local.add(key);
        var topic = terms.get(terms.size() - 3);
        if (topic.length() >= 3 && (tokens.contains(topic) || tokens.contains(topic + "s"))) {
          topical.add(key);
        }
      }
    }

    Set<IndexEntryKey> preferredKeys() {
      if (reference || !exact.isEmpty()) {
        return exact;
      }
      if (!local.isEmpty()) {
        return topical.isEmpty() ? local : topical;
      }
      return retained;
    }

    // Reject a long prefix collision only in the absence of a full significant word.
    // Candidates with no lexical overlap at all remain eligible as paraphrases.
    private boolean prefixOnly(List<String> tokens) {
      return !significant.isEmpty() && Collections.disjoint(significant, tokens) &&
          significant.stream().anyMatch(term -> tokens.stream().anyMatch(
              token -> token.length() >= 2 * term.length() && token.startsWith(term)));
    }

    // Only interpret a trailing French "à X" as a place when both fields corroborate it.
    private boolean matchesLocation(MatchingIndexEntry entry) {
      int size = terms.size();
      if (size < 3 || !"à".equals(terms.get(size - 2))) {
        return false;
      }
      var place = terms.getLast();
      return place.length() >= 3 && words(entry.getTitle()).contains(place) &&
          words(entry.getPreview()).contains(place);
    }
  }

  private static void reorder(List<MatchingIndexEntry> ranked, List<Integer> positions,
      float[] scores) {
    // Preserve the original score scale for downstream sorting and keep other slots fixed.
    var ordered = IntStream.range(0, scores.length).boxed()
        .sorted(Comparator.<Integer>comparingDouble(i -> scores[i]).reversed())
        .map(positions::get).map(ranked::get).toList();
    var originalScores = positions.stream().map(i -> ranked.get(i).getScore()).toList();
    for (int i = 0; i < positions.size(); i++) {
      var entry = ordered.get(i);
      entry.setScore(originalScores.get(i));
      ranked.set(positions.get(i), entry);
    }
  }

  private static void addRanks(List<MatchingIndexEntry> entries, Set<IndexEntryKey> allowed,
      Map<IndexEntryKey, Float> scores) {
    var seen = new HashSet<IndexEntryKey>();
    for (var entry : entries) {
      var key = entry.getPK();
      if (allowed.contains(key) && seen.add(key)) {
        scores.merge(key, 1f / (OFFSET + seen.size()), Float::sum);
      }
    }
  }
}
