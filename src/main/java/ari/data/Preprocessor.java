package ari.data;

import ari.AppException;
import ari.ExitCode;
import ari.config.AppConfig;
import ari.io.ArffData;
import com.fasterxml.jackson.core.JsonEncoding;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instances;
import weka.core.converters.ArffSaver;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Lượt 2 của DataPipeline: cleaning, subset CLS (train.arff/test.arff) và subset SEQ
 * (seq_reviews.jsonl), mỗi subset một manifest. Đọc file raw đúng 2 lần, không 5-core.
 *
 * <ol>
 *   <li>Lượt 1: cleaning, đếm review sạch mỗi user.</li>
 *   <li>Chọn user SEQ: user có ≥ data.seqMinReviewsPerUser review sạch, lấy ngẫu nhiên
 *       data.seqUsers user (tất định theo seed).</li>
 *   <li>Lượt 2: cleaning lại (cùng luật, cùng thứ tự nên cùng kết quả); reservoir sampling
 *       data.clsSize bản ghi cho CLS; gom review của user đã chọn cho SEQ.</li>
 *   <li>CLS: tách train/test phân tầng theo nhãn với data.testRatio, xuất bằng ArffSaver.
 *       SEQ: gắn platform_group từ metadata, sắp theo user_id rồi timestamp.</li>
 * </ol>
 *
 * Tên file và schema: docs/CONTRACTS.md.
 */
final class Preprocessor {

    static final String TRAIN_ARFF = "train.arff";
    static final String TEST_ARFF = "test.arff";
    static final String CLS_MANIFEST = "cls_manifest.json";
    static final String SEQ_REVIEWS = "seq_reviews.jsonl";
    static final String SEQ_MANIFEST = "seq_manifest.json";
    private static final long PROGRESS_EVERY = 1_000_000L;

    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private final AppConfig.Data cfg;
    private final long seed;
    private final Consumer<String> log;

    Preprocessor(AppConfig config, Consumer<String> log) {
        this.cfg = config.data;
        this.seed = config.seed;
        this.log = log;
        validate(cfg);
    }

    static void validate(AppConfig.Data d) {
        if (d.clsSize < 2) {
            throw AppException.badArgs("Config data.clsSize must be >= 2, got " + d.clsSize);
        }
        if (d.seqUsers < 1) {
            throw AppException.badArgs("Config data.seqUsers must be >= 1, got " + d.seqUsers);
        }
        if (d.seqMinReviewsPerUser < 1) {
            throw AppException.badArgs("Config data.seqMinReviewsPerUser must be >= 1, got "
                    + d.seqMinReviewsPerUser);
        }
        if (!(d.testRatio > 0 && d.testRatio < 1)) {
            throw AppException.badArgs("Config data.testRatio must be in (0, 1), got " + d.testRatio);
        }
    }

    /** Một dòng của seq_reviews.jsonl. */
    private static final class SeqRow {
        final String userId;
        final String parentAsin;
        final long timestamp;
        final double rating;

        SeqRow(ReviewCleaner.Review r) {
            userId = r.userId;
            parentAsin = r.parentAsin;
            timestamp = r.timestamp;
            rating = r.rating;
        }
    }

    void run(Path raw, Path metadata, Path dataDir) {
        String source = raw.getFileName().toString();

        // ---- lượt 1: đếm review sạch mỗi user
        log.accept("preprocess: pass 1 (clean + count reviews per user) " + source);
        ReviewCleaner pass1 = new ReviewCleaner();
        LongIntCounter perUser = new LongIntCounter(1 << 20);
        long[] clsEligible = new long[2];   // [Positive, NonPositive] có text (không title) khác rỗng
        JsonlReader.Stats read1 = new JsonlReader(log).read(raw, (rec, line) -> {
            ReviewCleaner.Review r = pass1.clean(rec);
            if (r != null) {
                perUser.increment(LongIntCounter.hash64(r.userId));
                if (!r.clsText.isEmpty()) {
                    clsEligible[r.positive() ? 0 : 1]++;
                }
            }
            progress("pass 1", line);
        });
        int[] quota = stratifiedQuota(clsEligible[0], clsEligible[1], cfg.clsSize);

        // ---- chọn user cho SEQ
        long[] eligible = perUser.keysWithCountAtLeast(cfg.seqMinReviewsPerUser);
        long[] chosen = chooseUsers(eligible, cfg.seqUsers, seed);
        LongIntCounter chosenSet = new LongIntCounter(chosen.length);
        for (long h : chosen) {
            chosenSet.increment(h);
        }
        log.accept("preprocess: " + eligible.length + " users with >= " + cfg.seqMinReviewsPerUser
                + " clean reviews, chosen " + chosen.length);

        // ---- lượt 2: CLS reservoir + gom SEQ
        log.accept("preprocess: pass 2 (clean + sample CLS + collect SEQ)");
        ReviewCleaner pass2 = new ReviewCleaner();
        // Mỗi nhãn một reservoir với hạn mức theo tỷ lệ nhãn thật → lấy mẫu phân tầng chính xác.
        Reservoir posSample = new Reservoir(quota[0], new Random(seed));
        Reservoir negSample = new Reservoir(quota[1], new Random(seed + 1));
        List<SeqRow> seqRows = new ArrayList<>();
        JsonlReader.Stats read2 = new JsonlReader().read(raw, (rec, line) -> {
            progress("pass 2", line);
            ReviewCleaner.Review r = pass2.clean(rec);
            if (r == null) {
                return;
            }
            if (!r.clsText.isEmpty()) {
                (r.positive() ? posSample : negSample).offer(r);
            }
            if (chosenSet.get(LongIntCounter.hash64(r.userId)) > 0) {
                seqRows.add(new SeqRow(r));
            }
        });
        if (read2.totalLines() != read1.totalLines() || pass2.kept() != pass1.kept()
                || posSample.seen != clsEligible[0] || negSample.seen != clsEligible[1]) {
            throw AppException.runtime("Input file changed between pass 1 and pass 2: " + raw, null);
        }
        if (posSample.items.size() + negSample.items.size() < 2) {
            throw AppException.badInput("Too few clean records with text for CLS in " + raw + ": "
                    + (posSample.items.size() + negSample.items.size()));
        }

        writeCls(posSample.items, negSample.items, clsEligible, pass1, read1, source, dataDir);
        writeSeq(seqRows, eligible.length, chosen.length, pass1, read1, source, metadata, dataDir);
    }

    // ------------------------------------------------------------------ CLS

    /** Reservoir sampling (Algorithm R) cố định dung lượng. */
    private static final class Reservoir {
        final int capacity;
        final Random rng;
        final List<ReviewCleaner.Review> items;
        long seen;

        Reservoir(int capacity, Random rng) {
            this.capacity = capacity;
            this.rng = rng;
            this.items = new ArrayList<>(Math.min(capacity, 1 << 20));
        }

        void offer(ReviewCleaner.Review r) {
            long i = seen++;
            if (i < capacity) {
                items.add(r);
            } else {
                long j = (long) (rng.nextDouble() * (i + 1));
                if (j < capacity) {
                    items.set((int) j, r);
                }
            }
        }
    }

    /**
     * Hạn mức [Positive, NonPositive] cho mẫu {@code size} bản ghi, giữ đúng tỷ lệ nhãn
     * của tập đủ điều kiện. Đủ điều kiện ít hơn {@code size} thì lấy hết.
     */
    static int[] stratifiedQuota(long pos, long neg, int size) {
        long total = pos + neg;
        if (total <= size) {
            return new int[] {(int) pos, (int) neg};
        }
        int qPos = (int) Math.round((double) size * pos / total);
        qPos = (int) Math.min(qPos, pos);
        int qNeg = (int) Math.min(size - qPos, neg);
        return new int[] {qPos, qNeg};
    }

    private void writeCls(List<ReviewCleaner.Review> pos, List<ReviewCleaner.Review> neg, long[] eligible,
                          ReviewCleaner cleaner, JsonlReader.Stats read, String source, Path dataDir) {
        int sampleSize = pos.size() + neg.size();
        Random rng = new Random(seed);
        List<ReviewCleaner.Review> train = new ArrayList<>();
        List<ReviewCleaner.Review> test = new ArrayList<>();
        int[] testCounts = new int[2];
        int k = 0;
        for (List<ReviewCleaner.Review> group : Arrays.asList(pos, neg)) {
            Collections.shuffle(group, rng);
            int nTest = (int) Math.round(group.size() * cfg.testRatio);
            testCounts[k++] = nTest;
            test.addAll(group.subList(0, nTest));
            train.addAll(group.subList(nTest, group.size()));
        }
        Collections.shuffle(train, rng);
        Collections.shuffle(test, rng);

        writeArff(train, "amazon_reviews_cls_train", dataDir.resolve(TRAIN_ARFF));
        writeArff(test, "amazon_reviews_cls_test", dataDir.resolve(TEST_ARFF));

        ObjectNode m = manifest("CLS", source, read, cleaner);
        ArrayNode filters = (ArrayNode) m.get("filters");
        filters.add("review_text uses text only, title dropped (auto titles like 'Five Stars' leak the rating);"
                + " drop records whose cleaned text is empty (CLS only): "
                + (cleaner.kept() - eligible[0] - eligible[1]));
        filters.add("stratified random sample by label (reservoir per label, seed=" + seed + "), data.clsSize="
                + cfg.clsSize + " from " + eligible[0] + " Positive + " + eligible[1] + " NonPositive: "
                + pos.size() + " Positive + " + neg.size() + " NonPositive");
        filters.add("stratified train/test split by label, data.testRatio=" + cfg.testRatio
                + ": train " + train.size() + ", test " + test.size());
        m.put("records_after", sampleSize);
        m.put("train_records", train.size());
        m.put("test_records", test.size());
        ObjectNode labels = m.putObject("label_counts");
        ObjectNode tr = labels.putObject("train");
        tr.put(ArffData.POSITIVE, pos.size() - testCounts[0]);
        tr.put(ArffData.NON_POSITIVE, neg.size() - testCounts[1]);
        ObjectNode te = labels.putObject("test");
        te.put(ArffData.POSITIVE, testCounts[0]);
        te.put(ArffData.NON_POSITIVE, testCounts[1]);
        writeJson(m, dataDir.resolve(CLS_MANIFEST));
        log.accept("preprocess: CLS train " + train.size() + ", test " + test.size());
    }

    private static void writeArff(List<ReviewCleaner.Review> rows, String relation, Path file) {
        ArrayList<Attribute> atts = new ArrayList<>();
        atts.add(new Attribute(ArffData.TEXT, (List<String>) null));
        atts.add(new Attribute(ArffData.VERIFIED, Arrays.asList("true", "false")));
        atts.add(new Attribute(ArffData.LENGTH));
        atts.add(new Attribute(ArffData.LABEL, ArffData.CLASS_VALUES));
        Instances data = new Instances(relation, atts, rows.size());
        data.setClassIndex(data.numAttributes() - 1);
        for (ReviewCleaner.Review r : rows) {
            double[] v = new double[4];
            v[0] = data.attribute(0).addStringValue(r.clsText);
            v[1] = r.verifiedPurchase ? 0 : 1;
            v[2] = ReviewCleaner.tokenCount(r.clsText);
            v[3] = r.positive() ? 0 : 1;
            data.add(new DenseInstance(1.0, v));
        }
        try {
            ArffSaver saver = new ArffSaver();
            saver.setInstances(data);
            saver.setFile(file.toFile());
            saver.writeBatch();
        } catch (IOException e) {
            throw new AppException(ExitCode.RUNTIME_ERROR, "Cannot write ARFF: " + file, e);
        }
    }

    // ------------------------------------------------------------------ SEQ

    private void writeSeq(List<SeqRow> rows, int eligibleUsers, int chosenUsers, ReviewCleaner cleaner,
                          JsonlReader.Stats read, String source, Path metadata, Path dataDir) {
        log.accept("preprocess: loading metadata " + metadata.getFileName());
        PlatformMapper platforms = PlatformMapper.load(metadata, log);

        rows.sort(Comparator.comparing((SeqRow r) -> r.userId)
                .thenComparingLong(r -> r.timestamp)
                .thenComparing(r -> r.parentAsin));

        Map<String, Long> groupCounts = new LinkedHashMap<>();
        for (String g : PlatformMapper.GROUPS) {
            groupCounts.put(g, 0L);
        }
        long noMeta = 0;
        Path out = dataDir.resolve(SEQ_REVIEWS);
        try (JsonGenerator g = mapper.getFactory().createGenerator(out.toFile(), JsonEncoding.UTF8)) {
            g.setPrettyPrinter(null);
            // Mặc định Jackson chèn dấu cách giữa các giá trị gốc; mỗi dòng phải bắt đầu bằng '{'.
            g.setRootValueSeparator(null);
            for (SeqRow r : rows) {
                String group = platforms.group(r.parentAsin);
                groupCounts.merge(group, 1L, Long::sum);
                if (!platforms.hasMetadata(r.parentAsin)) {
                    noMeta++;
                }
                g.writeStartObject();
                g.writeStringField("user_id", r.userId);
                g.writeStringField("parent_asin", r.parentAsin);
                g.writeNumberField("timestamp", r.timestamp);
                g.writeNumberField("rating", r.rating);
                g.writeStringField("platform_group", group);
                g.writeEndObject();
                g.writeRaw('\n');
            }
        } catch (IOException e) {
            throw new AppException(ExitCode.RUNTIME_ERROR, "Cannot write " + out, e);
        }

        ObjectNode m = manifest("SEQ", source, read, cleaner);
        ArrayNode filters = (ArrayNode) m.get("filters");
        filters.add("keep users with >= data.seqMinReviewsPerUser=" + cfg.seqMinReviewsPerUser
                + " clean reviews: " + eligibleUsers + " users");
        filters.add("random users (seed=" + seed + "), data.seqUsers=" + cfg.seqUsers + ": "
                + chosenUsers + " users, " + rows.size() + " reviews");
        filters.add("platform_group from metadata categories[1]; parent_asin without metadata -> Other: "
                + noMeta + " reviews");
        m.put("records_after", rows.size());
        m.put("users", chosenUsers);
        m.put("metadata_source", metadata.getFileName().toString());
        m.put("metadata_products", platforms.products());
        m.put("platform_mapping", PlatformMapper.MAPPING_VERSION);
        ObjectNode gc = m.putObject("platform_group_counts");
        groupCounts.forEach(gc::put);
        writeJson(m, dataDir.resolve(SEQ_MANIFEST));
        log.accept("preprocess: SEQ " + chosenUsers + " users, " + rows.size() + " reviews");
    }

    /**
     * Chọn ngẫu nhiên tất định {@code k} user: xếp hash user theo fmix64(hash ^ seed)
     * rồi lấy k phần tử đầu. Không phụ thuộc thứ tự trong bảng băm.
     */
    static long[] chooseUsers(long[] eligible, int k, long seed) {
        if (eligible.length <= k) {
            return eligible.clone();
        }
        Long[] boxed = new Long[eligible.length];
        for (int i = 0; i < eligible.length; i++) {
            boxed[i] = eligible[i];
        }
        long salt = LongIntCounter.fmix64(seed);
        Arrays.sort(boxed, Comparator.comparingLong((Long h) -> LongIntCounter.fmix64(h ^ salt))
                .thenComparingLong(h -> h));
        long[] out = new long[k];
        for (int i = 0; i < k; i++) {
            out[i] = boxed[i];
        }
        Arrays.sort(out);
        return out;
    }

    // ------------------------------------------------------------------ chung

    /** Manifest theo CONTRACTS, các bước lọc chung kèm số bản ghi bị loại. */
    private ObjectNode manifest(String subset, String source, JsonlReader.Stats read, ReviewCleaner cleaner) {
        ObjectNode m = mapper.createObjectNode();
        m.put("subset", subset);
        m.put("seed", seed);
        m.put("source", source);
        ArrayNode filters = m.putArray("filters");
        filters.add("skip malformed or non-object JSON lines: "
                + (read.malformedRecords() + read.invalidRecords()));
        for (ReviewCleaner.Drop d : ReviewCleaner.Drop.values()) {
            filters.add(d.description + ": " + cleaner.dropped(d));
        }
        m.put("records_before", read.totalLines() - read.emptyLines());
        m.put("records_after", 0);
        m.put("created", Instant.now().toString());
        return m;
    }

    private void writeJson(ObjectNode node, Path file) {
        try {
            mapper.writeValue(file.toFile(), node);
        } catch (IOException e) {
            throw new AppException(ExitCode.RUNTIME_ERROR, "Cannot write " + file, e);
        }
    }

    private void progress(String pass, long line) {
        if (line % PROGRESS_EVERY == 0) {
            log.accept("preprocess: " + pass + " line " + line);
        }
    }
}
