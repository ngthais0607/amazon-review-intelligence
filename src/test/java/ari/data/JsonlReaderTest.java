package ari.data;

import ari.AppException;
import ari.ExitCode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class JsonlReaderTest {

    private static final Path FIXTURE = Paths.get("fixtures/reviews_300.jsonl");

    @TempDir
    Path tmp;

    /** Đọc, gom object hợp lệ và số dòng tương ứng. */
    private static final class Collected {
        final List<ObjectNode> records = new ArrayList<>();
        final List<Long> lines = new ArrayList<>();
        final List<String> log = new ArrayList<>();
        JsonlReader.Stats stats;
    }

    private static Collected read(Path file) {
        Collected c = new Collected();
        c.stats = new JsonlReader(c.log::add).read(file, (rec, line) -> {
            c.records.add(rec);
            c.lines.add(line);
        });
        return c;
    }

    private static void assertInvariant(JsonlReader.Stats s) {
        assertEquals(s.totalLines(),
                s.emptyLines() + s.validJsonRecords() + s.malformedRecords() + s.invalidRecords(),
                "counters must add up: " + s);
    }

    private Path gzip(Path source, String name) throws IOException {
        Path out = tmp.resolve(name);
        try (OutputStream o = new GZIPOutputStream(Files.newOutputStream(out))) {
            Files.copy(source, o);
        }
        return out;
    }

    // ---- file không nén -------------------------------------------------

    @Test
    void readsPlainFixture() {
        Collected c = read(FIXTURE);
        JsonlReader.Stats s = c.stats;
        assertEquals(300, s.totalLines());
        // 5 bản ghi lỗi của fixture là lỗi cleaning, JSON vẫn hợp lệ (fixtures/README.md).
        assertEquals(300, s.validJsonRecords());
        assertEquals(0, s.malformedRecords());
        assertEquals(0, s.emptyLines());
        assertEquals(0, s.invalidRecords());
        assertInvariant(s);
        assertTrue(c.log.isEmpty());
    }

    @Test
    void firstFiveRecordsHaveExpectedFields() {
        Collected c = read(FIXTURE);
        ObjectNode first = c.records.get(0);
        assertEquals(4.0, first.get("rating").asDouble());
        assertEquals("B0VAR00027", first.get("asin").asText());
        assertEquals("B0FIX00027", first.get("parent_asin").asText());
        assertEquals(1453012856153L, first.get("timestamp").asLong());
        assertTrue(first.get("verified_purchase").asBoolean());
        for (int i = 0; i < 5; i++) {
            ObjectNode r = c.records.get(i);
            assertEquals(i + 1L, c.lines.get(i));
            for (String field : Arrays.asList("rating", "title", "text", "asin", "parent_asin",
                    "user_id", "timestamp", "helpful_vote", "verified_purchase")) {
                assertTrue(r.has(field), "line " + (i + 1) + " missing " + field);
            }
        }
    }

    @Test
    void readerDoesNotDoCleaning() {
        // Dòng 299 thiếu timestamp: reader vẫn giao cho người gọi, bước preprocess mới loại.
        Collected c = read(FIXTURE);
        assertEquals(299L, c.lines.get(298));
        assertFalse(c.records.get(298).has("timestamp"));
    }

    // ---- nhận dạng gzip -------------------------------------------------

    @Test
    void gzipDetectedByMagicBytesNotExtension() throws IOException {
        Path gz = gzip(FIXTURE, "reviews.data");   // không có đuôi .gz
        Collected c = read(gz);
        assertEquals(300, c.stats.totalLines());
        assertEquals(300, c.stats.validJsonRecords());
        assertEquals("B0VAR00027", c.records.get(0).get("asin").asText());
    }

    @Test
    void gzExtensionButPlainContentIsReadAsPlain() throws IOException {
        Path fake = tmp.resolve("fake.jsonl.gz");
        Files.copy(FIXTURE, fake);
        assertEquals(300, read(fake).stats.validJsonRecords());
    }

    @Test
    void gzipAndPlainGiveSameRecords() throws IOException {
        Collected plain = read(FIXTURE);
        Collected zipped = read(gzip(FIXTURE, "reviews.jsonl.gz"));
        assertEquals(plain.records, zipped.records);
    }

    // ---- dòng lỗi ---------------------------------------------------------

    private Path mixedFile(String name) throws IOException {
        List<String> fixture = Files.readAllLines(FIXTURE, StandardCharsets.UTF_8);
        List<String> lines = Arrays.asList(
                fixture.get(0),                                   // 1 hợp lệ
                "{\"rating\": 5.0, \"text\": \"SECRETREVIEWTEXT",  // 2 thiếu ngoặc đóng
                "",                                               // 3 rỗng
                "[1, 2, 3]",                                      // 4 JSON hợp lệ nhưng không phải object
                "SECRETWORD is not json",                         // 5 không phải JSON
                fixture.get(1) + " trailing",                     // 6 object + rác phía sau
                fixture.get(2),                                   // 7 hợp lệ
                "   \t",                                          // 8 chỉ có khoảng trắng
                "\"just a string\"",                              // 9 JSON hợp lệ nhưng không phải object
                fixture.get(3));                                  // 10 hợp lệ
        Path f = tmp.resolve(name);
        Files.write(f, lines, StandardCharsets.UTF_8);
        return f;
    }

    @Test
    void malformedLinesAreSkippedAndCounted() throws IOException {
        Collected c = read(mixedFile("mixed.jsonl"));
        JsonlReader.Stats s = c.stats;
        assertEquals(10, s.totalLines());
        assertEquals(3, s.validJsonRecords());
        assertEquals(3, s.malformedRecords());
        assertEquals(2, s.emptyLines());
        assertEquals(2, s.invalidRecords());
        assertInvariant(s);
        // Vẫn đọc tiếp sau dòng lỗi: dòng 7 và 10 có mặt.
        assertEquals(Arrays.asList(1L, 7L, 10L), c.lines);
    }

    @Test
    void malformedLinesAreSkippedInGzipToo() throws IOException {
        Collected c = read(gzip(mixedFile("mixed.jsonl"), "mixed.bin"));
        assertEquals(Arrays.asList(1L, 7L, 10L), c.lines);
        assertEquals(3, c.stats.malformedRecords());
    }

    @Test
    void errorLogHasLineNumbersButNoReviewContent() throws IOException {
        Collected c = read(mixedFile("mixed.jsonl"));
        assertEquals(5, c.log.size(), String.join("\n", c.log));   // 3 malformed + 2 invalid
        String all = String.join("\n", c.log);
        for (String expected : Arrays.asList("line 2:", "line 4:", "line 5:", "line 6:", "line 9:")) {
            assertTrue(all.contains(expected), "log missing " + expected + ":\n" + all);
        }
        assertFalse(all.contains("SECRET"), "log leaked review content:\n" + all);
        assertFalse(all.contains("Great game"), "log leaked review content:\n" + all);
        for (String line : c.log) {
            assertTrue(line.chars().allMatch(ch -> ch < 128), "log must be ASCII: " + line);
        }
    }

    @Test
    void errorLogIsCappedButCountersAreNot() throws IOException {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 150; i++) {
            lines.add("{broken");
        }
        Path f = tmp.resolve("many_bad.jsonl");
        Files.write(f, lines, StandardCharsets.UTF_8);
        Collected c = read(f);
        assertEquals(150, c.stats.malformedRecords());
        assertEquals(JsonlReader.MAX_LOGGED_ERRORS + 1, c.log.size());
        assertTrue(c.log.get(c.log.size() - 1).contains("50 more"));
    }

    @Test
    void emptyFileGivesZeroCounters() throws IOException {
        Path f = tmp.resolve("empty.jsonl");
        Files.createFile(f);
        JsonlReader.Stats s = read(f).stats;
        assertEquals(0, s.totalLines());
        assertEquals(0, s.validJsonRecords());
    }

    @Test
    void shortReasonDropsQuotedContent() {
        assertEquals("Unrecognized token",
                JsonlReader.shortReason("Unrecognized token 'Great': was expecting (JSON String...)"));
        assertEquals("parse error", JsonlReader.shortReason(null));
    }

    // ---- lỗi mức file: AppException mã 2 ----------------------------------

    @Test
    void missingFileIsBadInput() {
        Path missing = tmp.resolve("khong co.jsonl");
        AppException e = assertThrows(AppException.class, () -> read(missing));
        assertEquals(ExitCode.BAD_INPUT, e.exitCode());
        assertTrue(e.getMessage().contains("khong co.jsonl"), e.getMessage());
    }

    @Test
    void directoryIsBadInput() {
        AppException e = assertThrows(AppException.class, () -> read(tmp));
        assertEquals(ExitCode.BAD_INPUT, e.exitCode());
    }

    @Test
    void unreadableFileIsBadInput() throws IOException {
        Path f = tmp.resolve("locked.jsonl");
        Files.copy(FIXTURE, f);
        assumeTrue(f.toFile().setReadable(false) && !Files.isReadable(f),
                "cannot remove read permission on this OS/user");
        try {
            AppException e = assertThrows(AppException.class, () -> read(f));
            assertEquals(ExitCode.BAD_INPUT, e.exitCode());
            assertTrue(e.getMessage().contains("locked.jsonl"), e.getMessage());
        } finally {
            f.toFile().setReadable(true);
        }
    }

    @Test
    void truncatedGzipFailsLoudly() throws IOException {
        byte[] full = Files.readAllBytes(gzip(FIXTURE, "full.gz"));
        Path cut = tmp.resolve("truncated.jsonl.gz");
        Files.write(cut, Arrays.copyOf(full, full.length / 2));
        AppException e = assertThrows(AppException.class, () -> read(cut));
        assertEquals(ExitCode.BAD_INPUT, e.exitCode());
        assertTrue(e.getMessage().contains("gzip"), e.getMessage());
        assertTrue(e.getMessage().contains("truncated.jsonl.gz"), e.getMessage());
    }

    @Test
    void corruptGzipHeaderFailsLoudly() throws IOException {
        // Có magic 1F 8B nhưng phương thức nén sai: GZIPInputStream từ chối ngay ở header.
        Path bad = tmp.resolve("bad_header.gz");
        Files.write(bad, new byte[] {0x1F, (byte) 0x8B, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00});
        AppException e = assertThrows(AppException.class, () -> read(bad));
        assertEquals(ExitCode.BAD_INPUT, e.exitCode());
        assertTrue(e.getMessage().contains("gzip"), e.getMessage());
    }
}
