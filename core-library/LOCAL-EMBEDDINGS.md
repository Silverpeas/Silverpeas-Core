# Local embeddings for hybrid search

The optional CPU provider uses [multilingual-e5-small](https://huggingface.co/intfloat/multilingual-e5-small/tree/614241f622f53c4eeff9890bdc4f31cfecc418b3)
(MIT). Model files are external to the build. For an AVX512 VNNI host, install the following
files from this revision under `$SILVERPEAS_HOME/models/multilingual-e5-small/`.

| Source | Local name | SHA-256 |
| --- | --- | --- |
| tokenizer.json | tokenizer.json | 0b44a9d7b51c3c62626640cda0e2c2f70fdacdc25bbbd68038369d14ebdf4c39 |
| onnx/model_qint8_avx512_vnni.onnx | model.onnx | dd476dd0c2514e9b9be83aeb3853fac0763e0bdf4a71645407587d77c48a2d88 |

Set `RUST_FLAVOR=cpu` in the server environment before starting WildFly to use the bundled
DJL tokenizer. Allow the server account to extract native libraries to its cache and temporary
directory. Set `search.hybrid.enabled=true` in `searchEngineSettings.properties` to enable
the provider. It loads the model on the first nonblank input. If loading or inference fails,
the provider falls back to lexical search. The next request after 60 seconds retries loading.
Documents indexed during the outage need reindexing to acquire their missing vectors.

Run the optional real-model test from the repository root with Java 21:

```sh
RUST_FLAVOR=cpu DJL_OFFLINE=true mvn -pl core-library -am test \
  -Dtest=VectorIndexingTest,LocalEmbeddingServiceTest,SearchEnginePropertiesManagerTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -De5.test.directory="$SILVERPEAS_HOME/models/multilingual-e5-small"
```

## Lucene indexing

When enabled, indexing adds one normalized 384-dimensional vector to each eligible Lucene
document (field `embedding_e5_small_v1`, dot product). Titles, previews, keywords and text
are combined before file enrichment. File streams and linked attachments are excluded.
Long text is split into passages that fit the E5 token window. Their normalized vectors
are weighted by token count, summed and normalized. Queries use at most 512 tokens.
Trailing question marks are ignored only when embedding a query.

Existing documents acquire vectors on their next indexing. Reindex existing content for
full coverage. A replacement written without a vector removes the previous vector.
Disabling the feature does not purge vectors from unchanged documents.

## Hybrid contribution search

SearchService routes local free-text searches through the contribution search API.
The existing lexical API remains available for specialized consumers. Explicit Lucene
syntax, structured field queries, administrative and external searches remain lexical.
Only components in the requested user scope with a ComponentAuthorization handler
participate in vector retrieval. The directory and special indexes remain lexical.

Both candidate lists use the same scope, visibility, date, author, folder, form and
taxonomy restrictions. A taxonomy query with no matching contribution returns no
results. The service checks the final intersection again by contribution identity.
The engine deduplicates by Lucene entry key and checks resource permissions before
computing reciprocal rank fusion (offset 60, lexical order breaks ties). The initial
vector window is 50. If fewer than 50 authorized results remain and the vector window
was full, it doubles up to maxResults. Vector retrieval itself has no minimum similarity threshold.
Missing vectors leave lexical hits available. No user-specific ranking is cached.

## Optional local reranking

The [multilingual mMARCO cross-encoder](https://huggingface.co/cross-encoder/mmarco-mMiniLMv2-L12-H384-v1/tree/1427fd652930e4ba29e8149678df786c240d8825)
is distributed under Apache-2.0. On an AVX512 VNNI host install the following files from
that revision in `$SILVERPEAS_HOME/models/mmarco-mMiniLMv2-L12-H384-v1/`.

| Source | Local name | SHA-256 |
| --- | --- | --- |
| tokenizer.json | tokenizer.json | 62c24cdc13d4c9952d63718d6c9fa4c287974249e16b7ade6d5a85e7bbb75626 |
| onnx/model_qint8_avx512_vnni.onnx | model.onnx | 1825907d6c1a9001ff78124780bbde20a614a8c3df3b63409cf3c72c6fe5c8b4 |

Keep `RUST_FLAVOR=cpu` in the server environment. To enable the optional stage, configure
`searchEngineSettings.properties` and restart the application.

```properties
search.hybrid.enabled = true
search.hybrid.reranking.enabled = true
search.hybrid.reranking.maxResults = 10
```

Reranking defaults to off. In fixed mode, the window defaults to 10 and is capped at 50. Only authorized,
non-linked contributions from semantic components within the window are eligible. Each pair
contains the query, stored title and preview, truncated to 512 tokens in total.
Keywords are included only when available on the result. Lucene currently indexes the
keywords field without storing it.
No extra index or reindexing is required for this stage. By default at least two eligible results are needed.
Set `search.hybrid.reranking.minScore` to a raw model logit to filter even single hits.
Blank, invalid or non-finite values disable both score filtering and text checks in fixed
and progressive mode. Calibrate per model and corpus (local example below).
Authorized lexical hits outside the model's scope, linked hits and hits without a passage
are kept separately. For a single alphanumeric term, all authorized lexical matches are
preserved, including titles and descriptions. For two or three words, this protection
applies to phrase matches absent from the model passage (e.g. unstored keywords or body text). These results precede scored hits and consume no scoring slots. The overall Lucene
result limit still applies. If no pair can be scored or inference
fails, the original fallback is preserved. Explicit Lucene syntax bypasses this stage.

The threshold also enables conservative text checks on the visible candidate window.
Whole words are compared case-insensitively. A prefix of at most half a token, without
another full word of four or more characters, can indicate a false match. Pure semantic
paraphrases can still qualify. Standalone letter-number references such as RH-042 or volume15614 require
matching consecutive tokens. A complete two- or three-word sequence, when found, takes
precedence over partial hits. For French queries ending in “à X”, X must occur in both
the title and preview of at least one passing result to narrow by location. Within these
results a match on the preceding term (or its plural in s) takes priority when available.
These heuristics can reduce recall. They do not recognize arbitrary place names or
inspect full attachment text.
Hybrid results always omit trash and unclassified folders regardless of their labels.
The root folder is excluded by default. Set `search.hybrid.excludeRootFolder = false`
in `searchEngineSettings.properties` to allow it in results. Publications at the root
remain searchable in either case, subject to access rights and filters.
Scores are computed sequentially with one shared CPU session. The cross-encoder determines
the order within eligible slots, preserving the original score scale for subsequent sorting.
Ties keep the original order. If loading or inference fails, the fused ranking is preserved
and the next scoring request after 60 seconds retries loading the model.

## Progressive reranking

In addition to enabling hybrid search and reranking, configure the following in
`searchEngineSettings.properties`. Keep `search.hybrid.reranking.maxResults` positive.
The following example uses the local evaluation threshold. Tune it for your own data.

```properties
search.hybrid.reranking.progressive.enabled = true
search.hybrid.reranking.batchSize = 15
search.hybrid.reranking.maxCandidates = 150
search.hybrid.reranking.cache.ttlSeconds = 180
search.hybrid.reranking.minScore = -1.5
```

Progressive mode defaults to off. It scores up to one batch per request (1–50 candidates),
with a total budget of 1–1000 candidates per search. The initial vector query requests
at least 50 neighbours and targets the configured total budget. Results accumulate in
batch order, with relevance ordering inside each batch. Already displayed hits keep their
positions under the default relevance sort. The threshold and text checks can leave a
batch empty. A cursor indicates unevaluated candidates, not a guaranteed extra hit.

The Core results page offers a button on the last page of the currently loaded results.
For REST, use the usual GET /services/search. Repeat the same query and filters with the
value of the X-Silverpeas-Next-Cursor response header in the rerankingCursor parameter.
Replace the previous list with the cumulative JSON array. Stop when the header is absent.
Retries with the same cursor return the same prefix while the cache entry is valid.
An expired or mismatched cursor normally restarts on the first batch and sets
X-Silverpeas-Search-Restarted to true. A failed model on a later batch keeps validated
results only. Explicit Lucene syntax continues to use the lexical path.

Every request repeats retrieval and authorization. The application-local LRU holds at
most 256 rankings. It stores scores, cursors and positions, with a fixed lifetime of
1–3600 seconds from creation. The key fingerprints the user, request, ordered authorized
lexical prefix, candidate identities and scoring inputs. Changes that alter these inputs cannot reuse
the old ranking. Restarting the instance discards the cache. Use session affinity with
multiple nodes. Loading later batches avoids rescoring earlier pairs, but still incurs
Lucene retrieval, access control and response serialization.

Run the search tests from the repository root with both models installed:

```sh
RUST_FLAVOR=cpu DJL_OFFLINE=true mvn -pl core-services/search -am test \
  -Dreranker.test.directory="$SILVERPEAS_HOME/models/mmarco-mMiniLMv2-L12-H384-v1" \
  -Dtest=ProgressiveRankingTest,LocalRerankerTest,HybridSearchTest,SearchServiceTest,VectorIndexingTest,LocalEmbeddingServiceTest,SearchEnginePropertiesManagerTest,VisibilityPeriodSearchTest,FormSearchTest,LastUpdateDateSearchTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -De5.test.directory="$SILVERPEAS_HOME/models/multilingual-e5-small"
```
