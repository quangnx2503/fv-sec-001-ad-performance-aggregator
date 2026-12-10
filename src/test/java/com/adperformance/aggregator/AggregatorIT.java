package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * End-to-end runs of {@link Main#run} on a generated CSV whose expected output is written out by hand.
 *
 * <p>Each campaign repeats one row {@value #ROWS_PER_CAMPAIGN} times, so its totals are easy to check by
 * hand. The values are chosen to cover the edge cases: CTR and CPA ties broken by id, CTRs that round to
 * the same 4 decimals but differ exactly, zero impressions, zero conversions, zero clicks, HALF_UP at
 * {@code x.xx5}, and more than ten eligible campaigns.
 */
class AggregatorIT {

    private static final String INPUT_HEADER = "campaign_id,date,impressions,clicks,spend,conversions";
    private static final String OUTPUT_HEADER =
            "campaign_id,total_impressions,total_clicks,total_spend,total_conversions,CTR,CPA\n";
    private static final int ROWS_PER_CAMPAIGN = 150;
    private static final int MALFORMED_EVERY = 200;

    /** One repeated input row per campaign: id, impressions, clicks, spend, conversions. */
    private static final String[][] CAMPAIGN_ROWS = {
        {"C14", "100", "10", "0.01", "2"},
        {"C13", "8000", "0", "0.00", "0"},
        {"C12", "7000", "1", "50.00", "1"},
        {"C11", "6000", "6", "0.30", "1"},
        {"C10", "5000", "10", "2.22", "2"},
        {"C09", "4000", "20", "1.01", "1"},
        {"C08", "500", "40", "20.00", "0"},
        {"C07", "0", "0", "12.34", "1"},
        {"C06", "10000", "333", "9.99", "3"},
        {"C05", "30000", "1000", "7.50", "1"},
        {"C04", "3000", "100", "10.00", "2"},
        {"C03", "2000", "90", "18.00", "3"},
        {"C02", "1000", "50", "30.00", "5"},
        {"C01", "1000", "50", "25.00", "5"},
    };

    private static final String[] MALFORMED_ROWS = {
        "C01,2025-01-01,abc,1,1.00,1",
        "C01,2025-01-01,1,1,1.005,1",
        "\"C01\",2025-01-01,1,1,1.00,1",
        "C01,2025-01-01,1,1,1.00",
        "",
        "C01,2025-01-01,-5,1,1.00,1",
        "C01,2025-1-1,1,1,1.00,1",
        "C01,2025-01-01,1,1,1e3,1",
        INPUT_HEADER,
        "C01,2025-01-01,1,1,1.00,1,extra",
    };

    private static final String EXPECTED_CTR = OUTPUT_HEADER
            + "C14,15000,1500,1.50,300,0.1000,0.01\n"
            + "C08,75000,6000,3000.00,0,0.0800,\n"
            + "C01,150000,7500,3750.00,750,0.0500,5.00\n"
            + "C02,150000,7500,4500.00,750,0.0500,6.00\n"
            + "C03,300000,13500,2700.00,450,0.0450,6.00\n"
            + "C04,450000,15000,1500.00,300,0.0333,5.00\n"
            + "C05,4500000,150000,1125.00,150,0.0333,7.50\n"
            + "C06,1500000,49950,1498.50,450,0.0333,3.33\n"
            + "C09,600000,3000,151.50,150,0.0050,1.01\n"
            + "C10,750000,1500,333.00,300,0.0020,1.11\n";

    private static final String EXPECTED_CPA = OUTPUT_HEADER
            + "C14,15000,1500,1.50,300,0.1000,0.01\n"
            + "C11,900000,900,45.00,150,0.0010,0.30\n"
            + "C09,600000,3000,151.50,150,0.0050,1.01\n"
            + "C10,750000,1500,333.00,300,0.0020,1.11\n"
            + "C06,1500000,49950,1498.50,450,0.0333,3.33\n"
            + "C01,150000,7500,3750.00,750,0.0500,5.00\n"
            + "C04,450000,15000,1500.00,300,0.0333,5.00\n"
            + "C02,150000,7500,4500.00,750,0.0500,6.00\n"
            + "C03,300000,13500,2700.00,450,0.0450,6.00\n"
            + "C05,4500000,150000,1125.00,150,0.0333,7.50\n";

    @TempDir
    Path dir;

    private Path input;
    private final List<Long> malformedLineNumbers = new ArrayList<>();

    @BeforeEach
    void generateInput() throws IOException {
        StringBuilder csv = new StringBuilder(INPUT_HEADER).append("\r\n");
        long lineNumber = 1;
        int dataRows = 0;
        for (int round = 0; round < ROWS_PER_CAMPAIGN; round++) {
            for (String[] row : CAMPAIGN_ROWS) {
                if (++dataRows % MALFORMED_EVERY == 0) {
                    csv.append(MALFORMED_ROWS[malformedLineNumbers.size() % MALFORMED_ROWS.length]).append("\r\n");
                    malformedLineNumbers.add(++lineNumber);
                }
                String date = String.format("2025-%02d-%02d", round % 12 + 1, round % 28 + 1);
                csv.append(row[0]).append(',').append(date).append(',').append(row[1]).append(',')
                        .append(row[2]).append(',').append(row[3]).append(',').append(row[4]).append("\r\n");
                lineNumber++;
            }
        }
        input = Files.writeString(dir.resolve("ad_data.csv"), csv);
    }

    private record RunResult(int exitCode, String stdout, String stderr, Path output) {
    }

    private RunResult runMain(String outputName, int threads) {
        Path output = dir.resolve(outputName);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        int exit;
        try (PrintStream out = new PrintStream(stdout, true, StandardCharsets.UTF_8);
                PrintStream err = new PrintStream(stderr, true, StandardCharsets.UTF_8)) {
            exit = Main.run(new String[] {"--input", input.toString(), "--output", output.toString(),
                "--threads", Integer.toString(threads)}, out, err);
        }
        return new RunResult(exit, stdout.toString(StandardCharsets.UTF_8), stderr.toString(StandardCharsets.UTF_8),
                output);
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    @ParameterizedTest(name = "{0} threads")
    @ValueSource(ints = {1, 3, 8})
    void producesExactExpectedFiles(int threads) throws IOException {
        RunResult run = runMain("out", threads);

        assertEquals(Main.EXIT_OK, run.exitCode(), run.stderr());
        assertEquals(EXPECTED_CTR, read(run.output().resolve(CsvResultWriter.CTR_FILE)));
        assertEquals(EXPECTED_CPA, read(run.output().resolve(CsvResultWriter.CPA_FILE)));
    }

    @Test
    void countsAndReportsMalformedRows() {
        RunResult run = runMain("out", 4);

        int dataRows = CAMPAIGN_ROWS.length * ROWS_PER_CAMPAIGN;
        assertEquals(dataRows / MALFORMED_EVERY, malformedLineNumbers.size());
        StringBuilder expectedLines = new StringBuilder();
        for (int i = 0; i < ParseReport.MAX_SAMPLES; i++) {
            expectedLines.append(i == 0 ? "" : ", ").append(malformedLineNumbers.get(i));
        }
        assertEquals("Skipped " + malformedLineNumbers.size() + " malformed rows (first: " + expectedLines + ")",
                run.stderr().strip());
        assertTrue(run.stdout().contains("Processed " + dataRows + " rows"), run.stdout());
        assertTrue(run.stdout().contains("Campaigns: 14, malformed: " + malformedLineNumbers.size()
                + ", anomalies: clicks>impressions=0, conversions>clicks=" + ROWS_PER_CAMPAIGN), run.stdout());
    }

    @Test
    void singleAndMultiThreadedRunsAreByteIdentical() throws IOException {
        RunResult single = runMain("single", 1);
        RunResult parallel = runMain("parallel", 8);

        assertEquals(Main.EXIT_OK, single.exitCode());
        assertEquals(Main.EXIT_OK, parallel.exitCode());
        for (String file : List.of(CsvResultWriter.CTR_FILE, CsvResultWriter.CPA_FILE)) {
            assertEquals(-1L, Files.mismatch(single.output().resolve(file), parallel.output().resolve(file)), file);
        }
    }

    @Test
    void keepsTotalsBeyondIntegerMaxValue() throws IOException {
        String row = "BIG,2025-01-01,2000000000,1500000000,30000000.00,1000000000\n";
        input = Files.writeString(dir.resolve("big.csv"), INPUT_HEADER + "\n" + row.repeat(4));

        RunResult run = runMain("big-out", 2);

        assertEquals(Main.EXIT_OK, run.exitCode(), run.stderr());
        String expected = OUTPUT_HEADER + "BIG,8000000000,6000000000,120000000.00,4000000000,0.7500,0.03\n";
        assertEquals(expected, read(run.output().resolve(CsvResultWriter.CTR_FILE)));
        assertEquals(expected, read(run.output().resolve(CsvResultWriter.CPA_FILE)));
    }

    @Test
    void writesHeaderOnlyFilesForHeaderOnlyInput() throws IOException {
        input = Files.writeString(dir.resolve("empty.csv"), INPUT_HEADER + "\r\n");

        RunResult run = runMain("empty-out", 8);

        assertEquals(Main.EXIT_OK, run.exitCode(), run.stderr());
        assertEquals(OUTPUT_HEADER, read(run.output().resolve(CsvResultWriter.CTR_FILE)));
        assertEquals(OUTPUT_HEADER, read(run.output().resolve(CsvResultWriter.CPA_FILE)));
        assertEquals("Skipped 0 malformed rows", run.stderr().strip());
    }
}
