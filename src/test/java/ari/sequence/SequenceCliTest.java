package ari.sequence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SequenceCliTest {

    @TempDir
    Path tempDir;

    private Path reviews;
    private Path sequences;
    private Path tokenMap;
    private Path blocked;

    // Prepare independent fixtures for each test case.
    @BeforeEach
    void prepareFixtures() throws Exception {

        reviews = tempDir.resolve("reviews.jsonl");
        sequences = tempDir.resolve("sequences.txt");
        tokenMap = tempDir.resolve("token_map.csv");
        blocked = tempDir.resolve("blocked.txt");

        Files.write(reviews, List.of(
                "{\"user_id\":\"U1\","
                        + "\"parent_asin\":\"A1\","
                        + "\"timestamp\":1000,"
                        + "\"rating\":5.0,"
                        + "\"platform_group\":\"Xbox\"}"
        ), StandardCharsets.UTF_8);

        Files.write(sequences, List.of(
                "1 2 1",
                "1 2",
                "2 1"
        ), StandardCharsets.UTF_8);

        Files.write(tokenMap, List.of(
                "id,token",
                "1,PlayStation:POS",
                "2,PlayStation:NEG"
        ), StandardCharsets.UTF_8);

        Files.writeString(
                blocked,
                "Blocked output",
                StandardCharsets.UTF_8
        );
    }

    /**
     * Executes a CLI entry point in a separate JVM.
     * Verifies the exit code, error message and absence
     * of unhandled exception stack traces.
     */
    private void assertCli(
            int expectedCode,
            String expectedMessage,
            Class<?> mainClass,
            String... args) throws Exception {

        String javaExecutable = Path.of(
                System.getProperty("java.home"),
                "bin",
                System.getProperty("os.name")
                        .startsWith("Windows")
                        ? "java.exe" : "java"
        ).toString();

        String classpath = System.getProperty(
                "surefire.test.class.path",
                System.getProperty("java.class.path")
        );

        List<String> command = new ArrayList<>();

        command.add(javaExecutable);
        command.add("-cp");
        command.add(classpath);
        command.add(mainClass.getName());
        command.addAll(Arrays.asList(args));

        Path logFile = Files.createTempFile(
                tempDir,
                "cli-",
                ".log"
        );

        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(logFile.toFile())
                .start();

        try {
            if (!process.waitFor(30, TimeUnit.SECONDS)) {
                fail("CLI process timed out: "
                        + mainClass.getName());
            }

            String output = Files.readString(
                    logFile,
                    StandardCharsets.UTF_8
            );

            assertEquals(
                    expectedCode,
                    process.exitValue(),
                    "Unexpected exit code:\n" + output
            );

            assertTrue(
                    output.contains(expectedMessage),
                    "Expected message not found:\n" + output
            );

            assertFalse(
                    output.contains("Exception in thread"),
                    "Unhandled exception detected:\n" + output
            );

            assertFalse(
                    output.matches("(?s).*\\R\\s+at\\s+.*"),
                    "Stack trace detected:\n" + output
            );

        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    // --------------------------------------------------
    // TC01-TC03: Missing input files
    // --------------------------------------------------

    @Test
    void testBuilderMissingInput() throws Exception {

        assertCli(
                2,
                "Input file not found",
                SequenceBuilder.class,
                tempDir.resolve("missing.jsonl").toString(),
                tempDir.resolve("output").toString(),
                "1",
                "50"
        );
    }

    @Test
    void testExperimentsMissingInput() throws Exception {

        assertCli(
                2,
                "Cannot read",
                SequenceExperiments.class,
                tempDir.resolve("missing.txt").toString(),
                tempDir.resolve("sweep.csv").toString()
        );
    }

    @Test
    void testBaselineMissingInput() throws Exception {

        assertCli(
                2,
                "Cannot read",
                ShuffleBaseline.class,
                tempDir.resolve("missing.txt").toString(),
                tokenMap.toString(),
                tempDir.resolve("shuffle.csv").toString(),
                "1",
                "3",
                "10",
                "42"
        );
    }

    // --------------------------------------------------
    // TC04-TC08: Invalid command-line arguments
    // --------------------------------------------------

    @Test
    void testBuilderInvalidNumericArgument()
            throws Exception {

        assertCli(
                1,
                "must be integers",
                SequenceBuilder.class,
                reviews.toString(),
                tempDir.resolve("output").toString(),
                "abc",
                "50"
        );
    }

    @Test
    void testBuilderInvalidEventRange()
            throws Exception {

        assertCli(
                1,
                "Require 1 <= min-events <= max-events",
                SequenceBuilder.class,
                reviews.toString(),
                tempDir.resolve("output").toString(),
                "50",
                "3"
        );
    }

    @Test
    void testBaselineInvalidRepetitions()
            throws Exception {

        assertCli(
                1,
                "must be positive",
                ShuffleBaseline.class,
                sequences.toString(),
                tokenMap.toString(),
                tempDir.resolve("shuffle.csv").toString(),
                "1",
                "3",
                "0",
                "42"
        );
    }

    @Test
    void testBaselineInvalidSeed()
            throws Exception {

        assertCli(
                1,
                "must be integers",
                ShuffleBaseline.class,
                sequences.toString(),
                tokenMap.toString(),
                tempDir.resolve("shuffle.csv").toString(),
                "1",
                "3",
                "10",
                "abc"
        );
    }

    @Test
    void testExperimentsMissingArguments()
            throws Exception {

        assertCli(
                1,
                "Usage: SequenceExperiments",
                SequenceExperiments.class
        );
    }

    // --------------------------------------------------
    // TC09-TC12: Output writing failures
    // --------------------------------------------------

    @Test
    void testBuilderOutputFailure()
            throws Exception {

        assertCli(
                3,
                "Cannot write sequence output",
                SequenceBuilder.class,
                reviews.toString(),
                blocked.toString(),
                "1",
                "50"
        );
    }

    @Test
    void testExperimentsOutputFailure()
            throws Exception {

        assertCli(
                3,
                "Cannot write experiment results",
                SequenceExperiments.class,
                sequences.toString(),
                blocked.resolve("sweep.csv").toString()
        );
    }

    @Test
    void testBaselineOutputFailure()
            throws Exception {

        assertCli(
                3,
                "Cannot write shuffle results",
                ShuffleBaseline.class,
                sequences.toString(),
                tokenMap.toString(),
                blocked.resolve("shuffle.csv").toString(),
                "1",
                "3",
                "10",
                "42"
        );
    }

    @Test
    void testFinalPatternsOutputFailure()
            throws Exception {

        Path patterns = tempDir.resolve("patterns.csv");
        Path shuffle = tempDir.resolve("shuffle.csv");

        // Prevent the program from writing patterns.csv.
        Files.createDirectory(patterns);

        assertCli(
                3,
                "Cannot write final patterns",
                ShuffleBaseline.class,
                sequences.toString(),
                tokenMap.toString(),
                shuffle.toString(),
                "1",
                "3",
                "10",
                "42"
        );

        // Verify that the first output was written successfully.
        assertTrue(
                Files.isRegularFile(shuffle),
                "Shuffle results should exist"
        );

        assertTrue(
                Files.size(shuffle) > 0,
                "Shuffle results should not be empty"
        );

        // Verify that the second output remains blocked.
        assertTrue(
                Files.isDirectory(patterns),
                "Patterns output should remain blocked"
        );
    }
}