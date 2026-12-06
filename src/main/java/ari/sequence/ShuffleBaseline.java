package ari.sequence;

import ari.AppException;
import ari.core.Pattern;
import ari.io.SequenceFiles;
import ari.ExitCode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.StringJoiner;

/**
 * Evaluates sequential patterns against a shuffled baseline.
 *
 * Each user sequence is shuffled independently while
 * preserving sequence length and token frequencies.
 */
public final class ShuffleBaseline {

    /**
     * Shuffles user sequences using Fisher-Yates.
     * Original sequences remain unchanged.
     */
    public List<int[]> shuffleSequences(
            List<int[]> sequences,
            long seed) {

        Random random = new Random(seed);

        List<int[]> shuffled = new ArrayList<>();

        for (int[] original : sequences) {

            int[] copy = original.clone();

            for (int i = copy.length - 1; i > 0; i--) {

                int j = random.nextInt(i + 1);

                int temp = copy[i];
                copy[i] = copy[j];
                copy[j] = temp;
            }

            shuffled.add(copy);
        }

        return shuffled;
    }

    /**
     * Checks whether a pattern is an ordered subsequence.
     * Matching items do not need to be contiguous.
     */
    public boolean contains(
            int[] sequence,
            int[] pattern) {

        int index = 0;

        for (int item : sequence) {

            if (index < pattern.length
                    && item == pattern[index]) {

                index++;
            }

            if (index == pattern.length) {
                return true;
            }
        }

        return index == pattern.length;
    }

    /**
     * Counts user sequences containing a given pattern.
     * Each user contributes at most one support count.
     */
    public int countSupport(
            List<int[]> sequences,
            int[] pattern) {

        int support = 0;

        for (int[] sequence : sequences) {

            if (contains(sequence, pattern)) {
                support++;
            }
        }

        return support;
    }

    /**
     * Stores the baseline evaluation result.
     */
    public static final class Result {

        public final Pattern pattern;
        public final double meanShuffledSupport;
        public final double shuffleRatio;

        public Result(
                Pattern pattern,
                double meanShuffledSupport,
                double shuffleRatio) {

            this.pattern = pattern;
            this.meanShuffledSupport = meanShuffledSupport;
            this.shuffleRatio = shuffleRatio;
        }
    }

    /**
     * Evaluates original patterns over multiple
     * independently shuffled sequence databases.
     */
    public List<Result> evaluate(
            List<int[]> sequences,
            List<Pattern> patterns,
            int repetitions,
            long seed) {

        if (repetitions < 1) {

            throw new IllegalArgumentException(
                    "Repetitions must be positive");
        }

        List<Result> results = new ArrayList<>();

        double[] supportSums =
                new double[patterns.size()];

        Random seedGenerator = new Random(seed);

        // Repeat the shuffle experiment.
        for (int r = 0; r < repetitions; r++) {

            long shuffleSeed = seedGenerator.nextLong();

            List<int[]> shuffled = shuffleSequences(
                    sequences,
                    shuffleSeed
            );

            // Count support for every original pattern,
            // including patterns below minimum support.
            for (int p = 0; p < patterns.size(); p++) {

                Pattern pattern = patterns.get(p);

                int shuffledSupport = countSupport(
                        shuffled,
                        pattern.items
                );

                supportSums[p] += shuffledSupport;
            }
        }

        // Calculate mean support and shuffle ratio.
        for (int p = 0; p < patterns.size(); p++) {

            Pattern pattern = patterns.get(p);

            double meanSupport =
                    supportSums[p] / repetitions;

            double ratio;

            // Handle zero shuffled support.
            if (meanSupport == 0.0) {

                ratio = pattern.support > 0
                        ? Double.POSITIVE_INFINITY
                        : Double.NaN;

            } else {

                ratio = pattern.support / meanSupport;
            }

            results.add(new Result(
                    pattern,
                    meanSupport,
                    ratio
            ));
        }

        return results;
    }

    /**
     * Converts integer tokens into readable pattern names.
     */
    private String decodePattern(
            int[] items,
            Map<Integer, String> tokenMap) {

        StringJoiner joiner = new StringJoiner(" > ");

        for (int item : items) {

            joiner.add(
                    tokenMap.getOrDefault(
                            item,
                            Integer.toString(item)
                    )
            );
        }

        return joiner.toString();
    }

    /**
     * Formats shuffle ratio for CSV output.
     */
    private String formatRatio(double ratio) {

        if (Double.isInfinite(ratio)) {
            return "Infinity";
        }

        if (Double.isNaN(ratio)) {
            return "";
        }

        return String.format(
                Locale.ROOT,
                "%.6f",
                ratio
        );
    }

    /**
     * Escapes a CSV field when necessary.
     */
    private String escapeCsv(String value) {

        if (value.contains(",")
                || value.contains("\"")
                || value.contains("\n")
                || value.contains("\r")) {

            return "\"" + value.replace("\"", "\"\"") + "\"";
        }

        return value;
    }

    /**
     * Writes detailed shuffle baseline results.
     */
    public void writeResults(
            Path outputFile,
            List<Result> results,
            Map<Integer, String> tokenMap,
            int userCount) {

        List<String> lines = new ArrayList<>();

        lines.add(
                "pattern,length,support_abs,support_rel,"
                        + "mean_shuffled_support,shuffle_ratio"
        );

        for (Result result : results) {

            Pattern pattern = result.pattern;

            String decoded = decodePattern(
                    pattern.items,
                    tokenMap
            );

            double relativeSupport = userCount == 0
                    ? 0.0
                    : (double) pattern.support / userCount;

            lines.add(String.format(
                    Locale.ROOT,
                    "%s,%d,%d,%.6f,%.6f,%s",
                    escapeCsv(decoded),
                    pattern.items.length,
                    pattern.support,
                    relativeSupport,
                    result.meanShuffledSupport,
                    formatRatio(result.shuffleRatio)
            ));
        }

        try {

            Path parent = outputFile.getParent();

            if (parent != null) {
                Files.createDirectories(parent);
            }

            Files.write(
                    outputFile,
                    lines,
                    StandardCharsets.UTF_8
            );

        } catch (IOException e) {

        throw AppException.runtime(
                "Cannot write shuffle results: "
                        + e.getMessage(), e);
        }
    }

    /**
 * Writes the final patterns.csv according to the
 * project's sequence output contract.
 */
public void writePatternsWithShuffleRatio(
        Path outputFile,
        List<Result> results,
        Map<Integer, String> tokenMap,
        int userCount) {

    List<String> lines = new ArrayList<>();

    lines.add(
            "pattern,length,support_abs,"
                    + "support_rel,shuffle_ratio"
    );

    for (Result result : results) {

        Pattern pattern = result.pattern;

        String decoded = decodePattern(
                pattern.items,
                tokenMap
        );

        double relativeSupport = userCount == 0
                ? 0.0
                : (double) pattern.support / userCount;

        lines.add(String.format(
                Locale.ROOT,
                "%s,%d,%d,%.6f,%s",
                escapeCsv(decoded),
                pattern.length(),
                pattern.support,
                relativeSupport,
                formatRatio(result.shuffleRatio)
        ));
    }

    try {

        Path parent = outputFile.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        Files.write(
                outputFile,
                lines,
                StandardCharsets.UTF_8
        );

    } catch (IOException e) {

        throw AppException.runtime(
                "Cannot write final patterns: "
                        + e.getMessage(), e);
    }
}

    /**
     * Standalone entry point for shuffle baseline.
     *
     * Arguments:
     * 0: sequences.txt
     * 1: token_map.csv
     * 2: output CSV file
     * 3: absolute minimum support
     * 4: maximum pattern length
     * 5: number of shuffle repetitions
     * 6: random seed
     */
    public static void main(String[] args) {

        try {
                if (args.length != 7) {
                throw AppException.badArgs(
                        "Usage: ShuffleBaseline "
                                + "<sequences> <token-map> "
                                + "<output-csv> <min-support> "
                                + "<max-length> <repetitions> "
                                + "<seed>");
                }

                Path sequenceFile = Path.of(args[0]);
                Path tokenMapFile = Path.of(args[1]);
                Path outputFile = Path.of(args[2]);

                int minSupport;
                int maxLength;
                int repetitions;
                long seed;

                try {
                minSupport = Integer.parseInt(args[3]);
                maxLength = Integer.parseInt(args[4]);
                repetitions = Integer.parseInt(args[5]);
                seed = Long.parseLong(args[6]);

                } catch (NumberFormatException e) {
                throw AppException.badArgs(
                        "min-support, max-length, repetitions "
                                + "and seed must be integers.");
                }

                if (minSupport < 1
                        || maxLength < 1
                        || repetitions < 1) {

                throw AppException.badArgs(
                        "min-support, max-length and "
                                + "repetitions must be positive.");
                }

                // Read input files.
                List<int[]> sequences =
                        SequenceFiles.readSequences(sequenceFile);

                Map<Integer, String> tokenMap =
                        SequenceFiles.readTokenMap(tokenMapFile);

                // Mine original frequent patterns.
                PrefixSpanMiner miner = new PrefixSpanMiner();

                List<Pattern> patterns = miner.mine(
                        sequences,
                        minSupport,
                        maxLength
                );

                ShuffleBaseline baseline = new ShuffleBaseline();

                // Measure baseline evaluation time.
                long startTime = System.nanoTime();

                List<Result> results = baseline.evaluate(
                        sequences,
                        patterns,
                        repetitions,
                        seed
                );

                long elapsedMs =
                        (System.nanoTime() - startTime) / 1_000_000;

                // Export results.
                baseline.writeResults(
                        outputFile,
                        results,
                        tokenMap,
                        sequences.size()
                );

                // Export final patterns according to the project contract.
                Path patternsFile =
                        outputFile.resolveSibling("patterns.csv");

                baseline.writePatternsWithShuffleRatio(
                        patternsFile,
                        results,
                        tokenMap,
                        sequences.size()
                );

                System.out.println(
                        "Final patterns: " + patternsFile);

                // Print experiment summary.
                System.out.println(
                        "Shuffle baseline completed.");

                System.out.println(
                        "Users: " + sequences.size());

                System.out.println(
                        "Original patterns: " + patterns.size());

                System.out.println(
                        "Minimum support: " + minSupport);

                System.out.println(
                        "Maximum length: " + maxLength);

                System.out.println(
                        "Shuffle repetitions: " + repetitions);

                System.out.println(
                        "Random seed: " + seed);

                System.out.println(
                        "Execution time: " + elapsedMs + " ms");

                System.out.println(
                        "Output: " + outputFile);

        } catch (AppException e) {

                System.err.println(e.getMessage());
                System.exit(e.exitCode().code);

        } catch (Exception e) {

                System.err.println(
                        "Shuffle baseline failed: " + e.getMessage());

                System.exit(ExitCode.RUNTIME_ERROR.code);
        }
    }
}