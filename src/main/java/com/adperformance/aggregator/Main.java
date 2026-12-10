package com.adperformance.aggregator;

import com.adperformance.aggregator.AggregationRunner.AggregationResult;
import com.adperformance.aggregator.CliArgs.UsageException;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

/**
 * CLI entry point: aggregates the input CSV per campaign and writes the top-10 CTR and CPA files.
 *
 * <p>Exit codes: 0 success (malformed rows are skipped and reported, not fatal), 1 I/O or processing
 * error, 2 usage error.
 */
public final class Main {

    static final int EXIT_OK = 0;
    static final int EXIT_FAILURE = 1;
    static final int EXIT_USAGE = 2;

    private static final double BYTES_PER_MB = 1024.0 * 1024.0;

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (CliArgs.isHelpRequest(args)) {
            out.println(CliArgs.USAGE);
            return EXIT_OK;
        }
        CliArgs cli;
        try {
            cli = CliArgs.parse(args);
        } catch (UsageException e) {
            err.println("Error: " + e.getMessage());
            err.println(CliArgs.USAGE);
            return EXIT_USAGE;
        }
        if (!Files.isRegularFile(cli.input()) || !Files.isReadable(cli.input())) {
            err.println("Error: input file not found or not readable: " + cli.input());
            return EXIT_FAILURE;
        }
        try {
            aggregate(cli, out, err);
            return EXIT_OK;
        } catch (IOException | UncheckedIOException e) {
            err.println("Error: " + describe(e));
            return EXIT_FAILURE;
        } catch (ArithmeticException e) {
            err.println("Error: a campaign total does not fit in a 64-bit counter (" + e.getMessage() + ")");
            return EXIT_FAILURE;
        }
    }

    private static void aggregate(CliArgs cli, PrintStream out, PrintStream err) throws IOException {
        long started = System.nanoTime();
        AggregationResult result = AggregationRunner.run(cli.input(), cli.threads());
        List<CampaignMetrics> campaigns = result.totals().entrySet().stream()
                .map(entry -> CampaignMetrics.of(entry.getKey(), entry.getValue()))
                .toList();
        List<CampaignMetrics> topCtr = Ranker.topByCtr(campaigns, Ranker.TOP_N);
        List<CampaignMetrics> topCpa = Ranker.topByCpa(campaigns, Ranker.TOP_N);
        CsvResultWriter.write(cli.output(), topCtr, topCpa);
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;

        ParseReport report = result.report();
        err.println(report.malformedSummary());
        out.printf(Locale.ROOT, "Processed %d rows from %s in %d ms (%d threads)%n",
                report.validRows(), cli.input(), elapsedMs, cli.threads());
        out.printf(Locale.ROOT, "Campaigns: %d, malformed: %d, anomalies: clicks>impressions=%d, conversions>clicks=%d%n",
                campaigns.size(), report.malformedRows(), report.clicksAboveImpressions(),
                report.conversionsAboveClicks());
        out.printf(Locale.ROOT, "Peak heap: %.1f MB%n", peakHeapBytes() / BYTES_PER_MB);
        out.printf(Locale.ROOT, "Wrote %s (%d rows), %s (%d rows)%n",
                cli.output().resolve(CsvResultWriter.CTR_FILE), topCtr.size(),
                cli.output().resolve(CsvResultWriter.CPA_FILE), topCpa.size());
    }

    /** Sum of the peak usage of every heap pool; an upper bound, as pools may peak at different times. */
    private static long peakHeapBytes() {
        long peak = 0;
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (pool.getType() == MemoryType.HEAP) {
                peak += pool.getPeakUsage().getUsed();
            }
        }
        return peak;
    }

    private static String describe(Exception e) {
        Throwable cause = e instanceof UncheckedIOException unchecked ? unchecked.getCause() : e;
        String message = cause.getMessage();
        String type = cause.getClass().getSimpleName();
        return message == null ? type : type + ": " + message;
    }
}
