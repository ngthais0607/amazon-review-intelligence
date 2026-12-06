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

/**
 * Runs parameter sensitivity experiments
 * for sequential pattern mining.
 */
public final class SequenceExperiments {

    private static final double[] MIN_SUPPORTS = {
            0.05, 0.10, 0.15, 0.20
    };

    private static final int[] MAX_LENGTHS = {
            2, 3, 4
    };

    private final PrefixSpanMiner miner =
            new PrefixSpanMiner();

    /**
     * Stores the result of a single experiment.
     */
    public static final class ExperimentResult {

        public final double minSupportRelative;
        public final int minSupportAbsolute;
        public final int maxLength;
        public final int totalPatterns;
        public final int[] patternsByLength;
        public final double executionMs;

        public ExperimentResult(
                double minSupportRelative,
                int minSupportAbsolute,
                int maxLength,
                int totalPatterns,
                int[] patternsByLength,
                double executionMs) {

            this.minSupportRelative = minSupportRelative;
            this.minSupportAbsolute = minSupportAbsolute;
            this.maxLength = maxLength;
            this.totalPatterns = totalPatterns;
            this.patternsByLength = patternsByLength.clone();
            this.executionMs = executionMs;
        }
    }

    /**
     * Executes one PrefixSpan configuration.
     */
    public ExperimentResult runExperiment(
            List<int[]> sequences,
            double minSupportRelative,
            int maxLength) {

        if (!Double.isFinite(minSupportRelative)
                || minSupportRelative <= 0.0
                || minSupportRelative > 1.0
                || maxLength < 1) {

            throw new IllegalArgumentException(
                    "Invalid experiment parameters");
        }

        int minSupportAbsolute = Math.max(
                1,
                (int) Math.ceil(
                        minSupportRelative * sequences.size()
                )
        );

        long startTime = System.nanoTime();

        List<Pattern> patterns = miner.mine(
                sequences,
                minSupportAbsolute,
                maxLength
        );

        double executionMs =
                (System.nanoTime() - startTime)
                        / 1_000_000.0;

        int[] patternsByLength =
                new int[maxLength + 1];

        // Count patterns by length.
        for (Pattern pattern : patterns) {

            patternsByLength[pattern.length()]++;
        }

        return new ExperimentResult(
                minSupportRelative,
                minSupportAbsolute,
                maxLength,
                patterns.size(),
                patternsByLength,
                executionMs
        );
    }

    /**
     * Runs all combinations of minimum support
     * and maximum pattern length.
     */
    public List<ExperimentResult> runSweep(
            List<int[]> sequences) {

        List<ExperimentResult> results =
                new ArrayList<>();

        for (double minSupport : MIN_SUPPORTS) {

            for (int maxLength : MAX_LENGTHS) {

                ExperimentResult result =
                        runExperiment(
                                sequences,
                                minSupport,
                                maxLength
                        );

                results.add(result);

                System.out.printf(
                        Locale.ROOT,
                        "minSupport=%.2f, "
                                + "absolute=%d, "
                                + "maxLength=%d, "
                                + "patterns=%d, "
                                + "time=%.3f ms%n",
                        result.minSupportRelative,
                        result.minSupportAbsolute,
                        result.maxLength,
                        result.totalPatterns,
                        result.executionMs
                );
            }
        }

        return results;
    }

    /**
     * Returns the number of patterns of a given length.
     */
    private int countAtLength(
            ExperimentResult result,
            int length) {

        if (length >= result.patternsByLength.length) {
            return 0;
        }

        return result.patternsByLength[length];
    }

    /**
     * Writes the experiment results to CSV.
     */
    public void writeResults(
            Path outputFile,
            List<ExperimentResult> results,
            int userCount) {

        List<String> lines = new ArrayList<>();

        lines.add(
                "experiment_id,users,min_support_rel,"
                        + "min_support_abs,max_length,"
                        + "total_patterns,length_1,"
                        + "length_2,length_3,length_4,"
                        + "execution_ms"
        );

        int experimentIndex = 1;

        for (ExperimentResult result : results) {

            lines.add(String.format(
                    Locale.ROOT,
                    "SEQ-02-%02d,%d,%.6f,%d,%d,"
                            + "%d,%d,%d,%d,%d,%.3f",
                    experimentIndex++,
                    userCount,
                    result.minSupportRelative,
                    result.minSupportAbsolute,
                    result.maxLength,
                    result.totalPatterns,
                    countAtLength(result, 1),
                    countAtLength(result, 2),
                    countAtLength(result, 3),
                    countAtLength(result, 4),
                    result.executionMs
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
                        "Cannot write experiment results: "
                                + e.getMessage(), e
                );
        }
    }

    /**
     * Standalone entry point for parameter sweep.
     *
     * Arguments:
     * 0: sequences.txt
     * 1: output CSV file
     */
    public static void main(String[] args) {

        try {
                if (args.length != 2) {
                throw AppException.badArgs(
                        "Usage: SequenceExperiments "
                                + "<sequences> <output-csv>");
                }

                Path sequenceFile = Path.of(args[0]);
                Path outputFile = Path.of(args[1]);

                List<int[]> sequences =
                        SequenceFiles.readSequences(sequenceFile);

                SequenceExperiments experiments =
                        new SequenceExperiments();

                System.out.println(
                        "Starting parameter sweep.");

                System.out.println(
                        "Users: " + sequences.size());

                List<ExperimentResult> results =
                        experiments.runSweep(sequences);

                experiments.writeResults(
                        outputFile,
                        results,
                        sequences.size()
                );

                System.out.println(
                        "Parameter sweep completed.");

                System.out.println(
                        "Configurations: " + results.size());

                System.out.println(
                        "Output: " + outputFile);

        } catch (AppException e) {

                System.err.println(e.getMessage());
                System.exit(e.exitCode().code);

        } catch (Exception e) {

                System.err.println(
                        "Parameter sweep failed: " + e.getMessage());

                System.exit(ExitCode.RUNTIME_ERROR.code);
        }
    }
}