package com.adperformance.aggregator;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits a file into contiguous, non-empty byte ranges that each start at offset 0 or right after a
 * {@code \n}, so no line is ever cut between two workers.
 */
final class ChunkSplitter {

    record ByteRange(long start, long end) {
    }

    private static final int PROBE_SIZE = 64 * 1024;

    private ChunkSplitter() {
    }

    /**
     * Returns at most {@code parts} ranges, in file order, that together cover {@code [0, size)} without
     * overlap. An empty file gives an empty list; a file with fewer lines than {@code parts} gives fewer ranges.
     */
    static List<ByteRange> split(FileChannel channel, int parts) throws IOException {
        if (parts < 1) {
            throw new IllegalArgumentException("parts must be >= 1, was " + parts);
        }
        long size = channel.size();
        List<ByteRange> ranges = new ArrayList<>(parts);
        ByteBuffer probe = ByteBuffer.allocate(PROBE_SIZE);
        long start = 0;
        for (int i = 1; i < parts && start < size; i++) {
            long nominal = Math.multiplyExact(size, i) / parts;
            long boundary = nextLineStart(channel, Math.max(nominal, start), size, probe);
            if (boundary > start) {
                ranges.add(new ByteRange(start, boundary));
                start = boundary;
            }
        }
        if (start < size) {
            ranges.add(new ByteRange(start, size));
        }
        return ranges;
    }

    /** Returns the smallest offset {@code >= position} that is 0, {@code size}, or directly after a {@code \n}. */
    private static long nextLineStart(FileChannel channel, long position, long size, ByteBuffer probe)
            throws IOException {
        if (position == 0) {
            return 0;
        }
        long scanFrom = position - 1;
        while (scanFrom < size) {
            probe.clear();
            int read = channel.read(probe, scanFrom);
            if (read <= 0) {
                break;
            }
            for (int k = 0; k < read; k++) {
                if (probe.get(k) == '\n') {
                    return scanFrom + k + 1;
                }
            }
            scanFrom += read;
        }
        return size;
    }
}
