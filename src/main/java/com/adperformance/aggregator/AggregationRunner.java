package com.adperformance.aggregator;

import com.adperformance.aggregator.ChunkSplitter.ByteRange;
import com.adperformance.aggregator.ChunkWorker.ChunkResult;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Runs the single-pass aggregation: split the file into newline-aligned chunks, aggregate each chunk on
 * its own thread, then merge the per-chunk maps and reports in file order.
 */
final class AggregationRunner {

    record AggregationResult(SortedMap<String, CampaignStats> totals, ParseReport report) {
    }

    private AggregationRunner() {
    }

    static AggregationResult run(Path input, int threads) throws IOException {
        return run(input, threads, ChunkWorker.DEFAULT_BUFFER_SIZE);
    }

    static AggregationResult run(Path input, int threads, int bufferSize) throws IOException {
        List<ByteRange> ranges;
        try (FileChannel channel = FileChannel.open(input, StandardOpenOption.READ)) {
            ranges = ChunkSplitter.split(channel, threads);
        }
        return merge(runWorkers(input, ranges, bufferSize));
    }

    private static List<ChunkResult> runWorkers(Path input, List<ByteRange> ranges, int bufferSize)
            throws IOException {
        if (ranges.isEmpty()) {
            return List.of();
        }
        try (ExecutorService pool = Executors.newFixedThreadPool(ranges.size())) {
            List<Future<ChunkResult>> futures = new ArrayList<>(ranges.size());
            for (int i = 0; i < ranges.size(); i++) {
                futures.add(pool.submit(new ChunkWorker(input, ranges.get(i), i == 0, bufferSize)));
            }
            List<ChunkResult> results = new ArrayList<>(ranges.size());
            for (Future<ChunkResult> future : futures) {
                results.add(await(future, pool));
            }
            return results;
        }
    }

    private static ChunkResult await(Future<ChunkResult> future, ExecutorService pool) throws IOException {
        try {
            return future.get();
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Interrupted while aggregating");
        } catch (ExecutionException e) {
            pool.shutdownNow();
            Throwable cause = e.getCause();
            if (cause instanceof IOException io) {
                throw io;
            }
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IOException("Worker failed", cause);
        }
    }

    private static AggregationResult merge(List<ChunkResult> results) {
        SortedMap<String, CampaignStats> totals = new TreeMap<>();
        List<ParseReport> reports = new ArrayList<>(results.size());
        for (ChunkResult result : results) {
            for (Map.Entry<String, CampaignStats> entry : result.stats().entrySet()) {
                totals.computeIfAbsent(entry.getKey(), id -> new CampaignStats()).merge(entry.getValue());
            }
            reports.add(result.report());
        }
        return new AggregationResult(totals, ParseReport.mergeInFileOrder(reports));
    }
}
