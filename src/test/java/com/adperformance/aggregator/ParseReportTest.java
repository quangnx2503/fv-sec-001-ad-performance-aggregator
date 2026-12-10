package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ParseReportTest {

    private static ParseReport chunk(int lines, long... malformedLines) {
        ParseReport report = new ParseReport();
        for (int i = 0; i < lines; i++) {
            report.recordLine();
        }
        for (long line : malformedLines) {
            report.recordMalformed(line);
        }
        for (int i = malformedLines.length; i < lines; i++) {
            report.recordValid();
        }
        return report;
    }

    @Test
    void shiftsChunkLocalLineNumbersByPrecedingLineCounts() {
        ParseReport merged = ParseReport.mergeInFileOrder(List.of(
                chunk(10, 2, 7),
                chunk(5),
                chunk(8, 1, 8)));

        assertArrayEquals(new long[] {2, 7, 16, 23}, merged.firstMalformedLines());
        assertEquals(23, merged.lineCount());
        assertEquals(4, merged.malformedRows());
        assertEquals(19, merged.validRows());
    }

    @Test
    void keepsOnlyTheFirstTenMalformedLinesOfTheFile() {
        ParseReport merged = ParseReport.mergeInFileOrder(List.of(
                chunk(20, 1, 2, 3, 4, 5, 6, 7, 8),
                chunk(20, 1, 2, 3, 4, 5)));

        assertArrayEquals(new long[] {1, 2, 3, 4, 5, 6, 7, 8, 21, 22}, merged.firstMalformedLines());
        assertEquals(13, merged.malformedRows());
    }

    @Test
    void countsAllMalformedRowsBeyondTheSampleLimit() {
        ParseReport report = new ParseReport();
        for (int i = 1; i <= 25; i++) {
            report.recordMalformed(i);
        }

        assertEquals(25, report.malformedRows());
        assertEquals(ParseReport.MAX_SAMPLES, report.firstMalformedLines().length);
    }

    @Test
    void sumsAnomalyCountersAcrossChunks() {
        ParseReport first = new ParseReport();
        first.recordClicksAboveImpressions();
        first.recordConversionsAboveClicks();
        ParseReport second = new ParseReport();
        second.recordClicksAboveImpressions();

        ParseReport merged = ParseReport.mergeInFileOrder(List.of(first, second));

        assertEquals(2, merged.clicksAboveImpressions());
        assertEquals(1, merged.conversionsAboveClicks());
    }

    @Test
    void summarisesMalformedRowsWithFirstLineNumbers() {
        ParseReport merged = ParseReport.mergeInFileOrder(List.of(chunk(10, 5, 9), chunk(5, 2)));

        assertEquals("Skipped 3 malformed rows (first: 5, 9, 12)", merged.malformedSummary());
    }

    @Test
    void summarisesCleanInputWithoutLineList() {
        assertEquals("Skipped 0 malformed rows", new ParseReport().malformedSummary());
    }

    @Test
    void mergingNoChunksGivesEmptyReport() {
        ParseReport merged = ParseReport.mergeInFileOrder(List.of());

        assertEquals(0, merged.lineCount());
        assertEquals(0, merged.malformedRows());
    }
}
