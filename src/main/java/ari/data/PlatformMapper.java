package ari.data;

import com.fasterxml.jackson.databind.JsonNode;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Ánh xạ parent_asin → platform_group từ file metadata (meta_Video_Games.jsonl.gz).
 *
 * Bảng ánh xạ theo quyết định của E (2026-12-02, ghi ở data/data_sources.md, mục
 * "platform_group (E chốt)"). Nguyên tắc: ưu tiên platform cụ thể trước danh mục chung.
 *
 * <ol>
 *   <li>Nếu categories[1] có bảng con ({@link #LEVEL2}) và categories[2] khớp → nhóm đó.
 *       Ví dụ Legacy Systems > PlayStation Systems → PlayStation.</li>
 *   <li>Ngược lại theo categories[1] ({@link #LEVEL1}). Phụ kiện của một platform
 *       (Nintendo Switch > Accessories) đi theo categories[1] nên vào đúng platform.</li>
 *   <li>Không có metadata, danh mục rỗng/thiếu hoặc không khớp → Other.</li>
 * </ol>
 *
 * Mỗi sản phẩm chỉ có một đường dẫn danh mục; trên dữ liệu thật không đường dẫn nào
 * nhắc tới hai họ platform (kiểm 2026-12-02), nên không cần luật "nhiều platform".
 */
final class PlatformMapper {

    static final String MAPPING_VERSION = "E-2026-12-02 (data/data_sources.md, platform_group decided by member E)";

    static final String PLAYSTATION = "PlayStation";
    static final String XBOX = "Xbox";
    static final String NINTENDO = "Nintendo";
    static final String PC = "PC";
    static final String LEGACY = "Legacy";
    static final String ACCESSORIES = "Accessories";
    static final String OTHER = "Other";
    static final List<String> GROUPS = Collections.unmodifiableList(Arrays.asList(
            PLAYSTATION, XBOX, NINTENDO, PC, LEGACY, ACCESSORIES, OTHER));

    /** categories[1] → platform_group. */
    private static final Map<String, String> LEVEL1 = new LinkedHashMap<>();
    /** categories[1] → (categories[2] → platform_group); ưu tiên hơn LEVEL1. */
    private static final Map<String, Map<String, String>> LEVEL2 = new LinkedHashMap<>();
    static {
        level1(PLAYSTATION, "PlayStation 4", "PlayStation 5", "PlayStation Digital Content");
        level1(XBOX, "Xbox One", "Xbox Series X & S", "Xbox Digital Content");
        level1(NINTENDO, "Nintendo Switch");
        level1(PC, "PC", "Mac");
        level1(LEGACY, "Legacy Systems");                // nhánh con không có trong LEVEL2 giữ Legacy
        level1(ACCESSORIES, "Video Games Accessories");  // không có danh mục con trên dữ liệu thật
        level1(OTHER, "Virtual Reality");                // E: VR không mặc định gộp vào PC

        level2("Legacy Systems", "PlayStation Systems", PLAYSTATION);
        level2("Legacy Systems", "Nintendo Systems", NINTENDO);
        level2("Legacy Systems", "Xbox Systems", XBOX);
        level2("Legacy Systems", "Linux Games", PC);
        // Dịch vụ online ghi rõ platform: áp nguyên tắc "platform cụ thể trước" của E.
        level2("Online Game Services", "PlayStation Network", PLAYSTATION);
        level2("Online Game Services", "Xbox Live", XBOX);
        level2("Online Game Services", "Nintendo eShop", NINTENDO);
    }

    private static void level1(String group, String... categories) {
        for (String c : categories) {
            LEVEL1.put(c, group);
        }
    }

    private static void level2(String parent, String child, String group) {
        LEVEL2.computeIfAbsent(parent, k -> new HashMap<>()).put(child, group);
    }

    private final Map<String, String> byParentAsin = new HashMap<>();
    private JsonlReader.Stats metaStats;

    private PlatformMapper() {
    }

    /**
     * Đọc toàn bộ metadata (khoảng 137 nghìn dòng; chỉ giữ parent_asin → nhóm).
     * parent_asin xuất hiện nhiều lần thì giữ dòng đầu.
     */
    static PlatformMapper load(Path metadata, Consumer<String> errorLog) {
        PlatformMapper p = new PlatformMapper();
        p.metaStats = new JsonlReader(errorLog).read(metadata, (m, line) -> {
            JsonNode asin = m.get("parent_asin");
            if (asin != null && asin.isTextual()) {
                p.byParentAsin.putIfAbsent(asin.asText(), groupOf(m.get("categories")));
            }
        });
        return p;
    }

    /** Nhóm của một mảng categories; null hoặc không khớp → Other. */
    static String groupOf(JsonNode categories) {
        if (categories == null || !categories.isArray() || categories.size() < 2
                || !categories.get(1).isTextual()) {
            return OTHER;
        }
        String l1 = categories.get(1).asText();
        Map<String, String> sub = LEVEL2.get(l1);
        if (sub != null && categories.size() > 2 && categories.get(2).isTextual()) {
            String g = sub.get(categories.get(2).asText());
            if (g != null) {
                return g;
            }
        }
        return LEVEL1.getOrDefault(l1, OTHER);
    }

    String group(String parentAsin) {
        return byParentAsin.getOrDefault(parentAsin, OTHER);
    }

    boolean hasMetadata(String parentAsin) {
        return byParentAsin.containsKey(parentAsin);
    }

    int products() {
        return byParentAsin.size();
    }

    JsonlReader.Stats metaStats() {
        return metaStats;
    }
}
