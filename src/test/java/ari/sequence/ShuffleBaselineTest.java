package ari.sequence;

import ari.core.Pattern;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ShuffleBaselineTest {

    private final ShuffleBaseline baseline =
            new ShuffleBaseline();

    @Test
    void testOriginalSequencesUnchanged() {

        int[] original = {1, 2, 3, 4, 5};

        List<int[]> sequences = List.of(original);

        baseline.shuffleSequences(sequences, 42);

        assertArrayEquals(
                new int[]{1, 2, 3, 4, 5},
                original
        );
    }

    @Test
    void testSequenceLengthPreserved() {

        List<int[]> sequences = List.of(
                new int[]{1, 2, 3},
                new int[]{4, 5, 6, 7}
        );

        List<int[]> shuffled =
                baseline.shuffleSequences(sequences, 42);

        assertEquals(sequences.size(), shuffled.size());

        for (int i = 0; i < sequences.size(); i++) {

            assertEquals(
                    sequences.get(i).length,
                    shuffled.get(i).length
            );
        }
    }

    @Test
    void testTokenFrequencyPreserved() {

        List<int[]> sequences = List.of(
                new int[]{1, 1, 2, 3, 3, 3},
                new int[]{4, 4, 5, 6}
        );

        List<int[]> shuffled =
                baseline.shuffleSequences(sequences, 42);

        for (int i = 0; i < sequences.size(); i++) {

            int[] expected = sequences.get(i).clone();
            int[] actual = shuffled.get(i).clone();

            Arrays.sort(expected);
            Arrays.sort(actual);

            assertArrayEquals(expected, actual);
        }
    }

    @Test
    void testFixedSeedReproducibility() {

        List<int[]> sequences = List.of(
                new int[]{1, 2, 3, 4, 5},
                new int[]{2, 3, 4, 5, 6}
        );

        List<int[]> first =
                baseline.shuffleSequences(sequences, 42);

        List<int[]> second =
                baseline.shuffleSequences(sequences, 42);

        for (int i = 0; i < first.size(); i++) {

            assertArrayEquals(
                    first.get(i),
                    second.get(i)
            );
        }
    }

    @Test
    void testNonContiguousSubsequence() {

        int[] sequence = {1, 2, 3, 4, 5};

        assertTrue(
                baseline.contains(
                        sequence,
                        new int[]{1, 3, 5}
                )
        );

        assertFalse(
                baseline.contains(
                        sequence,
                        new int[]{5, 3, 1}
                )
        );
    }

    @Test
    void testUserBasedSupport() {

        List<int[]> sequences = List.of(
                new int[]{1, 2, 1, 2},
                new int[]{1, 3, 2},
                new int[]{2, 1}
        );

        int support = baseline.countSupport(
                sequences,
                new int[]{1, 2}
        );

        assertEquals(2, support);
    }

    @Test
    void testSingleTokenShuffleRatio() {

        List<int[]> sequences = List.of(
                new int[]{1, 2, 3},
                new int[]{1, 1, 2},
                new int[]{2, 3, 4}
        );

        List<Pattern> patterns = List.of(
                new Pattern(new int[]{1}, 2)
        );

        List<ShuffleBaseline.Result> results =
                baseline.evaluate(
                        sequences,
                        patterns,
                        10,
                        42
                );

        assertEquals(1, results.size());

        assertEquals(
                2.0,
                results.get(0).meanShuffledSupport,
                0.000001
        );

        assertEquals(
                1.0,
                results.get(0).shuffleRatio,
                0.000001
        );
    }

    @Test
    void testInvalidRepetitions() {

        assertThrows(
                IllegalArgumentException.class,
                () -> baseline.evaluate(
                        List.of(new int[]{1, 2, 3}),
                        List.of(new Pattern(
                                new int[]{1}, 1)),
                        0,
                        42
                )
        );
    }

    @Test
    void testRepeatedIdenticalTokenRatio() {

        List<int[]> sequences = List.of(
                new int[]{1, 2, 1, 3},
                new int[]{1, 1, 2},
                new int[]{1, 2, 3}
        );

        List<Pattern> patterns = List.of(
                new Pattern(new int[]{1, 1}, 2)
        );

        List<ShuffleBaseline.Result> results =
                baseline.evaluate(
                        sequences,
                        patterns,
                        10,
                        42
                );

        assertEquals(
                2.0,
                results.get(0).meanShuffledSupport,
                0.000001
        );

        assertEquals(
                1.0,
                results.get(0).shuffleRatio,
                0.000001
        );
    }
    
    @Test
    void testBaselineReproducibility() {

        List<int[]> sequences = List.of(
                new int[]{1, 2, 3, 1},
                new int[]{2, 1, 3, 2},
                new int[]{1, 2, 3}
        );

        List<Pattern> patterns = List.of(
                new Pattern(new int[]{1, 2}, 3)
        );

        List<ShuffleBaseline.Result> first =
                baseline.evaluate(
                        sequences, patterns, 10, 42);

        List<ShuffleBaseline.Result> second =
                baseline.evaluate(
                        sequences, patterns, 10, 42);

        assertEquals(
                first.get(0).meanShuffledSupport,
                second.get(0).meanShuffledSupport,
                0.000001
        );

        assertEquals(
                first.get(0).shuffleRatio,
                second.get(0).shuffleRatio,
                0.000001
        );
    }
}