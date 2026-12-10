package com.adperformance.aggregator;

import java.util.Arrays;
import java.util.List;

/**
 * Counts what happened while parsing: lines seen, valid rows, malformed rows (with the first few line
 * numbers) and kept-but-suspicious anomalies. Each worker fills its own report with chunk-local line
 * numbers; {@link #mergeInFileOrder(List)} turns them into global line numbers.
 */
final class ParseReport {

    static final int MAX_SAMPLES = 10;

    private long lineCount;
    private long validRows;
    private long malformedRows;
    private long clicksAboveImpressions;
    private long conversionsAboveClicks;
    private final long[] malformedLineSamples = new long[MAX_SAMPLES];
    private int sampleCount;

    void recordLine() {
        lineCount++;
    }

    void recordValid() {
        validRows++;
    }

    void recordMalformed(long lineNumber) {
        malformedRows++;
        if (sampleCount < MAX_SAMPLES) {
            malformedLineSamples[sampleCount++] = lineNumber;
        }
    }

    void recordClicksAboveImpressions() {
        clicksAboveImpressions++;
    }

    void recordConversionsAboveClicks() {
        conversionsAboveClicks++;
    }

    /**
     * Merges per-chunk reports given in file order. Each chunk's line numbers are shifted by the number of
     * lines in all earlier chunks, so the samples become global line numbers. Earlier chunks hold earlier
     * lines, so the first {@link #MAX_SAMPLES} samples kept are the first malformed lines of the file.
     */
    static ParseReport mergeInFileOrder(List<ParseReport> chunkReports) {
        ParseReport merged = new ParseReport();
        for (ParseReport chunk : chunkReports) {
            long lineOffset = merged.lineCount;
            for (int i = 0; i < chunk.sampleCount && merged.sampleCount < MAX_SAMPLES; i++) {
                merged.malformedLineSamples[merged.sampleCount++] = lineOffset + chunk.malformedLineSamples[i];
            }
            merged.lineCount = Math.addExact(merged.lineCount, chunk.lineCount);
            merged.validRows = Math.addExact(merged.validRows, chunk.validRows);
            merged.malformedRows = Math.addExact(merged.malformedRows, chunk.malformedRows);
            merged.clicksAboveImpressions = Math.addExact(merged.clicksAboveImpressions, chunk.clicksAboveImpressions);
            merged.conversionsAboveClicks = Math.addExact(merged.conversionsAboveClicks, chunk.conversionsAboveClicks);
        }
        return merged;
    }

    /** Returns e.g. {@code Skipped 3 malformed rows (first: 5, 9, 12)}. */
    String malformedSummary() {
        StringBuilder summary = new StringBuilder("Skipped ").append(malformedRows).append(" malformed rows");
        if (sampleCount > 0) {
            summary.append(" (first: ");
            for (int i = 0; i < sampleCount; i++) {
                if (i > 0) {
                    summary.append(", ");
                }
                summary.append(malformedLineSamples[i]);
            }
            summary.append(')');
        }
        return summary.toString();
    }

    long lineCount() {
        return lineCount;
    }

    long validRows() {
        return validRows;
    }

    long malformedRows() {
        return malformedRows;
    }

    long clicksAboveImpressions() {
        return clicksAboveImpressions;
    }

    long conversionsAboveClicks() {
        return conversionsAboveClicks;
    }

    long[] firstMalformedLines() {
        return Arrays.copyOf(malformedLineSamples, sampleCount);
    }
}
