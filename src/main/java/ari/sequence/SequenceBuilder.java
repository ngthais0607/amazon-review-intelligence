package ari.sequence;

import ari.AppException;
import ari.data.JsonlReader;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.StringJoiner;
import ari.ExitCode;

/**
 * Builds chronological user-level sequences from
 * preprocessed Amazon review data.
 *
 * Each event is represented by platform_group:sentiment.
 */
public final class SequenceBuilder {

    private static final Map<String, Integer> TOKEN_MAP =
            createTokenMap();

    /**
     * Creates a deterministic token mapping.
     */
    private static Map<String, Integer> createTokenMap() {

        Map<String, Integer> map = new LinkedHashMap<>();

        map.put("PlayStation:POS", 1);
        map.put("PlayStation:NEG", 2);
        map.put("Nintendo:POS", 3);
        map.put("PC:NEG", 4);
        map.put("Nintendo:NEG", 5);
        map.put("PC:POS", 6);
        map.put("Xbox:POS", 7);
        map.put("Xbox:NEG", 8);
        map.put("Legacy:POS", 9);
        map.put("Legacy:NEG", 10);
        map.put("Accessories:POS", 11);
        map.put("Accessories:NEG", 12);
        map.put("Other:POS", 13);
        map.put("Other:NEG", 14);

        return map;
    }

    /**
     * Represents a single review event.
     */
    private static final class Event {

        final long timestamp;
        final String parentAsin;
        final int tokenId;

        Event(long timestamp,
              String parentAsin,
              int tokenId) {

            this.timestamp = timestamp;
            this.parentAsin = parentAsin;
            this.tokenId = tokenId;
        }
    }

    /**
     * Reads preprocessed reviews and groups events by user.
     */
    private Map<String, List<Event>> readEvents(Path input) {

        Map<String, List<Event>> users = new TreeMap<>();

        JsonlReader reader = new JsonlReader();

        JsonlReader.Stats stats = reader.read(
                input, (node, line) -> {

            String userId = requiredText(
                    node, "user_id", line);

            String parentAsin = requiredText(
                    node, "parent_asin", line);

            String platform = requiredText(
                    node, "platform_group", line);

            JsonNode timestampNode = node.get("timestamp");

            if (timestampNode == null
                    || !timestampNode.isIntegralNumber()
                    || !timestampNode.canConvertToLong()) {

                throw AppException.badInput(
                        "Invalid timestamp at line " + line);
            }

            long timestamp = timestampNode.asLong();

            JsonNode ratingNode = node.get("rating");

            if (ratingNode == null
                    || !ratingNode.isNumber()) {

                throw AppException.badInput(
                        "Invalid rating at line " + line);
            }

            double rating = ratingNode.asDouble();

            if (!Double.isFinite(rating)
                    || rating < 1.0
                    || rating > 5.0) {

                throw AppException.badInput(
                        "Rating out of range at line " + line);
            }

            // Rating 4 or 5 is Positive.
            // Rating below 4 is Negative.
            String sentiment =
                    rating >= 4.0 ? "POS" : "NEG";

            String token = platform + ":" + sentiment;

            Integer tokenId = TOKEN_MAP.get(token);

            if (tokenId == null) {

                throw AppException.badInput(
                        "Unknown token at line "
                                + line + ": " + token);
            }

            users.computeIfAbsent(
                    userId,
                    key -> new ArrayList<>()
            ).add(new Event(
                    timestamp,
                    parentAsin,
                    tokenId
            ));
        });

        if (stats.malformedRecords() > 0
                || stats.invalidRecords() > 0) {

            throw AppException.badInput(
                    "Invalid records in sequence input: "
                            + input);
        }

        return users;
    }

    /**
     * Validates required textual fields.
     */
    private static String requiredText(
            JsonNode node,
            String field,
            long line) {

        JsonNode value = node.get(field);

        if (value == null
                || !value.isTextual()
                || value.asText().isBlank()) {

            throw AppException.badInput(
                    "Missing or invalid field "
                            + field + " at line " + line);
        }

        return value.asText();
    }

    /**
     * Builds sequences.txt and token_map.csv.
     */
    public void build(
            Path input,
            Path outputDirectory,
            int minEvents,
            int maxEvents) {

        // Validate sequence length parameters.
        if (minEvents < 1 || maxEvents < minEvents) {

            throw new IllegalArgumentException(
                    "Invalid minEvents or maxEvents");
        }

        Map<String, List<Event>> users =
                readEvents(input);

        List<String> sequenceLines = new ArrayList<>();

        int totalUsers = users.size();
        int retainedUsers = 0;
        int skippedUsers = 0;
        int truncatedUsers = 0;

        long totalEvents = 0;
        long retainedEvents = 0;

        for (Map.Entry<String, List<Event>> entry
                : users.entrySet()) {

            List<Event> events = entry.getValue();

            totalEvents += events.size();

            // Sort by timestamp, then parent_asin.
            events.sort(
                    Comparator.comparingLong(
                            (Event e) -> e.timestamp)
                            .thenComparing(e -> e.parentAsin)
            );

            // Skip users with insufficient events.
            if (events.size() < minEvents) {

                skippedUsers++;
                continue;
            }

            // Keep the most recent maxEvents events.
            int startIndex = Math.max(
                    0, events.size() - maxEvents);

            if (startIndex > 0) {
                truncatedUsers++;
            }

            StringJoiner sequence = new StringJoiner(" ");

            // Encode retained events.
            for (int i = startIndex;
                i < events.size();
                i++) {

                sequence.add(
                        Integer.toString(events.get(i).tokenId)
                );

                retainedEvents++;
            }

            sequenceLines.add(sequence.toString());

            retainedUsers++;
        }

        // Prepare token_map.csv.
        List<String> tokenLines = new ArrayList<>();

        tokenLines.add("id,token");

        for (Map.Entry<String, Integer> entry
                : TOKEN_MAP.entrySet()) {

            tokenLines.add(
                    entry.getValue()
                            + ","
                            + entry.getKey()
            );
        }

        // Write output files.
        try {

            Files.createDirectories(outputDirectory);

            Files.write(
                    outputDirectory.resolve("sequences.txt"),
                    sequenceLines,
                    StandardCharsets.UTF_8
            );

            Files.write(
                    outputDirectory.resolve("token_map.csv"),
                    tokenLines,
                    StandardCharsets.UTF_8
            );

        } catch (IOException e) {

        throw AppException.runtime(
                "Cannot write sequence output: "
                        + e.getMessage(), e);
        }

        // Print build summary.
        System.out.println("Sequence building completed.");

        System.out.println(
                "Input users: " + totalUsers);

        System.out.println(
                "Input events: " + totalEvents);

        System.out.println(
                "Retained users: " + retainedUsers);

        System.out.println(
                "Skipped users: " + skippedUsers);

        System.out.println(
                "Truncated users: " + truncatedUsers);

        System.out.println(
                "Retained events: " + retainedEvents);

        System.out.println(
                "Token types: " + TOKEN_MAP.size());

        System.out.println(
                "Sequences: "
                        + outputDirectory.resolve(
                                "sequences.txt"));

        System.out.println(
                "Token map: "
                        + outputDirectory.resolve(
                                "token_map.csv"));
    }

    /**
     * Standalone entry point for sequence generation.
     *
     * Arguments:
     * 0: Input JSONL file
     * 1: Output directory
     * 2: Minimum events per user
     * 3: Maximum events per user
     */
    public static void main(String[] args) {

        try {
                if (args.length != 4) {
                throw AppException.badArgs(
                        "Usage: SequenceBuilder "
                                + "<input> <output-directory> "
                                + "<min-events> <max-events>");
                }

                Path input = Path.of(args[0]);

                Path outputDirectory = Path.of(args[1]);

                int minEvents;
                int maxEvents;

                try {
                minEvents = Integer.parseInt(args[2]);
                maxEvents = Integer.parseInt(args[3]);

                } catch (NumberFormatException e) {
                throw AppException.badArgs(
                        "min-events and max-events must be integers.");
                }

                if (minEvents < 1 || maxEvents < minEvents) {
                throw AppException.badArgs(
                        "Require 1 <= min-events <= max-events.");
                }

                new SequenceBuilder().build(
                        input,
                        outputDirectory,
                        minEvents,
                        maxEvents
                );

        } catch (AppException e) {

                System.err.println(e.getMessage());
                System.exit(e.exitCode().code);

        } catch (Exception e) {

                System.err.println(
                        "Sequence building failed: " + e.getMessage());

                System.exit(ExitCode.RUNTIME_ERROR.code);
        }
    }
}