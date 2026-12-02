package ari.cli;

import ari.ExitCode;
import ari.io.PathResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test CLI end-to-end trên fixture với module giả (ari.testsupport). Thư mục làm việc
 * có dấu cách trong tên, giống clean-room test.
 */
class CliTest {

    @TempDir
    Path tmp;

    private Path work;
    private ByteArrayOutputStream out;
    private ByteArrayOutputStream err;

    private static final Path TRAIN = Paths.get("fixtures/train.arff").toAbsolutePath();
    private static final Path TEST = Paths.get("fixtures/test.arff").toAbsolutePath();

    @BeforeEach
    void setUp() throws Exception {
        work = Files.createDirectories(tmp.resolve("thu muc lam viec"));
        out = new ByteArrayOutputStream();
        err = new ByteArrayOutputStream();
    }

    private int run(String... args) {
        Cli cli = new Cli(new PrintStream(out, true), new PrintStream(err, true), new PathResolver(work));
        return cli.execute(args);
    }

    private String stderr() {
        return new String(err.toByteArray(), StandardCharsets.UTF_8);
    }

    private String stdout() {
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    @Test
    void helpExitsZero() {
        assertEquals(0, run());
        assertTrue(stdout().contains("run"));
        assertEquals(0, run("run", "--help"));
    }

    @Test
    void unknownCommandIsBadArguments() {
        assertEquals(ExitCode.BAD_ARGUMENTS.code, run("fly"));
        assertTrue(stderr().contains("fly"));
    }

    @Test
    void runWithoutTestIsBadArguments() {
        assertEquals(ExitCode.BAD_ARGUMENTS.code, run("run", "--train", TRAIN.toString()));
    }

    @Test
    void unknownOptionIsBadArguments() {
        assertEquals(ExitCode.BAD_ARGUMENTS.code,
                run("run", "--train", TRAIN.toString(), "--test", TEST.toString(), "--folds", "3"));
    }

    @Test
    void missingFileIsBadInput() {
        assertEquals(ExitCode.BAD_INPUT.code, run("run", "--train", "nope.arff", "--test", TEST.toString()));
        assertTrue(stderr().contains("nope.arff"));
    }

    @Test
    void runEndToEndWithRelativePaths() throws Exception {
        Path data = Files.createDirectories(work.resolve("data"));
        Files.copy(TRAIN, data.resolve("train.arff"));
        Files.copy(TEST, data.resolve("test.arff"));

        int code = run("run", "--train", "data/train.arff", "--test", "data/test.arff");
        assertEquals(0, code, stderr());

        Path outDir = work.resolve("output");
        assertTrue(Files.isRegularFile(outDir.resolve("models/DECISIONTREE")));
        assertTrue(Files.isRegularFile(outDir.resolve("models/RANDOMFOREST")));
        assertTrue(Files.isRegularFile(outDir.resolve("logs/run.log")));
        assertTrue(Files.isRegularFile(outDir.resolve("logs/config.used.json")));

        List<String> metrics = Files.readAllLines(outDir.resolve("classification/metrics.csv"));
        assertEquals(3, metrics.size());
        assertTrue(metrics.get(0).startsWith("timestamp,experiment_id,model,split"));
        assertTrue(metrics.get(1).contains(",DECISIONTREE,holdout,"));

        List<String> predictions = Files.readAllLines(outDir.resolve("classification/predictions.csv"));
        assertEquals(1 + 2 * 59, predictions.size());
        assertTrue(stdout().contains("Macro-F1"));
    }

    @Test
    void predictFromSavedModel() throws Exception {
        assertEquals(0, run("train", "--model", "j48", "--train", TRAIN.toString(), "--out", "out dir"));
        Path model = work.resolve("out dir/models/DECISIONTREE");
        assertTrue(Files.isRegularFile(model));

        assertEquals(0, run("predict", "--model", model.toString(), "--test", TEST.toString(), "--out", "out dir"));
        List<String> lines = Files.readAllLines(work.resolve("out dir/classification/predictions.csv"));
        assertEquals(60, lines.size());
    }

    @Test
    void evaluateAppendsCvAndHoldout() throws Exception {
        assertEquals(0, run("evaluate", "--train", TRAIN.toString(), "--test", TEST.toString(),
                "--folds", "3", "--exp", "EXP-01"), stderr());
        List<String> metrics = Files.readAllLines(work.resolve("output/classification/metrics.csv"));
        assertEquals(1 + 4, metrics.size());
        assertTrue(metrics.get(1).contains(",EXP-01,DECISIONTREE,cv,3,"));
    }

    @Test
    void mineToyDataMatchesBruteForceCount() throws Exception {
        assertEquals(0, run("mine", "--sequences", Paths.get("fixtures/toy_sequences.txt").toAbsolutePath().toString(),
                "--min-support", "2", "--max-length", "3"), stderr());
        List<String> lines = Files.readAllLines(work.resolve("output/sequence/patterns.csv"));
        long expected = Files.readAllLines(Paths.get("fixtures/toy_expected_patterns.csv")).stream()
                .filter(l -> !l.startsWith("#") && !l.startsWith("pattern")).count();
        assertEquals(expected + 1, lines.size());
        assertTrue(lines.get(1).startsWith("PlayStation:POS,"));
    }

    @Test
    void mineWritesEffectiveOverridesToConfigUsed() throws Exception {
        assertEquals(0, run("mine", "--sequences", Paths.get("fixtures/toy_sequences.txt").toAbsolutePath().toString(),
                "--min-support", "2", "--max-length", "2"), stderr());
        com.fasterxml.jackson.databind.JsonNode seq = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(work.resolve("output/logs/config.used.json").toFile()).get("sequence");
        assertEquals(2.0, seq.get("minSupport").asDouble(), 0.0);
        assertEquals(2, seq.get("maxLength").asInt());
    }

    @Test
    void badConfigOverrideIsBadArguments() {
        assertEquals(ExitCode.BAD_ARGUMENTS.code,
                run("train", "--model", "j48", "--train", TRAIN.toString(), "--set", "j48.nope=1"));
    }
}
