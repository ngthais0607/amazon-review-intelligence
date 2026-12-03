package ari.sequence;

import ari.core.Pattern;
import ari.io.SequenceFiles;
import ari.testsupport.BruteForceMiner;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class PrefixSpanMinerTest {

    private final PrefixSpanMiner miner =
            new PrefixSpanMiner();

    private final BruteForceMiner bruteForce =
            new BruteForceMiner();

    private Map<String, Integer> toPatternMap(
            List<Pattern> patterns) {

        Map<String, Integer> result = new TreeMap<>();

        for (Pattern pattern : patterns) {
            String key = Arrays.toString(pattern.items);

            assertFalse(result.containsKey(key),
                    "Duplicate pattern: " + key);

            result.put(key, pattern.support);
        }

        return result;
    }

    @Test
    void testToyDataset() {

        List<int[]> sequences = SequenceFiles.readSequences(
                Path.of("fixtures", "toy_sequences.txt")
        );

        List<Pattern> actual = miner.mine(
                sequences, 2, 3
        );

        assertEquals(18, actual.size());
    }

    @Test
    void testAgainstBruteForce() {

        List<int[]> sequences = SequenceFiles.readSequences(
                Path.of("fixtures", "toy_sequences.txt")
        );

        List<Pattern> expected = bruteForce.mine(
                sequences, 2, 3
        );

        List<Pattern> actual = miner.mine(
                sequences, 2, 3
        );

        assertEquals(
                toPatternMap(expected),
                toPatternMap(actual)
        );
    }

    @Test
    void testEmptyDatabase() {

        List<Pattern> actual = miner.mine(
                List.of(), 1, 3
        );

        assertTrue(actual.isEmpty());
    }

    @Test
    void testRepeatedPatternCountsOncePerUser() {

        List<int[]> sequences = List.of(
                new int[]{1, 2, 1, 2, 1, 2},
                new int[]{1, 3, 2},
                new int[]{2, 1}
        );

        List<Pattern> patterns =
                new PrefixSpanMiner().mine(sequences, 2, 2);

        Pattern target = patterns.stream()
                .filter(p -> Arrays.equals(
                        p.items, new int[]{1, 2}))
                .findFirst()
                .orElseThrow();

        assertEquals(2, target.support);
    }

    @Test
    void testSupportGreaterThanUserCount() {

        List<int[]> sequences = List.of(
                new int[]{1, 2, 3},
                new int[]{1, 2, 3}
        );

        List<Pattern> patterns =
                new PrefixSpanMiner().mine(sequences, 3, 3);

        assertTrue(patterns.isEmpty());
    }

    @Test
    void testMaximumLengthOne() {

        List<int[]> sequences = List.of(
                new int[]{1, 2, 3},
                new int[]{1, 2, 3}
        );

        List<Pattern> patterns =
                new PrefixSpanMiner().mine(sequences, 2, 1);

        assertEquals(3, patterns.size());

        assertTrue(patterns.stream()
                .allMatch(p -> p.length() == 1));
    }

    @Test
    void testInvalidParameters() {

        List<int[]> sequences =
                List.of(new int[]{1, 2, 3});

        PrefixSpanMiner miner = new PrefixSpanMiner();

        assertThrows(
                IllegalArgumentException.class,
                () -> miner.mine(sequences, 0, 3)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> miner.mine(sequences, 2, 0)
        );
    }

    
}