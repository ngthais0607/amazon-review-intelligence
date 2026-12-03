package ari.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Luật cleaning dùng chung cho subset CLS và SEQ (lượt 1 và lượt 2 của preprocess
 * gọi cùng luật, theo cùng thứ tự, nên cho cùng kết quả).
 *
 * Thứ tự kiểm: trường bắt buộc → timestamp → text rỗng → trùng khóa. Một bản ghi bị
 * loại chỉ tính vào lý do đầu tiên nó vi phạm. Mỗi lượt đọc phải dùng một cleaner mới
 * (bộ nhớ khóa trùng gắn với lượt).
 */
final class ReviewCleaner {

    /** Lý do loại; tên dùng trong manifest và log. */
    enum Drop {
        INVALID_FIELD("drop records with missing or invalid rating/user_id/parent_asin/timestamp/verified_purchase"),
        TIMESTAMP_OUT_OF_RANGE("drop timestamp outside [1996-01-01, 2024-01-01) UTC"),
        EMPTY_TEXT("drop empty title + text after cleaning"),
        DUPLICATE("drop duplicate user_id + parent_asin + timestamp (keep first occurrence)");

        final String description;

        Drop(String description) {
            this.description = description;
        }
    }

    /** Bản ghi đã qua cleaning. */
    static final class Review {
        final String userId;
        final String parentAsin;
        final long timestamp;
        final double rating;
        final boolean verifiedPurchase;
        /**
         * review_text của CLS: chỉ trường {@code text} đã làm sạch, KHÔNG có title, vì
         * title tự sinh kiểu "Five Stars"/"One Star" làm lộ rating (leakage audit với C,
         * 2026-12-02). Có thể rỗng nếu review chỉ có title; CLS bỏ các bản ghi đó.
         */
        final String clsText;

        Review(String userId, String parentAsin, long timestamp, double rating,
               boolean verifiedPurchase, String clsText) {
            this.userId = userId;
            this.parentAsin = parentAsin;
            this.timestamp = timestamp;
            this.rating = rating;
            this.verifiedPurchase = verifiedPurchase;
            this.clsText = clsText;
        }

        /** Nhãn theo CONTRACTS: rating ≥ 4 là Positive. */
        boolean positive() {
            return rating >= 4;
        }
    }

    private static final Pattern BR = Pattern.compile("(?i)<br\\s*/?>");
    private static final Pattern ENTITY = Pattern.compile("&(#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z]{2,8});");
    private static final Map<String, String> NAMED = Map.of(
            "quot", "\"", "amp", "&", "lt", "<", "gt", ">", "apos", "'", "nbsp", " ");

    private final LongIntCounter seenKeys = new LongIntCounter(1 << 22);
    private final Map<Drop, Long> dropped = new EnumMap<>(Drop.class);
    private long kept;

    ReviewCleaner() {
        for (Drop d : Drop.values()) {
            dropped.put(d, 0L);
        }
    }

    /** Trả về bản ghi sạch, hoặc null nếu bị loại (lý do được đếm). */
    Review clean(ObjectNode r) {
        JsonNode rating = r.get("rating");
        JsonNode user = r.get("user_id");
        JsonNode parent = r.get("parent_asin");
        JsonNode ts = r.get("timestamp");
        JsonNode verified = r.get("verified_purchase");
        if (rating == null || !rating.isNumber() || rating.asDouble() < 1 || rating.asDouble() > 5
                || !nonBlankText(user) || !nonBlankText(parent)
                || ts == null || !ts.isIntegralNumber() || !ts.canConvertToLong()
                || verified == null || !verified.isBoolean()) {
            return drop(Drop.INVALID_FIELD);
        }
        long t = ts.asLong();
        if (t < DataProfiler.TS_MIN || t >= DataProfiler.TS_MAX_EXCLUSIVE) {
            return drop(Drop.TIMESTAMP_OUT_OF_RANGE);
        }
        // Luật chung (cả SEQ): loại khi cả title lẫn text đều rỗng sau làm sạch.
        String text = cleanText(textOrEmpty(r.get("text")));
        if (text.isEmpty() && cleanText(textOrEmpty(r.get("title"))).isEmpty()) {
            return drop(Drop.EMPTY_TEXT);
        }
        String key = user.asText() + '\u0000' + parent.asText() + '\u0000' + t;
        if (seenKeys.increment(LongIntCounter.hash64(key)) > 1) {
            return drop(Drop.DUPLICATE);
        }
        kept++;
        return new Review(user.asText(), parent.asText(), t, rating.asDouble(), verified.asBoolean(), text);
    }

    long kept() {
        return kept;
    }

    long dropped(Drop reason) {
        return dropped.get(reason);
    }

    private Review drop(Drop reason) {
        dropped.merge(reason, 1L, Long::sum);
        return null;
    }

    /**
     * Làm sạch một chuỗi: bỏ thẻ {@code <br>}, giải mã entity HTML, bỏ ký tự điều khiển,
     * gộp mọi khoảng trắng thành một dấu cách và trim (khi không có HTML thì giống
     * {@code " ".join(s.split())} của Python).
     */
    static String cleanText(String s) {
        if (s.indexOf('<') >= 0) {
            s = BR.matcher(s).replaceAll(" ");
        }
        if (s.indexOf('&') >= 0) {
            s = decodeEntities(s);
        }
        StringBuilder b = new StringBuilder(s.length());
        boolean pendingSpace = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c) || Character.isSpaceChar(c) || Character.isISOControl(c)) {
                pendingSpace = b.length() > 0;
                continue;
            }
            if (pendingSpace) {
                b.append(' ');
                pendingSpace = false;
            }
            b.append(c);
        }
        return b.toString();
    }

    /** Text sau cleaning tách theo dấu cách đơn nên số token = số dấu cách + 1. */
    static int tokenCount(String reviewText) {
        if (reviewText.isEmpty()) {
            return 0;
        }
        int n = 1;
        for (int i = 0; i < reviewText.length(); i++) {
            if (reviewText.charAt(i) == ' ') {
                n++;
            }
        }
        return n;
    }

    private static String decodeEntities(String s) {
        Matcher m = ENTITY.matcher(s);
        StringBuilder b = new StringBuilder(s.length());
        int last = 0;
        while (m.find()) {
            String body = m.group(1);
            String rep = null;
            if (body.charAt(0) == '#') {
                try {
                    int cp = body.charAt(1) == 'x' || body.charAt(1) == 'X'
                            ? Integer.parseInt(body.substring(2), 16)
                            : Integer.parseInt(body.substring(1));
                    if (Character.isValidCodePoint(cp)) {
                        rep = new String(Character.toChars(cp));
                    }
                } catch (NumberFormatException ignored) {
                    // để nguyên
                }
            } else {
                rep = NAMED.get(body.toLowerCase());
            }
            b.append(s, last, m.start()).append(rep != null ? rep : m.group());
            last = m.end();
        }
        return b.append(s, last, s.length()).toString();
    }

    private static boolean nonBlankText(JsonNode v) {
        return v != null && v.isTextual() && !v.asText().isBlank();
    }

    private static String textOrEmpty(JsonNode v) {
        return v != null && v.isTextual() ? v.asText() : "";
    }
}
