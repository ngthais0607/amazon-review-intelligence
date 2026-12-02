package ari.data;

import ari.AppException;
import ari.ExitCode;
import ari.cli.Cli;
import ari.config.AppConfig;
import ari.io.ArffData;
import ari.io.PathResolver;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import weka.core.Instance;
import weka.core.Instances;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Số kỳ vọng tính độc lập bằng Python theo cùng luật cleaning (xem PROGRESS.md),
 * và đối chiếu với fixtures/train.arff + test.arff do scripts/make_fixtures.py sinh.
 */
class PreprocessorTest {

    private static final Path RAW = Paths.get("fixtures/reviews_300.jsonl");
    private static final Path META = Paths.get("fixtures/meta.jsonl");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TempDir
    Path tmp;

    private Path run(String name, AppConfig config) throws Exception {
        return run(name, RAW, config);
    }

    private Path run(String name, Path raw, AppConfig config) throws Exception {
        Path out = tmp.resolve(name);
        new AmazonDataPipeline().preprocess(raw, META, out, config);
        return out.resolve("data");
    }

    /** Mỗi dòng ARFF thành chuỗi "text|verified|length|label" để so như multiset. */
    private static List<String> rows(Instances data) {
        List<String> out = new ArrayList<>();
        for (Instance i : data) {
            out.add(i.stringValue(0) + "|" + i.stringValue(1) + "|" + (int) i.value(2) + "|" + i.stringValue(3));
        }
        return out;
    }

    private static int count(Instances data, String label) {
        int n = 0;
        for (Instance i : data) {
            if (i.stringValue(data.numAttributes() - 1).equals(label)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Cài lại độc lập, đơn giản, luật của scripts/make_fixtures.py (is_clean) nhưng
     * review_text chỉ lấy text, không title: " ".join(text.split()).
     */
    private static List<String> expectedClsRows() throws IOException {
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String line : Files.readAllLines(RAW, StandardCharsets.UTF_8)) {
            JsonNode r = MAPPER.readTree(line);
            JsonNode ts = r.get("timestamp");
            if (ts == null || ts.asLong() < 820454400000L || ts.asLong() >= 1704067200000L) {
                continue;
            }
            if ((r.get("title").asText() + " " + r.get("text").asText()).trim().isEmpty()) {
                continue;
            }
            if (!seen.add(r.get("user_id").asText() + "|" + r.get("parent_asin").asText() + "|" + ts.asLong())) {
                continue;
            }
            String text = String.join(" ", r.get("text").asText().trim().split("\\s+"));
            if (text.isEmpty()) {
                continue;
            }
            out.add(text + "|" + r.get("verified_purchase").asBoolean() + "|" + text.split(" ").length + "|"
                    + (r.get("rating").asDouble() >= 4 ? "Positive" : "NonPositive"));
        }
        return out;
    }

    // ---- CLS --------------------------------------------------------------

    @Test
    void clsMatchesIndependentImplementationRowForRow() throws Exception {
        Path data = run("out", new AppConfig());
        Instances train = ArffData.load(data.resolve(Preprocessor.TRAIN_ARFF));   // đúng schema CONTRACTS
        Instances test = ArffData.load(data.resolve(Preprocessor.TEST_ARFF));
        assertEquals(236, train.numInstances());
        assertEquals(59, test.numInstances());
        assertEquals(43, count(test, "Positive"));    // round(216 * 0.2)
        assertEquals(16, count(test, "NonPositive")); // round(79 * 0.2)
        assertEquals(null, train.equalHeadersMsg(test));

        List<String> ours = rows(train);
        ours.addAll(rows(test));
        List<String> expected = expectedClsRows();
        Collections.sort(ours);
        Collections.sort(expected);
        assertEquals(expected, ours);
    }

    /** Mỗi dòng của ta = một dòng ARFF Python (title + text) bỏ phần title ở đầu. */
    @Test
    void clsRowsAreFixtureRowsWithoutTitle() throws Exception {
        Path data = run("out", new AppConfig());
        List<Instance> python = new ArrayList<>(ArffData.load(Paths.get("fixtures/train.arff")));
        python.addAll(ArffData.load(Paths.get("fixtures/test.arff")));
        assertEquals(295, python.size());
        for (String f : Arrays.asList(Preprocessor.TRAIN_ARFF, Preprocessor.TEST_ARFF)) {
            for (Instance ours : ArffData.load(data.resolve(f))) {
                String text = ours.stringValue(0);
                boolean found = python.stream().anyMatch(p -> p.stringValue(0).endsWith(" " + text)
                        && p.stringValue(1).equals(ours.stringValue(1))
                        && p.stringValue(3).equals(ours.stringValue(3))
                        && p.value(2) > ours.value(2));
                assertTrue(found, "no fixture row ends with: " + text);
            }
        }
    }

    @Test
    void noAutoStarTitleLeaksIntoText() throws Exception {
        // Title "Five Stars" ghép vào text sẽ làm lộ rating; CLS chỉ dùng text.
        Path raw = tmp.resolve("stars.jsonl");
        Files.write(raw, Arrays.asList(
                "{\"rating\": 5.0, \"title\": \"Five Stars\", \"text\": \"great\", \"user_id\": \"U1\","
                        + " \"parent_asin\": \"P1\", \"timestamp\": 1500000000000, \"verified_purchase\": true}",
                "{\"rating\": 1.0, \"title\": \"One Star\", \"text\": \"bad game\", \"user_id\": \"U2\","
                        + " \"parent_asin\": \"P2\", \"timestamp\": 1500000000000, \"verified_purchase\": false}",
                "{\"rating\": 2.0, \"title\": \"Two Stars\", \"text\": \" \", \"user_id\": \"U3\","
                        + " \"parent_asin\": \"P3\", \"timestamp\": 1500000000000, \"verified_purchase\": true}"),
                StandardCharsets.UTF_8);
        AppConfig c = new AppConfig();
        c.data.testRatio = 0.5;
        Path data = run("stars", raw, c);
        List<String> all = rows(ArffData.load(data.resolve(Preprocessor.TRAIN_ARFF)));
        all.addAll(rows(ArffData.load(data.resolve(Preprocessor.TEST_ARFF))));
        Collections.sort(all);
        assertEquals(Arrays.asList("bad game|false|2|NonPositive", "great|true|1|Positive"), all);
        // Dòng chỉ có title vẫn sạch (không bị luật chung loại) nhưng bị loại khỏi CLS và có trong audit
        String f = MAPPER.readTree(data.resolve(Preprocessor.CLS_MANIFEST).toFile()).get("filters").toString();
        assertTrue(f.contains("drop records whose cleaned text is empty (CLS only): 1"), f);
    }

    @Test
    void clsManifestHasAuditCounts() throws Exception {
        JsonNode m = MAPPER.readTree(run("out", new AppConfig()).resolve(Preprocessor.CLS_MANIFEST).toFile());
        assertEquals("CLS", m.get("subset").asText());
        assertEquals(42, m.get("seed").asLong());
        assertEquals("reviews_300.jsonl", m.get("source").asText());
        assertEquals(300, m.get("records_before").asLong());
        assertEquals(295, m.get("records_after").asLong());
        assertEquals(236, m.get("train_records").asLong());
        assertEquals(59, m.get("test_records").asLong());
        assertEquals(173, m.at("/label_counts/train/Positive").asLong());
        assertEquals(63, m.at("/label_counts/train/NonPositive").asLong());
        assertTrue(m.get("created").asText().endsWith("Z"));
        String f = m.get("filters").toString();
        // 1 thiếu timestamp, 1 năm 1990, 2 text rỗng, 1 bản sao (fixtures/README.md)
        assertTrue(f.contains("skip malformed or non-object JSON lines: 0"), f);
        assertTrue(f.contains("verified_purchase: 1"), f);
        assertTrue(f.contains("UTC: 1"), f);
        assertTrue(f.contains("after cleaning: 2"), f);
        assertTrue(f.contains("(keep first occurrence): 1"), f);
    }

    @Test
    void smallClsSizeSamplesFromCleanRecords() throws Exception {
        AppConfig c = new AppConfig();
        c.data.clsSize = 50;
        c.data.testRatio = 0.3;
        Path data = run("out", c);
        Instances train = ArffData.load(data.resolve(Preprocessor.TRAIN_ARFF));
        Instances test = ArffData.load(data.resolve(Preprocessor.TEST_ARFF));
        assertEquals(50, train.numInstances() + test.numInstances());
        // Lấy mẫu phân tầng chính xác: round(50 * 216 / 295) = 37 Positive, 13 NonPositive
        assertEquals(37, count(train, "Positive") + count(test, "Positive"));
        assertEquals(13, count(train, "NonPositive") + count(test, "NonPositive"));
        assertEquals(Math.round(37 * 0.3) + Math.round(13 * 0.3), test.numInstances());

        Set<String> allClean = new HashSet<>(expectedClsRows());
        for (String r : rows(train)) {
            assertTrue(allClean.contains(r), "not a clean record: " + r);
        }
    }

    @Test
    void outputIsDeterministicForSameSeedAndDiffersForOtherSeed() throws Exception {
        AppConfig c = new AppConfig();
        c.data.clsSize = 100;
        c.data.seqUsers = 10;
        Path a = run("a", c);
        Path b = run("b", c);
        for (String f : Arrays.asList(Preprocessor.TRAIN_ARFF, Preprocessor.TEST_ARFF, Preprocessor.SEQ_REVIEWS)) {
            assertArrayEquals(Files.readAllBytes(a.resolve(f)), Files.readAllBytes(b.resolve(f)), f);
        }
        c.seed = 7;
        Path other = run("other", c);
        assertNotEquals(Files.readAllLines(a.resolve(Preprocessor.TRAIN_ARFF)),
                Files.readAllLines(other.resolve(Preprocessor.TRAIN_ARFF)));
        assertNotEquals(Files.readAllLines(a.resolve(Preprocessor.SEQ_REVIEWS)),
                Files.readAllLines(other.resolve(Preprocessor.SEQ_REVIEWS)));
    }

    @Test
    void gzipInputGivesSameOutput() throws Exception {
        Path gz = tmp.resolve("raw.jsonl.gz");
        try (OutputStream o = new GZIPOutputStream(Files.newOutputStream(gz))) {
            Files.copy(RAW, o);
        }
        Path plain = run("plain", new AppConfig());
        Path zipped = run("zipped", gz, new AppConfig());
        for (String f : Arrays.asList(Preprocessor.TRAIN_ARFF, Preprocessor.TEST_ARFF, Preprocessor.SEQ_REVIEWS)) {
            assertArrayEquals(Files.readAllBytes(plain.resolve(f)), Files.readAllBytes(zipped.resolve(f)), f);
        }
    }

    // ---- SEQ --------------------------------------------------------------

    @Test
    void seqReviewsFollowContract() throws Exception {
        Path data = run("out", new AppConfig());
        List<String> lines = Files.readAllLines(data.resolve(Preprocessor.SEQ_REVIEWS), StandardCharsets.UTF_8);
        assertEquals(239, lines.size());   // 40 user có >= 5 review sạch

        Map<String, Integer> perUser = new HashMap<>();
        Map<String, Integer> groups = new HashMap<>();
        String prevUser = "";
        long prevTs = Long.MIN_VALUE;
        for (String line : lines) {
            assertTrue(line.startsWith("{\"user_id\":") && line.endsWith("}"), "not one JSON object per line: " + line);
            JsonNode r = MAPPER.readTree(line);
            List<String> keys = new ArrayList<>();
            for (Iterator<String> it = r.fieldNames(); it.hasNext(); ) {
                keys.add(it.next());
            }
            assertEquals(Arrays.asList("user_id", "parent_asin", "timestamp", "rating", "platform_group"), keys);
            assertTrue(r.get("timestamp").isIntegralNumber());
            assertTrue(r.get("rating").isFloatingPointNumber());
            assertTrue(PlatformMapper.GROUPS.contains(r.get("platform_group").asText()));
            String u = r.get("user_id").asText();
            long ts = r.get("timestamp").asLong();
            int cmp = u.compareTo(prevUser);
            assertTrue(cmp > 0 || (cmp == 0 && ts >= prevTs), "not sorted by user_id, timestamp: " + line);
            prevUser = u;
            prevTs = ts;
            perUser.merge(u, 1, Integer::sum);
            groups.merge(r.get("platform_group").asText(), 1, Integer::sum);
        }
        assertEquals(40, perUser.size());
        assertTrue(perUser.values().stream().allMatch(n -> n >= 5));
        assertEquals(60, groups.get("PlayStation"));
        assertEquals(58, groups.get("Xbox"));
        // 26 Nintendo Switch + 23 Legacy Systems > Nintendo Systems (luật của E)
        assertEquals(49, groups.get("Nintendo"));
        assertEquals(21, groups.get("PC"));
        assertEquals(null, groups.get("Legacy"));
        assertEquals(51, groups.get("Other"));   // gồm 27 review của 3 sản phẩm không có metadata
    }

    @Test
    void seqManifestHasAuditCounts() throws Exception {
        JsonNode m = MAPPER.readTree(run("out", new AppConfig()).resolve(Preprocessor.SEQ_MANIFEST).toFile());
        assertEquals("SEQ", m.get("subset").asText());
        assertEquals(300, m.get("records_before").asLong());
        assertEquals(239, m.get("records_after").asLong());
        assertEquals(40, m.get("users").asLong());
        assertEquals(27, m.get("metadata_products").asLong());
        assertEquals(0, m.at("/platform_group_counts/Accessories").asLong());
        assertTrue(m.get("platform_mapping").asText().contains("member E"));
        assertEquals(0, m.at("/platform_group_counts/Legacy").asLong());
        assertEquals(49, m.at("/platform_group_counts/Nintendo").asLong());
        String f = m.get("filters").toString();
        assertTrue(f.contains("-> Other: 27 reviews"), f);
        assertTrue(f.contains(">= data.seqMinReviewsPerUser=5 clean reviews: 40 users"), f);
    }

    @Test
    void seqUsersLimitsChosenUsers() throws Exception {
        AppConfig c = new AppConfig();
        c.data.seqUsers = 7;
        List<String> lines = Files.readAllLines(run("out", c).resolve(Preprocessor.SEQ_REVIEWS));
        Set<String> users = new HashSet<>();
        for (String l : lines) {
            users.add(MAPPER.readTree(l).get("user_id").asText());
        }
        assertEquals(7, users.size());
    }

    @Test
    void chooseUsersIsDeterministicSubset() {
        long[] eligible = new long[1000];
        for (int i = 0; i < eligible.length; i++) {
            eligible[i] = LongIntCounter.hash64("user" + i);
        }
        Arrays.sort(eligible);
        long[] a = Preprocessor.chooseUsers(eligible, 100, 42);
        assertArrayEquals(a, Preprocessor.chooseUsers(eligible, 100, 42));
        assertEquals(100, a.length);
        assertEquals(100, Arrays.stream(a).distinct().count());
        assertTrue(Arrays.stream(a).allMatch(h -> Arrays.binarySearch(eligible, h) >= 0));
        assertNotEquals(Arrays.toString(a), Arrays.toString(Preprocessor.chooseUsers(eligible, 100, 7)));
        assertEquals(1000, Preprocessor.chooseUsers(eligible, 5000, 42).length);
    }

    // ---- lỗi ----------------------------------------------------------------

    @Test
    void badConfigIsBadArguments() {
        AppConfig c = new AppConfig();
        c.data.testRatio = 1.0;
        AppException e = assertThrows(AppException.class, () -> run("out", c));
        assertEquals(ExitCode.BAD_ARGUMENTS, e.exitCode());
        assertTrue(e.getMessage().contains("data.testRatio"), e.getMessage());
    }

    @Test
    void missingMetadataIsBadInput() {
        AppException e = assertThrows(AppException.class, () -> new AmazonDataPipeline()
                .preprocess(RAW, tmp.resolve("no meta.jsonl"), tmp.resolve("out"), new AppConfig()));
        assertEquals(ExitCode.BAD_INPUT, e.exitCode());
        assertTrue(e.getMessage().contains("no meta.jsonl"), e.getMessage());
    }

    @Test
    void cliPreprocessWritesAllContractFiles() throws IOException {
        Path work = Files.createDirectories(tmp.resolve("thu muc lam viec"));
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        Cli cli = new Cli(new PrintStream(new ByteArrayOutputStream(), true), new PrintStream(err, true),
                new PathResolver(work));
        int code = cli.execute(new String[] {"preprocess",
                "--raw", RAW.toAbsolutePath().toString(), "--meta", META.toAbsolutePath().toString()});
        assertEquals(0, code, new String(err.toByteArray(), StandardCharsets.UTF_8));
        Path data = work.resolve("output/data");
        for (String f : Arrays.asList(Preprocessor.TRAIN_ARFF, Preprocessor.TEST_ARFF, Preprocessor.CLS_MANIFEST,
                Preprocessor.SEQ_REVIEWS, Preprocessor.SEQ_MANIFEST)) {
            assertTrue(Files.size(data.resolve(f)) > 0, f);
        }
    }
}
