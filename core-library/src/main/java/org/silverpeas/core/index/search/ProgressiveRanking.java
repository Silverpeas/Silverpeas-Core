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

import org.silverpeas.core.index.search.model.MatchingIndexEntry;
import org.silverpeas.core.index.search.model.QueryDescription;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.stream.IntStream;

/** Cache only scores and positions, never the documents or the authorization decision. */
final class ProgressiveRanking {
  private static final int CAPACITY = 256;
  private final LinkedHashMap<String, Ranking> cache = new LinkedHashMap<>(16, 0.75f, true);
  private final LongSupplier clock;

  ProgressiveRanking() {
    this(System::nanoTime);
  }

  ProgressiveRanking(LongSupplier clock) {
    this.clock = clock;
  }

  void rank(QueryDescription query, List<MatchingIndexEntry> ranked,
      List<MatchingIndexEntry> preserved, Set<String> components,
      LocalReranker model, int batchSize, int maximum) {
    var candidates = new ArrayList<MatchingIndexEntry>();
    var passages = new ArrayList<String>();
    for (var entry : ranked) {
      if (components.contains(entry.getComponent()) && !entry.isLinkedObject()) {
        var passage = HybridRanking.passage(entry);
        if (!passage.isBlank()) {
          candidates.add(entry);
          passages.add(passage);
          if (candidates.size() == maximum) {
            break;
          }
        }
      }
    }
    if (candidates.isEmpty()) {
      return;
    }
    float minimum = SearchEnginePropertiesManager.rerankingMinimumScore();
    var key = fingerprint(query, candidates, preserved, passages, batchSize, minimum);
    var ranking = lookup(key);
    var indices = ranking.evaluate(query, candidates, passages, model, batchSize, minimum);
    if (indices != null) {
      // Preserve the order of previous pages even if a later document scores higher.
      var slots = candidates.stream().map(MatchingIndexEntry::getScore).toList();
      ranked.clear();
      for (int index : indices) {
        var entry = candidates.get(index);
        entry.setScore(slots.get(ranked.size()));
        ranked.add(entry);
      }
    }
  }

  private synchronized Ranking lookup(String key) {
    long now = clock.getAsLong();
    long ttl = TimeUnit.SECONDS.toNanos(SearchEnginePropertiesManager.rerankingCacheSeconds());
    cache.values().removeIf(value -> now - value.created >= ttl);
    var result = cache.computeIfAbsent(key, ignored -> new Ranking(now));
    if (cache.size() > CAPACITY) {
      cache.pollFirstEntry();
    }
    return result;
  }

  // Bind the cursor to fresh ACL-filtered Lucene output, including the exact model inputs.
  private static String fingerprint(QueryDescription q, List<MatchingIndexEntry> candidates,
      List<MatchingIndexEntry> preserved, List<String> passages, int batchSize, float minimum) {
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      update(digest, q.getSearchingUser(), q.getQuery(), q.getRequestedLanguage(),
          q.getRequestedCreatedAfter(), q.getRequestedCreatedBefore(), q.getRequestedUpdatedAfter(),
          q.getRequestedUpdatedBefore(), q.getRequestedFolder(), q.getRequestedAuthor(),
          q.getRequestedFormName(), q.getTaxonomyPosition(), batchSize, minimum,
          q.getWhereToSearch().size());
      q.getWhereToSearch().stream().sorted().forEach(id -> update(digest, id));
      // A changed lexical prefix shifts every page, even with identical model inputs.
      update(digest, preserved.size());
      preserved.forEach(entry -> update(digest, entry.getPK()));
      for (int i = 0; i < candidates.size(); i++) {
        var entry = candidates.get(i);
        update(digest, entry.getPK(), entry.getTitle(), entry.getPreview(), passages.get(i));
      }
      return HexFormat.of().formatHex(digest.digest());
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private static void update(MessageDigest digest, Object... fields) {
    for (Object field : fields) {
      if (field == null) {
        digest.update((byte) 0);
      } else {
        var value = field.toString();
        digest.update((value.length() + ":").getBytes(StandardCharsets.UTF_8));
        digest.update(value.getBytes(StandardCharsets.UTF_8));
      }
    }
  }

  private static final class Ranking {
    private final long created;
    private final List<String> cursors = new ArrayList<>();
    private final List<Integer> order = new ArrayList<>();
    private final List<Integer> sizes = new ArrayList<>();
    private float[] scores = new float[0];

    Ranking(long created) {
      this.created = created;
    }

    // Serialize only identical searches. A replay returns the same prefix without another inference.
    synchronized List<Integer> evaluate(QueryDescription query, List<MatchingIndexEntry> candidates,
        List<String> passages, LocalReranker model, int batchSize, float minimum) {
      String cursor = query.getRerankingCursor();
      int page = cursor == null ? 0 : cursors.indexOf(cursor) + 1;
      boolean restarted = cursor != null && page == 0;
      if (page == sizes.size()) {
        int start = scores.length;
        int end = Math.min(start + batchSize, passages.size());
        var result = model.score(query.getQuery(), passages.subList(start, end));
        if (result.isEmpty()) {
          // No cache entry on initial failure. Never expose the unevaluated tail on continuation.
          query.setRerankingProgress(null, restarted);
          return page == 0 ? null : List.copyOf(order);
        }
        var batch = result.get();
        var combined = Arrays.copyOf(scores, end);
        System.arraycopy(batch, 0, combined, start, batch.length);
        var retained = Float.isFinite(minimum) ? HybridRanking.relevantKeys(query.getQuery(), candidates,
            IntStream.range(0, end).boxed().toList(), passages, combined, minimum) : null;
        IntStream.range(start, end).boxed()
            .filter(i -> retained == null || retained.contains(candidates.get(i).getPK()))
            .sorted(Comparator.<Integer>comparingDouble(i -> combined[i]).reversed())
            .forEachOrdered(order::add);
        scores = combined;
        sizes.add(order.size());
        if (end < passages.size()) {
          cursors.add(UUID.randomUUID().toString());
        }
      }
      query.setRerankingProgress(page < cursors.size() ? cursors.get(page) : null, restarted);
      return List.copyOf(order.subList(0, sizes.get(page)));
    }
  }
}
