package ari.data;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class ReviewCleanerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static ObjectNode rec(String json) throws Exception {
        return (ObjectNode) MAPPER.readTree(json);
    }

    private static final String OK = "{\"rating\": 5.0, \"title\": \"T\", \"text\": \"x\", \"user_id\": \"U\","
            + " \"parent_asin\": \"P\", \"timestamp\": 1500000000000, \"verified_purchase\": true}";

    @Test
    void cleanTextRemovesBrDecodesEntitiesAndCollapsesSpace() {
        assertEquals("Great game Loved it", ReviewCleaner.cleanText("  Great  game <br />Loved<BR>it\n"));
        assertEquals("He said \"wow\" & left <3 'ok'",
                ReviewCleaner.cleanText("He said &#34;wow&quot; &amp; left &lt;3 &#x27;ok&#39;"));
        assertEquals("café &unknown;", ReviewCleaner.cleanText("caf&#233; &unknown;"));
        assertEquals("a b", ReviewCleaner.cleanText("a \u0001 \tb"));
        assertEquals("", ReviewCleaner.cleanText(" <br/><br />&nbsp;"));
    }

    @Test
    void tokenCountMatchesWhitespaceSplit() {
        assertEquals(0, ReviewCleaner.tokenCount(""));
        assertEquals(1, ReviewCleaner.tokenCount("one"));
        assertEquals(3, ReviewCleaner.tokenCount(ReviewCleaner.cleanText(" a  b c ")));
    }

    @Test
    void clsTextHasNoTitle() throws Exception {
        ReviewCleaner.Review r = new ReviewCleaner().clean(rec(OK.replace("\"T\"", "\"Five Stars\"")));
        assertEquals("x", r.clsText);
        // Chỉ có title: vẫn sạch theo luật chung (SEQ dùng được) nhưng clsText rỗng
        ReviewCleaner.Review titleOnly = new ReviewCleaner().clean(rec(OK.replace("\"x\"", "\"<br />\"")));
        assertNotNull(titleOnly);
        assertEquals("", titleOnly.clsText);
    }

    @Test
    void stratifiedQuotaKeepsLabelRatio() {
        assertArrayEquals(new int[] {37, 13}, Preprocessor.stratifiedQuota(216, 79, 50));
        assertArrayEquals(new int[] {216, 79}, Preprocessor.stratifiedQuota(216, 79, 20000));
        assertArrayEquals(new int[] {14897, 5103}, Preprocessor.stratifiedQuota(3404000, 1166000, 20000));
        assertArrayEquals(new int[] {0, 10}, Preprocessor.stratifiedQuota(0, 100, 10));
    }

    @Test
    void dropReasonsAreCountedInOrder() throws Exception {
        ReviewCleaner c = new ReviewCleaner();
        assertNotNull(c.clean(rec(OK)));
        assertNull(c.clean(rec(OK)));                                                   // trùng khóa
        assertNull(c.clean(rec(OK.replace("5.0", "0.5"))));                             // rating ngoài [1,5]
        assertNull(c.clean(rec(OK.replace("\"U\"", "\"  \""))));                        // user_id rỗng
        assertNull(c.clean(rec(OK.replace("true", "\"yes\""))));                        // verified sai kiểu
        assertNull(c.clean(rec(OK.replace("1500000000000", "631152000000"))));          // năm 1990
        assertNull(c.clean(rec(OK.replace("\"T\"", "\"\"").replace("\"x\"", "\"<br />\""))));   // text rỗng
        // Text rỗng nhưng cùng khóa: tính là EMPTY_TEXT, không phải DUPLICATE (luật đầu tiên vi phạm)
        assertEquals(1, c.dropped(ReviewCleaner.Drop.DUPLICATE));
        assertEquals(3, c.dropped(ReviewCleaner.Drop.INVALID_FIELD));
        assertEquals(1, c.dropped(ReviewCleaner.Drop.TIMESTAMP_OUT_OF_RANGE));
        assertEquals(1, c.dropped(ReviewCleaner.Drop.EMPTY_TEXT));
        assertEquals(1, c.kept());
    }

    @Test
    void timestampBoundsAreHalfOpen() throws Exception {
        ReviewCleaner c = new ReviewCleaner();
        assertNotNull(c.clean(rec(OK.replace("1500000000000", "820454400000"))));      // 1996-01-01 giữ
        assertNull(c.clean(rec(OK.replace("1500000000000", "1704067200000"))));        // 2024-01-01 loại
    }

    private static String group(String... categories) throws Exception {
        return PlatformMapper.groupOf(MAPPER.valueToTree(categories));
    }

    /** Bảng của E (data/data_sources.md, mục "platform_group (E chốt)"). */
    @Test
    void platformMappingFollowsMemberEDecision() throws Exception {
        // 1. Phụ kiện của một platform đi theo platform; phụ kiện chung → Accessories
        assertEquals("Nintendo", group("Video Games", "Nintendo Switch", "Accessories", "Controllers"));
        assertEquals("PlayStation", group("Video Games", "PlayStation 5", "Accessories"));
        assertEquals("Xbox", group("Video Games", "Xbox One", "Accessories", "Headsets"));
        assertEquals("Accessories", group("Video Games", "Video Games Accessories"));
        // 2. Legacy theo hệ sinh thái nếu xác định được, còn lại Legacy
        assertEquals("PlayStation", group("Video Games", "Legacy Systems", "PlayStation Systems", "PlayStation 2"));
        assertEquals("Nintendo", group("Video Games", "Legacy Systems", "Nintendo Systems", "Nintendo 64"));
        assertEquals("Xbox", group("Video Games", "Legacy Systems", "Xbox Systems", "Xbox 360"));
        assertEquals("PC", group("Video Games", "Legacy Systems", "Linux Games"));
        assertEquals("Legacy", group("Video Games", "Legacy Systems", "Sega Systems", "Dreamcast"));
        assertEquals("Legacy", group("Video Games", "Legacy Systems", "Atari Systems"));
        assertEquals("Legacy", group("Video Games", "Legacy Systems", "Microconsoles", "Playstation TV"));
        assertEquals("Legacy", group("Video Games", "Legacy Systems"));
        // 3. Mac → PC; VR → Other
        assertEquals("PC", group("Video Games", "Mac", "Games"));
        assertEquals("PC", group("Video Games", "PC", "Games"));
        assertEquals("Other", group("Video Games", "Virtual Reality", "Standalone Hardware", "Headsets"));
        // Platform cụ thể trước danh mục chung
        assertEquals("PlayStation", group("Video Games", "Online Game Services", "PlayStation Network"));
        assertEquals("Xbox", group("Video Games", "Online Game Services", "Xbox Live"));
        assertEquals("Nintendo", group("Video Games", "Online Game Services", "Nintendo eShop"));
        assertEquals("Other", group("Video Games", "Online Game Services"));
        // Rỗng, không xác định, thiếu metadata → Other
        assertEquals("Other", PlatformMapper.groupOf(MAPPER.readTree("[]")));
        assertEquals("Other", group("Video Games"));
        assertEquals("Other", PlatformMapper.groupOf(null));
        assertEquals("Other", group("Video Games", "Game Genre of the Month"));
        assertEquals("Other", PlatformMapper.groupOf(MAPPER.readTree("[\"Video Games\", 5]")));
    }
}
