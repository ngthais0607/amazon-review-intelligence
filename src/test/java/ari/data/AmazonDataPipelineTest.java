package ari.data;

import ari.AppException;
import ari.ExitCode;
import ari.cli.Cli;
import ari.config.AppConfig;
import ari.io.PathResolver;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Số kỳ vọng trên fixtures/reviews_300.jsonl được tính độc lập bằng Python
 * (json + collections.Counter), không lấy từ chính code này.
 */
class AmazonDataPipelineTest {

    private static final Path FIXTURE = Paths.get("fixtures/reviews_300.jsonl");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TempDir
    Path tmp;

    private JsonNode profile(Path raw) throws Exception {
        Path out = tmp.resolve("out");
        new AmazonDataPipeline().profile(raw, out, new AppConfig());
        return MAPPER.readTree(out.resolve("data").resolve(AmazonDataPipeline.PROFILE_FILE).toFile());
    }

    @Test
    void fixtureProfileMatchesIndependentCount() throws Exception {
        JsonNode p = profile(FIXTURE);
        assertEquals("reviews_300.jsonl", p.get("source").asText());
        assertEquals(300, p.at("/read/totalLines").asLong());
        assertEquals(300, p.at("/read/validJsonRecords").asLong());
        assertEquals(0, p.at("/read/malformedRecords").asLong());
        assertEquals(300, p.get("records").asLong());

        // Rating và nhãn (rating >= 4 là Positive)
        assertEquals(23, p.at("/rating/distribution/1.0").asLong());
        assertEquals(26, p.at("/rating/distribution/2.0").asLong());
        assertEquals(31, p.at("/rating/distribution/3.0").asLong());
        assertEquals(65, p.at("/rating/distribution/4.0").asLong());
        assertEquals(155, p.at("/rating/distribution/5.0").asLong());
        assertEquals(0, p.at("/rating/invalid").asLong());
        assertEquals(220, p.at("/label/Positive").asLong());
        assertEquals(80, p.at("/label/NonPositive").asLong());

        // Bản ghi lỗi có chủ đích (fixtures/README.md)
        assertEquals(1, p.at("/fields/timestamp/missing").asLong());
        assertEquals(299, p.at("/fields/timestamp/present").asLong());
        assertEquals(1, p.at("/timestamp/outOfRange1996to2023").asLong());
        assertEquals(1, p.at("/timestamp/byYear/1990").asLong());
        assertEquals(631152000000L, p.at("/timestamp/min").asLong());
        assertEquals(1689158772638L, p.at("/timestamp/max").asLong());
        assertEquals(2, p.at("/reviewTextTokens/emptyTitleAndText").asLong());
        // 1 bản sao + 2 dòng text rỗng chép từ review khác nên trùng khóa
        assertEquals(3, p.at("/duplicates/records").asLong());

        // Token của text đã làm sạch, không title (= text_length)
        assertEquals(0, p.at("/reviewTextTokens/min").asLong());
        assertEquals(13, p.at("/reviewTextTokens/max").asLong());
        assertEquals(7.83, p.at("/reviewTextTokens/mean").asDouble(), 1e-9);   // 2349 / 300
        assertEquals(8, p.at("/reviewTextTokens/p50").asLong());
        assertEquals(11, p.at("/reviewTextTokens/p90").asLong());
        assertEquals(12, p.at("/reviewTextTokens/p99").asLong());

        // User: 96 user; 40 user có >= 5 review (đủ cho subset SEQ), tổng 243 review
        assertEquals(96, p.at("/users/distinct").asLong());
        assertEquals(8, p.at("/users/maxReviewsPerUser").asLong());
        assertEquals(55, p.at("/users/reviewsPerUser/1").asLong());
        assertEquals(1, p.at("/users/reviewsPerUser/2").asLong());
        assertEquals(16, p.at("/users/reviewsPerUser/5").asLong());
        assertEquals(7, p.at("/users/reviewsPerUser/6").asLong());
        assertEquals(15, p.at("/users/reviewsPerUser/7").asLong());
        assertEquals(2, p.at("/users/reviewsPerUser/8").asLong());
        assertEquals(5, p.at("/users/withAtLeastMinReviews/minReviews").asInt());
        assertEquals(40, p.at("/users/withAtLeastMinReviews/users").asLong());
        assertEquals(243, p.at("/users/withAtLeastMinReviews/reviews").asLong());
    }

    @Test
    void gzipInputGivesSameProfile() throws Exception {
        Path gz = tmp.resolve("reviews.jsonl.gz");
        try (OutputStream o = new GZIPOutputStream(Files.newOutputStream(gz))) {
            Files.copy(FIXTURE, o);
        }
        JsonNode plain = profile(FIXTURE);
        JsonNode zipped = profile(gz);
        assertEquals(plain.get("users"), zipped.get("users"));
        assertEquals(plain.get("rating"), zipped.get("rating"));
        assertEquals(plain.get("duplicates"), zipped.get("duplicates"));
    }

    @Test
    void wrongTypesAndBadLinesAreCountedNotFatal() throws Exception {
        Path f = tmp.resolve("odd.jsonl");
        Files.write(f, Arrays.asList(
                "{\"rating\": \"five\", \"text\": 3, \"user_id\": \"U1\", \"timestamp\": \"x\"}",
                "{broken",
                "{\"rating\": 9.0, \"user_id\": null}",
                "{\"rating\": 2.0, \"title\": \"ok\", \"text\": \"a b c\", \"user_id\": \"U1\","
                        + " \"parent_asin\": \"P\", \"timestamp\": 1500000000000}"), StandardCharsets.UTF_8);
        JsonNode p = profile(f);
        assertEquals(1, p.at("/read/malformedRecords").asLong());
        assertEquals(3, p.get("records").asLong());
        assertEquals(1, p.at("/fields/rating/wrongType").asLong());
        assertEquals(1, p.at("/fields/text/wrongType").asLong());
        assertEquals(1, p.at("/fields/timestamp/wrongType").asLong());
        assertEquals(1, p.at("/fields/timestamp/missing").asLong());
        assertEquals(1, p.at("/fields/user_id/missing").asLong());
        assertEquals(2, p.at("/rating/invalid").asLong());   // "five" và 9.0
        assertEquals(1, p.at("/label/NonPositive").asLong());
        assertEquals(1, p.at("/users/distinct").asLong());
        assertEquals(3, p.at("/reviewTextTokens/max").asLong());   // "a b c", title không tính
        // Dòng lỗi được ghi vào run.log, không lộ nội dung
        String log = new String(Files.readAllBytes(tmp.resolve("out/logs/run.log")), StandardCharsets.UTF_8);
        assertTrue(log.contains("odd.jsonl line 2"), log);
    }

    @Test
    void missingRawFileIsBadInput() {
        AppException e = assertThrows(AppException.class, () -> profile(tmp.resolve("nope.jsonl.gz")));
        assertEquals(ExitCode.BAD_INPUT, e.exitCode());
    }

    /** Thay cho CliTest.missingModuleIsRuntimeError: lệnh profile chạy thật qua ServiceLoader. */
    @Test
    void cliProfileUsesRegisteredPipeline() throws IOException {
        Path work = Files.createDirectories(tmp.resolve("thu muc lam viec"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        Cli cli = new Cli(new PrintStream(out, true), new PrintStream(err, true), new PathResolver(work));
        int code = cli.execute(new String[] {"profile", "--raw", FIXTURE.toAbsolutePath().toString()});
        assertEquals(0, code, new String(err.toByteArray(), StandardCharsets.UTF_8));
        Path written = work.resolve("output/data/data_profile.json");
        assertTrue(Files.exists(written), "missing " + written);
        assertEquals(300, MAPPER.readTree(written.toFile()).get("records").asLong());
        assertFalse(new String(out.toByteArray(), StandardCharsets.UTF_8).isEmpty());
    }
}
