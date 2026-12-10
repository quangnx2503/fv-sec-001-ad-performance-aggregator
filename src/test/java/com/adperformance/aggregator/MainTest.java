package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {

    @TempDir
    Path dir;

    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();

    private int run(String... args) {
        try (PrintStream out = new PrintStream(stdout, true, StandardCharsets.UTF_8);
                PrintStream err = new PrintStream(stderr, true, StandardCharsets.UTF_8)) {
            return Main.run(args, out, err);
        }
    }

    private String out() {
        return stdout.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return stderr.toString(StandardCharsets.UTF_8);
    }

    private Path validInput() throws IOException {
        return Files.writeString(dir.resolve("in.csv"),
                "campaign_id,date,impressions,clicks,spend,conversions\r\n"
                        + "A,2025-01-01,100,10,5.00,2\r\n"
                        + "A,2025-01-01,x,10,5.00,2\r\n");
    }

    @Test
    void returnsUsageExitCodeWhenNoArgumentsGiven() {
        assertEquals(Main.EXIT_USAGE, run());
        assertTrue(err().contains("Missing required option --input"));
        assertTrue(err().contains("Usage:"));
    }

    @Test
    void returnsUsageExitCodeForUnknownFlag() {
        assertEquals(Main.EXIT_USAGE, run("--input", "in.csv", "--bogus", "1"));
        assertTrue(err().contains("Unknown option: --bogus"));
    }

    @Test
    void returnsUsageExitCodeForInvalidThreads() {
        assertEquals(Main.EXIT_USAGE, run("--input", "in.csv", "--threads", "0"));
    }

    @Test
    void printsHelpToStdoutAndSucceeds() {
        assertEquals(Main.EXIT_OK, run("--help"));
        assertTrue(out().startsWith("Usage:"));
        assertEquals("", err());
    }

    @Test
    void returnsFailureExitCodeWhenInputFileIsMissing() {
        Path missing = dir.resolve("missing.csv");

        assertEquals(Main.EXIT_FAILURE, run("--input", missing.toString(), "--output", dir.toString()));
        assertTrue(err().contains("input file not found or not readable: " + missing));
    }

    @Test
    void returnsFailureExitCodeWhenInputIsADirectory() {
        assertEquals(Main.EXIT_FAILURE, run("--input", dir.toString(), "--output", dir.resolve("o").toString()));
    }

    @Test
    void returnsFailureExitCodeWhenOutputCannotBeCreated() throws IOException {
        Path input = validInput();
        Path blocker = Files.writeString(dir.resolve("not-a-dir"), "x");

        assertEquals(Main.EXIT_FAILURE, run("--input", input.toString(), "--output", blocker.toString()));
        assertTrue(err().startsWith("Error: "), err());
    }

    @Test
    void succeedsAndReportsSummaryAndMalformedRows() throws IOException {
        Path input = validInput();
        Path output = dir.resolve("out");

        assertEquals(Main.EXIT_OK, run("--input", input.toString(), "--output", output.toString(), "--threads", "2"));

        assertTrue(out().contains("Processed 1 rows from " + input), out());
        assertTrue(out().contains("Campaigns: 1, malformed: 1, anomalies: clicks>impressions=0, conversions>clicks=0"),
                out());
        assertTrue(out().contains("Peak heap: "), out());
        assertTrue(out().contains("(1 rows)"), out());
        assertEquals("Skipped 1 malformed rows (first: 3)", err().strip());
        assertEquals(CsvResultWriter.HEADER + "\nA,100,10,5.00,2,0.1000,2.50\n",
                Files.readString(output.resolve(CsvResultWriter.CTR_FILE)));
    }

    @Test
    void returnsFailureExitCodeWhenTotalsOverflow() throws IOException {
        Path input = Files.writeString(dir.resolve("huge.csv"),
                "X,2025-01-01,999999999999999999,0,0,0\n".repeat(10));

        assertEquals(Main.EXIT_FAILURE, run("--input", input.toString(), "--output", dir.resolve("o").toString()));
        assertTrue(err().contains("does not fit in a 64-bit counter"), err());
    }
}
