package ari.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Tích lũy thống kê của file review raw trong một lượt đọc (lượt 1 của DataPipeline).
 * Bộ nhớ không phụ thuộc số dòng, chỉ phụ thuộc số user và số khóa phân biệt
 * (xem {@link LongIntCounter}). Không làm cleaning; chỉ đếm cái mà cleaning sẽ loại.
 *
 * Schema output: docs/CONTRACTS.md, mục "data_profile.json".
 */
final class DataProfiler {

    /** Khoảng timestamp hợp lệ [1996-01-01, 2024-01-01) UTC, millisecond (data/data_sources.md). */
    static final long TS_MIN = 820454400000L;
    static final long TS_MAX_EXCLUSIVE = 1704067200000L;

    /** Histogram số token chính xác tới ngưỡng này; lớn hơn dồn vào ô cuối (max vẫn chính xác). */
    private static final int TOKEN_HIST_CAP = 10_000;
    /** Phân bố số review mỗi user: chính xác tới ngưỡng này, lớn hơn gộp thành một ô. */
    private static final int PER_USER_CAP = 50;

    private enum Kind { NUMBER, INTEGER, STRING, BOOLEAN, ARRAY }

    private static final Map<String, Kind> FIELDS = new LinkedHashMap<>();
    static {
        FIELDS.put("rating", Kind.NUMBER);
        FIELDS.put("title", Kind.STRING);
        FIELDS.put("text", Kind.STRING);
        FIELDS.put("images", Kind.ARRAY);
        FIELDS.put("asin", Kind.STRING);
        FIELDS.put("parent_asin", Kind.STRING);
        FIELDS.put("user_id", Kind.STRING);
        FIELDS.put("timestamp", Kind.INTEGER);
        FIELDS.put("helpful_vote", Kind.INTEGER);
        FIELDS.put("verified_purchase", Kind.BOOLEAN);
    }

    private long records;
    /** [present, missing, wrongType] theo thứ tự của FIELDS. */
    private final long[][] fieldCounts = new long[FIELDS.size()][3];

    private final Map<String, Long> ratingDist = new TreeMap<>();
    private long ratingInvalid;
    private long positive;
    private long nonPositive;

    private final long[] tokenHist = new long[TOKEN_HIST_CAP + 1];
    private long tokenCount;
    private long tokenSum;
    private long tokenMin = Long.MAX_VALUE;
    private long tokenMax = Long.MIN_VALUE;
    private long emptyTitleAndText;

    private long tsMin = Long.MAX_VALUE;
    private long tsMax = Long.MIN_VALUE;
    private long tsOutOfRange;
    private final Map<Integer, Long> byYear = new TreeMap<>();

    private final LongIntCounter users = new LongIntCounter(1 << 20);
    private final LongIntCounter recordKeys = new LongIntCounter(1 << 22);
    private long duplicateRecords;

    void accept(ObjectNode r) {
        records++;
        int f = 0;
        for (Map.Entry<String, Kind> e : FIELDS.entrySet()) {
            JsonNode v = r.get(e.getKey());
            if (v == null || v.isNull()) {
                fieldCounts[f][1]++;
            } else if (hasKind(v, e.getValue())) {
                fieldCounts[f][0]++;
            } else {
                fieldCounts[f][2]++;
            }
            f++;
        }

        JsonNode rating = r.get("rating");
        if (rating != null && rating.isNumber() && rating.asDouble() >= 1 && rating.asDouble() <= 5) {
            double v = rating.asDouble();
            ratingDist.merge(String.valueOf(v), 1L, Long::sum);
            if (v >= 4) {
                positive++;
            } else {
                nonPositive++;
            }
        } else {
            ratingInvalid++;
        }

        String title = textOrEmpty(r.get("title"));
        String text = textOrEmpty(r.get("text"));
        if (title.isBlank() && text.isBlank()) {
            emptyTitleAndText++;
        }
        long tokens = ReviewCleaner.tokenCount(ReviewCleaner.cleanText(text));   // = text_length (CLS không dùng title)
        tokenCount++;
        tokenSum += tokens;
        tokenMin = Math.min(tokenMin, tokens);
        tokenMax = Math.max(tokenMax, tokens);
        tokenHist[(int) Math.min(tokens, TOKEN_HIST_CAP)]++;

        JsonNode ts = r.get("timestamp");
        boolean tsOk = ts != null && ts.isIntegralNumber() && ts.canConvertToLong();
        if (tsOk) {
            long t = ts.asLong();
            tsMin = Math.min(tsMin, t);
            tsMax = Math.max(tsMax, t);
            if (t < TS_MIN || t >= TS_MAX_EXCLUSIVE) {
                tsOutOfRange++;
            }
            byYear.merge(Instant.ofEpochMilli(t).atZone(ZoneOffset.UTC).getYear(), 1L, Long::sum);
        }

        JsonNode user = r.get("user_id");
        JsonNode parent = r.get("parent_asin");
        if (user != null && user.isTextual()) {
            users.increment(LongIntCounter.hash64(user.asText()));
            if (tsOk && parent != null && parent.isTextual()) {
                String key = user.asText() + '\u0000' + parent.asText() + '\u0000' + ts.asLong();
                if (recordKeys.increment(LongIntCounter.hash64(key)) > 1) {
                    duplicateRecords++;
                }
            }
        }
    }

    long records() {
        return records;
    }

    ObjectNode toJson(ObjectMapper mapper, int minReviewsPerUser) {
        ObjectNode root = mapper.createObjectNode();
        root.put("records", records);

        ObjectNode fields = root.putObject("fields");
        int f = 0;
        for (Map.Entry<String, Kind> e : FIELDS.entrySet()) {
            ObjectNode o = fields.putObject(e.getKey());
            o.put("expectedType", e.getValue().name().toLowerCase());
            o.put("present", fieldCounts[f][0]);
            o.put("missing", fieldCounts[f][1]);
            o.put("wrongType", fieldCounts[f][2]);
            f++;
        }

        ObjectNode rating = root.putObject("rating");
        ObjectNode dist = rating.putObject("distribution");
        ratingDist.forEach(dist::put);
        rating.put("invalid", ratingInvalid);
        ObjectNode label = root.putObject("label");
        label.put("Positive", positive);
        label.put("NonPositive", nonPositive);

        ObjectNode tok = root.putObject("reviewTextTokens");
        tok.put("definition", "tokens of cleaned text without title, same as ARFF text_length");
        tok.put("emptyTitleAndText", emptyTitleAndText);
        if (tokenCount > 0) {
            tok.put("min", tokenMin);
            tok.put("max", tokenMax);
            tok.put("mean", Math.round(tokenSum * 100.0 / tokenCount) / 100.0);
            tok.put("p50", percentile(0.50));
            tok.put("p90", percentile(0.90));
            tok.put("p99", percentile(0.99));
        }

        ObjectNode ts = root.putObject("timestamp");
        ts.put("unit", "epoch_millis_utc");
        if (tsMin <= tsMax) {
            ts.put("min", tsMin);
            ts.put("max", tsMax);
            ts.put("minIso", Instant.ofEpochMilli(tsMin).toString());
            ts.put("maxIso", Instant.ofEpochMilli(tsMax).toString());
        }
        ts.put("outOfRange1996to2023", tsOutOfRange);
        ObjectNode years = ts.putObject("byYear");
        byYear.forEach((y, n) -> years.put(String.valueOf(y), n));

        root.set("users", usersJson(mapper, minReviewsPerUser));

        ObjectNode dup = root.putObject("duplicates");
        dup.put("key", "user_id + parent_asin + timestamp");
        dup.put("records", duplicateRecords);
        return root;
    }

    private ObjectNode usersJson(ObjectMapper mapper, int minReviews) {
        long[] perUser = new long[PER_USER_CAP + 2];   // ô cuối: > PER_USER_CAP
        long[] atLeast = new long[2];                 // [users, reviews] có >= minReviews
        int[] maxReviews = {0};
        users.forEachCount(n -> {
            perUser[Math.min(n, PER_USER_CAP + 1)]++;
            maxReviews[0] = Math.max(maxReviews[0], n);
            if (n >= minReviews) {
                atLeast[0]++;
                atLeast[1] += n;
            }
        });
        ObjectNode u = mapper.createObjectNode();
        u.put("distinct", users.size());
        u.put("countMethod", "64-bit hash of user_id");
        u.put("maxReviewsPerUser", maxReviews[0]);
        ObjectNode hist = u.putObject("reviewsPerUser");
        for (int n = 1; n <= PER_USER_CAP; n++) {
            if (perUser[n] > 0) {
                hist.put(String.valueOf(n), perUser[n]);
            }
        }
        if (perUser[PER_USER_CAP + 1] > 0) {
            hist.put(">" + PER_USER_CAP, perUser[PER_USER_CAP + 1]);
        }
        ObjectNode al = u.putObject("withAtLeastMinReviews");
        al.put("minReviews", minReviews);
        al.put("users", atLeast[0]);
        al.put("reviews", atLeast[1]);
        return u;
    }

    /** Giá trị nhỏ nhất v sao cho ít nhất p·n bản ghi có số token ≤ v. */
    private long percentile(double p) {
        long need = (long) Math.ceil(p * tokenCount);
        long seen = 0;
        for (int v = 0; v < tokenHist.length; v++) {
            seen += tokenHist[v];
            if (seen >= need) {
                return v;
            }
        }
        return TOKEN_HIST_CAP;
    }

    private static boolean hasKind(JsonNode v, Kind k) {
        switch (k) {
            case NUMBER: return v.isNumber();
            case INTEGER: return v.isIntegralNumber();
            case STRING: return v.isTextual();
            case BOOLEAN: return v.isBoolean();
            case ARRAY: return v.isArray();
            default: return false;
        }
    }

    private static String textOrEmpty(JsonNode v) {
        return v != null && v.isTextual() ? v.asText() : "";
    }
}
