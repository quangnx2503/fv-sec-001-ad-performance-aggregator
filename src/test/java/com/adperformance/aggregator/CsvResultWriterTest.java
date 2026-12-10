package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CsvResultWriterTest {

    private static final String HEADER_LINE =
            "campaign_id,total_impressions,total_clicks,total_spend,total_conversions,CTR,CPA\n";

    @TempDir
    Path dir;

    @Test
    void writesExactHeader() {
        assertEquals("campaign_id,total_impressions,total_clicks,total_spend,total_conversions,CTR,CPA",
                CsvResultWriter.HEADER);
    }

    @Test
    void rendersOnlyHeaderForEmptyRanking() {
        assertEquals(HEADER_LINE, CsvResultWriter.render(List.of()));
    }

    @Test
    void rendersBriefExampleRowWithScales242() {
        String csv = CsvResultWriter.render(List.of(new CampaignMetrics("CMP042", 125000, 6250, 1250050, 625)));

        assertEquals(HEADER_LINE + "CMP042,125000,6250,12500.50,625,0.0500,20.00\n", csv);
    }

    @Test
    void leavesUndefinedMetricsEmpty() {
        String csv = CsvResultWriter.render(List.of(
                new CampaignMetrics("NO_IMP", 0, 0, 100, 1),
                new CampaignMetrics("NO_CONV", 10, 1, 0, 0)));

        assertEquals(HEADER_LINE
                + "NO_IMP,0,0,1.00,1,,1.00\n"
                + "NO_CONV,10,1,0.00,0,0.1000,\n", csv);
    }

    @Test
    void writesLargeTotalsWithoutScientificNotationOrGrouping() {
        String csv = CsvResultWriter.render(List.of(
                new CampaignMetrics("BIG", 13_702_609_739L, 376_766_821L, 39_582_525_210L, 20_450_945L)));

        assertEquals(HEADER_LINE + "BIG,13702609739,376766821,395825252.10,20450945,0.0275,19.35\n", csv);
        assertFalse(csv.contains("E"));
    }

    @Test
    void createsMissingOutputDirectories() throws IOException {
        Path out = dir.resolve("nested").resolve("results");

        CsvResultWriter.write(out, List.of(), List.of());

        assertTrue(Files.isRegularFile(out.resolve(CsvResultWriter.CTR_FILE)));
        assertTrue(Files.isRegularFile(out.resolve(CsvResultWriter.CPA_FILE)));
    }

    @Test
    void writesEachRankingToItsOwnFile() throws IOException {
        CampaignMetrics a = new CampaignMetrics("A", 100, 10, 500, 5);
        CampaignMetrics b = new CampaignMetrics("B", 100, 5, 100, 5);

        CsvResultWriter.write(dir, List.of(a, b), List.of(b, a));

        assertEquals(HEADER_LINE + "A,100,10,5.00,5,0.1000,1.00\nB,100,5,1.00,5,0.0500,0.20\n",
                Files.readString(dir.resolve(CsvResultWriter.CTR_FILE)));
        assertEquals(HEADER_LINE + "B,100,5,1.00,5,0.0500,0.20\nA,100,10,5.00,5,0.1000,1.00\n",
                Files.readString(dir.resolve(CsvResultWriter.CPA_FILE)));
    }

    @Test
    void overwritesExistingResultFiles() throws IOException {
        Files.writeString(dir.resolve(CsvResultWriter.CTR_FILE), "stale content that is much longer\n".repeat(20));

        CsvResultWriter.write(dir, List.of(), List.of());

        assertEquals(HEADER_LINE, Files.readString(dir.resolve(CsvResultWriter.CTR_FILE)));
    }

    @Test
    void writesUtf8WithoutBomAndWithLfOnly() throws IOException {
        CsvResultWriter.write(dir, List.of(new CampaignMetrics("A", 1, 1, 1, 1)), List.of());

        byte[] bytes = Files.readAllBytes(dir.resolve(CsvResultWriter.CTR_FILE));
        String text = new String(bytes, StandardCharsets.UTF_8);
        assertEquals('c', bytes[0]);
        assertFalse(text.contains("\r"));
        assertTrue(text.endsWith(",1.0000,0.01\n"));
        assertFalse(text.endsWith("\n\n"));
    }
}
