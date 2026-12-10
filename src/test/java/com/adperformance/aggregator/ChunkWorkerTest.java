package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.adperformance.aggregator.ChunkSplitter.ByteRange;
import com.adperformance.aggregator.ChunkWorker.ChunkResult;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChunkWorkerTest {

    private static final String HEADER = "campaign_id,date,impressions,clicks,spend,conversions";
    /** Smallest buffer that still holds the 55-byte CRLF header line. */
    private static final int TINY_BUFFER = 64;

    @TempDir
    Path dir;

    private ChunkResult runWhole(byte[] content, boolean firstChunk, int bufferSize) throws IOException {
        Path file = Files.write(dir.resolve("input.csv"), content);
        return new ChunkWorker(file, new ByteRange(0, content.length), firstChunk, bufferSize).call();
    }

    private ChunkResult runWhole(String content, int bufferSize) throws IOException {
        return runWhole(content.getBytes(StandardCharsets.UTF_8), true, bufferSize);
    }

    private static void assertStats(CampaignStats stats, long impressions, long clicks, long spendCents,
            long conversions) {
        assertEquals(impressions, stats.impressions(), "impressions");
        assertEquals(clicks, stats.clicks(), "clicks");
        assertEquals(spendCents, stats.spendCents(), "spendCents");
        assertEquals(conversions, stats.conversions(), "conversions");
    }

    @Test
    void skipsHeaderAndSumsRowsPerCampaign() throws IOException {
        ChunkResult result = runWhole(HEADER + "\r\n"
                + "A,2025-01-01,100,10,1.50,2\r\n"
                + "B,2025-01-01,50,5,2,1\r\n"
                + "A,2025-01-01,200,20,0.25,3\r\n", ChunkWorker.DEFAULT_BUFFER_SIZE);

        assertEquals(2, result.stats().size());
        assertStats(result.stats().get("A"), 300, 30, 175, 5);
        assertStats(result.stats().get("B"), 50, 5, 200, 1);
        assertEquals(3, result.report().validRows());
        assertEquals(0, result.report().malformedRows());
        assertEquals(4, result.report().lineCount());
    }

    @ParameterizedTest(name = "buffer {0} bytes")
    @ValueSource(ints = {29, 32, 33, 47, 64, 1 << 20})
    void rowsSpanningBufferRefillsGiveSameTotals(int bufferSize) throws IOException {
        StringBuilder content = new StringBuilder();
        long[] expectedA = new long[4];
        long[] expectedB = new long[4];
        for (int i = 0; i < 300; i++) {
            boolean isA = i % 2 == 0;
            content.append(isA ? "A" : "BB").append(",2025-01-01,").append(i).append(',')
                    .append(i % 10).append(',').append(i % 5).append(".0").append(i % 10).append(",1\r\n");
            long[] expected = isA ? expectedA : expectedB;
            expected[0] += i;
            expected[1] += i % 10;
            expected[2] += (i % 5) * 100L + i % 10;
            expected[3] += 1;
        }
        ChunkResult result = runWhole(content.toString(), bufferSize);

        assertStats(result.stats().get("A"), expectedA[0], expectedA[1], expectedA[2], expectedA[3]);
        assertStats(result.stats().get("BB"), expectedB[0], expectedB[1], expectedB[2], expectedB[3]);
        assertEquals(300, result.report().validRows());
        assertEquals(0, result.report().malformedRows());
    }

    @Test
    void treatsLfAndCrlfAlike() throws IOException {
        ChunkResult crlf = runWhole("A,2025-01-01,1,1,1,1\r\nA,2025-01-01,2,2,2,2\r\n", TINY_BUFFER);
        ChunkResult lf = runWhole("A,2025-01-01,1,1,1,1\nA,2025-01-01,2,2,2,2\n", TINY_BUFFER);

        assertStats(crlf.stats().get("A"), 3, 3, 300, 3);
        assertStats(lf.stats().get("A"), 3, 3, 300, 3);
    }

    @Test
    void parsesLastLineWithoutTrailingNewline() throws IOException {
        ChunkResult result = runWhole(HEADER + "\nA,2025-01-01,1,1,1,1\nA,2025-01-01,2,2,2,2", TINY_BUFFER);

        assertStats(result.stats().get("A"), 3, 3, 300, 3);
        assertEquals(2, result.report().validRows());
    }

    @Test
    void trailingCrlfDoesNotProduceBlankRow() throws IOException {
        ChunkResult result = runWhole(HEADER + "\r\nA,2025-01-01,1,1,1,1\r\n", TINY_BUFFER);

        assertEquals(0, result.report().malformedRows());
        assertEquals(2, result.report().lineCount());
    }

    @Test
    void countsBlankLineInTheMiddleAsMalformed() throws IOException {
        ChunkResult result = runWhole(HEADER + "\r\nA,2025-01-01,1,1,1,1\r\n\r\nA,2025-01-01,1,1,1,1\r\n",
                TINY_BUFFER);

        assertEquals(1, result.report().malformedRows());
        assertArrayEquals(new long[] {3}, result.report().firstMalformedLines());
    }

    @Test
    void skipsHeaderOnlyFile() throws IOException {
        ChunkResult result = runWhole(HEADER + "\r\n", TINY_BUFFER);

        assertTrue(result.stats().isEmpty());
        assertEquals(0, result.report().malformedRows());
        assertEquals(1, result.report().lineCount());
    }

    @Test
    void skipsUtf8ByteOrderMarkBeforeHeader() throws IOException {
        byte[] body = (HEADER + "\r\nA,2025-01-01,1,1,1,1\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[body.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(body, 0, withBom, 3, body.length);

        ChunkResult result = runWhole(withBom, true, TINY_BUFFER);

        assertEquals(0, result.report().malformedRows());
        assertEquals(1, result.report().validRows());
    }

    @Test
    void countsRepeatedHeaderAsMalformed() throws IOException {
        ChunkResult result = runWhole(HEADER + "\r\nA,2025-01-01,1,1,1,1\r\n" + HEADER + "\r\n",
                ChunkWorker.DEFAULT_BUFFER_SIZE);

        assertEquals(1, result.report().malformedRows());
        assertArrayEquals(new long[] {3}, result.report().firstMalformedLines());
    }

    @Test
    void parsesFirstLineAsDataWhenItIsNotTheHeader() throws IOException {
        ChunkResult result = runWhole("A,2025-01-01,1,1,1,1\r\nA,2025-01-01,1,1,1,1\r\n", TINY_BUFFER);

        assertEquals(2, result.report().validRows());
    }

    @Test
    void doesNotSkipHeaderOutsideTheFirstChunk() throws IOException {
        byte[] content = (HEADER + "\r\nA,2025-01-01,1,1,1,1\r\n").getBytes(StandardCharsets.UTF_8);

        ChunkResult result = runWhole(content, false, ChunkWorker.DEFAULT_BUFFER_SIZE);

        assertEquals(1, result.report().malformedRows());
        assertEquals(1, result.report().validRows());
    }

    @Test
    void skipsLineLongerThanTheBufferAndCountsItOnce() throws IOException {
        String overlong = "A,2025-01-01,1,1,1,1" + " ".repeat(100) + "x";
        ChunkResult result = runWhole(HEADER + "\r\nA,2025-01-01,1,1,1,1\r\n" + overlong + "\r\nB,2025-01-01,2,2,2,2\r\n",
                TINY_BUFFER);

        assertEquals(1, result.report().malformedRows());
        assertArrayEquals(new long[] {3}, result.report().firstMalformedLines());
        assertStats(result.stats().get("A"), 1, 1, 100, 1);
        assertStats(result.stats().get("B"), 2, 2, 200, 2);
        assertEquals(4, result.report().lineCount());
    }

    @Test
    void skipsUnterminatedOverlongLastLine() throws IOException {
        ChunkResult result = runWhole("A,2025-01-01,1,1,1,1\n" + "z".repeat(100), TINY_BUFFER);

        assertEquals(1, result.report().validRows());
        assertEquals(1, result.report().malformedRows());
        assertArrayEquals(new long[] {2}, result.report().firstMalformedLines());
    }

    @Test
    void recordsChunkLocalLineNumbersOfMalformedRows() throws IOException {
        ChunkResult result = runWhole(HEADER + "\n"
                + "A,2025-01-01,1,1,1,1\n"
                + "A,bad,1,1,1,1\n"
                + "A,2025-01-01,1,1,1,1\n"
                + "A,2025-01-01,1,1,1.234,1\n"
                + "\"A\",2025-01-01,1,1,1,1\n", TINY_BUFFER);

        assertArrayEquals(new long[] {3, 5, 6}, result.report().firstMalformedLines());
        assertEquals(2, result.report().validRows());
    }

    @Test
    void keepsAndCountsAnomalousRows() throws IOException {
        ChunkResult result = runWhole("A,2025-01-01,5,9,1,1\nA,2025-01-01,10,2,1,3\nA,2025-01-01,10,2,1,1\n",
                TINY_BUFFER);

        assertEquals(3, result.report().validRows());
        assertEquals(1, result.report().clicksAboveImpressions());
        assertEquals(1, result.report().conversionsAboveClicks());
        assertStats(result.stats().get("A"), 25, 13, 300, 5);
    }

    @Test
    void treatsCampaignIdsCaseSensitively() throws IOException {
        Map<String, CampaignStats> stats = runWhole("cmp1,2025-01-01,1,1,1,1\nCMP1,2025-01-01,2,2,2,2\n",
                TINY_BUFFER).stats();

        assertEquals(2, stats.size());
        assertStats(stats.get("cmp1"), 1, 1, 100, 1);
        assertStats(stats.get("CMP1"), 2, 2, 200, 2);
    }

    @Test
    void keepsManyDistinctCampaignsApart() throws IOException {
        StringBuilder content = new StringBuilder();
        for (int round = 0; round < 3; round++) {
            for (int c = 0; c < 500; c++) {
                content.append("CMP").append(c).append(",2025-01-01,").append(c).append(",0,0,0\n");
            }
        }
        Map<String, CampaignStats> stats = runWhole(content.toString(), 4096).stats();

        assertEquals(500, stats.size());
        for (int c = 0; c < 500; c++) {
            assertEquals(3L * c, stats.get("CMP" + c).impressions());
        }
    }

    @Test
    void readsOnlyItsOwnRange() throws IOException {
        String first = "A,2025-01-01,1,1,1,1\n";
        String second = "B,2025-01-01,2,2,2,2\n";
        Path file = Files.writeString(dir.resolve("input.csv"), first + second);

        ChunkResult result = new ChunkWorker(file, new ByteRange(first.length(), first.length() + second.length()),
                false, TINY_BUFFER).call();

        assertEquals(1, result.report().validRows());
        assertStats(result.stats().get("B"), 2, 2, 200, 2);
        assertEquals(1, result.stats().size());
    }
}
