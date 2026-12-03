package ari.sequence;

import ari.core.Pattern;
import ari.core.SequenceMiner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * PrefixSpan algorithm for sequential pattern mining.
 * Support is counted once per user sequence.
 *
 * Each event contains a single integer token.
 * Patterns are ordered subsequences, not necessarily contiguous.
 */
public final class PrefixSpanMiner implements SequenceMiner {

    /**
     * Represents a projected sequence without copying
     * the original sequence.
     */
    private static final class Projection {

        final int[] sequence;
        final int startIndex;

        Projection(int[] sequence, int startIndex) {
            this.sequence = sequence;
            this.startIndex = startIndex;
        }
    }

    @Override
    public List<Pattern> mine(
            List<int[]> sequences,
            int minSupport,
            int maxLength) {

        // Validate input parameters.
        if (minSupport < 1 || maxLength < 1) {
            throw new IllegalArgumentException(
                    "minSupport and maxLength must be positive");
        }

        List<Pattern> result = new ArrayList<>();
        List<Projection> database = new ArrayList<>();

        // Initialize the projected database.
        for (int[] sequence : sequences) {
            database.add(new Projection(sequence, 0));
        }

        // Start mining with an empty prefix.
        grow(
                new int[0],
                database,
                minSupport,
                maxLength,
                result
        );

        return result;
    }

    /**
     * Recursively extends frequent sequential patterns.
     */
    private void grow(
            int[] prefix,
            List<Projection> database,
            int minSupport,
            int maxLength,
            List<Pattern> result) {

        // Stop when the maximum pattern length is reached.
        if (prefix.length >= maxLength) {
            return;
        }

        Map<Integer, List<Projection>> extensions =
                new TreeMap<>();

        // Step 1: Build projected databases.
        for (Projection projection : database) {

            // Count each extension at most once per user.
            Set<Integer> seen = new HashSet<>();

            for (int i = projection.startIndex;
                 i < projection.sequence.length;
                 i++) {

                int item = projection.sequence[i];

                // Keep only the earliest occurrence.
                if (seen.add(item)) {

                    extensions.computeIfAbsent(
                            item,
                            key -> new ArrayList<>()
                    ).add(new Projection(
                            projection.sequence,
                            i + 1
                    ));
                }
            }
        }

        // Step 2: Calculate support and prune candidates.
        for (Map.Entry<Integer, List<Projection>> entry
                : extensions.entrySet()) {

            int item = entry.getKey();

            List<Projection> projectedDatabase =
                    entry.getValue();

            int support = projectedDatabase.size();

            // Remove infrequent candidates.
            if (support < minSupport) {
                continue;
            }

            // Step 3: Extend the current prefix.
            int[] newPrefix = Arrays.copyOf(
                    prefix,
                    prefix.length + 1
            );

            newPrefix[prefix.length] = item;

            // Step 4: Save the frequent pattern.
            result.add(new Pattern(newPrefix, support));

            // Step 5: Recursive pattern growth.
            grow(
                    newPrefix,
                    projectedDatabase,
                    minSupport,
                    maxLength,
                    result
            );
        }
    }
}