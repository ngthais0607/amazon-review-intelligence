package ari.data;

import ari.AppException;
import ari.ExitCode;
import ari.config.AppConfig;
import ari.core.DataPipeline;
import ari.io.OutputLayout;
import ari.io.RunLog;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;

/**
 * Cài đặt {@link DataPipeline} cho Amazon Reviews 2023 (Người B).
 * Đăng ký ở src/main/resources/META-INF/services/ari.core.DataPipeline.
 */
public final class AmazonDataPipeline implements DataPipeline {

    static final String PROFILE_FILE = "data_profile.json";
    private static final long PROGRESS_EVERY = 1_000_000L;

    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    @Override
    public void profile(Path rawReviews, Path outDir, AppConfig config) throws Exception {
        OutputLayout layout = new OutputLayout(outDir);
        RunLog log = new RunLog(layout);
        long started = System.currentTimeMillis();
        log.line("profile: reading " + rawReviews.getFileName());

        DataProfiler profiler = new DataProfiler();
        JsonlReader.Stats stats = new JsonlReader(log::line).read(rawReviews, (record, lineNo) -> {
            profiler.accept(record);
            if (profiler.records() % PROGRESS_EVERY == 0) {
                log.line("profile: " + profiler.records() + " records");
            }
        });

        ObjectNode root = mapper.createObjectNode();
        // Chỉ tên file, không ghi đường dẫn tuyệt đối của máy chạy.
        root.put("source", rawReviews.getFileName().toString());
        root.put("created", Instant.now().toString());
        ObjectNode read = root.putObject("read");
        read.put("totalLines", stats.totalLines());
        read.put("validJsonRecords", stats.validJsonRecords());
        read.put("malformedRecords", stats.malformedRecords());
        read.put("emptyLines", stats.emptyLines());
        read.put("invalidRecords", stats.invalidRecords());
        root.setAll(profiler.toJson(mapper, config.data.seqMinReviewsPerUser));

        Path out = layout.data().resolve(PROFILE_FILE);
        try {
            mapper.writeValue(out.toFile(), root);
        } catch (IOException e) {
            throw new AppException(ExitCode.RUNTIME_ERROR, "Cannot write profile: " + out, e);
        }
        log.line("profile: " + stats + ", " + (System.currentTimeMillis() - started) + " ms -> " + out);
    }

    @Override
    public void preprocess(Path rawReviews, Path metadata, Path outDir, AppConfig config) throws Exception {
        OutputLayout layout = new OutputLayout(outDir);
        RunLog log = new RunLog(layout);
        long started = System.currentTimeMillis();
        new Preprocessor(config, log::line).run(rawReviews, metadata, layout.data());
        log.line("preprocess: done in " + (System.currentTimeMillis() - started) + " ms -> " + layout.data());
    }
}
