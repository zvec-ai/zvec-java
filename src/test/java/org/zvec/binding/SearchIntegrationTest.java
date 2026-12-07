package org.zvec.binding;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end search integration tests that require the native zvec_c_api
 * library: FTS-only collections, hybrid (vector + FTS) ranking, and multi-query
 * fan-out over several sub-queries.
 */
class SearchIntegrationTest extends TestSupport {

    // ------------------------------------------------------------------ FTS-only collection

    @Test
    void testFtsOnlyCollection(@TempDir Path dir) {
        CollectionSchema schema = new CollectionSchema("fts_only");
        try (FieldSchema title = new FieldSchema("title", DataType.STRING, false, 0)) {
            schema.addField(title);
        }
        try (FieldSchema content = new FieldSchema("content", DataType.STRING, false, 0)) {
            try (IndexParams fts = IndexParams.createFTS("standard", new String[]{"lowercase"}, null)) {
                content.setIndexParams(fts);
            }
            schema.addField(content);
        }

        String path = dir.resolve("coll").toString();
        try (Collection coll = Zvec.createAndOpen(path, schema, null)) {
            schema.close();

            List<Doc> docs = new ArrayList<>();
            docs.add(makeDoc("pk_0", "hello world", "intro"));
            docs.add(makeDoc("pk_1", "hello foo bar", "guide"));
            docs.add(makeDoc("pk_2", "hello baz", "tips"));
            docs.add(makeDoc("pk_3", "hello hello", "more"));
            docs.add(makeDoc("pk_4", "nothing relevant", "other"));
            Collection.WriteResult wr = coll.insert(docs);
            Doc.freeDocs(docs);
            assertEquals(5, wr.successCount, "all docs should insert");
            coll.flush();

            List<Doc> hits = ftsQuery(coll, "hello");
            try {
                assertFalse(hits.isEmpty(), "FTS must match 'hello'");
                Set<String> matched = new HashSet<>();
                for (Doc d : hits) {
                    matched.add(d.getPK());
                }
                assertTrue(matched.contains("pk_0"), "pk_0 should match hello");
                assertTrue(matched.contains("pk_3"), "pk_3 should match hello");
                assertFalse(matched.contains("pk_4"), "pk_4 has no hello");
            } finally {
                Doc.freeDocs(hits);
            }

            List<Doc> none = ftsQuery(coll, "missing_term_xyz");
            try {
                assertTrue(none.isEmpty(), "nonexistent term should return empty");
            } finally {
                Doc.freeDocs(none);
            }
        }
    }

    // ------------------------------------------------------ FTS `code` token filter

    /**
     * The {@code code} token filter, added in zvec v0.9.0, emits the complete
     * identifier with its connectors stripped plus its camelCase, acronym and
     * snake_case subwords, so a source identifier becomes searchable by the
     * parts a plain tokenizer would swallow. It has to run before
     * {@code lowercase}, because that is where the case boundaries are.
     */
    @Test
    void testFtsCodeTokenFilter(@TempDir Path dir) {
        CollectionSchema schema = new CollectionSchema("fts_code_filter");
        try (FieldSchema title = new FieldSchema("title", DataType.STRING, false, 0)) {
            schema.addField(title);
        }
        try (FieldSchema content = new FieldSchema("content", DataType.STRING, false, 0)) {
            try (IndexParams fts = IndexParams.createFTS(
                    "standard", new String[]{"code", "lowercase"}, null)) {
                content.setIndexParams(fts);
            }
            schema.addField(content);
        }

        String path = dir.resolve("coll").toString();
        try (Collection coll = Zvec.createAndOpen(path, schema, null)) {
            schema.close();

            List<Doc> docs = new ArrayList<>();
            docs.add(makeDoc("pk_0", "call getHTTP_response to refresh the cache", "camel"));
            docs.add(makeDoc("pk_1", "a snake_case helper parses identifiers", "snake"));
            docs.add(makeDoc("pk_2", "unrelated prose about vector databases", "plain"));
            Collection.WriteResult wr = coll.insert(docs);
            Doc.freeDocs(docs);
            assertEquals(3, wr.successCount, "all docs should insert");
            coll.flush();

            // "http" is reachable only through the acronym subword of
            // getHTTP_response, and "gethttpresponse" only as that identifier
            // whole with its connector stripped and lowercased. "snake" is a
            // snake_case subword. "databases" pins an ordinary prose token the
            // filter must leave alone.
            assertEquals(Collections.singleton("pk_0"), ftsMatchedPks(coll, "http"),
                    "the code filter must expose the acronym subword");
            assertEquals(Collections.singleton("pk_0"), ftsMatchedPks(coll, "gethttpresponse"),
                    "the code filter must keep the complete identifier");
            assertEquals(Collections.singleton("pk_1"), ftsMatchedPks(coll, "snake"),
                    "the code filter must expose the snake_case subword");
            assertEquals(Collections.singleton("pk_2"), ftsMatchedPks(coll, "databases"),
                    "ordinary tokens must survive the code filter");
        }
    }

    // ------------------------------------------- jieba FTS on the embedded dictionary

    /**
     * Chinese full-text search through the {@code jieba} tokenizer, with no
     * dictionary configured anywhere: the default dictionary and HMM model are
     * embedded in the native library (zvec &ge; v0.8.0) and decompressed on
     * first use. Before that they had to be shipped alongside the library and
     * registered explicitly, so this is what proves the embedded defaults are
     * really wired up - a missing dictionary fails index creation or leaves the
     * query matching nothing.
     */
    @Test
    void testJiebaFtsOnEmbeddedDict(@TempDir Path dir) {
        CollectionSchema schema = new CollectionSchema("jieba_fts");
        try (FieldSchema title = new FieldSchema("title", DataType.STRING, false, 0)) {
            schema.addField(title);
        }
        try (FieldSchema content = new FieldSchema("content", DataType.STRING, false, 0)) {
            // No extra_params: no "jieba_dict_dir", so the embedded default
            // dictionary is the only source the tokenizer can use.
            try (IndexParams fts = IndexParams.createFTS("jieba", null, null)) {
                content.setIndexParams(fts);
            }
            schema.addField(content);
        }

        String path = dir.resolve("coll").toString();
        try (Collection coll = Zvec.createAndOpen(path, schema, null)) {
            schema.close();

            List<Doc> docs = new ArrayList<>();
            docs.add(makeDoc("pk_0", "向量数据库支持全文检索", "db"));
            docs.add(makeDoc("pk_1", "分布式系统需要高可用", "dist"));
            docs.add(makeDoc("pk_2", "plain ascii document", "ascii"));
            Collection.WriteResult wr = coll.insert(docs);
            Doc.freeDocs(docs);
            assertEquals(3, wr.successCount, "all docs should insert");
            coll.flush();

            List<Doc> hits = ftsQuery(coll, "数据库");
            try {
                Set<String> matched = new HashSet<>();
                for (Doc d : hits) {
                    matched.add(d.getPK());
                }
                assertTrue(matched.contains("pk_0"), "jieba must match 数据库 in pk_0, got " + matched);
                assertFalse(matched.contains("pk_1"), "pk_1 has no 数据库");
                assertFalse(matched.contains("pk_2"), "pk_2 is ascii only");
            } finally {
                Doc.freeDocs(hits);
            }

            List<Doc> other = ftsQuery(coll, "分布式");
            try {
                Set<String> matched = new HashSet<>();
                for (Doc d : other) {
                    matched.add(d.getPK());
                }
                assertTrue(matched.contains("pk_1"), "jieba must match 分布式 in pk_1, got " + matched);
                assertFalse(matched.contains("pk_0"), "pk_0 has no 分布式");
            } finally {
                Doc.freeDocs(other);
            }

            List<Doc> none = ftsQuery(coll, "不存在的词语");
            try {
                assertTrue(none.isEmpty(), "a term in no document should return empty");
            } finally {
                Doc.freeDocs(none);
            }
        }
    }

    // ------------------------------------------------------------------ Hybrid vector + FTS

    @Test
    void testHybridVectorAndFts(@TempDir Path dir) {
        CollectionSchema schema = new CollectionSchema("hybrid");
        try (FieldSchema vec = new FieldSchema("vec", DataType.VECTOR_FP32, false, 4)) {
            try (IndexParams hnsw = IndexParams.createHNSW(MetricType.COSINE, 16, 200)) {
                vec.setIndexParams(hnsw);
            }
            schema.addField(vec);
        }
        try (FieldSchema content = new FieldSchema("content", DataType.STRING, false, 0)) {
            try (IndexParams fts = IndexParams.createFTS("standard", new String[]{"lowercase"}, null)) {
                content.setIndexParams(fts);
            }
            schema.addField(content);
        }

        String path = dir.resolve("coll").toString();
        try (Collection coll = Zvec.createAndOpen(path, schema, null)) {
            schema.close();

            // Insert docs where vector similarity and text relevance disagree.
            List<Doc> docs = new ArrayList<>();
            docs.add(makeHybridDoc("pk_0", vecOf(0), "zvec database"));
            docs.add(makeHybridDoc("pk_1", vecOf(1), "java binding"));
            docs.add(makeHybridDoc("pk_2", vecOf(2), "zvec java binding"));
            docs.add(makeHybridDoc("pk_3", vecOf(3), "unrelated text"));
            Collection.WriteResult wr = coll.insert(docs);
            Doc.freeDocs(docs);
            assertEquals(4, wr.successCount);
            coll.flush();

            try (MultiQuery mq = new MultiQuery()) {
                mq.setTopk(10);

                try (SubQuery vecSq = new SubQuery()) {
                    vecSq.setFieldName("vec");
                    vecSq.setQueryVector(vecOf(2)); // closest to pk_2
                    mq.addSubQuery(vecSq);
                }

                try (SubQuery ftsSq = new SubQuery()) {
                    ftsSq.setFieldName("content");
                    try (FtsPayload fts = new FtsPayload()) {
                        fts.setMatchString("zvec");
                        ftsSq.setFts(fts);
                    }
                    mq.addSubQuery(ftsSq);
                }

                mq.setRerankRrf(60);

                List<Doc> results = coll.query(mq);
                try {
                    assertFalse(results.isEmpty(), "hybrid query should return results");
                    Set<String> pks = new HashSet<>();
                    for (Doc d : results) {
                        pks.add(d.getPK());
                    }
                    // pk_2 matches both vector near q=2 and text "zvec" -> should appear.
                    assertTrue(pks.contains("pk_2"), "pk_2 must be in hybrid results");
                } finally {
                    Doc.freeDocs(results);
                }
            }
        }
    }

    @Test
    void testMultiQueryVectorOnly(@TempDir Path dir) {
        try (Collection coll = openIndexed(dir, "multi_vec")) {
            insertGraded(coll, 8);
            coll.flush();

            try (MultiQuery mq = new MultiQuery()) {
                mq.setTopk(3);
                mq.setIncludeVector(true);
                mq.setOutputFields(new String[]{"num"});

                try (SubQuery sq1 = new SubQuery()) {
                    sq1.setFieldName("vec");
                    sq1.setQueryVector(vecOf(3));
                    mq.addSubQuery(sq1);
                }

                try (SubQuery sq2 = new SubQuery()) {
                    sq2.setFieldName("vec");
                    sq2.setQueryVector(vecOf(2));
                    mq.addSubQuery(sq2);
                }

                List<Doc> results = coll.query(mq);
                try {
                    assertEquals(3, results.size(), "topk should be respected");
                    assertEquals("pk_3", results.get(0).getPK(), "exact vector match first");
                    assertEquals(3, results.get(0).getInt32Field("num"));
                } finally {
                    Doc.freeDocs(results);
                }
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private List<Doc> ftsQuery(Collection coll, String term) {
        try (VectorQuery vq = new VectorQuery()) {
            vq.setFieldName("content");
            vq.setTopK(10);
            vq.setOutputFields(new String[]{"title", "content"});
            try (FtsPayload fts = new FtsPayload()) {
                fts.setMatchString(term);
                vq.setFts(fts);
            }
            return coll.query(vq);
        }
    }

    private Set<String> ftsMatchedPks(Collection coll, String term) {
        List<Doc> hits = ftsQuery(coll, term);
        try {
            Set<String> pks = new HashSet<>();
            for (Doc d : hits) {
                pks.add(d.getPK());
            }
            return pks;
        } finally {
            Doc.freeDocs(hits);
        }
    }

    private Doc makeDoc(String pk, String content, String title) {
        Doc d = new Doc();
        d.setPK(pk);
        d.addStringField("content", content);
        if (title != null) {
            d.addStringField("title", title);
        }
        return d;
    }

    private Doc makeHybridDoc(String pk, float[] vec, String content) {
        Doc d = new Doc();
        d.setPK(pk);
        d.addVectorFP32Field("vec", vec);
        d.addStringField("content", content);
        return d;
    }
}
