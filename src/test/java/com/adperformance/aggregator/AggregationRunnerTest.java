package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.adperformance.aggregator.AggregationRunner.AggregationResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AggregationRunnerTest {

    private static final String HEADER = "campaign_id,date,impressions,clicks,spend,conversions";
    private static final int ROWS = 2_000;
    private static final int CAMPAIGNS = 13;
    private static final List<Long> MALFORMED_LINES = List.of(2L, 100L, 777L, 1500L, 2001L);

    @TempDir
    Path dir;

    /** Lines are numbered from 1; line 1 is the header. Malformed lines replace data rows. */
    private record Fixture(Path file, Map<String, long[]> expected) {
    }

    private Fixture generate() throws IOException {
        StringBuilder content = new StringBuilder(HEADER).append("\r\n");
        Map<String, long[]> expected = new TreeMap<>();
        for (int i = 0; i < ROWS; i++) {
            long lineNumber = i + 2L;
            if (MALFORMED_LINES.contains(lineNumber)) {
                content.append("CMP1,2025-01-01,1,1,1.999,1\r\n");
                continue;
            }
            String campaign = "CMP" + (i % CAMPAIGNS);
            long impressions = 1_000L + i * 7L;
            long clicks = i % 97;
            long cents = i * 31L % 10_000;
            long conversions = i % 5;
            content.append(campaign).append(",2025-02-").append(String.format("%02d", i % 28 + 1)).append(',')
                    .append(impressions).append(',').append(clicks).append(',')
                    .append(cents / 100).append('.').append(String.format("%02d", cents % 100)).append(',')
                    .append(conversions).append("\r\n");
            long[] totals = expected.computeIfAbsent(campaign, c -> new long[4]);
            totals[0] += impressions;
            totals[1] += clicks;
            totals[2] += cents;
            totals[3] += conversions;
        }
        return new Fixture(Files.writeString(dir.resolve("input.csv"), content), expected);
    }

    private static void assertTotals(Map<String, long[]> expected, Map<String, CampaignStats> actual) {
        assertEquals(expected.keySet(), actual.keySet());
        expected.forEach((campaign, totals) -> {
            CampaignStats stats = actual.get(campaign);
            assertArrayEquals(totals,
                    new long[] {stats.impressions(), stats.clicks(), stats.spendCents(), stats.conversions()},
                    campaign);
        });
    }

    @ParameterizedTest(name = "{0} threads")
    @ValueSource(ints = {1, 2, 3, 8, 32})
    void mergesChunksIntoExactTotals(int threads) throws IOException {
        Fixture fixture = generate();

        AggregationResult result = AggregationRunner.run(fixture.file(), threads);

        assertTotals(fixture.expected(), result.totals());
        assertEquals(ROWS - MALFORMED_LINES.size(), result.report().validRows());
        assertEquals(ROWS + 1, result.report().lineCount());
    }

    @ParameterizedTest(name = "{0} threads")
    @ValueSource(ints = {1, 4, 8, 32})
    void reportsGlobalMalformedLineNumbersRegardlessOfThreads(int threads) throws IOException {
        Fixture fixture = generate();

        AggregationResult result = AggregationRunner.run(fixture.file(), threads, 64);

        assertEquals(MALFORMED_LINES.size(), result.report().malformedRows());
        assertArrayEquals(MALFORMED_LINES.stream().mapToLong(Long::longValue).toArray(),
                result.report().firstMalformedLines());
        assertEquals("Skipped 5 malformed rows (first: 2, 100, 777, 1500, 2001)",
                result.report().malformedSummary());
    }

    @Test
    void tinyBufferGivesSameTotalsAsDefaultBuffer() throws IOException {
        Fixture fixture = generate();

        assertTotals(fixture.expected(), AggregationRunner.run(fixture.file(), 4, 60).totals());
    }

    @Test
    void returnsCampaignsInAscendingIdOrder() throws IOException {
        Path file = Files.writeString(dir.resolve("input.csv"),
                "b,2025-01-01,1,1,1,1\na,2025-01-01,1,1,1,1\nc,2025-01-01,1,1,1,1\n");

        assertEquals(List.of("a", "b", "c"), List.copyOf(AggregationRunner.run(file, 3).totals().keySet()));
    }

    @Test
    void emptyFileGivesNoCampaigns() throws IOException {
        Path file = Files.writeString(dir.resolve("input.csv"), "");

        AggregationResult result = AggregationRunner.run(file, 8);

        assertTrue(result.totals().isEmpty());
        assertEquals(0, result.report().lineCount());
        assertEquals(0, result.report().malformedRows());
    }

    @Test
    void headerOnlyFileGivesNoCampaigns() throws IOException {
        Path file = Files.writeString(dir.resolve("input.csv"), HEADER + "\r\n");

        AggregationResult result = AggregationRunner.run(file, 8);

        assertTrue(result.totals().isEmpty());
        assertEquals(0, result.report().malformedRows());
    }

    @Test
    void handlesMoreThreadsThanLines() throws IOException {
        Path file = Files.writeString(dir.resolve("input.csv"),
                HEADER + "\nA,2025-01-01,1,1,1,1\nA,2025-01-01,2,2,2,2");

        AggregationResult result = AggregationRunner.run(file, 32);

        assertEquals(3, result.totals().get("A").impressions());
        assertEquals(2, result.report().validRows());
    }

    @Test
    void keepsTotalsBeyondIntegerMaxValue() throws IOException {
        StringBuilder content = new StringBuilder(HEADER).append('\n');
        for (int i = 0; i < 4; i++) {
            content.append("BIG,2025-01-01,2000000000,1500000000,30000000.00,1000000000\n");
        }
        Path file = Files.writeString(dir.resolve("input.csv"), content);

        CampaignStats big = AggregationRunner.run(file, 2).totals().get("BIG");

        assertEquals(8_000_000_000L, big.impressions());
        assertEquals(6_000_000_000L, big.clicks());
        assertEquals(12_000_000_000L, big.spendCents());
        assertEquals(4_000_000_000L, big.conversions());
    }

    @Test
    void failsLoudlyWhenTotalsOverflow() throws IOException {
        String row = "X,2025-01-01,999999999999999999,0,0,0\n";
        Path file = Files.writeString(dir.resolve("input.csv"), row.repeat(10));

        assertThrows(ArithmeticException.class, () -> AggregationRunner.run(file, 2));
    }

    @Test
    void missingInputFileThrowsIoException() {
        assertThrows(NoSuchFileException.class, () -> AggregationRunner.run(dir.resolve("missing.csv"), 2));
    }
}
