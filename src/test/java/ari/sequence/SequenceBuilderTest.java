package ari.sequence;

import ari.io.SequenceFiles;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SequenceBuilderTest {

    @TempDir
    Path tempDir;

    private final SequenceBuilder builder =
            new SequenceBuilder();

    private String review(
            String user,
            String asin,
            long timestamp,
            double rating,
            String platform) {

        return String.format(
                java.util.Locale.ROOT,
                "{\"user_id\":\"%s\","
                        + "\"parent_asin\":\"%s\","
                        + "\"timestamp\":%d,"
                        + "\"rating\":%.1f,"
                        + "\"platform_group\":\"%s\"}",
                user, asin, timestamp, rating, platform
        );
    }

    @Test
    void testChronologicalOrder() throws Exception {

        Path input = tempDir.resolve("reviews.jsonl");
        Path output = tempDir.resolve("output");

        Files.write(input, List.of(
                review("U1", "A3", 3000, 5, "Xbox"),
                review("U1", "A1", 1000, 4, "PlayStation"),
                review("U1", "A2", 2000, 3, "Nintendo")
        ));

        builder.build(input, output, 3, 50);

        List<int[]> sequences =
                SequenceFiles.readSequences(
                        output.resolve("sequences.txt")
                );

        assertEquals(1, sequences.size());

        assertArrayEquals(
                new int[]{1, 5, 7},
                sequences.get(0)
        );
    }

    @Test
    void testTokenMap() throws Exception {

        Path input = tempDir.resolve("reviews.jsonl");
        Path output = tempDir.resolve("output");

        Files.write(input, List.of(
                review("U1", "A1", 1000, 5, "Xbox")
        ));

        builder.build(input, output, 1, 50);

        Map<Integer, String> tokens =
                SequenceFiles.readTokenMap(
                        output.resolve("token_map.csv")
                );

        assertEquals(14, tokens.size());
        assertEquals("PlayStation:POS", tokens.get(1));
        assertEquals("Xbox:POS", tokens.get(7));
        assertEquals("Other:NEG", tokens.get(14));
    }

    @Test
    void testMinimumEventsFiltering() throws Exception {

        Path input = tempDir.resolve("reviews.jsonl");
        Path output = tempDir.resolve("output");

        Files.write(input, List.of(
                review("U1", "A1", 1000, 5, "Xbox"),
                review("U1", "A2", 2000, 5, "PC"),

                review("U2", "A1", 1000, 5, "Xbox"),
                review("U2", "A2", 2000, 5, "PC"),
                review("U2", "A3", 3000, 5, "Nintendo")
        ));

        builder.build(input, output, 3, 50);

        List<int[]> sequences =
                SequenceFiles.readSequences(
                        output.resolve("sequences.txt")
                );

        assertEquals(1, sequences.size());

        assertArrayEquals(
                new int[]{7, 6, 3},
                sequences.get(0)
        );
    }

    @Test
    void testMaximumEventsTruncation() throws Exception {

        Path input = tempDir.resolve("reviews.jsonl");
        Path output = tempDir.resolve("output");

        Files.write(input, List.of(
                review("U1", "A1", 1000, 5, "Xbox"),
                review("U1", "A2", 2000, 5, "PC"),
                review("U1", "A3", 3000, 5, "Nintendo"),
                review("U1", "A4", 4000, 5, "PlayStation")
        ));

        builder.build(input, output, 1, 2);

        List<int[]> sequences =
                SequenceFiles.readSequences(
                        output.resolve("sequences.txt")
                );

        assertEquals(1, sequences.size());

        assertArrayEquals(
                new int[]{3, 1},
                sequences.get(0)
        );
    }

    @Test
    void testEqualTimestampOrdering() throws Exception {

        Path input = tempDir.resolve("reviews.jsonl");
        Path output = tempDir.resolve("output");

        Files.write(input, List.of(
                review("U1", "A3", 1000, 5, "Xbox"),
                review("U1", "A1", 1000, 5, "PlayStation"),
                review("U1", "A2", 1000, 5, "PC")
        ));

        builder.build(input, output, 1, 50);

        List<int[]> sequences =
                SequenceFiles.readSequences(
                        output.resolve("sequences.txt")
                );

        assertArrayEquals(
                new int[]{1, 6, 7},
                sequences.get(0)
        );
    }

    @Test
    void testSentimentBoundary() throws Exception {

        Path input = tempDir.resolve("reviews.jsonl");
        Path output = tempDir.resolve("output");

        Files.write(input, List.of(
                review("U1", "A1", 1000, 3, "PlayStation"),
                review("U1", "A2", 2000, 4, "PlayStation")
        ));

        builder.build(input, output, 1, 50);

        List<int[]> sequences =
                SequenceFiles.readSequences(
                        output.resolve("sequences.txt")
                );

        assertArrayEquals(
                new int[]{2, 1},
                sequences.get(0)
        );
    }
}