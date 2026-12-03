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
}