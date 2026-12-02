package ari.data;

import ari.AppException;
import ari.ExitCode;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.ObjLongConsumer;
import java.util.zip.GZIPInputStream;

/**
 * Đọc streaming file JSON Lines (mỗi dòng một object JSON), nén gzip hoặc không.
 *
 * <ul>
 *   <li>Nhận dạng gzip bằng 2 byte đầu {@code 1F 8B}, không dựa vào phần mở rộng;
 *       giải nén trực tiếp trên stream, không ghi file tạm.</li>
 *   <li>Mỗi lần chỉ giữ một dòng trong RAM, nên đọc được file nhiều GB.</li>
 *   <li>Dòng JSON hỏng bị bỏ qua và đếm; log chỉ ghi số dòng, cột và loại lỗi,
 *       không ghi nội dung review.</li>
 *   <li>Lỗi ở mức file (không tồn tại, không có quyền, I/O, gzip hỏng) ném
 *       {@link AppException} mã {@link ExitCode#BAD_INPUT}.</li>
 * </ul>
 *
 * Reader không làm cleaning (trùng, text rỗng, timestamp...): việc đó thuộc bước preprocess.
 */
public final class JsonlReader {

    /** Số dòng lỗi tối đa ghi chi tiết vào log; phần còn lại chỉ đếm. */
    public static final int MAX_LOGGED_ERRORS = 100;

    private static final int BUFFER_SIZE = 1 << 16;
    private static final int GZIP_MAGIC_1 = 0x1F;
    private static final int GZIP_MAGIC_2 = 0x8B;
    private static final int MAX_REASON_LENGTH = 60;

    private final ObjectMapper mapper = new ObjectMapper();
    private final Consumer<String> errorLog;

    /** @param errorLog nơi ghi cảnh báo từng dòng lỗi, ví dụ {@code runLog::line}. */
    public JsonlReader(Consumer<String> errorLog) {
        this.errorLog = errorLog == null ? s -> { } : errorLog;
    }

    /** Reader không ghi log, chỉ đếm. */
    public JsonlReader() {
        this(null);
    }

    /**
     * Đọc toàn bộ file, gọi {@code sink} với từng object hợp lệ và số dòng (bắt đầu từ 1).
     * Exception do {@code sink} ném ra được truyền nguyên cho người gọi.
     */
    public Stats read(Path file, ObjLongConsumer<ObjectNode> sink) {
        if (Files.isDirectory(file)) {
            throw AppException.badInput("Input path is a directory, expected a .jsonl or .jsonl.gz file: " + file);
        }
        Stats stats = new Stats();
        boolean gzip = false;
        try (InputStream raw = Files.newInputStream(file);
             BufferedInputStream buffered = new BufferedInputStream(raw, BUFFER_SIZE)) {
            gzip = isGzip(buffered);
            try (InputStream data = gzip ? new GZIPInputStream(buffered, BUFFER_SIZE) : buffered;
                 BufferedReader reader = new BufferedReader(
                         new InputStreamReader(data, StandardCharsets.UTF_8), BUFFER_SIZE)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    stats.totalLines++;
                    handleLine(file, line, stats, sink);
                }
            }
        } catch (NoSuchFileException e) {
            throw AppException.badInput("Input file not found: " + file);
        } catch (AccessDeniedException e) {
            throw AppException.badInput("Cannot read input file (permission denied): " + file);
        } catch (IOException e) {
            String where = " (after line " + stats.totalLines + "): " + e.getMessage();
            if (gzip) {
                throw new AppException(ExitCode.BAD_INPUT,
                        "Corrupt or truncated gzip file: " + file + where, e);
            }
            throw new AppException(ExitCode.BAD_INPUT, "I/O error reading " + file + where, e);
        }
        long notLogged = stats.malformedRecords + stats.invalidRecords - MAX_LOGGED_ERRORS;
        if (notLogged > 0) {
            errorLog.accept("WARN " + file.getFileName() + ": " + notLogged
                    + " more bad lines not logged individually");
        }
        return stats;
    }

    /** Nhìn trước 2 byte rồi trả stream về vị trí cũ. */
    private static boolean isGzip(BufferedInputStream in) throws IOException {
        in.mark(2);
        int b1 = in.read();
        int b2 = in.read();
        in.reset();
        return b1 == GZIP_MAGIC_1 && b2 == GZIP_MAGIC_2;
    }

    private void handleLine(Path file, String line, Stats stats, ObjLongConsumer<ObjectNode> sink)
            throws IOException {
        long lineNo = stats.totalLines;
        if (line.isBlank()) {
            stats.emptyLines++;
            return;
        }
        JsonNode node;
        try (JsonParser parser = mapper.getFactory().createParser(line)) {
            node = mapper.readTree(parser);
            // "{...} rac" vẫn parse được object đầu; coi phần thừa là lỗi cú pháp.
            if (parser.nextToken() != null) {
                stats.malformedRecords++;
                logBad(stats, file, lineNo, "malformed JSON: trailing content after value");
                return;
            }
        } catch (JsonProcessingException e) {
            stats.malformedRecords++;
            String col = e.getLocation() == null ? "" : " col " + e.getLocation().getColumnNr();
            logBad(stats, file, lineNo, "malformed JSON" + col + ": " + shortReason(e.getOriginalMessage()));
            return;
        }
        if (node == null || !node.isObject()) {
            stats.invalidRecords++;
            logBad(stats, file, lineNo, "valid JSON but not an object ("
                    + (node == null ? "empty" : node.getNodeType().name().toLowerCase()) + ")");
            return;
        }
        stats.validJsonRecords++;
        sink.accept((ObjectNode) node, lineNo);
    }

    private void logBad(Stats stats, Path file, long lineNo, String reason) {
        if (stats.malformedRecords + stats.invalidRecords <= MAX_LOGGED_ERRORS) {
            errorLog.accept("WARN " + file.getFileName() + " line " + lineNo + ": " + reason);
        }
    }

    /**
     * Rút gọn message của Jackson, cắt trước dấu nháy hoặc ngoặc đầu tiên vì sau đó
     * Jackson thường trích nguyên token hoặc đoạn nội dung review.
     */
    static String shortReason(String message) {
        if (message == null) {
            return "parse error";
        }
        int cut = message.length();
        for (char c : new char[] {'\'', '"', '(', '\n'}) {
            int i = message.indexOf(c);
            if (i >= 0 && i < cut) {
                cut = i;
            }
        }
        String s = message.substring(0, cut).trim();
        if (s.endsWith(":")) {
            s = s.substring(0, s.length() - 1).trim();
        }
        if (s.length() > MAX_REASON_LENGTH) {
            s = s.substring(0, MAX_REASON_LENGTH);
        }
        return s.isEmpty() ? "parse error" : s;
    }

    /**
     * Bộ đếm của một lần đọc. Luôn đúng:
     * totalLines = emptyLines + validJsonRecords + malformedRecords + invalidRecords.
     */
    public static final class Stats {
        private long totalLines;
        private long validJsonRecords;
        private long malformedRecords;
        private long emptyLines;
        private long invalidRecords;

        public long totalLines() { return totalLines; }
        public long validJsonRecords() { return validJsonRecords; }
        public long malformedRecords() { return malformedRecords; }
        public long emptyLines() { return emptyLines; }
        public long invalidRecords() { return invalidRecords; }

        @Override
        public String toString() {
            return "totalLines=" + totalLines + ", validJsonRecords=" + validJsonRecords
                    + ", malformedRecords=" + malformedRecords + ", emptyLines=" + emptyLines
                    + ", invalidRecords=" + invalidRecords;
        }
    }
}
